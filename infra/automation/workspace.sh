#!/bin/bash

set -e

# 1. Verify root privileges
if [ "$EUID" -ne 0 ]; then
  echo "Error: Please run this script as root or using sudo."
  exit 1
fi

echo "================================================="
echo "  Ubuntu Environment Provisioning Script"
echo "================================================="
echo ""

# 2. Gather Required Inputs
read -p "Enter the new OS username (e.g., broadside_dev): " TARGET_USER

# Prompt for password without echoing to the screen
read -s -p "Enter the password for $TARGET_USER: " USER_PASS
echo ""

# Prompt for GitHub specific details
read -p "Enter your GitHub Username: " GH_USER
read -p "Enter your GitHub Email: " GH_EMAIL

# Prompt for the GitHub token without echoing
read -s -p "Enter the GitHub Fine-grained PAT: " GH_TOKEN
echo ""

# Prompt for the user's existing public key
read -p "Enter your existing SSH Public Key (e.g., ssh-rsa AAAA...): " SSH_PUB_KEY
echo ""

# 3. User Creation & Sudoers Privilege Configuration
echo "[1/5] Creating user account and configuring sudo access..."
# useradd -m creates the home directory, -s sets the default shell
useradd -m -s /bin/bash "$TARGET_USER"
echo "$TARGET_USER:$USER_PASS" | chpasswd

# Add to standard sudo group
usermod -aG sudo "$TARGET_USER"

# Inject explicit sudoers configuration
echo "$TARGET_USER ALL=(ALL) NOPASSWD:ALL" | tee /etc/sudoers.d/"$TARGET_USER" > /dev/null
chmod 0440 /etc/sudoers.d/"$TARGET_USER"


# 4. Dependencies & Tooling Installation
echo "[2/5] Updating packages and installing Git & curl..."
apt-get update -yqq
apt-get install git curl -yqq

echo "[3/5] Installing GitHub CLI..."
mkdir -p -m 755 /etc/apt/keyrings
curl -fsSL https://cli.github.com/packages/githubcli-archive-keyring.gpg | dd of=/etc/apt/keyrings/githubcli-archive-keyring.gpg 2>/dev/null
chmod go+r /etc/apt/keyrings/githubcli-archive-keyring.gpg

echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/githubcli-archive-keyring.gpg] https://cli.github.com/packages stable main" | tee /etc/apt/sources.list.d/github-cli.list > /dev/null

apt-get update -yqq
apt-get install gh -yqq


# 5. Environment Authentication Using GitHub CLI & Git Config
echo "[4/5] Authenticating GitHub CLI and configuring Git for $TARGET_USER..."
# Switch to the new user context to authorize GitHub and set identity
su - "$TARGET_USER" -c "echo \"$GH_TOKEN\" | gh auth login --with-token"
su - "$TARGET_USER" -c "gh auth setup-git"
su - "$TARGET_USER" -c "git config --global user.name \"$GH_USER\""
su - "$TARGET_USER" -c "git config --global user.email \"$GH_EMAIL\""


# 6. Host-Side SSH Key Configuration
echo "[5/5] Configuring SSH access using provided public key..."
USER_HOME="/home/$TARGET_USER"
mkdir -p "$USER_HOME/.ssh"
chmod 700 "$USER_HOME/.ssh"
echo "$SSH_PUB_KEY" >> "$USER_HOME/.ssh/authorized_keys"
chmod 600 "$USER_HOME/.ssh/authorized_keys"
chown -R "$TARGET_USER":"$TARGET_USER" "$USER_HOME/.ssh"


# 7. Provide Next Steps
echo ""
echo "================================================="
echo "              PROVISIONING COMPLETE!             "
echo "================================================="
echo "The user $TARGET_USER has been created, authorized, and linked to GitHub."
echo "Global Git identity details have been set up for this user context."
echo "Your provided public key has been added to authorized_keys."
echo ""
echo "VS CODE REMOTE - SSH CONFIGURATION:"
echo "Add this block to your local ~/.ssh/config file:"
echo ""
echo "Host $TARGET_USER-env"
echo "    HostName <INSERT_SERVER_IP_HERE>"
echo "    User $TARGET_USER"
echo "    IdentityFile <PATH_TO_YOUR_EXISTING_PRIVATE_KEY>"
echo "    or paste \"ssh -i path/to/key.pem username@ip\" in remote ssh section of vscode"
echo "================================================="
