# Arquitectura del Backend — AeroTech Avionics

Documento técnico del backend Spring Boot que soporta el portal B2B de
aprovisionamiento de aviónica.

- **Stack:** Java 21, Spring Boot 3.5, Spring Web, Spring Data JPA, Spring
  Security, JJWT 0.12, springdoc-openapi 2.8, Lombok.
- **Base de datos:** H2 en archivo para desarrollo; MySQL 8 / Amazon RDS en el
  perfil `aws`.
- **Puerto por defecto:** `8080`.

---

## 1. Vista general

```mermaid
flowchart TB
    subgraph Cliente
        F[React SPA]
    end

    subgraph Backend
        C[Controllers REST]
        SEC[Security Filter Chain]
        JWT[JwtService]
        S[Services de negocio]
        R[Repositories JPA]
        EX[Manejador global de errores]
    end

    F -->|HTTP /api| SEC
    SEC --> JWT
    SEC --> C
    C --> S
    S --> R
    R --> DB[(H2 / MySQL)]
    C --> EX
    S --> EX
```

### Capas

| Capa | Paquete | Responsabilidad |
| --- | --- | --- |
| Configuración | `config` | Propiedades, OpenAPI, CORS, datos iniciales. |
| Dominio | `domain` | Entidades JPA y enums del negocio. |
| Repositorios | `repository` | Consultas Spring Data, paginación y locks. |
| DTOs | `dto` | Contratos de entrada/salida y validaciones. |
| Seguridad | `security` | Filtro JWT, `UserDetailsService`, principal. |
| Servicios | `service` | Reglas de negocio y transacciones. |
| API | `controller` | Endpoints REST y autorización declarativa. |
| Errores | `exception` | Excepciones de negocio y `ProblemDetail`. |

El flujo es unidireccional: `controller → service → repository`. Los
controladores no acceden a repositorios ni devuelven entidades.

---

## 2. Modelo de datos

```mermaid
erDiagram
    CLIENTE ||--o{ USUARIO : tiene
    CLIENTE ||--o{ PEDIDO : realiza
    CLIENTE ||--o{ PROYECTO : contrata
    USUARIO ||--o{ PEDIDO : crea
    USUARIO ||--o{ REFRESH_TOKEN : posee
    PEDIDO ||--|{ DETALLE_PEDIDO : contiene
    COMPONENTE ||--o{ DETALLE_PEDIDO : participa

    CLIENTE {
        Long id PK
        String empresa
        String contacto
        String correo
        String telefono
        String pais
        Enum estado
        Instant fechaRegistro
    }

    USUARIO {
        Long id PK
        String nombre
        String email UK
        String password
        Enum rol
        boolean activo
        Long clienteId FK
        Instant fechaCreacion
    }

    COMPONENTE {
        Long id PK
        String codigo UK
        String nombre
        Enum categoria
        String descripcion
        String fabricante
        BigDecimal precio
        int stock
        int stockMinimo
        Enum estado
        Long version
    }

    PEDIDO {
        Long id PK
        String numeroOrden UK
        Long clienteId FK
        Long creadoPorId FK
        Enum estado
        String observaciones
        BigDecimal subtotal
        BigDecimal impuesto
        BigDecimal total
        Instant fechaCreacion
        Instant fechaActualizacion
        Long version
    }

    DETALLE_PEDIDO {
        Long id PK
        Long pedidoId FK
        Long componenteId FK
        int cantidad
        BigDecimal precioUnitario
        BigDecimal subtotal
    }

    PROYECTO {
        Long id PK
        String nombre
        String descripcion
        Long clienteId FK
        Enum estado
        BigDecimal presupuesto
        LocalDate fechaInicio
        LocalDate fechaEntrega
    }

    REFRESH_TOKEN {
        Long id PK
        String tokenHash UK
        Long usuarioId FK
        Instant expiraEn
        boolean revocado
        Instant creadoEn
    }
```

### Enumeraciones

| Enum | Valores |
| --- | --- |
| `Rol` | `ADMIN`, `VENDEDOR`, `CLIENTE` |
| `EstadoCliente` | `ACTIVO`, `INACTIVO` |
| `CategoriaComponente` | `NAVEGACION`, `COMUNICACIONES`, `INSTRUMENTACION`, `UAV`, `CONECTIVIDAD`, `DEFENSA` |
| `EstadoComponente` | `DISPONIBLE`, `EN_MANTENIMIENTO`, `AGOTADO`, `DESCONTINUADO` |
| `EstadoPedido` | `PENDIENTE`, `APROBADO`, `RECHAZADO`, `ENVIADO`, `ENTREGADO`, `CANCELADO` |
| `EstadoProyecto` | `PLANIFICACION`, `EN_EJECUCION`, `FINALIZADO`, `CANCELADO` |

