# API REST — AeroTech Avionics

Documentación de referencia de la API del portal B2B de aprovisionamiento de
aviónica.

- **Base URL local:** `http://localhost:8080`
- **Prefijo de recursos:** `/api`
- **Swagger UI:** <http://localhost:8080/swagger-ui.html>
- **OpenAPI JSON:** <http://localhost:8080/v3/api-docs>
- **Formato:** JSON (`application/json`); errores en
  `application/problem+json`.

---

## 1. Autenticación

### 1.1 Flujo general

1. `POST /api/auth/login` con correo y contraseña.
2. La respuesta incluye `accessToken` (JWT, 15 minutos) y el objeto `usuario`.
3. El servidor setea la cookie `aerotech_refresh` (`HttpOnly`, `SameSite=Lax`,
   `Path=/api/auth`), válida 7 días.
4. Cada petición protegida envía `Authorization: Bearer <accessToken>`.
5. Cuando el access token expira, el cliente llama a `POST /api/auth/refresh`;
   la cookie viaja automáticamente y se obtiene un nuevo access token.
6. `POST /api/auth/logout` revoca el refresh token y borra la cookie.

### 1.2 Login

```http
POST /api/auth/login
Content-Type: application/json
```

```json
{
  "email": "admin@aerotech.cl",
  "password": "Admin123!"
}
```

