from __future__ import annotations
import typer
from pathlib import Path
from rich.console import Console

app = typer.Typer(help="Collect all the code in current directory and it's childen. Can be used to immediatly inform the robot of current context")
console = Console()

EXCLUDED_DIRS = {"node_modules", ".git", "__pycache__", ".venv", "venv", "build", "dist", ".mypy_cache", ".env"}

def collect_code(path: Path, output: Path) -> int:
    """Walk path, concatenate all files into output. Returns file count."""
    files_written = 0

    with open(output, "w", encoding="utf-8") as out:
        for file in sorted(path.rglob("*")):
            if not file.is_file():
                continue
            if file.resolve() == output.resolve():
                continue
            if any(part in EXCLUDED_DIRS for part in file.parts):
                continue

            out.write("=" * 80 + "\n")
            out.write(f"FILE PATH: {file.relative_to(path)}\n")
            out.write("=" * 80 + "\n")

            try:
                out.write(file.read_text(encoding="utf-8"))
            except (UnicodeDecodeError, PermissionError):
                out.write("[binary or unreadable file — skipped]\n")

            out.write("\n\n")
            files_written += 1

    return files_written


@app.command()
def collect_cmd(
    path: str = typer.Argument(..., help="Path of the directory to collect. Defaults to current directory."),
    output: str = typer.Option(None, "--output", "-o", help="Output file path (default: <path>/combined_files_output.txt)."),
    exclude: list[str] = typer.Option(None, "--exclude", "-e", help="Dirs and files to exclude from collection"),
) -> None:
    """
    Collect all code in a directory into a single file.

    \b
    Examples:
      mzq collect
      mzq collect services/auth
      mzq collect services/auth -o /tmp/auth_context.txt
      mzq collect services/auth -e secrets -e .gitignore,noshow
    """
    resolved_path = Path(path).expanduser().resolve()

    if not resolved_path.is_dir():
        console.print(f"[bold red]failed[/bold red]Not a directory: {resolved_path}")
        raise typer.Exit(1)

    resolved_output = Path(output).expanduser().resolve() if output else resolved_path / "combined_files_output.txt"

    console.print(f"\nCollecting [cyan]{resolved_path}[/cyan] → [bold]{resolved_output}[/bold]\n")

    if exclude:
        global EXCLUDED_DIRS
        for item in exclude:
            split_items = [i.strip() for i in item.split(",")]
            EXCLUDED_DIRS.update(split_items)
    
    count = collect_code(resolved_path, resolved_output)

    console.print(f"[green]passed[/green]  {count} files written to [bold]{resolved_output}[/bold]")