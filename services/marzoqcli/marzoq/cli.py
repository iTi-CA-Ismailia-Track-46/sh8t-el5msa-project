import typer
from rich.console import Console

from marzoq.commands import config, copy, zot
from marzoq.commands.build import build_cmd
from marzoq.commands.collect import collect_cmd
from marzoq.commands.deploy import deploy_cmd

app = typer.Typer(
    name="marzoq",
    help="[bold cyan]marzoq[/bold cyan] — team CLI for automation & pipelines.",
    rich_markup_mode="rich",
    no_args_is_help=True,
)

console = Console()

app.add_typer(config.app, name="config")
app.add_typer(copy.app, name="copy")
app.add_typer(zot.app, name="zot")
app.command(name="build")(build_cmd)
app.command(name="deploy")(deploy_cmd)
app.command(name="collect")(collect_cmd)

if __name__ == "__main__":
    app()
