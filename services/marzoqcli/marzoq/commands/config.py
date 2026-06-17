"""
marzoq config  —  set and inspect the CLI context.

Config is stored at ~/.marzoq/config.env so it persists across sessions.
"""

from __future__ import annotations

import os
from pathlib import Path
from typing import Optional

import typer
from dotenv import dotenv_values, set_key
from rich import box
from rich.console import Console
from rich.table import Table

# ── constants ────────────────────────────────────────────────────────────────

CONFIG_DIR = Path.home() / ".marzoq"
CONFIG_FILE = CONFIG_DIR / "config.env"

DEFAULTS = {
    "MARZOQ_ROOT_DIR": str(Path.home() / "sh8t-el5msa-project"),
    "MARZOQ_BOT_URL": "marzoq.github.svc.cluster.local",
    "REGISTRY": "zot.registry.svc.cluster.local:5000",
    "REGISTRY_PREFIX": "/sh8t-el5msa",
}

console = Console()
app = typer.Typer(
    help="Set or view the [bold cyan]marzoq[/bold cyan] CLI context.",
    no_args_is_help=False,
)

# ── helpers ──────────────────────────────────────────────────────────────────


def _ensure_config_file() -> None:
    CONFIG_DIR.mkdir(parents=True, exist_ok=True)
    if not CONFIG_FILE.exists():
        CONFIG_FILE.touch()
        for key, value in DEFAULTS.items():
            set_key(str(CONFIG_FILE), key, value)


def _read_config() -> dict[str, str]:
    _ensure_config_file()
    stored = dotenv_values(CONFIG_FILE)
    # fill in any missing keys with defaults
    return {**DEFAULTS, **{k: v for k, v in stored.items() if v is not None}}


def _write_key(key: str, value: str) -> None:
    _ensure_config_file()
    set_key(str(CONFIG_FILE), key, value)


# ── commands ─────────────────────────────────────────────────────────────────


@app.callback(invoke_without_command=True)
def config_cmd(
    ctx: typer.Context,
    root_dir: Optional[str] = typer.Option(
        None,
        "--root-dir",
        help="Root directory marzoq operates in.",
        show_default=False,
    ),
    bot_url: Optional[str] = typer.Option(
        None,
        "--bot-url",
        help="URL of the marzoq GitHub bot.",
        show_default=False,
    ),
    registry: Optional[str] = typer.Option(
        None,
        "--registry",
        help="Image registry marzoq pushes to",
        show_default=False,
    ),
    registry_prefix: Optional[str] = typer.Option(
        None,
        "--registry-prefix",
        help="Image registry prefix marzoq pushes to",
        show_default=False,
    ),
) -> None:
    """
    Set or show the current marzoq context.

    Run with no flags to print the current config.
    Pass flags to update individual values.

    \b
    Examples:
      mzq config
      mzq config --root-dir ~/projects/cool-thing
      mzq config --bot-url http://my-bot.internal
    """
    # If a sub-command was invoked (e.g. `mzq config reset`) let it run.
    if ctx.invoked_subcommand is not None:
        return

    updated = False

    if root_dir is not None:
        expanded = str(Path(root_dir).expanduser().resolve())
        _write_key("MARZOQ_ROOT_DIR", expanded)
        console.print(f"[green]passed[/green]  root-dir  →  [bold]{expanded}[/bold]")
        updated = True

    if bot_url is not None:
        _write_key("MARZOQ_BOT_URL", bot_url)
        console.print(f"[green]passed[/green]  bot-url   →  [bold]{bot_url}[/bold]")
        updated = True

    if registry is not None:
        _write_key("REGISTRY", registry)
        console.print(f"[green]passed[/green]  bot-url   →  [bold]{registry}[/bold]")
        updated = True

    if registry_prefix is not None:
        _write_key("REGISTRY_PREFIX", registry_prefix)
        console.print(
            f"[green]passed[/green]  bot-url   →  [bold]{registry_prefix}[/bold]"
        )
        updated = True

    if updated:
        console.print(f"\n[dim]Saved to {CONFIG_FILE}[/dim]")
    else:
        # No flags — just show current config
        _show_config()


@app.command("show")
def show_cmd() -> None:
    """Print the current marzoq config (same as running `mzq config` with no flags)."""
    _show_config()


@app.command("reset")
def reset_cmd(
    yes: bool = typer.Option(False, "--yes", "-y", help="Skip confirmation prompt."),
) -> None:
    """Reset all config values back to their defaults."""
    if not yes:
        typer.confirm("Reset all config to defaults?", abort=True)
    _ensure_config_file()
    for key, value in DEFAULTS.items():
        set_key(str(CONFIG_FILE), key, value)
    console.print("[green]passed[/green]  Config reset to defaults.")
    _show_config()


# ── internal display ──────────────────────────────────────────────────────────


def _show_config() -> None:
    cfg = _read_config()

    table = Table(
        box=box.ROUNDED,
        show_header=True,
        header_style="bold cyan",
        border_style="bright_black",
        pad_edge=True,
    )
    table.add_column("Key", style="bold white", no_wrap=True)
    table.add_column("Value", style="green")
    table.add_column("Source", style="dim")

    stored = dotenv_values(CONFIG_FILE) if CONFIG_FILE.exists() else {}

    rows = [
        ("root-dir", cfg["MARZOQ_ROOT_DIR"], "MARZOQ_ROOT_DIR"),
        ("bot-url", cfg["MARZOQ_BOT_URL"], "MARZOQ_BOT_URL"),
        ("registry", cfg["REGISTRY"], "REGISTRY"),
        ("registry-prefix", cfg["REGISTRY_PREFIX"], "REGISTRY_PREFIX"),
    ]

    for label, value, env_key in rows:
        source = "default" if stored.get(env_key) == DEFAULTS.get(env_key) else "custom"
        table.add_row(label, value, source)

    console.print()
    console.print("[bold cyan]marzoq[/bold cyan] context", highlight=False)
    console.print(table)
    console.print(f"[dim]Config file: {CONFIG_FILE}[/dim]\n")
