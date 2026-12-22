#!/bin/bash
# Runs once, when the server is first created.
set -euxo pipefail

# Spare memory for short peaks
dd if=/dev/zero of=/swapfile bs=1M count=1024
chmod 600 /swapfile
mkswap /swapfile
swapon /swapfile
echo '/swapfile none swap sw 0 0' >>/etc/fstab

dnf install -y docker
plugins=/usr/local/lib/docker/cli-plugins
mkdir -p "$plugins"
curl -fsSL -o "$plugins/docker-compose" \
	https://github.com/docker/compose/releases/download/v5.8.1/docker-compose-linux-x86_64
echo "cf2713394ca63900da5d00e0be12045634cea93a504e1ab2f2ae24eed7f2d359  $plugins/docker-compose" | sha256sum -c
chmod +x "$plugins/docker-compose"
systemctl enable --now docker

# 22:00 UTC is 03:30 in India
cat >/etc/systemd/system/reset-demo.service <<'UNIT'
[Unit]
Description=Delete demo data

[Service]
Type=oneshot
ExecStart=/bin/bash /opt/expense-splitter/reset-demo.sh
UNIT
cat >/etc/systemd/system/reset-demo.timer <<'UNIT'
[Unit]
Description=Delete demo data every night

[Timer]
OnCalendar=*-*-* 22:00:00 UTC

[Install]
WantedBy=timers.target
UNIT
systemctl enable --now reset-demo.timer
touch /var/lib/expense-splitter-ready
