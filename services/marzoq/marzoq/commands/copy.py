from __future__ import annotations
import json
import subprocess
from typing import Optional
import typer
from rich.console import Console

app = typer.Typer(help="Copy k8s resources between namespaces.")
console = Console()


def _kubectl(args: list[str], input: Optional[str] = None) -> subprocess.CompletedProcess:
    """Run a kubectl command. Exits on failure."""
    cmd = ["kubectl", *args]
    console.print(f"[dim]$ {' '.join(cmd)}[/dim]")
    result = subprocess.run(cmd, input=input, capture_output=True, text=True)
    if result.returncode != 0:
        console.print(f"[bold red]kubectl failed:[/bold red]\n{result.stderr.strip()}")
        raise typer.Exit(result.returncode)
    return result


def _clean_metadata(resource: dict) -> dict:
    meta = resource.get("metadata", {})
    for field in ("namespace", "resourceVersion", "uid", "creationTimestamp", "ownerReferences"):
        meta.pop(field, None)
    resource["metadata"] = meta
    return resource


@app.command("secret")
def copy_secret(
    name: str = typer.Argument(..., help="Name of the secret to copy."),
    from_ns: str = typer.Argument(..., help="Source namespace."),
    to_ns: str = typer.Argument(..., help="Destination namespace."),
) -> None:
    """
    Copy a Kubernetes secret from one namespace to another.

    \b
    Examples:
      mzq copy secret mysecret ns1 ns2
      mzq copy secret db-creds staging production
    """
    # ── fetch ────────────────────────────────────────────────────────────────
    console.print(f"\nCopying secret [bold]{name}[/bold] from [cyan]{from_ns}[/cyan] → [cyan]{to_ns}[/cyan]\n")
    result = _kubectl(["get", "secret", name, "-n", from_ns, "-o", "json"])

    # ── clean ────────────────────────────────────────────────────────────────
    resource = json.loads(result.stdout)
    resource = _clean_metadata(resource)

    # ── apply ────────────────────────────────────────────────────────────────
    result2 = _kubectl(["apply", "-n", to_ns, "-f", "-"], input=json.dumps(resource))
    console.print(result2.stdout)
    console.print(f"\n[green]✔[/green]  secret [bold]{name}[/bold] copied to namespace [cyan]{to_ns}[/cyan]")