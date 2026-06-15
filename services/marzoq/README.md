# marzoq (`mzq`)

Team CLI for automation, pipelines, kubectl wrappers, and bash helpers.

## Install (once per machine)

```bash
git clone <your-repo> marzoq
cd marzoq
chmod +x install.sh && ./install.sh
source ~/.bashrc   # or ~/.zshrc
```

Both `marzoq` and `mzq` are registered as entry-points — they're identical.

---

## Commands

### `config`

Set or view the CLI context (saved to `~/.marzoq/config.env`).

```bash
# show current config
mzq config

# set values
mzq config --root-dir ~/projects/sh8t-el5msa-project
mzq config --marzoq-bot-url http://marzoq.github.svc.cluster.local

# both at once
mzq config --root-dir ~/projects --marzoq-bot-url http://bot.local

# reset to defaults
mzq config reset

# explicit show sub-command (same as bare `mzq config`)
mzq config show
```

**Options:**

| Flag | Default | Description |
|------|---------|-------------|
| `--root-dir` | `~/sh8t-el5msa-project` | Root dir the CLI operates in |
| `--marzoq-bot-url` | `marzoq.github.svc.cluster.local` | URL of the marzoq GitHub bot |

---

## Adding new commands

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

3. Done — `mzq mycmd --help` works immediately (no reinstall needed in editable mode).

---

## Config file

Stored at `~/.marzoq/config.env`. Plain key=value, easy to diff and commit.

```env
MARZOQ_ROOT_DIR=/home/you/sh8t-el5msa-project
MARZOQ_BOT_URL=marzoq.github.svc.cluster.local
```

Other commands can read config like this:

```python
from marzoq.commands.config import _read_config
cfg = _read_config()
root = cfg["MARZOQ_ROOT_DIR"]
```
