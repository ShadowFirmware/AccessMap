#!/bin/bash
# Prepara una instancia EC2 con Ubuntu 24.04: Docker (+ compose), git, Jenkins, swap y respaldos.
# Uso:  sudo bash setup-ec2.sh
set -euo pipefail

if [ "$(id -u)" -ne 0 ]; then
  echo "Ejecútalo con sudo." >&2
  exit 1
fi
cd "$(dirname "$0")"
export DEBIAN_FRONTEND=noninteractive

echo "### Paquetes base"
apt-get update -y
apt-get upgrade -y
apt-get install -y ca-certificates curl gnupg git fontconfig openjdk-21-jre unattended-upgrades

# Swap antes de instalar lo pesado: 3 proyectos + MySQL + Jenkins van justos de RAM.
if ! swapon --show | grep -q /swapfile; then
  echo "### Swap de 2 GB"
  fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

echo "### Docker Engine + plugin de compose"
install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
chmod a+r /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
  > /etc/apt/sources.list.d/docker.list
apt-get update -y
apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
systemctl enable --now docker

echo "### Jenkins (puerto 8080)"
curl -fsSL https://pkg.jenkins.io/debian-stable/jenkins.io-2026.key -o /usr/share/keyrings/jenkins-keyring.asc
echo "deb [signed-by=/usr/share/keyrings/jenkins-keyring.asc] https://pkg.jenkins.io/debian-stable binary/" \
  > /etc/apt/sources.list.d/jenkins.list
apt-get update -y
apt-get install -y jenkins

# Jenkins ejecuta "docker compose" en los pipelines. Ojo: esto equivale a darle root.
usermod -aG docker jenkins
systemctl enable jenkins
systemctl restart jenkins

echo "### Red compartida de los proyectos"
docker network inspect integradora > /dev/null 2>&1 || docker network create --subnet 172.30.0.0/16 integradora

echo "### Respaldo diario de MySQL"
install -m 0700 respaldo.sh /usr/local/sbin/respaldo-mysql
echo '0 9 * * * root /usr/local/sbin/respaldo-mysql' > /etc/cron.d/respaldo-mysql

echo "Listo. Contraseña inicial de Jenkins: sudo cat /var/lib/jenkins/secrets/initialAdminPassword"
