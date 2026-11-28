#!/usr/bin/env bash
set -euo pipefail
if [[ ${EUID} != 0 ]]; then echo '请在专用 Ubuntu 主机上以 sudo 执行' >&2;exit 1;fi
. /etc/os-release
[[ "$ID" == ubuntu ]] || { echo '当前脚本只适配 Ubuntu';exit 1; }
apt-get update
apt-get install -y ca-certificates curl git python3 util-linux
install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
chmod a+r /etc/apt/keyrings/docker.asc
arch=$(dpkg --print-architecture)
cat > /etc/apt/sources.list.d/docker.sources <<EOF
Types: deb
URIs: https://download.docker.com/linux/ubuntu
Suites: ${UBUNTU_CODENAME:-$VERSION_CODENAME}
Components: stable
Architectures: $arch
Signed-By: /etc/apt/keyrings/docker.asc
EOF
apt-get update
apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
systemctl enable --now docker
docker compose version
echo '运行环境就绪。请配置受限部署账号、可信镜像仓库、安全组、环境密钥和 TLS。'
