from __future__ import annotations
import subprocess
import sys
from pathlib import Path
import typer
from typing import Optional
from rich.console import Console
from rich import box
from rich.table import Table
from marzoq.commands.config import _read_config

app = typer.Typer(help="Build and push a service image with podman.")
console = Console()

def _run(cmd: list[str]) -> None:
    """Run a shell command, streaming output live. Exits on failure."""
    console.print(f"[dim]$ {' '.join(cmd)}[/dim]")
    result = subprocess.run(cmd)
    if result.returncode != 0:
        console.print(f"[bold red]✖  Command failed (exit {result.returncode})[/bold red]")
        raise typer.Exit(result.returncode)

@app.command()
def build_cmd(
    service: str = typer.Argument(..., help="Name of the service to build."),
    tag: str = typer.Option("latest", "--tag", "-t", help="Image tag (default: latest)."),
    registry: Optional[str] = typer.Option(None, "--registry", "-r", help="upload registry (default: from config)."),
) -> None:
    """
    Build, tag, and push a service image.
    \b
    Examples:
      mzq build api
      mzq build api --tag v1.2.3
      mzq build worker --registry dev
    """
    cfg = _read_config()
    root_dir = cfg["MARZOQ_ROOT_DIR"]
    registry = registry or cfg["REGISTRY"]
    context  = str(Path(root_dir) / "services" / service)
    local_image    = f"{service}:local"
    registry_image = f"{registry}/{service}:{tag}"
    # ── plan ─────────────────────────────────────────────────────────────────
    table = Table(box=box.ROUNDED, show_header=False, border_style="bright_black", pad_edge=True)
    table.add_column(style="dim")
    table.add_column(style="bold white")
    table.add_row("service",  service)
    table.add_row("context",  context)
    table.add_row("local",    local_image)
    table.add_row("push →",   registry_image)
    console.print()
    console.print("[bold cyan]marzoq build[/bold cyan]")
    console.print(table)
    console.print()
    # ── steps ────────────────────────────────────────────────────────────────
    steps = [
        ("Build",  ["podman", "build", "-t", local_image, context]),
        ("Tag",    ["podman", "tag",   local_image, registry_image]),
        ("Push",   ["podman", "push",  registry_image]),
    ]
    for label, cmd in steps:
        console.rule(f"[cyan]{label}[/cyan]")
        _run(cmd)
    console.print()
    console.print(f"[green]✔[/green]  [bold]{service}[/bold] pushed as [cyan]{registry_image}[/cyan]")