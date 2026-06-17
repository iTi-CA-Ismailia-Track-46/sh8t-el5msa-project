#!/usr/bin/env bash
set -euo pipefail

GREEN='\033[0;32m'; CYAN='\033[0;36m'; RED='\033[0;31m'; NC='\033[0m'
info()  { echo -e "${CYAN}[marzoq]${NC} $*"; }
ok()    { echo -e "${GREEN}  ✔${NC} $*"; }
err()   { echo -e "${RED}  ✖${NC} $*" >&2; exit 1; }

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
info "Installing marzoq from: $SCRIPT_DIR"

# ── ensure pipx ──────────────────────────────────────────────────────────────
if ! command -v pipx &>/dev/null; then
    info "pipx not found — installing via apt..."
    sudo apt-get install -y pipx 2>/dev/null || python3 -m pip install --user pipx
    python3 -m pipx ensurepath
fi
ok "pipx ready."

# ── install marzoq via pipx ───────────────────────────────────────────────────
info "Installing marzoq..."
pipx install --force "$SCRIPT_DIR"
ok "marzoq installed."

# ── ensure pipx bin dir is on PATH ───────────────────────────────────────────
PIPX_BIN="$HOME/.local/bin"
RC_FILE="$HOME/.bashrc"
[[ "$SHELL" == */zsh ]] && RC_FILE="$HOME/.zshrc"

if ! grep -qF "$PIPX_BIN" "$RC_FILE" 2>/dev/null; then
    echo "" >> "$RC_FILE"
    echo "export PATH=\"$PIPX_BIN:\$PATH\"  # added by marzoq installer" >> "$RC_FILE"
    ok "Added $PIPX_BIN to PATH in $RC_FILE"
else
    ok "PATH already set in $RC_FILE"
fi

# ── shell completion ──────────────────────────────────────────────────────────
info "Setting up shell completion..."
if [[ "$SHELL" == */zsh ]]; then
    mkdir -p ~/.zfunc
    marzoq --show-completion zsh > ~/.zfunc/_marzoq
    if ! grep -q "fpath.*zfunc" "$RC_FILE" 2>/dev/null; then
        echo 'fpath+=~/.zfunc; autoload -Uz compinit && compinit' >> "$RC_FILE"
    fi
else
    # bash — always regenerate so new commands are picked up
    COMP_DIR="$HOME/.bash_completions"
    mkdir -p "$COMP_DIR"
    marzoq --show-completion bash > "$COMP_DIR/marzoq"

    if ! grep -q "bash_completions" "$RC_FILE" 2>/dev/null; then
        echo "" >> "$RC_FILE"
        echo "# marzoq completion" >> "$RC_FILE"
        echo "for f in \$HOME/.bash_completions/*; do source \$f 2>/dev/null; done" >> "$RC_FILE"
    fi

    # trailing space fix — write once, idempotent
    if ! grep -q "nospace.*mzq" "$RC_FILE" 2>/dev/null; then
        echo "" >> "$RC_FILE"
        echo "# marzoq trailing space fix" >> "$RC_FILE"
        echo "complete -o nospace -F _mzq_completion mzq 2>/dev/null || true" >> "$RC_FILE"
        echo "complete -o nospace -F _marzoq_completion marzoq 2>/dev/null || true" >> "$RC_FILE"
    fi
fi
ok "Completion set up."

export PATH="$PIPX_BIN:$PATH"

echo ""
echo -e "${GREEN}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"
echo -e "${CYAN}  marzoq installed!${NC}"
echo -e "${GREEN}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"
echo ""
echo "  Reload your shell:"
echo -e "    ${CYAN}source $RC_FILE${NC}"
echo ""
echo "  Then try:"
echo -e "    ${CYAN}mzq --help${NC}"
echo -e "    ${CYAN}mzq config${NC}"
echo ""