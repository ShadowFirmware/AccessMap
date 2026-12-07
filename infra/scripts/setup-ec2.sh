#!/bin/bash
# Prepara una instancia EC2 con Ubuntu 22.04/24.04: Docker (+ compose), git y Jenkins.
# Uso:  sudo bash setup-ec2.sh
set -euo pipefail

if [ "$(id -u)" -ne 0 ]; then
  echo "Ejecútalo con sudo." >&2
  exit 1
fi

echo "### Paquetes base"
apt-get update -y
apt-get install -y ca-certificates curl gnupg git fontconfig openjdk-21-jre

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
curl -fsSL https://pkg.jenkins.io/debian-stable/jenkins.io-2023.key -o /usr/share/keyrings/jenkins-keyring.asc
echo "deb [signed-by=/usr/share/keyrings/jenkins-keyring.asc] https://pkg.jenkins.io/debian-stable binary/" \
  > /etc/apt/sources.list.d/jenkins.list
apt-get update -y
apt-get install -y jenkins

# Jenkins ejecuta "docker compose" en los pipelines
usermod -aG docker jenkins
usermod -aG docker "${SUDO_USER:-ubuntu}" || true
systemctl enable jenkins
systemctl restart jenkins

echo "### Red compartida entre el proxy inverso y los proyectos"
docker network inspect proxy-net > /dev/null 2>&1 || docker network create proxy-net

# Swap de 2 GB: 3 proyectos (6 contenedores por entorno) + MySQL + Jenkins no caben en 1-2 GB de RAM.
if ! swapon --show | grep -q /swapfile; then
  echo "### Swap de 2 GB"
  fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

echo
echo "Listo. Contraseña inicial de Jenkins:"
cat /var/lib/jenkins/secrets/initialAdminPassword
echo
echo "Abre http://<ip-publica>:8080 y cierra la sesión SSH para que tu usuario tome el grupo docker."
