import typer
from rich.console import Console
from marzoq.commands import config

app = typer.Typer(
    name="marzoq",
    help="[bold cyan]marzoq[/bold cyan] — team CLI for automation & pipelines.",
    rich_markup_mode="rich",
    no_args_is_help=True,
)

console = Console()

app.add_typer(config.app, name="config")

if __name__ == "__main__":
    app()
