"""
marzoq zot  —  manage images in the zot OCI registry.
"""

from __future__ import annotations

import subprocess
from typing import Optional

import httpx
import typer
from rich import box
from rich.console import Console
from rich.table import Table

from marzoq.commands.config import _read_config

app = typer.Typer(help="Manage images in the zot OCI registry.")
console = Console()

# ── helpers ──────────────────────────────────────────────────────────────────


def _get(path: str) -> dict:
    cfg = _read_config()
    url = f"https://{cfg['REGISTRY']}{path}"
    try:
        r = httpx.get(url, verify=False, timeout=10)
        r.raise_for_status()
        return r.json()
    except httpx.HTTPStatusError as e:
        console.print(f"[bold red]HTTP {e.response.status_code}[/bold red] {url}")
        console.print(e.response.text)
        raise typer.Exit(1)
    except Exception as e:
        console.print(f"[bold red]Request failed:[/bold red] {e}")
        raise typer.Exit(1)


def _delete(path: str) -> httpx.Response:
    cfg = _read_config()
    url = f"https://{cfg['REGISTRY']}{path}"
    try:
        return httpx.delete(url, verify=False, timeout=10)
    except Exception as e:
        console.print(f"[bold red]Request failed:[/bold red] {e}")
        raise typer.Exit(1)


def _graphql(query: str) -> dict:
    cfg = _read_config()
    url = f"https://{cfg['REGISTRY']}/v2/_zot/ext/search"
    try:
        r = httpx.post(url, json={"query": query}, verify=False, timeout=10)
        r.raise_for_status()
        return r.json()
    except httpx.HTTPStatusError as e:
        console.print(f"[bold red]HTTP {e.response.status_code}[/bold red] {url}")
        console.print(e.response.text)
        raise typer.Exit(1)
    except Exception as e:
        console.print(f"[bold red]Request failed:[/bold red] {e}")
        raise typer.Exit(1)


def _get_digest(repo: str, tag: str) -> str:
    """Fetch the manifest digest for repo:tag. Exits if not found."""
    cfg = _read_config()
    url = f"https://{cfg['REGISTRY']}/v2/{repo}/manifests/{tag}"
    headers = {
        "Accept": (
            "application/vnd.docker.distribution.manifest.v2+json,"
            "application/vnd.oci.image.manifest.v1+json"
        )
    }
    try:
        r = httpx.head(url, headers=headers, verify=False, timeout=10)
        r.raise_for_status()
        digest = r.headers.get("docker-content-digest", "")
        if not digest:
            console.print(f"[bold red]No digest returned for {repo}:{tag}[/bold red]")
            raise typer.Exit(1)
        return digest
    except httpx.HTTPStatusError as e:
        console.print(
            f"[bold red]HTTP {e.response.status_code}[/bold red] — "
            f"tag [bold]{tag}[/bold] not found in [bold]{repo}[/bold]"
        )
        raise typer.Exit(1)


# ── commands ──────────────────────────────────────────────────────────────────


@app.command("images")
def images_cmd() -> None:
    """
    List all image repositories in the zot registry.

    \b
    Example:
      mzq zot images
    """
    cfg = _read_config()

    data = _get("/v2/_catalog")
    repos: list[str] = data.get("repositories", [])

    table = Table(
        box=box.ROUNDED,
        show_header=True,
        header_style="bold cyan",
        border_style="bright_black",
        pad_edge=True,
    )
    table.add_column("#", style="dim", justify="right", no_wrap=True)
    table.add_column("Repository", style="bold white")

    for i, repo in enumerate(repos):
        table.add_row(str(i), repo)

    console.print()
    console.print(
        f"[bold cyan]zot registry[/bold cyan] — {len(repos)} repositor{'y' if len(repos) == 1 else 'ies'}"
    )
    console.print(table)
    console.print()


@app.command("image")
def image_cmd(
    image: str = typer.Argument(
        ..., help="Image name (e.g. auth or sh8t-el5msa/auth)."
    ),
) -> None:
    """
    Show details for a single image repository.

    \b
    Examples:
      mzq zot image auth
      mzq zot image sh8t-el5msa/frontend
    """

    query = '{ ExpandedRepoInfo(repo: "' + image + '") { Images { Tag Digest Size } } }'
    data = _graphql(query)
    images_data = data.get("data", {}).get("ExpandedRepoInfo", {}).get("Images") or []

    if not images_data:
        console.print(f"[dim]No images found for [bold]{image}[/bold][/dim]")
        return

    table = Table(
        box=box.ROUNDED,
        show_header=True,
        header_style="bold cyan",
        border_style="bright_black",
        pad_edge=True,
    )
    table.add_column("Tag", style="bold white", no_wrap=True)
    table.add_column("Digest", style="dim")
    table.add_column("Size", style="green", justify="right")

    for img in images_data:
        tag = img.get("Tag") or "[dim]<untagged>[/dim]"
        digest = (img.get("Digest") or "")[:19] + "…"
        size = img.get("Size")
        size_str = f"{int(size) // 1024 // 1024} MB" if size else "—"
        table.add_row(tag, digest, size_str)

    console.print()
    console.print(
        f"[bold cyan]{image}[/bold cyan] — {len(images_data)} image{'s' if len(images_data) != 1 else ''}"
    )
    console.print(table)
    console.print()