### Restricciones de integridad

- `usuario.email` y `componente.codigo` son únicos.
- `pedido.numero_orden` es único.
- No se elimina un cliente con pedidos, proyectos o usuarios.
- No se elimina un componente que participa en pedidos.
- Los usuarios se desactivan en lugar de eliminarse.
- `Pedido` y `Componente` usan `@Version` para concurrencia optimista.

---

## 3. Reglas de negocio

### 3.1 Creación de pedidos

1. Validar que el carrito no esté vacío y que no repita componentes.
2. Determinar el cliente:
   - `CLIENTE`: se usa el `clienteId` del usuario autenticado.
   - `ADMIN` / `VENDEDOR`: deben enviar `clienteId`; se valida que exista y
     esté activo.
3. Para cada ítem:
   - buscar el componente con bloqueo de lectura,
   - validar estado vendible,
   - validar `cantidad <= stock`,
   - congelar `precioUnitario`,
   - calcular `subtotal = precio × cantidad`.
4. Calcular `subtotal`, `impuesto = subtotal × 0.19`, `total`.
5. Generar `numeroOrden` con formato `PO-AAAA-NNNN`.
6. Persistir el pedido con estado `PENDIENTE`.

### 3.2 Aprobación y stock

```mermaid
sequenceDiagram
    participant C as Controller
    participant S as PedidoService
    participant R as ComponenteRepository
    participant DB as Base de datos

    C->>S: cambiarEstado(id, APROBADO)
    S->>S: validar transición PENDIENTE → APROBADO
    loop Cada detalle
        S->>R: findByIdParaActualizar(componenteId)
        Note over R,DB: SELECT ... FOR UPDATE (PESSIMISTIC_WRITE)
        R-->>S: Componente bloqueado
        S->>S: validar stock suficiente
        S->>S: stock -= cantidad
    end
    S->>DB: guardar pedido APROBADO
    S-->>C: PedidoResponse
```

- Si cualquier componente no tiene stock, se lanza `StockInsuficienteException`
  y la transacción se revierte completa.
- Al cancelar una orden `APROBADA`, el stock se repone.
- Cancelar una orden `PENDIENTE` no modifica stock.

### 3.3 Transiciones de estado

| Desde | Hacia | Quién |
| --- | --- | --- |
| `PENDIENTE` | `APROBADO` | ADMIN / VENDEDOR |
| `PENDIENTE` | `RECHAZADO` | ADMIN / VENDEDOR |
| `PENDIENTE` | `CANCELADO` | ADMIN / VENDEDOR / CLIENTE dueño |
| `APROBADO` | `ENVIADO` | ADMIN / VENDEDOR |
| `APROBADO` | `CANCELADO` | ADMIN / VENDEDOR |
| `ENVIADO` | `ENTREGADO` | ADMIN / VENDEDOR |

Cualquier otra transición responde `409 Conflict`.

### 3.4 Cálculo de IVA

```java
BigDecimal subtotal = ...
BigDecimal impuesto = subtotal.multiply(new BigDecimal("0.19"))
        .setScale(2, RoundingMode.HALF_UP);
BigDecimal total = subtotal.add(impuesto);
```

Se usa `BigDecimal` para evitar errores de punto flotante en montos.

---

## 4. Seguridad

### 4.1 Cadena de filtros

```mermaid
flowchart LR
    A[Request] --> B[CorsFilter]
    B --> C[JwtAuthenticationFilter]
    C --> D[AuthorizationFilter]
    D --> E[Controller]
    E --> F[ExceptionTranslationFilter]
```

- `SecurityConfig` define una sesión **stateless** (`SessionCreationPolicy.STATELESS`).
- CSRF está deshabilitado porque la API usa tokens, no sesión de servidor.
- Los `401` y `403` se devuelven como JSON (`ProblemDetail`), no como HTML.
- Se permite `OPTIONS` para preflight de CORS.
- H2 console usa `frameOptions().sameOrigin()` para poder embeberse.

### 4.2 JWT

| Aspecto | Implementación |
| --- | --- |
| Firma | HMAC-SHA256 con secreto Base64 ≥ 256 bits |
| Duración access token | 15 minutos (configurable) |
| Claims | `sub`, `email`, `rol`, `nombre`, `iat`, `exp` |
| Transporte | `Authorization: Bearer <token>` |
| Validación | firma, expiración y usuario activo |
| Algoritmo | JJWT 0.12 con clave derivada del secreto |

### 4.3 Refresh token

