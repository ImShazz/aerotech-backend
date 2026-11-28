# Despliegue en AWS Academy

Guía para publicar AeroTech Avionics en **AWS Academy Learner Lab** usando
Amazon RDS (MySQL), una instancia EC2 con Nginx y el build estático del
frontend.

> **Importante:** el Learner Lab entrega credenciales temporales, un presupuesto
> limitado y reinicia la sesión cada cierto tiempo. No se pueden crear usuarios
> IAM ni usar servicios fuera de los habilitados. Guarda el trabajo en GitHub y
> documenta las capturas: al cerrar el laboratorio, las instancias pueden
> detenerse y los recursos se eliminan al terminar el curso.

---

## 1. Arquitectura propuesta

```mermaid
flowchart LR
    U[Usuario] -->|HTTPS/HTTP| N[Nginx en EC2]
    N -->|/| S[dist React]
    N -->|/api| B[Spring Boot :8080]
    B -->|JDBC 3306| R[(Amazon RDS MySQL)]
    B -->|logs| L[CloudWatch / journalctl]
```

Un solo origen (el dominio o IP de EC2) evita problemas con la cookie
`SameSite=Lax` del refresh token:

- Nginx sirve `dist/` en `/`.
- Nginx hace proxy de `/api` hacia `http://127.0.0.1:8080`.
- Spring Boot corre como servicio `systemd` en la misma instancia.
- La base de datos vive en RDS.

Alternativa: dos instancias (frontend en S3 + CloudFront y backend en EC2). En
ese caso hay que configurar CORS con credenciales, `SameSite=None; Secure` y
HTTPS en ambos lados.

---

## 2. Requisitos previos

1. Iniciar el **Learner Lab** y esperar a que el indicador esté en verde.
2. Tener el código en GitHub:
   - `https://github.com/ImShazz/aerotech-avionics`
   - `https://github.com/ImShazz/aerotech-backend`
3. Tener a mano las credenciales de la sesión (AWS Details → Show).
4. Región sugerida: `us-east-1` (la más usada en Academy).

---

## 3. Crear la base de datos en RDS

### 3.1 Instancia

1. Consola → **RDS** → **Create database**.
2. **Standard create** → **MySQL**.
3. Plantilla **Free tier**.
4. Configuración:
   - **DB instance identifier:** `aerotech-db`
   - **Master username:** `aerotech`
   - **Master password:** una contraseña robusta (guárdala)
   - **DB instance class:** `db.t3.micro` o `db.t4g.micro`
   - **Storage:** 20 GB gp2, sin autoscaling
5. **Connectivity:**
   - VPC: la **default** del laboratorio.
   - **Public access:** No.
   - **VPC security group:** crear uno nuevo llamado `aerotech-db-sg`.
6. **Additional configuration → Initial database name:** `aerotech`
7. Desactivar backups automáticos si el laboratorio lo permite (ahorra tiempo).
8. **Create database** y esperar a que el estado sea **Available**.

### 3.2 Security group de la base

En `aerotech-db-sg` agrega una regla de entrada:

| Tipo | Puerto | Origen |
| --- | --- | --- |
| MySQL/Aurora | 3306 | Security group de la instancia EC2 (`aerotech-web-sg`) |

No abras `3306` a `0.0.0.0/0`: la base solo debe aceptar tráfico desde EC2.

### 3.3 Endpoint

Copia el **endpoint** de RDS (por ejemplo
`aerotech-db.abc123xyz.us-east-1.rds.amazonaws.com`). Lo usarás en
`DB_URL`.

---

## 4. Crear la instancia EC2

1. Consola → **EC2** → **Launch instance**.
2. Configuración:
   - **Name:** `aerotech-web`
   - **AMI:** Amazon Linux 2023
   - **Instance type:** `t3.small` (mínimo recomendado para Java + Nginx;
     `t2.micro` puede quedarse corto al compilar).
   - **Key pair:** crear o seleccionar uno existente (descarga el `.pem`).
   - **Network settings:**
     - VPC default.
     - **Auto-assign public IP:** Enable.
     - Security group `aerotech-web-sg` con reglas:
       - SSH (22) desde **My IP**.
       - HTTP (80) desde `0.0.0.0/0`.
       - HTTPS (443) desde `0.0.0.0/0` (si usarás certificado).
3. **Storage:** 20 GB gp3.
4. Lanzar y esperar a que el estado sea **Running**.

Conéctate:

```bash
chmod 400 aerotech-key.pem
ssh -i aerotech-key.pem ec2-user@<IP_PUBLICA>
```

---

## 5. Preparar el servidor

### 5.1 Instalar Java 21, Git y Nginx

