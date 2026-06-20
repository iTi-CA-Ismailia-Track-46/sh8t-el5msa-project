"""
marzoq zot  —  manage images in the zot OCI registry.
"""

from __future__ import annotations

import os
import platform
import shutil
import stat
import subprocess
from pathlib import Path
from typing import Optional

import httpx
import typer
from rich import box
from rich.console import Console
from rich.table import Table

from marzoq.commands.config import _read_config

app = typer.Typer(help="Manage images in the zot OCI registry.")
console = Console()

# ── setup constants ───────────────────────────────────────────────────────────

ZLI_GITHUB_REPO = "project-zot/zot"
ZLI_INSTALL_DIR = Path.home() / ".local" / "bin"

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


def _catalog() -> list[str]:
    """Fetch all repos from the registry."""
    data = _get("/v2/_catalog")
    return data.get("repositories", [])


def _complete_images(incomplete: str) -> list[str]:
    """Tab-completion: fetch live repo list from zot."""
    try:
        repos = _catalog()
        return [r for r in repos if r.startswith(incomplete)]
    except Exception:
        return []


def _prune_image(
    image: str, keep: str, yes: bool, force: bool, _quiet: bool = False
) -> None:
    """Core prune logic for a single image. Shared by prune_cmd and nuke_cmd."""
    if not _quiet:
        console.print(f"\n[bold cyan]{image}[/bold cyan]")

    data = _get(f"/v2/{image}/tags/list")
    all_tags: list[str] = data.get("tags") or []

    if not all_tags:
        console.print("  [dim]No tags found — nothing to prune.[/dim]")
        if not _quiet:
            raise typer.Exit(1)
        return

    to_delete = [t for t in all_tags if t != keep]

    if not to_delete:
        console.print(
            f"  [dim]Only tag is [bold]{keep}[/bold] — nothing to prune.[/dim]"
        )
        if not _quiet:
            raise typer.Exit(1)
        return

    keep_digest = _get_digest(image, keep)

    safe_to_delete: list[tuple[str, str]] = []
    skipped: list[str] = []
    for t in to_delete:
        d = _get_digest(image, t)
        if d == keep_digest:
            skipped.append(t)
        else:
            safe_to_delete.append((t, d))

    if skipped:
        console.print(
            f"  [dim]skipping {len(skipped)} tag(s) sharing digest with "
            f"[bold]{keep}[/bold]: {', '.join(skipped)}[/dim]"
        )

    if not safe_to_delete:
        console.print("  [dim]Nothing left to prune after digest check.[/dim]")
        if force and not _quiet:
            console.print("  [dim]--force: deleting repo entirely.[/dim]")
            delete_cmd([image])
        if not _quiet:
            raise typer.Exit(1)
        return

    console.print(
        f"  keeping [green]{keep}[/green], "
        f"deleting {len(safe_to_delete)} tag(s): "
        f"[dim]{', '.join(t for t, _ in safe_to_delete)}[/dim]"
    )

    if not yes:
        typer.confirm(f"  Prune '{image}'?", abort=True)

    all_ok = True
    for t, digest in safe_to_delete:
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

    if all_ok:
        console.print(
            f"  [green]passed[/green]  pruned {len(safe_to_delete)} tag(s), kept [bold]{keep}[/bold]"
        )
    else:
        console.print(
            "  [yellow]partial[/yellow]  some tags failed — check output above"
        )
        if not _quiet:
            raise typer.Exit(1)