- Valor aleatorio de 256 bits generado con `SecureRandom`.
- Se persiste únicamente su **hash SHA-256**.
- Cookie `HttpOnly`, `SameSite=Lax`, `Path=/api/auth`, `Secure` configurable.
- Rotación en cada refresh.
- Detección de reuso: si llega un token revocado, se revocan todos los tokens
  del usuario.
- Expiración por defecto: 7 días.
- Logout: revoca el token y envía cookie con `Max-Age=0`.

### 4.4 Autorización

- Reglas de ruta en `SecurityConfig`.
- `@PreAuthorize` en controladores para operaciones sensibles.
- Validaciones de pertenencia en servicios:
  - CLIENTE solo accede a sus pedidos y proyectos.
  - CLIENTE no puede indicar otro `clienteId`.
  - ADMIN no puede desactivar su propia cuenta.

---

## 5. Manejo de errores

`GlobalExceptionHandler` extiende `ResponseEntityExceptionHandler` y traduce:

| Excepción | HTTP | `title` |
| --- | --- | --- |
| `MethodArgumentNotValidException` | 400 | Validación de datos |
| `BadCredentialsException` | 401 | Credenciales inválidas |
| `AccessDeniedException` | 403 | Acceso denegado |
| `RecursoNoEncontradoException` | 404 | Recurso no encontrado |
| `ReglaNegocioException` | 409 | Conflicto de negocio |
| `DataIntegrityViolationException` | 409 | Conflicto de datos |
| `Exception` | 500 | Error interno |

Formato:

```json
{
  "type": "about:blank",
  "title": "Conflicto de negocio",
  "status": 409,
  "detail": "El componente ya existe con el código NAV-1001.",
  "instance": "/api/componentes"
}
```

Los errores de validación agregan un mapa `errors` con campo → mensaje.

---

## 6. Transacciones y concurrencia

- `@Transactional` en los servicios de escritura.
- `@Transactional(readOnly = true)` en consultas.
- `findByIdParaActualizar` usa `@Lock(LockModeType.PESSIMISTIC_WRITE)` para
  evitar sobreventa durante la aprobación.
- `@Version` en `Pedido` y `Componente` aporta control optimista adicional.
- `open-in-view` está desactivado para evitar consultas perezosas fuera de
  transacción.

---

## 7. Paginación y búsqueda

`PageResponse<T>` normaliza la respuesta de Spring Data:

```json
{
  "contenido": [],
  "pagina": 0,
  "tamanio": 10,
  "totalElementos": 0,
  "totalPaginas": 0
}
```

Consultas destacadas:

- Componentes: búsqueda por nombre, código o fabricante; filtros por categoría
  y estado.
- Clientes: empresa, contacto o correo; filtro por estado.
- Pedidos: número de orden o empresa; filtro por estado y cliente.
- Proyectos: nombre o descripción; filtro por estado y cliente.
- Usuarios: nombre o correo; filtro por rol.

---

## 8. Documentación OpenAPI

- `OpenApiConfig` define título, versión y esquema `bearerAuth`.
- Cada controlador usa `@Tag`, `@Operation` y `@SecurityRequirement`.
- Swagger UI: `/swagger-ui.html`.
- JSON OpenAPI: `/v3/api-docs`.

---

## 9. Datos iniciales

`DataInitializer` implementa `CommandLineRunner` y solo actúa si
`app.seed.enabled=true` y no existen usuarios.

Carga:

- 3 usuarios (ADMIN, VENDEDOR, CLIENTE).
- 5 clientes corporativos.
- 14 componentes de aviónica.
- 5 proyectos.
- 4 pedidos con distintos estados.

Credenciales:

| Rol | Correo | Contraseña |
| --- | --- | --- |
| ADMIN | `admin@aerotech.cl` | `Admin123!` |
| VENDEDOR | `vendedor@aerotech.cl` | `Vendedor123!` |
| CLIENTE | `cliente@aerotech.cl` | `Cliente123!` |

---

## 10. Pruebas

```bash
./mvnw test        # Linux / macOS
mvnw.cmd test      # Windows
```

Cobertura funcional:

- `AuthIntegrationTest`: login correcto e incorrecto, access token válido y
  expirado, refresh con rotación, detección de reutilización, logout y `/me`.
- `ComponenteIntegrationTest`: listado público, filtros, CRUD con roles y
  validaciones de entrada.
- `PedidoIntegrationTest`: creación con IVA, stock insuficiente, descuento al
  aprobar, reposición al cancelar, transiciones inválidas y aislamiento por
  cliente.
- `AerotechBackendApplicationTests`: carga del contexto de Spring.

Las pruebas usan un perfil `test` con H2 en memoria y `SEED_ENABLED=false`.