Respuesta `200 OK`:

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "usuario": {
    "id": 1,
    "nombre": "Administrador AeroTech",
    "email": "admin@aerotech.cl",
    "rol": "ADMIN",
    "clienteId": null,
    "clienteNombre": null
  }
}
```

Credenciales inválidas → `401 Unauthorized`.

### 1.3 Refresh

```http
POST /api/auth/refresh
Cookie: aerotech_refresh=<token>
```

Respuesta `200 OK` con la misma estructura del login y una **nueva** cookie.
Cada refresh rota el token: el anterior queda revocado. Si se reutiliza un
token revocado, el servidor revoca toda la familia y responde `401`.

### 1.4 Logout

```http
POST /api/auth/logout
Cookie: aerotech_refresh=<token>
```

Respuesta `204 No Content` y cookie con `Max-Age=0`.

### 1.5 Sesión actual

```http
GET /api/auth/me
Authorization: Bearer <accessToken>
```

Respuesta `200 OK`:

```json
{
  "id": 3,
  "nombre": "Carlos Pérez",
  "email": "cliente@aerotech.cl",
  "rol": "CLIENTE",
  "clienteId": 2,
  "clienteNombre": "AeroSur Ingeniería"
}
```

---

## 2. Convenciones

### 2.1 Paginación

Todos los listados aceptan `page` (base 0) y `size` (máximo 100). La respuesta
usa `PageResponse<T>`:

```json
{
  "contenido": [],
  "pagina": 0,
  "tamanio": 9,
  "totalElementos": 14,
  "totalPaginas": 2
}
```

### 2.2 Búsqueda y filtros

| Recurso | Parámetros |
| --- | --- |
| Componentes | `q`, `categoria`, `estado`, `page`, `size` |
| Clientes | `q`, `estado`, `page`, `size` |
| Proyectos | `q`, `clienteId`, `estado`, `page`, `size` |
| Pedidos | `q`, `estado`, `clienteId`, `page`, `size` |
| Usuarios | `q`, `rol`, `page`, `size` |

`q` busca en los campos descriptivos de cada recurso (nombre, código,
fabricante, empresa, contacto, correo, número de orden).

### 2.3 Errores (`ProblemDetail`)

```json
{
  "type": "about:blank",
  "title": "Conflicto de negocio",
  "status": 409,
  "detail": "El componente INS-3002 solo tiene 3 unidades disponibles.",
  "instance": "/api/pedidos"
}
```

Los errores de validación agregan `errors`:

```json
{
  "type": "about:blank",
  "title": "Validación de datos",
  "status": 400,
  "detail": "La solicitud contiene campos inválidos.",
  "instance": "/api/componentes",
  "errors": {
    "codigo": "El codigo es obligatorio",
    "precio": "El precio debe ser mayor que cero"
  }
}
```

| Código | Significado |
| --- | --- |
| 200 | Consulta o actualización correcta. |
| 201 | Recurso creado. |
| 204 | Sin contenido (logout, eliminación). |
| 400 | Datos inválidos. |
| 401 | Sin token, token inválido o credenciales incorrectas. |
| 403 | Rol sin permisos. |
| 404 | Recurso inexistente. |
| 409 | Conflicto de negocio o integridad referencial. |

---

## 3. Componentes

### `GET /api/componentes` — público

```http
GET /api/componentes?q=FCC&categoria=INSTRUMENTACION&page=0&size=9
```

```json
{
  "contenido": [
    {
      "id": 3,
      "codigo": "INS-3002",
      "nombre": "Computadora de vuelo FCC-320",
      "categoria": "INSTRUMENTACION",
      "descripcion": "Computadora de vuelo redundante para UAV táctico.",
      "fabricante": "Honeywell",
      "precio": 67200.00,
      "stock": 3,
      "stockMinimo": 4,
      "estado": "DISPONIBLE",
      "stockCritico": false
    }
  ],
  "pagina": 0,
  "tamanio": 9,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

`stockCritico` es `true` cuando `stock <= stockMinimo`.

### `GET /api/componentes/{id}` — público

`200 OK` con el componente o `404`.

### `POST /api/componentes` — ADMIN, VENDEDOR

```json
{
  "codigo": "NAV-1003",
  "nombre": "Unidad de referencia inercial IRU-9",
  "categoria": "NAVEGACION",
  "descripcion": "IRU de estado sólido con GNSS integrado.",
  "fabricante": "Northrop Grumman",
  "precio": 148000.00,
  "stock": 8,
  "stockMinimo": 2,
  "estado": "DISPONIBLE"
}
```

`201 Created` + `Location: /api/componentes/{id}`. Código duplicado → `409`.

### `PUT /api/componentes/{id}` — ADMIN, VENDEDOR

Mismo cuerpo que `POST`. `200 OK` con el componente actualizado.

### `DELETE /api/componentes/{id}` — ADMIN, VENDEDOR

`204 No Content`. Si el componente aparece en pedidos → `409`; usar estado
`DESCONTINUADO`.

---

## 4. Clientes

Todas las operaciones requieren **ADMIN** o **VENDEDOR**.

### `GET /api/clientes`

```http
GET /api/clientes?q=aero&estado=ACTIVO&page=0&size=10
```

```json
{
  "contenido": [
    {
      "id": 2,
      "empresa": "AeroSur Ingeniería",
      "contacto": "Carlos Pérez",
      "correo": "carlos.perez@aerosur.cl",
      "telefono": "+56 2 2345 6789",
      "pais": "Chile",
      "estado": "ACTIVO",
      "fechaRegistro": "2026-01-15T12:00:00Z"
    }
  ],
  "pagina": 0,
  "tamanio": 10,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### `GET /api/clientes/{id}`

`200 OK` o `404`.

### `POST /api/clientes`

```json
{
  "empresa": "Andes Defence Systems",
  "contacto": "María Soto",
  "correo": "contacto@andesdefence.cl",
  "telefono": "+56 2 2987 6543",
  "pais": "Chile",
  "estado": "ACTIVO"
}
```

`201 Created`. Correo duplicado → `409`.

### `PUT /api/clientes/{id}`

Mismo cuerpo. `200 OK`.

### `DELETE /api/clientes/{id}`

`204 No Content`. Si tiene pedidos, proyectos o usuarios → `409`; cambiar a
estado `INACTIVO`.

---

## 5. Proyectos

### `GET /api/proyectos` — autenticado

- **CLIENTE:** solo ve los proyectos de su empresa (`clienteId` se fuerza en el
  servidor).
- **ADMIN / VENDEDOR:** ven todos y pueden filtrar por `clienteId`.

```http
GET /api/proyectos?estado=EN_EJECUCION&page=0&size=10
```

### `GET /api/proyectos/{id}` — autenticado

Un CLIENTE que solicite un proyecto de otra empresa recibe `403`.

### `POST /api/proyectos` — ADMIN, VENDEDOR

```json
{
  "nombre": "Programa UAV Austral — Fase 2",
  "descripcion": "Integración de aviónica y pruebas de vuelo.",
  "clienteId": 2,
  "estado": "PLANIFICACION",
  "presupuesto": 250000000.00,
  "fechaInicio": "2026-12-01",
  "fechaEntrega": "2027-06-30"
}
```

`201 Created`. Fecha de entrega anterior al inicio → `400`.

### `PUT /api/proyectos/{id}` — ADMIN, VENDEDOR

Mismo cuerpo. `200 OK`.

### `DELETE /api/proyectos/{id}` — ADMIN, VENDEDOR

`204 No Content`.

---

## 6. Pedidos

### `GET /api/pedidos` — autenticado

- **CLIENTE:** solo sus pedidos.
- **ADMIN / VENDEDOR:** todos, con filtros.

```http
GET /api/pedidos?estado=PENDIENTE&q=PO-2026&page=0&size=10
```

```json
{
  "contenido": [
    {
      "id": 5,
      "numeroOrden": "PO-2026-0005",
      "clienteId": 2,
      "clienteNombre": "AeroSur Ingeniería",
      "creadoPor": "Carlos Pérez",
      "estado": "PENDIENTE",
      "observaciones": "Programa UAV Austral",
      "subtotal": 134400.00,
      "impuesto": 25536.00,
      "total": 159936.00,
      "fechaCreacion": "2026-11-30T17:29:00Z",
      "fechaActualizacion": "2026-11-30T17:29:00Z",
      "cantidadItems": 2,
      "detalles": [
        {
          "componenteId": 3,
          "codigo": "INS-3002",
          "nombre": "Computadora de vuelo FCC-320",
          "cantidad": 2,
          "precioUnitario": 67200.00,
          "subtotal": 134400.00
        }
      ]
    }
  ],
  "pagina": 0,
  "tamanio": 10,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

### `GET /api/pedidos/{id}` — autenticado

Un CLIENTE solo puede consultar pedidos de su empresa (`403` en caso
contrario).

### `POST /api/pedidos` — autenticado

**CLIENTE:** no envía `clienteId`; el servidor usa su empresa.

```json
{
  "observaciones": "Programa UAV Austral",
  "items": [
    { "componenteId": 3, "cantidad": 2 }
  ]
}
```

**ADMIN / VENDEDOR:** deben enviar `clienteId`.

```json
{
  "clienteId": 2,
  "observaciones": "Reposición de stock",
  "items": [
    { "componenteId": 3, "cantidad": 2 },
    { "componenteId": 8, "cantidad": 1 }
  ]
}
```

El servidor:

1. Valida stock y estado vendible de cada componente.
2. Congela el precio unitario.
3. Calcula `subtotal`, `impuesto` (19 %) y `total`.
4. Genera `numeroOrden` con formato `PO-AAAA-NNNN`.
5. Persiste el pedido en estado `PENDIENTE`.

Respuesta `201 Created` con el `PedidoResponse`. Errores frecuentes:

| Caso | Código |
| --- | --- |
| Componente repetido en `items` | 400 |
| Stock insuficiente | 409 |
| Componente descontinuado o en mantenimiento | 409 |
| `clienteId` faltante para staff | 400 |
| `clienteId` de otra empresa para CLIENTE | 403 |

### `PATCH /api/pedidos/{id}/estado` — autenticado

```json
{
  "estado": "APROBADO",
  "motivo": "Validación comercial conforme"
}
```

`motivo` es opcional (máximo 300 caracteres).

| Desde | Hacia | Roles |
| --- | --- | --- |
| `PENDIENTE` | `APROBADO` | ADMIN, VENDEDOR |
| `PENDIENTE` | `RECHAZADO` | ADMIN, VENDEDOR |
| `PENDIENTE` | `CANCELADO` | ADMIN, VENDEDOR, CLIENTE dueño |
| `APROBADO` | `ENVIADO` | ADMIN, VENDEDOR |
| `APROBADO` | `CANCELADO` | ADMIN, VENDEDOR |
| `ENVIADO` | `ENTREGADO` | ADMIN, VENDEDOR |

- Aprobar descuenta stock con bloqueo pesimista.
- Cancelar una orden aprobada repone stock.
- Cualquier otra transición → `409`.

---

## 7. Usuarios

Solo **ADMIN**.

### `GET /api/usuarios`

```http
GET /api/usuarios?rol=CLIENTE&page=0&size=10
```

### `GET /api/usuarios/{id}`

`200 OK` o `404`.

### `POST /api/usuarios`

```json
{
  "nombre": "María Soto",
  "email": "maria.soto@andesdefence.cl",
  "password": "Secreta123!",
  "rol": "CLIENTE",
  "clienteId": 4
}
```

`201 Created`. Reglas:

- `email` único (`409` si se repite).
- `password` entre 8 y 60 caracteres.
- `rol=CLIENTE` exige `clienteId` válido.

### `PUT /api/usuarios/{id}`

```json
{
  "nombre": "María Soto",
  "email": "maria.soto@andesdefence.cl",
  "password": null,
  "rol": "CLIENTE",
  "clienteId": 4,
  "activo": true
}
```

Si `password` es `null` o vacío se conserva la actual. Un ADMIN no puede
desactivar su propia cuenta (`409`).

### `DELETE /api/usuarios/{id}`

Desactiva la cuenta (`activo=false`) y responde `204`. No elimina el historial
de pedidos.

---

## 8. Dashboard

### `GET /api/dashboard/resumen` — autenticado

**ADMIN / VENDEDOR:**

```json
{
  "clientes": 5,
  "componentes": 14,
  "stockCritico": 2,
  "pedidosPendientes": 1,
  "ventasMes": 180404.00,
  "proyectosActivos": 3,
  "misPedidos": 0,
  "totalComprado": 0,
  "pedidosRecientes": []
}
```

**CLIENTE:** los campos globales llegan en `0`; se completan `misPedidos`,
`totalComprado` y `pedidosRecientes` con la información de su empresa.

---

## 9. Ejemplos con `curl`

```bash
# Login y guardar cookie de refresh
curl -c cookies.txt -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@aerotech.cl","password":"Admin123!"}'

# Guardar el accessToken de la respuesta y usarlo
curl http://localhost:8080/api/dashboard/resumen \
  -H "Authorization: Bearer <accessToken>"

# Renovar el access token con la cookie
curl -b cookies.txt -c cookies.txt -X POST http://localhost:8080/api/auth/refresh

# Cerrar sesión
curl -b cookies.txt -X POST http://localhost:8080/api/auth/logout
```

En PowerShell:

```powershell
$login = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login `
  -ContentType 'application/json' `
  -Body '{"email":"admin@aerotech.cl","password":"Admin123!"}'
$headers = @{ Authorization = "Bearer $($login.accessToken)" }
Invoke-RestMethod -Uri http://localhost:8080/api/dashboard/resumen -Headers $headers
```

---

## 10. Notas de seguridad

- El access token **no** debe guardarse en `localStorage`; el frontend lo
  mantiene en memoria.
- El refresh token es `HttpOnly`: JavaScript no puede leerlo.
- La cookie usa `Path=/api/auth`, por lo que no se envía en cada petición.
- En producción con HTTPS, `COOKIE_SECURE=true` es obligatorio.
- Si frontend y backend están en dominios distintos, se requiere CORS con
  credenciales y `SameSite=None; Secure`.