def _zli_release_asset() -> tuple[str, str]:
    """
    Resolve the (version, download_url) of the latest zli binary release
    matching the current OS/architecture, from project-zot/zot on GitHub.
    """
    system = platform.system().lower()
    machine = platform.machine().lower()

    os_map = {"linux": "linux", "darwin": "darwin"}
    arch_map = {
        "x86_64": "amd64",
        "amd64": "amd64",
        "arm64": "arm64",
        "aarch64": "arm64",
    }

    zos = os_map.get(system)
    arch = arch_map.get(machine)
    if not zos or not arch:
        console.print(
            f"[bold red]Unsupported platform for zli:[/bold red] {system}/{machine}"
        )
        raise typer.Exit(1)

    asset_name = f"zli-{zos}-{arch}"

    try:
        r = httpx.get(
            f"https://api.github.com/repos/{ZLI_GITHUB_REPO}/releases/latest",
            timeout=10,
            follow_redirects=True,
        )
        r.raise_for_status()
        data = r.json()
    except Exception as e:
        console.print(f"[bold red]Failed to query GitHub releases:[/bold red] {e}")
        raise typer.Exit(1)

    version = data.get("tag_name", "")
    for asset in data.get("assets", []):
        if asset.get("name") == asset_name:
            return version, asset["browser_download_url"]

    console.print(
        f"[bold red]No release asset found:[/bold red] [bold]{asset_name}[/bold] "
        f"(latest tag: {version or 'unknown'})"
    )
    raise typer.Exit(1)


# ── commands ──────────────────────────────────────────────────────────────────


@app.command("images")
def images_cmd(
    mine: bool = typer.Option(
        False, "--mine", "-m", help="Show only repos under REGISTRY_PREFIX."
    ),
) -> None:
    """
    List all image repositories in the zot registry.

    \b
    Examples:
      mzq zot images
      mzq zot images --mine
    """
    cfg = _read_config()
    prefix = cfg["REGISTRY_PREFIX"].strip("/")

    repos = _catalog()

    if mine:
        repos = [r for r in repos if prefix and r.startswith(f"{prefix}/")]

    if not repos:
        console.print("[dim]No repositories found.[/dim]")
        return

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
        if prefix and repo.startswith(f"{prefix}/"):
            short = repo[len(prefix) + 1 :]
            label = f"[dim]{prefix}/[/dim]{short}"
        else:
            label = repo
        table.add_row(str(i), label)

    qualifier = " [dim](--mine)[/dim]" if mine else ""
    console.print()
    console.print(
        f"[bold cyan]zot registry[/bold cyan]{qualifier} — {len(repos)} repositor{'y' if len(repos) == 1 else 'ies'}"
    )
    console.print(table)
    console.print()


@app.command("image")
def image_cmd(
    image: str = typer.Argument(
        ...,
        help="Image name (e.g. auth or sh8t-el5msa/auth).",
        autocompletion=_complete_images,
    ),
    mine: bool = typer.Option(
        False,
        "--mine",
        "-m",
        help="Show only images that belong to sh8t-el5msa (e.g. sh8t-el5msa/auth).",
    ),
) -> None:
    """
    Show details for a single image repository.

    \b
    Examples:
      mzq zot image auth
      mzq zot image sh8t-el5msa/frontend
    """
    if mine:
        image = f"sh8t-el5msa/{image}"

    query = '{ ExpandedRepoInfo(repo: "' + image + '") { Images { Tag Digest Size } } }'
    data = _graphql(query)
    images_data = ((data.get("data") or {}).get("ExpandedRepoInfo") or {}).get(
        "Images"
    ) or []

    if not images_data:
        console.print(f"\n[yellow]image not found:[/yellow] [bold]{image}[/bold]\n")
        raise typer.Exit(1)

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
    images: list[str] = typer.Argument(
        ...,
        help="Image name(s) to delete (e.g. auth crud osman).",
        autocompletion=_complete_images,
    ),
    tag: Optional[str] = typer.Option(
        None,
        "--tag",
        "-t",
        help="Delete only this tag. Omit to delete all tags in the repo.",
    ),
    yes: bool = typer.Option(False, "--yes", "-y", help="Skip confirmation prompt."),
) -> None:
    """
    Delete one or more images (or a specific tag) from zot.

    Without --tag: deletes ALL tags in each repo.
    With --tag:    deletes that one tag across all given repos.

    \b
    Examples:
      mzq zot delete auth
      mzq zot delete auth crud osman --yes
      mzq zot delete auth --tag report
      mzq zot delete sh8t-el5msa/frontend --tag v1.2 --yes
    """
    for image in images:
        console.print(f"\n[bold cyan]{image}[/bold cyan]")

        if tag:
            if not yes:
                typer.confirm(f"  Delete tag '{tag}' from '{image}'?", abort=True)

            digest = _get_digest(image, tag)
            console.print(f"  [dim]digest: {digest}[/dim]")
            r = _delete(f"/v2/{image}/manifests/{digest}")

            if r.status_code in (200, 202):
                console.print(
                    f"  [green]passed[/green]  tag [bold]{tag}[/bold] deleted"
                )
            else:
                console.print(
                    f"  [bold red]failed ({r.status_code}):[/bold red] {r.text}"
                )
                raise typer.Exit(1)

        else:
            data = _get(f"/v2/{image}/tags/list")
            tags: list[str] = data.get("tags") or []

            if not tags:
                console.print("[dim]No tags found — nothing to delete.[/dim]")
                continue

            if not yes:
                typer.confirm(
                    f"  Delete ALL {len(tags)} tag(s) from '{image}'?",
                    abort=True,
                )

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

            if all_ok:
                console.print(f"  [green]passed[/green]  {len(tags)} tag(s) removed")
                console.print(
                    "  [dim]Repo will disappear from catalog after gc runs.[/dim]"
                )
            else:
                console.print(
                    "  [yellow]partial[/yellow]  some tags failed — check output above"
                )
                raise typer.Exit(1)


