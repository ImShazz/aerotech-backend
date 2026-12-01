#!/usr/bin/env bash
# Bootstrap de despliegue para AeroTech Avionics en Amazon Linux 2023 (EC2).
# Uso: curl -sSL https://raw.githubusercontent.com/ImShazz/aerotech-backend/main/deploy/aws-bootstrap.sh | sudo bash
set -euo pipefail

APP_DIR=/opt/aerotech
REPO_FRONT=https://github.com/ImShazz/aerotech-avionics.git
REPO_BACK=https://github.com/ImShazz/aerotech-backend.git
DB_HOST=aerotech-db.cwsejectjdjy.us-east-1.rds.amazonaws.com
DB_NAME=aerotech
DB_USER=aerotech
DB_PASSWORD='AeroTech2026!'
PUBLIC_IP=$(curl -s http://169.254.169.254/latest/meta-data/public-ipv4 || echo "localhost")

echo "==> Instalando paquetes base"
dnf -y update
dnf -y install java-21-amazon-corretto nodejs20 nginx git

echo "==> Preparando directorio"
mkdir -p "$APP_DIR"
chown ec2-user:ec2-user "$APP_DIR"

echo "==> Clonando repositorios"
sudo -u ec2-user git clone "$REPO_FRONT" "$APP_DIR/frontend" 2>/dev/null || (cd "$APP_DIR/frontend" && sudo -u ec2-user git pull)
sudo -u ec2-user git clone "$REPO_BACK" "$APP_DIR/backend" 2>/dev/null || (cd "$APP_DIR/backend" && sudo -u ec2-user git pull)

echo "==> Compilando backend"
cd "$APP_DIR/backend"
sudo -u ec2-user ./mvnw -q -DskipTests package

echo "==> Compilando frontend"
cd "$APP_DIR/frontend"
sudo -u ec2-user npm ci
sudo -u ec2-user npm run build

echo "==> Generando secreto JWT"
JWT_SECRET=$(openssl rand -base64 32)

echo "==> Configurando servicio systemd del backend"
cat > /etc/systemd/system/aerotech-backend.service <<EOF
[Unit]
Description=AeroTech Avionics Backend
After=network.target

[Service]
User=ec2-user
WorkingDirectory=$APP_DIR/backend
Environment=SPRING_PROFILES_ACTIVE=aws
Environment=DB_URL=jdbc:mysql://${DB_HOST}:3306/${DB_NAME}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
Environment=DB_USERNAME=${DB_USER}
Environment=DB_PASSWORD=${DB_PASSWORD}
Environment=JWT_SECRET=${JWT_SECRET}
Environment=CORS_ORIGINS=http://${PUBLIC_IP}
Environment=COOKIE_SECURE=false
Environment=SEED_ENABLED=true
ExecStart=/usr/bin/java -jar $APP_DIR/backend/target/aerotech-backend-0.0.1-SNAPSHOT.jar
Restart=always
RestartSec=5

[Install]
WantedBy=multi-user.target
EOF

systemctl daemon-reload
systemctl enable --now aerotech-backend

echo "==> Configurando Nginx"
cat > /etc/nginx/conf.d/aerotech.conf <<'EOF'
server {
    listen 80 default_server;
    server_name _;

    root /opt/aerotech/frontend/dist;
    index index.html;

    location / {
        try_files $uri $uri/ /index.html;
    }

    location /api/ {
        proxy_pass http://127.0.0.1:8080/api/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    location /swagger-ui/ {
        proxy_pass http://127.0.0.1:8080/swagger-ui/;
    }

    location /v3/api-docs {
        proxy_pass http://127.0.0.1:8080/v3/api-docs;
    }
}
EOF

# Remove default server block that conflicts
rm -f /etc/nginx/conf.d/default.conf 2>/dev/null || true
nginx -t
systemctl enable --now nginx
systemctl restart nginx

echo "==> Despliegue finalizado"
echo "URL publica: http://${PUBLIC_IP}"
echo "Swagger:     http://${PUBLIC_IP}/swagger-ui.html"
echo "Backend:     http://${PUBLIC_IP}/api"
echo "JWT_SECRET generado (guardar si se requiere): ${JWT_SECRET}"
