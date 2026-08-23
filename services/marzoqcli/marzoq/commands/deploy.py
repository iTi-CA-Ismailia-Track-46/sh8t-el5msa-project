from __future__ import annotations

import subprocess
from pathlib import Path

import typer
from rich import box
from rich.console import Console
from rich.table import Table

from marzoq.commands.build import _build
from marzoq.commands.config import _read_config
from marzoq.commands.constants import AllServices, ServiceChoices, exclude

app = typer.Typer(help="Deploy a service to Kubernetes.")
console = Console()


def _kubectl(args: list[str]) -> None:
    """Run a kubectl command, streaming output live. Exits on failure."""
    cmd = ["kubectl", *args]
    console.print(f"[dim]$ {' '.join(cmd)}[/dim]")
    result = subprocess.run(cmd)
    if result.returncode != 0:
        console.print(f"[bold red]kubectl failed (exit {result.returncode})[/bold red]")
        raise typer.Exit(result.returncode)


@app.command()
def deploy_cmd(
    services: list[ServiceChoices] = typer.Argument(
        ..., help="Name of the service to deploy."
    ),
    wait: bool = typer.Option(
        False, "--wait", "-w", help="Wait for rollout to complete."
    ),
    build: bool = typer.Option(
        False, "--build", "-b", help="Build and push the image before deploying."
    ),
    tag: str = typer.Option(
        "latest",
        "--tag",
        "-t",
        help="Build and deploy the image with this tag. Doesn't change the actual manifest",
    ),
    no_cache: bool = typer.Option(
        False, "--no-cache", "-c", help="Build the image without using the cache."
    ),
    timeout: int = typer.Option(
        60,
        "--timeout",
        "-s",
        help="wait timeout. Only used with --wait flag. (default: 60s).",
    ),
    namespace: str = typer.Option(
        "sh8t-el5msa",
        "--namespace",
        "-n",
        help="Namespace of the service to deploy. (default: sh8t-el5msa).",
    ),
    parent: str = typer.Option(
        "services",
        "--parent",
        "-p",
        help="Parent dir of the service. (default: services).",
    ),
    child: str = typer.Option(
        "k8s",
        "--child",
        "-c",
        help="Child dir of the service that holds k8s manifests. (default: k8s).",
    ),
    excluded: list[ServiceChoices] = typer.Option(
        [],
        "--exclude",
        "-e",
        help="A list of services to exclude from deployment. Use with [cyan]all[/cyan]",
    ),
) -> None:
    """
    Deploy a service to Kubernetes.

    Applies manifests, restarts the deployment, and optionally waits for
    the rollout to finish.

    \b
    Examples:
      mzq deploy frontend
      mzq deploy frontend --wait
      mzq deploy frontend --build
      mzq deploy frontend -p microservices -c manifests
      mzq deploy all -e momiji -e auth
    """
    cfg = _read_config()
    root_dir = cfg["MARZOQ_ROOT_DIR"]
    registry = cfg["REGISTRY"]
    registry_prefix = cfg["REGISTRY_PREFIX"]

    if "all" in services:
        services = exclude(AllServices, excluded)

    for service in services:
        manifests = str(Path(root_dir) / parent / service / child)

        table = Table(
            box=box.ROUNDED,
            show_header=False,
            border_style="bright_black",
            pad_edge=True,
        )
        table.add_column(style="dim")
        table.add_column(style="bold white")
        table.add_row("service", service)
        table.add_row("namespace", namespace)
        table.add_row("manifests", manifests)
        table.add_row("build", "yes" if build else "no")
        table.add_row("wait", "yes" if wait else "no")
        console.print()
        console.print("[bold cyan]marzoq deploy[/bold cyan]")
        console.print(table)
        console.print()

        if build:
            console.rule("[cyan]Build[/cyan]")
            _build(
                service,
                tag=tag,
                no_cache=no_cache,
                registry=registry,
                registry_prefix=registry_prefix,
            )

        console.rule("[cyan]Apply[/cyan]")
        _kubectl(["apply", "-f", manifests])

        if tag != "latest":
            console.rule(f"Deployng [cyan]sh8t-el5msa/{service}:{tag}[/cyan]")
            _kubectl(
                [
                    "patch",
                    "deployment",
                    service,
                    "-n",
                    namespace,
                    "--type=json",
                    "-p",
                    f'[{{"op":"replace","path":"/spec/template/spec/containers/0/image","value":"{registry}{registry_prefix}/{service}:{tag}"}}]',
                ]
            )

        console.rule("[cyan]Restart[/cyan]")
        _kubectl(["rollout", "restart", f"deployment/{service}", "-n", namespace])

        if wait:
            console.rule("[cyan]Rollout Status[/cyan]")
            _kubectl(
                [
                    "rollout",
                    "status",
                    f"deployment/{service}",
                    "-n",
                    namespace,
                    f"--timeout={timeout}s",
                ]
            )

        console.print()
        console.print(
            f"[green]passed[/green]  [bold]{service}[/bold] deployed to namespace [cyan]{namespace}[/cyan]"
        )