@app.command("prune")
def prune_cmd(
    image: str = typer.Argument(
        ...,
        help="Image to prune (e.g. sh8t-el5msa/auth).",
        autocompletion=_complete_images,
    ),
    keep: str = typer.Option(
        "latest", "--keep", "-k", help="Tag to keep (default: latest)."
    ),
    yes: bool = typer.Option(False, "--yes", "-y", help="Skip confirmation prompt."),
    force: bool = typer.Option(
        False,
        "--force",
        "-f",
        help="Delete the entire image if nothing left after prune.",
    ),
) -> None:
    """
    Delete all tags in a repo except the one specified by --keep.

    \b
    Examples:
      mzq zot prune sh8t-el5msa/auth
      mzq zot prune sh8t-el5msa/auth --keep v2.0
      mzq zot prune sh8t-el5msa/auth --yes
    """
    _prune_image(image=image, keep=keep, yes=yes, force=force)


@app.command("nuke")
def nuke_cmd(
    keep: str = typer.Option(
        "latest", "--keep", "-k", help="Tag to keep in each repo (default: latest)."
    ),
    mine: bool = typer.Option(
        False, "--mine", "-m", help="Only nuke repos under REGISTRY_PREFIX."
    ),
) -> None:
    """
    Prune ALL repos in the registry, keeping only --keep in each.

    Requires typing 'prune registry' to confirm. Cannot be skipped.

    \b
    Examples:
      mzq zot nuke
      mzq zot nuke --keep v2.0
      mzq zot nuke --mine
      mzq zot nuke --mine --keep v2.0
    """
    cfg = _read_config()
    prefix = cfg["REGISTRY_PREFIX"].strip("/")

    repos = _catalog()
    if mine:
        repos = [r for r in repos if prefix and r.startswith(f"{prefix}/")]

    if not repos:
        console.print("[dim]No repositories found.[/dim]")
        return

    scope = f"[bold]{prefix}/...[/bold]" if mine else "[bold]the entire registry[/bold]"
    console.print()
    console.print(
        f"[bold red]⚠  WARNING:[/bold red] This will prune [bold red]{len(repos)}[/bold red] "
        f"repo(s) in {scope}, keeping only [green]{keep}[/green] in each."
    )
    console.print(f"[dim]Repos affected: {', '.join(repos)}[/dim]")
    console.print()
    console.print(
        "  To confirm, type [bold cyan]prune registry[/bold cyan] and press Enter:"
    )

    answer = input("  > ").strip()
    if answer != "prune registry":
        console.print("[yellow]Aborted.[/yellow]")
        raise typer.Exit(0)

    console.print()
    any_failed = False
    for repo in repos:
        console.print(f"[bold cyan]{repo}[/bold cyan]")
        try:
            _prune_image(image=repo, keep=keep, yes=True, force=False, _quiet=True)
        except SystemExit:
            any_failed = True

    console.print()
    if any_failed:
        console.print(
            "[yellow]partial[/yellow]  some repos had failures — check output above"
        )
        raise typer.Exit(1)
    else:
        console.print(
            f"[green]passed[/green]  all repos pruned, kept [bold]{keep}[/bold] in each"
        )