@app.command("delete")
def delete_cmd(
    image: str = typer.Argument(
        ..., help="Image name (e.g. auth or sh8t-el5msa/auth)."
    ),
    tag: Optional[str] = typer.Option(
        None,
        "--tag",
        "-t",
        help="Delete only this tag. Omit to delete the entire repo.",
    ),
    yes: bool = typer.Option(False, "--yes", "-y", help="Skip confirmation prompt."),
) -> None:
    """
    Delete an image or a specific tag from zot.

    Without --tag: deletes ALL tags in the repo, removing it entirely.
    With --tag:    resolves the tag to its digest and deletes that manifest only.

    \b
    Examples:
      mzq zot delete auth
      mzq zot delete auth --tag report
      mzq zot delete sh8t-el5msa/frontend --tag v1.2 --yes
    """

    if tag:
        if not yes:
            typer.confirm(f"Delete tag '{tag}' from '{image}'?", abort=True)

        digest = _get_digest(image, tag)
        console.print(f"\n[dim]digest: {digest}[/dim]")
        r = _delete(f"/v2/{image}/manifests/{digest}")

        if r.status_code in (200, 202):
            console.print(
                f"[green]passed[/green]  tag [bold]{tag}[/bold] deleted from [bold]{image}[/bold]"
            )
        else:
            console.print(f"[bold red]Failed ({r.status_code}):[/bold red] {r.text}")
            raise typer.Exit(1)

    else:
        data = _get(f"/v2/{image}/tags/list")
        tags: list[str] = data.get("tags") or []

        if not tags:
            console.print(
                f"[dim]No tags found for [bold]{image}[/bold] — nothing to delete.[/dim]"
            )
            return

        if not yes:
            typer.confirm(
                f"Delete ALL {len(tags)} tag(s) from '{image}'? This removes the entire image.",
                abort=True,
            )

        console.print()
        all_ok = True
        for t in tags:
            digest = _get_digest(image, t)
            r = _delete(f"/v2/{image}/manifests/{digest}")
            if r.status_code in (200, 202):
                console.print(
                    f"  [green]✔[/green] deleted tag [bold]{t}[/bold]  [dim]{digest[:19]}…[/dim]"
                )
            else:
                console.print(
                    f"  [red]✖[/red] failed tag [bold]{t}[/bold] ({r.status_code}): {r.text}"
                )
                all_ok = False

        console.print()
        if all_ok:
            console.print(
                f"[green]passed[/green]  image [bold]{image}[/bold] fully deleted ({len(tags)} tag(s) removed)"
            )
            console.print(
                "All tags have been deleted, but the repo is still there. It will be cleaned up by [cyan]gc[/cyan] when the interval hits."
            )
        else:
            console.print(
                "[yellow]partial[/yellow]  some tags failed — check output above"
            )
            raise typer.Exit(1)


@app.command("add")
def add_cmd(
    image: str = typer.Argument(
        ..., help="Image to pull into zot (e.g. nginx:latest or library/alpine:3.19)."
    ),
) -> None:
    """
    Pull an image into zot (zot acts as a proxy/cache).

    Runs: podman pull <REGISTRY>/<image>

    \b
    Examples:
      mzq zot add nginx:latest
      mzq zot add library/alpine:3.19
      mzq zot add oven/bun:1.1
    """
    cfg = _read_config()
    full_ref = f"{cfg['REGISTRY']}/{image}"

    cmd = ["podman", "pull", full_ref]
    console.print()
    console.print("[bold cyan]marzoq zot add[/bold cyan]")
    console.print(f"[dim]$ {' '.join(cmd)}[/dim]\n")

    result = subprocess.run(cmd)
    if result.returncode != 0:
        console.print(
            f"[bold red]podman pull failed (exit {result.returncode})[/bold red]"
        )
        raise typer.Exit(result.returncode)

    console.print()
    console.print(f"[green]passed[/green]  [bold]{image}[/bold] pulled via zot proxy")
