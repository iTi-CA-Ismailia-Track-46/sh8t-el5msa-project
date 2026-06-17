#!/usr/bin/env bash
set -euo pipefail

GREEN='\033[0;32m'; CYAN='\033[0;36m'; RED='\033[0;31m'; NC='\033[0m'
info()  { echo -e "${CYAN}[marzoq-uninstall]${NC} $*"; }
ok()    { echo -e "${GREEN}  ✔${NC} $*"; }
warn()  { echo -e "${RED}  !${NC} $*"; }

RC_FILE="$HOME/.bashrc"
[[ "$SHELL" == */zsh ]] && RC_FILE="$HOME/.zshrc"

info "Starting marzoq uninstallation..."

# 1. Uninstall marzoq via pipx
if command -v pipx &>/dev/null; then
    info "Uninstalling marzoq package..."
    pipx uninstall marzoq || warn "marzoq was not installed via pipx or already removed."
else
    warn "pipx not found. Skipping package uninstallation."
fi

# 2. Remove Shell Completion Files
info "Removing completion files..."
if [[ "$SHELL" == */zsh ]]; then
    rm -f "$HOME/.zfunc/_marzoq"
    # Clean up directory if it's completely empty
    [ -d "$HOME/.zfunc" ] && rmdir "$HOME/.zfunc" 2>/dev/null || true
else
    rm -f "$HOME/.bash_completions/marzoq"
    [ -d "$HOME/.bash_completions" ] && rmdir "$HOME/.bash_completions" 2>/dev/null || true
fi
ok "Completion files removed."

# 3. Clean up the RC file (.bashrc or .zshrc)
if [ -f "$RC_FILE" ]; then
    info "Cleaning up $RC_FILE..."

    # Create a temporary file for updates
    TMP_RC=$(mktemp)
    
    # Filter out lines injected by the installer using a sed/grep logic
    # This leaves your personal configurations perfectly intact.
    sed -e '/added by marzoq installer/d' \
        -e '/# marzoq completion/,/done/d' \
        -e '/# marzoq trailing space fix/,/|| true/d' \
        -e '/fpath.*zfunc/d' \
        "$RC_FILE" > "$TMP_RC"
    
    mv "$TMP_RC" "$RC_FILE"
    ok "$RC_FILE cleaned up."
else
    warn "$RC_FILE not found. Skipping file cleanup."
fi

# 4. Clear active completions from current memory
if [[ "$SHELL" != */zsh ]]; then
    info "Clearing current session bash completions..."
    complete -r mzq 2>/dev/null || true
    complete -r marzoq 2>/dev/null || true
fi

echo ""
echo -e "${GREEN}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"
echo -e "${CYAN}  marzoq has been successfully uninstalled!${NC}"
echo -e "${GREEN}━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━${NC}"
echo ""
echo "  To completely reset your current terminal session, run:"
echo -e "    ${CYAN}source $RC_FILE${NC}"
echo "  (Or simply close this terminal tab and open a new one)"
echo ""