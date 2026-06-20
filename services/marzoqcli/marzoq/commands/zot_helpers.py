"""
marzoq zot — shared helpers for talking to the zot registry and installing zli.
"""

from __future__ import annotations

import platform
from pathlib import Path

import httpx
import typer
from rich.console import Console

from marzoq.commands.config import _read_config

console = Console()

# ── zli setup constants ───────────────────────────────────────────────────────

ZLI_GITHUB_REPO = "project-zot/zot"
ZLI_INSTALL_DIR = Path.home() / ".local" / "bin"

# ── registry request helpers ────────────────────────────────────────────────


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
            # Local import to avoid a circular import: zot.py imports the
            # helpers in this module at module load time, so importing
            # delete_cmd back from zot.py has to happen lazily, at call time.
            from marzoq.commands.zot import delete_cmd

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


# ── zli install helper ──────────────────────────────────────────────────────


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