```bash
sudo dnf update -y
sudo dnf install -y java-21-amazon-corretto-headless git nginx
java -version
```

### 5.2 Clonar el backend

```bash
git clone https://github.com/ImShazz/aerotech-backend.git
cd aerotech-backend
chmod +x mvnw
./mvnw -q -DskipTests package
ls target/
```

Se genera `target/aerotech-backend-0.0.1-SNAPSHOT.jar` (el nombre puede variar).

### 5.3 Variables de entorno

Crea `/etc/aerotech.env`:

```bash
sudo tee /etc/aerotech.env > /dev/null <<'EOF'
PORT=8080
SPRING_PROFILES_ACTIVE=aws

DB_URL=jdbc:mysql://aerotech-db.abc123xyz.us-east-1.rds.amazonaws.com:3306/aerotech?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
DB_USERNAME=aerotech
DB_PASSWORD=CAMBIA_ESTA_CLAVE

JWT_SECRET=CAMBIA_POR_UN_SECRETO_BASE64_DE_AL_MENOS_32_BYTES
JWT_ACCESS_MINUTES=15
JWT_REFRESH_DAYS=7
COOKIE_SECURE=false

CORS_ORIGINS=http://<IP_PUBLICA_O_DOMINIO>
SEED_ENABLED=true
EOF

sudo chmod 600 /etc/aerotech.env
```

Genera `JWT_SECRET` con:

```bash
openssl rand -base64 48
```

> `COOKIE_SECURE=false` solo si vas a probar sobre HTTP sin certificado. En
> producción con HTTPS debes usar `true`; con `false` la cookie funciona en
> HTTP, pero es menos segura.

### 5.4 Servicio systemd

```bash
sudo tee /etc/systemd/system/aerotech.service > /dev/null <<'EOF'
[Unit]
Description=AeroTech Avionics API
After=network.target

[Service]
Type=simple
User=ec2-user
WorkingDirectory=/home/ec2-user/aerotech-backend
EnvironmentFile=/etc/aerotech.env
ExecStart=/usr/bin/java -jar /home/ec2-user/aerotech-backend/target/aerotech-backend-0.0.1-SNAPSHOT.jar
SuccessExitStatus=143
Restart=on-failure
RestartSec=5

[Install]
WantedBy=multi-user.target
EOF

sudo systemctl daemon-reload
sudo systemctl enable --now aerotech
sudo systemctl status aerotech
```

Revisa logs:

```bash
sudo journalctl -u aerotech -f
```

Prueba local:

```bash
curl http://localhost:8080/api/componentes?size=1
```

La primera ejecución crea las tablas y carga los datos de demostración.

---

## 6. Publicar el frontend

### 6.1 Compilar en local

En tu equipo:

```bash
cd aerotech-avionics
npm ci
npm run build
```

`dist/` contiene los archivos estáticos. Súbelos al servidor:

```bash
scp -i aerotech-key.pem -r dist/* ec2-user@<IP_PUBLICA>:/tmp/aerotech-dist
```

O clona el repositorio en EC2 e instala Node 20+ para compilar allí:

```bash
curl -fsSL https://rpm.nodesource.com/setup_20.x | sudo bash -
sudo dnf install -y nodejs
cd ~ && git clone https://github.com/ImShazz/aerotech-avionics.git
cd aerotech-avionics && npm ci && npm run build
```

### 6.2 Copiar el build

```bash
sudo mkdir -p /usr/share/nginx/aerotech
sudo cp -r /tmp/aerotech-dist/* /usr/share/nginx/aerotech/
# o, si compilaste en EC2:
# sudo cp -r ~/aerotech-avionics/dist/* /usr/share/nginx/aerotech/
```

### 6.3 Configurar Nginx

```bash
sudo tee /etc/nginx/conf.d/aerotech.conf > /dev/null <<'EOF'
server {
    listen 80;
    server_name _;

    root /usr/share/nginx/aerotech;
    index index.html;

    # SPA: cualquier ruta desconocida vuelve a index.html
    location / {
        try_files $uri $uri/ /index.html;
    }

    # API Spring Boot en el mismo origen
    location /api/ {
        proxy_pass http://127.0.0.1:8080/api/;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    # Documentación interactiva
    location /swagger-ui/ {
        proxy_pass http://127.0.0.1:8080/swagger-ui/;
        proxy_set_header Host $host;
    }
    location /v3/api-docs {
        proxy_pass http://127.0.0.1:8080/v3/api-docs;
        proxy_set_header Host $host;
    }

    client_max_body_size 2m;
}
EOF

sudo nginx -t
sudo systemctl enable --now nginx
sudo systemctl reload nginx
```