@app.command("add")
def add_cmd(
    images: list[str] = typer.Argument(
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
    for image in images:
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
        console.print(
            f"[green]passed[/green]  [bold]{image}[/bold] pulled via zot proxy"
        )


@app.command("setup")
def setup_cmd(
    force: bool = typer.Option(
        False,
        "--force",
        "-f",
        help="Reinstall zli and overwrite its existing 'main' config entry.",
    ),
) -> None:
    """
    Install the zli CLI and point it at the zot registry as 'main'.

    Downloads the zli binary matching your OS/arch from the project-zot
    GitHub releases, installs it to ~/.local/bin, then runs
    `zli config add main https://<REGISTRY>` (and disables TLS verification
    to match how marzoq itself talks to the registry).

    \b
    Examples:
      mzq zot setup
      mzq zot setup --force
    """
    cfg = _read_config()
    registry_url = f"https://{cfg['REGISTRY']}"

    console.print()
    console.print("[bold cyan]marzoq zot setup[/bold cyan]")

    # ── install zli ──────────────────────────────────────────────────────
    target = ZLI_INSTALL_DIR / "zli"
    on_path = shutil.which("zli")

    if (on_path or target.exists()) and not force:
        location = on_path or str(target)
        console.print(
            f"  [dim]zli already installed at {location} — "
            f"skipping (use --force to reinstall)[/dim]"
        )
    else:
        version, url = _zli_release_asset()
        console.print(f"  [dim]downloading zli {version}…[/dim]")
        try:
            r = httpx.get(url, follow_redirects=True, timeout=60)
            r.raise_for_status()
        except Exception as e:
            console.print(f"[bold red]Download failed:[/bold red] {e}")
            raise typer.Exit(1)

        ZLI_INSTALL_DIR.mkdir(parents=True, exist_ok=True)
        target.write_bytes(r.content)
        target.chmod(target.stat().st_mode | stat.S_IXUSR | stat.S_IXGRP | stat.S_IXOTH)
        console.print(
            f"  [green]✔[/green] installed zli {version} → [bold]{target}[/bold]"
        )

        if str(ZLI_INSTALL_DIR) not in os.environ.get("PATH", "").split(os.pathsep):
            console.print(
                f"  [yellow]![/yellow] {ZLI_INSTALL_DIR} is not on your PATH — add it, e.g.:\n"
                f'      [dim]export PATH="{ZLI_INSTALL_DIR}:$PATH"[/dim]'
            )

    zli_bin = shutil.which("zli") or str(target)

    # ── configure zli's 'main' registry alias ──────────────────────────────
    if force:
        subprocess.run([zli_bin, "config", "remove", "main"], capture_output=True)

    result = subprocess.run(
        [zli_bin, "config", "add", "main", registry_url],
        capture_output=True,
        text=True,
    )

    if result.returncode != 0:
        stderr = (result.stderr or result.stdout).strip()
        if "exist" in stderr.lower():
            console.print(
                "  [dim]'main' already configured in zli — "
                "use [bold]mzq zot setup --force[/bold] to overwrite[/dim]"
            )
        else:
            console.print(f"  [bold red]zli config failed:[/bold red] {stderr}")
            raise typer.Exit(1)
    else:
        console.print(
            f"  [green]✔[/green] zli configured: [bold]main[/bold] → {registry_url}"
        )

    # registry uses a self-signed cert (marzoq itself uses verify=False),
    # so disable TLS verification on zli's side too
    subprocess.run(
        [zli_bin, "config", "main", "verify-tls", "false"], capture_output=True
    )

    console.print()
    console.print(
        "[green]passed[/green]  setup complete — try [bold]zli config -l[/bold]"
    )
