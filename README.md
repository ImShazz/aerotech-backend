# Backend AeroTech Avionics

API REST del portal B2B de aprovisionamiento de avionica de AeroTech Avionics.
Proyecto academico DSY1104 - Desarrollo Fullstack II (Duoc UC).

- Frontend (código): <https://github.com/ImShazz/aerotech-avionics>
- Backend (código): <https://github.com/ImShazz/aerotech-backend>
- Aplicación en vivo: <https://nikon-monitoring-tests-boating.trycloudflare.com>
- Swagger local: <http://localhost:8080/swagger-ui.html>

## Descripcion

El backend administra el catalogo de componentes de avionica, las empresas
compradoras, sus proyectos y las ordenes de compra. Incluye autenticacion JWT
con tres roles (`ADMIN`, `VENDEDOR`, `CLIENTE`), refresh token rotativo en
cookie `HttpOnly`, validacion de stock, calculo de IVA y un flujo de estados
para los pedidos.

## Tecnologias

- Java 21 + Spring Boot 3.5
- Spring Web, Spring Data JPA, Spring Security
- JWT (JJWT 0.12) + refresh token rotativo en cookie HttpOnly
- H2 en archivo (desarrollo) / MySQL (perfil `aws`)
- Swagger UI (springdoc-openapi)
- JUnit 5 + MockMvc

## Requisitos

- JDK 21
- No es necesario instalar Maven: el proyecto incluye `mvnw`.

## Ejecucion local

```bash
# Windows
mvnw.cmd spring-boot:run

# Linux / macOS
./mvnw spring-boot:run
```

- API: <http://localhost:8080>
- Swagger: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>
- Consola H2: <http://localhost:8080/h2-console>
  - JDBC URL: `jdbc:h2:file:./data/aerotech`
  - Usuario: `sa` / sin contrasena

La primera ejecucion crea `data/aerotech.mv.db` y carga 3 usuarios, 5 clientes,
14 componentes, 5 proyectos y 4 pedidos de demostracion.

## Usuarios de demostracion

| Rol | Correo | Contrasena |
| --- | --- | --- |
| ADMIN | admin@aerotech.cl | Admin123! |
| VENDEDOR | vendedor@aerotech.cl | Vendedor123! |
| CLIENTE | cliente@aerotech.cl | Cliente123! |

El usuario CLIENTE esta vinculado a la empresa **AeroSur Ingeniería**.

## Endpoints principales

| Recurso | Ruta | Acceso |
| --- | --- | --- |
| Autenticacion | `/api/auth/login`, `/refresh`, `/logout`, `/me` | Publico / cookie / autenticado |
| Componentes | `/api/componentes` | Lectura publica, escritura ADMIN/VENDEDOR |
| Clientes | `/api/clientes` | ADMIN / VENDEDOR |
| Proyectos | `/api/proyectos` | Autenticado (CLIENTE ve los suyos) |
| Pedidos | `/api/pedidos`, `/api/pedidos/{id}/estado` | Autenticado |
| Usuarios | `/api/usuarios` | ADMIN |
| Dashboard | `/api/dashboard/resumen` | Autenticado |

El detalle de cada operacion, DTOs y ejemplos esta en [`docs/API.md`](docs/API.md).

## Reglas de negocio

- El stock se valida al crear la orden y se descuenta al aprobarla con bloqueo
  pesimista (`PESSIMISTIC_WRITE`); al cancelar una orden aprobada se repone.
- Los precios se congelan en el detalle del pedido.
- El IVA (19 %) y los totales se calculan en el servidor con `BigDecimal`.
- El numero de orden usa el formato `PO-AAAA-NNNN`.
- Solo se permiten transiciones de estado validas.
- Los usuarios se desactivan en lugar de eliminarse.
- No se eliminan clientes o componentes con historial asociado.

## Pruebas

```bash
mvnw.cmd test
```

22 pruebas con JUnit 5 + MockMvc: autenticacion JWT, refresh con rotacion y
deteccion de reuso, roles, CRUD de componentes, IVA, stock, transiciones de
estado y aislamiento por cliente.

## Variables de entorno

| Variable | Descripcion | Default |
| --- | --- | --- |
| `PORT` | Puerto HTTP | `8080` |
| `JWT_SECRET` | Secreto Base64 (>= 256 bits) | valor de desarrollo |
| `JWT_ACCESS_MINUTES` | Duracion del access token | `15` |
| `JWT_REFRESH_DAYS` | Duracion del refresh token | `7` |
| `COOKIE_SECURE` | Cookie solo por HTTPS | `false` |
| `CORS_ORIGINS` | Origenes permitidos | `http://localhost:5173` |
| `SEED_ENABLED` | Cargar datos demo | `true` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Conexion MySQL (perfil `aws`) | - |

Copia `.env.example` como referencia.

## Perfil AWS (MySQL)

```bash
mvnw.cmd clean package
java -jar target/aerotech-backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=aws
```

Guia completa en [`docs/AWS_ACADEMY.md`](docs/AWS_ACADEMY.md).

## Estructura

```text
src/main/java/cl/aerotech/backend/
├── config/        Propiedades, OpenAPI, CORS y datos iniciales
├── controller/    Endpoints REST y autorizacion declarativa
├── domain/        Entidades JPA y enums del negocio
├── dto/           Contratos de entrada/salida con Bean Validation
├── exception/     Excepciones de negocio y ProblemDetail
├── repository/    Consultas Spring Data y bloqueos
├── security/      Filtro JWT, UserDetailsService y principal
└── service/       Reglas de negocio y transacciones
```

## Documentacion del proyecto

- [`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md) — capas, modelo de datos,
  seguridad y concurrencia.
- [`docs/API.md`](docs/API.md) — endpoints, DTOs, ejemplos y codigos HTTP.
- [`docs/PRUEBAS.md`](docs/PRUEBAS.md) — 22 pruebas de integración y evidencias.
- [`docs/AWS_ACADEMY.md`](docs/AWS_ACADEMY.md) — despliegue con RDS, EC2 y
  Nginx.
- [`DOCUMENTO_INTEGRACION.md`](https://github.com/ImShazz/aerotech-avionics/blob/main/DOCUMENTO_INTEGRACION.md)
  — integracion frontend/backend.
- [`MANUAL_USUARIO.md`](https://github.com/ImShazz/aerotech-avionics/blob/main/MANUAL_USUARIO.md)
  — manual de usuario con capturas.
