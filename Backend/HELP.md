# POLARIS CAFETERÍA — BACKEND (SPRING BOOT 3.3.5 + JAVA 21 + MYSQL 8)

API REST y lógica de negocio para la gestión de pedidos, catálogo, seguridad JWT/BCrypt, reportes Excel y módulo predictivo climático-bayesiano.

---

## 1. Arquitectura y Seguridad (Sprint 4)

- **Cifrado y Protección de Credenciales (COR-01):**
  - `EmpleadoBusiness`, `EmpleadoController` y `AuthService` utilizan `BCryptPasswordEncoder` (fuerza 12) para registrar, actualizar y autenticar empleados (con compatibilidad temporal para registros legados en texto plano).
  - `DtoEmpleado` y `Empleado` marcan `password` con `@JsonProperty(access = JsonProperty.Access.WRITE_ONLY)` para no exponer contraseñas en respuestas JSON.
- **Filtro JWT Stateless (COR-02 & COR-09):**
  - Toda la generación y validación HS256 se unificó en `JwtService` (eliminando `JwtUtil` duplicado).
  - `JwtAuthenticationFilter` (`OncePerRequestFilter`) valida el header `Authorization: Bearer <token>` y puebla el `SecurityContextHolder` antes de `UsernamePasswordAuthenticationFilter`.
  - `SecurityConfig` protege `/empleado/**`, `/estadisticas/**`, `/reportes/**`, `/pedido/getall`, `/api/recomendaciones/prevision-insumos` y operaciones CRUD; mantiene públicos los endpoints de autenticación (`/api/auth/**`, `/api/cliente/**`, `POST /empleado/login`), catálogo GET, sugerencias de carrito y flujo de pedidos por cliente.
- **Integridad de Pedidos y Stock (COR-04):**
  - `Producto` incorpora `stock` (por defecto `50`).
  - `PedidoBusiness.insert()` y `PedidoItemBusiness` rechazan ítems vacíos o cantidades `<= 0`, validan disponibilidad y stock suficiente, descuentan `stock` transaccionalmente y recalculan `precioUnitarioFinal` y `totalPagar` desde los precios almacenados en MySQL.
- **Base de Datos y Estadísticas MySQL 8 (COR-03 & COR-06):**
  - `BaseDatos/datos base/dbpolaris2025.sql` sincronizado con todas las entidades JPA (`cliente`, `empleado`, `producto`, `acompanamiento`, `pedido`, `pedidoItem`).
  - `EstadisticaRepository` migrado a consultas nativas compatibles con MySQL 8 (`CURDATE()`, `DATE_SUB`, `STR_TO_DATE`).
- **Limpieza `pom.xml` (COR-09):**
  - Eliminadas dependencias sin uso (`itextpdf`, `gson`) y comentarios muertos (Twilio, Redis).

---

## 2. Módulo Predictivo (Sprint 5 — 50% Backend)

- **Clima Abancay (`OpenMeteoService`):**
  - Consulta `https://api.open-meteo.com/v1/forecast` para Abancay (`lat=-13.6339`, `lon=-72.8814`) usando `WebClient` con timeout de `3000 ms` y fallback local (`TEMPLADO`) sin internet.
  - Clasifica el clima en `FRIO`, `TEMPLADO`, `CALUROSO` o `LLUVIOSO`.
- **Redes Bayesianas (`RecomendacionBayesService` & `RecomendacionController`):**
  - Aplica Teorema de Bayes con Suavizado de Laplace ($\alpha = 1.0$) sobre el historial de `Pedido` / `PedidoItem` y el estado climático actual.
  - Endpoints:
    - `GET /api/recomendaciones/carrito` (público)
    - `GET /api/recomendaciones/prevision-insumos` (protegido por JWT)

---

## 3. Pruebas Unitarias y Compilación (COR-07)

Suites JUnit 5 + Mockito en `Backend/src/test/java/`:
- `JwtServiceTest`: generación, claims, expiración y manipulación de tokens.
- `EmpleadoBusinessTest`: cifrado BCrypt, verificación de login legado/BCrypt y no exposición de password.
- `PedidoBusinessTest`: rechazo de ítems vacíos, cantidad `<= 0`, stock insuficiente y recálculo estricto de totales.
- `RecomendacionBayesServiceTest`: ranking bayesiano por clima y alertas de stock bajo en cocina.

```bash
./mvnw test
./mvnw compile
```