Si SELinux está en enforcing y Nginx no puede conectarse al backend:

```bash
sudo setsebool -P httpd_can_network_connect 1
```

Abre `http://<IP_PUBLICA>/` y verifica el catálogo.

---

## 7. HTTPS opcional con Let's Encrypt

Solo si tienes un dominio apuntando a la IP elástica de EC2:

```bash
sudo dnf install -y certbot python3-certbot-nginx
sudo certbot --nginx -d aerotech.tudominio.cl
```

Luego cambia en `/etc/aerotech.env`:

```env
COOKIE_SECURE=true
CORS_ORIGINS=https://aerotech.tudominio.cl
```

```bash
sudo systemctl restart aerotech
sudo systemctl reload nginx
```

---

## 8. Verificación

| Prueba | Comando / acción | Resultado esperado |
| --- | --- | --- |
| Catálogo público | `GET http://<IP>/api/componentes` | 200 con 14 componentes |
| Swagger | `http://<IP>/swagger-ui.html` | UI con todos los tags |
| Login | formulario con `admin@aerotech.cl` | Redirige a `/admin` |
| Sesión | recargar con F5 | Se mantiene la sesión |
| Cookies | DevTools → Application → Cookies | `aerotech_refresh` HttpOnly |
| Roles | login CLIENTE e ir a `/admin` | Acceso restringido |
| Base de datos | `mysql -h <endpoint> -u aerotech -p` | Tablas con datos |
| Pedido | crear orden y aprobarla | Stock descontado |

Consulta de la base desde EC2 (opcional):

```bash
sudo dnf install -y mariadb105
mysql -h aerotech-db.abc123xyz.us-east-1.rds.amazonaws.com -u aerotech -p aerotech
SHOW TABLES;
SELECT numero_orden, estado, total FROM pedido;
```

---

## 9. Operación

### Reiniciar servicios

```bash
sudo systemctl restart aerotech
sudo systemctl reload nginx
```

### Actualizar el backend

```bash
cd ~/aerotech-backend
git pull
./mvnw -q -DskipTests package
sudo systemctl restart aerotech
```

### Actualizar el frontend

```bash
cd ~/aerotech-avionics
git pull
npm ci
npm run build
sudo rm -rf /usr/share/nginx/aerotech/*
sudo cp -r dist/* /usr/share/nginx/aerotech/
sudo systemctl reload nginx
```

### Logs

```bash
sudo journalctl -u aerotech -n 200 --no-pager
sudo tail -f /var/log/nginx/error.log
```

---

## 10. Problemas frecuentes

| Síntoma | Causa probable | Solución |
| --- | --- | --- |
| `Communications link failure` | RDS inaccesible | Revisar security group y que EC2 y RDS estén en la misma VPC. |
| `Access denied for user` | Credenciales incorrectas | Revisar `/etc/aerotech.env`. |
| `502 Bad Gateway` | Backend no responde | `systemctl status aerotech`, revisar logs. |
| Login funciona y luego 401 | Cookie bloqueada | Servir frontend y API en el mismo origen o usar HTTPS + `SameSite=None`. |
| La cookie no se guarda | `COOKIE_SECURE=true` sobre HTTP | Usar HTTPS o `COOKIE_SECURE=false` en pruebas. |
| Página en blanco al recargar una ruta | Falta `try_files` | Revisar la configuración de Nginx. |
| `OutOfMemoryError` al compilar | Instancia muy pequeña | Usar `t3.small` o compilar en local y subir el jar. |
| Datos duplicados al reiniciar | `SEED_ENABLED=true` con datos existentes | El seed es idempotente; si persiste, revisar logs. |

---

## 11. Limpieza de recursos

Al terminar la demostración:

1. Detener o terminar la instancia EC2.
2. Eliminar la instancia RDS (desactivar **Deletion protection** si aplica).
3. Eliminar los security groups creados.
4. Confirmar en **Billing** que no queden recursos activos.

> En Learner Lab el presupuesto es limitado; detén los recursos cuando no los
> estés usando.

---

## 12. Alternativa con Docker

El backend incluye un `Dockerfile` multi-stage. En una instancia con Docker:

```bash
sudo dnf install -y docker
sudo systemctl enable --now docker
sudo usermod -aG docker ec2-user   # cerrar y volver a entrar

cd ~/aerotech-backend
docker build -t aerotech-backend .
docker run -d --name aerotech \
  --env-file /etc/aerotech.env \
  --restart unless-stopped \
  -p 127.0.0.1:8080:8080 \
  aerotech-backend
```

Nginx se configura igual que en la sección 6.3. Ventaja: no es necesario
instalar Java en el host. Desventaja: el build consume más CPU y disco.
