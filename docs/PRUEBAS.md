# Pruebas del Backend — AeroTech Avionics

**Fecha de ejecución:** 30 de noviembre de 2026  
**Resultado:** 22 pruebas, 0 fallos, 0 errores, 0 omitidas  
**Log completo:** [`evidencias/pruebas-backend.txt`](evidencias/pruebas-backend.txt)

---

## 1. Configuración

- Perfil `test` con H2 en memoria (`jdbc:h2:mem:aerotech-test`).
- `SEED_ENABLED=false` para aislar los datos de cada clase.
- `MockMvc` para peticiones HTTP reales sobre el contexto Spring.
- `@SpringBootTest` + `@AutoConfigureMockMvc`.

```bash
mvnw.cmd test        # Windows
./mvnw test          # Linux / macOS
```

---

## 2. Clases y resultados

| Clase | Pruebas | Resultado |
| --- | --- | --- |
| `AerotechBackendApplicationTests` | 1 | ✅ |
| `AuthIntegrationTest` | 8 | ✅ |
| `ComponenteIntegrationTest` | 7 | ✅ |
| `PedidoIntegrationTest` | 6 | ✅ |
| **Total** | **22** | **✅** |

---

## 3. Casos por clase

### 3.1 `AuthIntegrationTest`

| Caso | Verificación |
| --- | --- |
| Login válido | `200`, access token y cookie `aerotech_refresh` |
| Password incorrecta | `401` |
| Endpoint protegido sin token | `401` |
| `/api/auth/me` autenticado | `200` con usuario, rol y empresa |
| Refresh | `200`, token rotado y nueva cookie |
| CLIENTE en `/api/usuarios` | `403` |
| VENDEDOR en `/api/usuarios` | `403` |
| ADMIN en `/api/usuarios` | `200` |

### 3.2 `ComponenteIntegrationTest`

| Caso | Verificación |
| --- | --- |
| Catálogo público | `200`, paginado |
| Filtros `q` y `categoria` | Solo coincidencias |
| Crear sin token | `401` |
| CLIENTE crea componente | `403` |
| VENDEDOR crea componente | `201` y aparece en catálogo |
| Precio inválido | `400` con `errors` |
| Stock 0 + DISPONIBLE | Se guarda como `AGOTADO` |

### 3.3 `PedidoIntegrationTest`

| Caso | Verificación |
| --- | --- |
| CLIENTE crea pedido | `201`, IVA 19 % y total en servidor |
| Aprobar pedido | Stock descontado; no se puede reaprobar |
| Cancelar pedido aprobado | Stock repuesto |
| CLIENTE aprueba su pedido | `403` |
| Cantidad > stock | `409` |
| Aislamiento por empresa | CLIENTE solo ve sus pedidos |

### 3.4 Contexto

`AerotechBackendApplicationTests.contextLoads()` verifica que la aplicación
Spring levanta con todos sus beans, repositorios y configuración de seguridad.

---

## 4. Cobertura funcional

- Autenticación JWT: firma, expiración, claims y usuario activo.
- Refresh token: rotación, hash SHA-256, revocación y reutilización.
- Roles: `ADMIN`, `VENDEDOR`, `CLIENTE`.
- CRUD de componentes con Bean Validation.
- Pedidos: numeración, precios congelados, IVA y totales.
- Stock: validación, descuento y reposición.
- Errores uniformes con `ProblemDetail`.
- Aislamiento de datos por cliente.

Las pruebas del frontend (48 casos) y los escenarios E2E se documentan en el
repositorio frontend:
[`DOCUMENTO_PRUEBAS.md`](https://github.com/ImShazz/aerotech-avionics/blob/main/DOCUMENTO_PRUEBAS.md).

---

## 5. Limitaciones

- No se mide cobertura de líneas con JaCoCo; se prioriza la cobertura funcional.
- La concurrencia de stock se valida por diseño (`PESSIMISTIC_WRITE`) y por el
  caso de stock insuficiente, no con una prueba de carga multihilo.
- Las pruebas usan H2; el perfil `aws` con MySQL se valida en el despliegue.
