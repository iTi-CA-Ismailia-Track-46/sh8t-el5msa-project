# marzoq (`mzq`)

Team CLI for automation, pipelines, container builds, and Kubernetes helpers. 

Both `marzoq` and `mzq` are registered as entry-points — they are identical.

---

## Installation & Removal

### Install (once per machine)

```bash
git clone <your-repo> marzoq
cd marzoq
chmod +x install.sh && ./install.sh
source ~/.bashrc   # or ~/.zshrc
```

### Uninstall

To completely remove the CLI, shell completions, and `.bashrc`/`.zshrc` entries:

```bash
chmod +x uninstall.sh && ./uninstall.sh
source ~/.bashrc   # or ~/.zshrc
```

---

## Configuration

Set or view the CLI context. Configuration is stored at `~/.marzoq/config.env`, keeping it persistent, plain key-value, and easy to inspect.

### `mzq config`

```bash
# Show current config
mzq config

# Set values
mzq config --root-dir ~/projects/sh8t-el5msa-project
mzq config --bot-url [http://marzoq.github.svc.cluster.local](http://marzoq.github.svc.cluster.local)
mzq config --registry custom.registry.local:5000/my-project

# Reset to defaults
mzq config reset
```

**Configuration Flags:**

| Flag | Env Key | Default | Description |
|------|---------|---------|-------------|
| `--root-dir` | `MARZOQ_ROOT_DIR` | `~/sh8t-el5msa-project` | Root directory the CLI operates in |
| `--bot-url` | `MARZOQ_BOT_URL` | `marzoq.github.svc.cluster.local` | URL of the GitHub bot |
| `--registry` | `REGISTRY` | `zot.registry.svc.cluster.local:5000/sh8t-el5msa` | Image registry for pushes |

---

## Core Commands

### `mzq build`
Build, tag, and push a service image using `podman`.

```bash
mzq build api
mzq build worker --tag v1.2.3 --registry custom-registry
```

| Argument / Flag | Default | Description |
|-----------------|---------|-------------|
| `service` (Arg) | *Required* | Name of the service to build |
| `--tag`, `-t` | `latest` | Image tag |
| `--registry`, `-r` | From Config | Override the upload registry |

### `mzq deploy`
Deploy a service to Kubernetes. Applies manifests, restarts the deployment, and optionally builds the image first or waits for the rollout.

```bash
mzq deploy frontend
mzq deploy frontend --build --wait
mzq deploy backend -p microservices -c manifests
```

| Argument / Flag | Default | Description |
|-----------------|---------|-------------|
| `service` (Arg) | *Required* | Name of the service to deploy |
| `--wait`, `-w` | `False` | Wait for rollout to complete (60s timeout) |
| `--build`, `-b` | `False` | Build and push the image before deploying |
| `--namespace`, `-n` | `sh8t-el5msa` | Namespace of the service |
| `--parent`, `-p` | `services` | Parent directory of the service |
| `--child`, `-c` | `k8s` | Child directory holding k8s manifests |

### `mzq copy secret`
Safely copy a Kubernetes secret from one namespace to another, stripping out environment-specific metadata.

```bash
mzq copy secret staging db-creds production
```

| Argument | Description |
|----------|-------------|
| `from_ns` | Source namespace |
| `name` | Name of the secret to copy |
| `to_ns` | Destination namespace |

### `mzq collect`
Collect all code in a directory (and its children) into a single text file. Useful for quickly passing context to LLMs. Automatically skips binary files and common ignored directories (e.g., `node_modules`, `.git`, `__pycache__`).

```bash
mzq collect .
mzq collect services/auth -o /tmp/auth_context.txt
mzq collect services/auth -e secrets -e .gitignore,noshow
```

| Argument / Flag | Default | Description |
|-----------------|---------|-------------|
| `path` (Arg) | *Required* | Path of the directory to collect |
| `--output`, `-o` | `<path>/combined_files_output.txt` | Output file path |
| `--exclude`, `-e` | *None* | Extra directories/files to exclude |

---

## Extending the CLI

1. Create `marzoq/commands/mycmd.py` with a Typer app:

```python
import typer
app = typer.Typer(help="Does something useful.")

@app.command()
def run(name: str = typer.Argument(...)):
    typer.echo(f"Hello {name}")
```

2. Register it in `marzoq/cli.py`:

```python
from marzoq.commands import mycmd
app.add_typer(mycmd.app, name="mycmd")
```

3. Done — `mzq mycmd --help` works immediately (no reinstall needed if installed via the script). Other commands can read the shared configuration like this:

```python
from marzoq.commands.config import _read_config
cfg = _read_config()
root = cfg["MARZOQ_ROOT_DIR"]
```