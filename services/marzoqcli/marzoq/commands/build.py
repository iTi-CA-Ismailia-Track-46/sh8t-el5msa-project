from __future__ import annotations

import subprocess
from pathlib import Path

import typer
from rich import box
from rich.console import Console
from rich.table import Table

from marzoq.commands.config import _read_config
from marzoq.commands.constants import AllServices, ServiceChoices, exclude

app = typer.Typer(help="Build and push a service image with podman.")
console = Console()


def _run(cmd: list[str]) -> None:
    """Run a shell command, streaming output live. Exits on failure."""
    console.print(f"[dim]$ {' '.join(cmd)}[/dim]")
    result = subprocess.run(cmd)
    if result.returncode != 0:
        console.print(f"[bold red]Command failed (exit {result.returncode})[/bold red]")
        raise typer.Exit(result.returncode)


def _build(
    service: str, tag: str, no_cache: bool, registry: str, registry_prefix: str
) -> None:
    """Core build logic — callable from other commands without Typer magic."""
    cfg = _read_config()
    root_dir = cfg["MARZOQ_ROOT_DIR"]
    context = str(Path(root_dir) / "services" / service)
    local_image = f"{service}:local"
    registry_image = f"{registry}{registry_prefix}/{service}:{tag}"

    table = Table(
        box=box.ROUNDED, show_header=False, border_style="bright_black", pad_edge=True
    )
    table.add_column(style="dim")
    table.add_column(style="bold white")
    table.add_row("service", service)
    table.add_row("context", context)
    table.add_row("local", local_image)
    table.add_row("push →", registry_image)
    console.print()
    if no_cache:
        console.print("Building without [cyan]cache[/cyan]")
    console.print("[bold cyan]marzoq build[/bold cyan]")
    console.print(table)
    console.print()

    steps = [
        (
            "Build",
            [
                "podman",
                "build",
                *(["--no-cache"] if no_cache else []),
                "-t",
                local_image,
                context,
            ],
        ),
        ("Tag", ["podman", "tag", local_image, registry_image]),
        ("Push", ["podman", "push", registry_image]),
    ]
    for label, cmd in steps:
        console.rule(f"[cyan]{label}[/cyan]")
        _run(cmd)

    console.print()
    console.print(
        f"[green]passed[/green]  [bold]{service}[/bold] pushed as [cyan]{registry_image}[/cyan]"
    )


@app.command()
def build_cmd(
    services: list[ServiceChoices] = typer.Argument(
        ..., help="Name of the service to build."
    ),
    tag: str = typer.Option(
        "latest", "--tag", "-t", help="Image tag (default: latest)."
    ),
    no_cache: bool = typer.Option(
        False, "--no_cache", "-n", help="Fresh build (default: false)."
    ),
    registry: str = typer.Option(
        None, "--registry", "-r", help="Upload registry (default: from config)."
    ),
    registry_prefix: str = typer.Option(
        None, "--registry-prefix", help="Upload registry prefix (default: from config)."
    ),
    excluded: list[ServiceChoices] = typer.Option(
        [],
        "--exclude",
        "-e",
        help="A list of services to exclude from building. Use with [cyan]all[/cyan]",
    ),
) -> None:
    """
    Build, tag, and push a service image.

    \b
    Examples:
      mzq build api
      mzq build api --tag v1.2.3
      mzq build worker --registry dev
      mzq build all -e terminal -e crud
    """
    cfg = _read_config()

    if "all" in services:
        services = exclude(AllServices, excluded)

    for service in services:
        _build(
            service,
            tag,
            no_cache,
            registry or cfg["REGISTRY"],
            registry_prefix or cfg["REGISTRY_PREFIX"],
        )
