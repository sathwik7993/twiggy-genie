#!/usr/bin/env bash
# One-time setup for a fresh Ubuntu 22.04 VM. Safe to run again.
# Usage: bash setup-vm.sh [repo-url]
set -euo pipefail

REPO_URL="${1:-https://github.com/sathwik7993/twiggy-genie.git}"
APP_DIR="$HOME/twiggy-genie"

if [ "$(id -u)" -eq 0 ]; then
    echo "Run this as your normal user, not root. It uses sudo where needed." >&2
    exit 1
fi

apt_get() {
    sudo DEBIAN_FRONTEND=noninteractive NEEDRESTART_MODE=a apt-get -y "$@"
}

echo "==> Updating package lists"
apt_get update
apt_get install ca-certificates curl git ufw unattended-upgrades

echo "==> Installing Docker from Docker's apt repository"
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc
# shellcheck disable=SC1091
codename="$(. /etc/os-release && echo "$VERSION_CODENAME")"
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $codename stable" |
    sudo tee /etc/apt/sources.list.d/docker.list >/dev/null
apt_get update
apt_get install docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
sudo systemctl enable --now docker
sudo usermod -aG docker "$USER"

echo "==> Swap file (the image build needs more memory than a small VM has)"
if [ -z "$(swapon --show --noheadings)" ]; then
    if [ ! -f /swapfile ]; then
        sudo fallocate -l 2G /swapfile
        sudo chmod 600 /swapfile
        sudo mkswap /swapfile
    fi
    sudo swapon /swapfile
    if ! grep -q '^/swapfile ' /etc/fstab; then
        echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab >/dev/null
    fi
else
    echo "Swap already present, skipping"
fi

echo "==> Firewall: SSH, HTTP, HTTPS"
sudo ufw allow 22/tcp
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw allow 443/udp
sudo ufw --force enable

echo "==> Automatic security updates"
printf '%s\n' \
    'APT::Periodic::Update-Package-Lists "1";' \
    'APT::Periodic::Unattended-Upgrade "1";' |
    sudo tee /etc/apt/apt.conf.d/20auto-upgrades >/dev/null

echo "==> Getting the code into $APP_DIR"
if [ -d "$APP_DIR/.git" ]; then
    git -C "$APP_DIR" pull --ff-only
else
    git clone "$REPO_URL" "$APP_DIR"
fi

echo
echo "Done. Next:"
echo "  1. Log out and SSH in again, so your user can run docker without sudo"
echo "  2. cd $APP_DIR && cp -n .env.example .env && chmod 600 .env && nano .env"
echo "     (set POSTGRES_PASSWORD and DOMAIN)"
echo "  3. bash deploy/deploy.sh"
