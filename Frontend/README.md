# POLARIS CAFETERÍA - FRONTEND (ANGULAR 20.3)

Sistema Frontend desarrollado en **Angular 20.3** (Standalone Components + Signals + Chart.js) para la carta digital interactiva, carrito reactivo, monitor de cocina/barra y administración gerencial de la cafetería POLARIS.

---

## 1. Arquitectura de Componentes y Servicios

```text
Frontend/src/app/
├── component/
│   ├── login/                     # Autenticación de empleados y SuperAdmin (JWT)
│   ├── modal-login-dni/           # Registro y login de clientes con DNI (RENIEC) y OTP Email
│   ├── modal-recuperar-password/  # Recuperación de contraseña vía OTP
│   ├── categoria/                 # Explorador de categorías del menú
│   ├── producto/                  # Catálogo dinámico con selector de acompañamientos
│   ├── carritos/                  # Vista de carrito para orden rápida
│   ├── carrito-flotante/          # Drawer flotante reactivo con Angular Signals (sin polling)
│   ├── pedido/                    # Confirmación atómica de pedido (mesa/llevar, pago, ítems)
│   ├── estado-pedido/             # Seguimiento en tiempo real por cliente y cancelación
│   ├── panel-empleado/            # Monitor de cocina/barra (responsive hasta 360px)
│   ├── panel-superadmin/          # Panel gerencial (ABM empleados, productos, gráficos, Excel)
│   ├── estadistica/               # Dashboard Chart.js (ventas semanales y productos estrella)
│   └── modal-pedido-listo/        # Alerta emergente cuando el pedido pasa a LISTO
├── guards/
│   └── role.guard.ts              # Control de acceso RBAC (SUPERADMIN, EMPLEADO)
└── service/
    ├── auth.interceptor.ts        # Inyección de Bearer JWT en peticiones protegidas
    ├── carrito-service.ts         # Estado global del carrito con signal() y computed()
    ├── pedido-service.ts          # Envío atómico de pedidos, consulta por cliente y estados
    ├── pedido-monitor.service.ts  # Monitoreo de pedidos listos vía /pedido/cliente/{nombre}
    ├── estadistica-service.ts     # Métricas semanales y producto estrella (MySQL 8)
    └── reporte-service.ts         # Descarga de reportes Excel (.xlsx)
```

---

## 2. Seguridad y Hardening (Sprint 4)

- **Carrito Reactivo con Signals (`CarritoService`):** Uso de `signal<any[]>([])`, `computed()` (`cantidadTotal`, `totalCalculado`) e inmutabilidad; `CarritoFlotanteComponent` consume las señales directamente sin `setInterval`.
- **Gráficas Estadísticas (`Estadistica`):** Renderizado dual de `<canvas id="ventasSemanaChart">` y `<canvas id="productoChart">` con filtro por rango de fechas y limpieza de instancias Chart.js.
- **Diseño Responsivo 360px (`PanelEmpleado`):** Media queries para `<= 768px`, `<= 480px` y `<= 360px` evitando desbordamiento horizontal en móviles de cocina/barra.
- **Pruebas Unitarias (`app.spec.ts`):** Validación de arranque y señal `title() === 'POLARIS'`.

---

## 3. Matriz de Casos de Prueba QA (Sprint 4)

| ID | Caso de Prueba | Criterio de Aceptación | Estado |
|---|---|---|---|
| **CP-01** | Cifrado BCrypt Empleados | `EmpleadoBusiness` / `EmpleadoController` encriptan con BCrypt y nunca retornan `password` en JSON. | Aprobado |
| **CP-02** | Login Legado + BCrypt | `AuthService` y `EmpleadoController` validan BCrypt y mantienen compatibilidad temporal con texto plano legado. | Aprobado |
| **CP-03** | Filtro JWT en `SecurityConfig` | `JwtAuthenticationFilter` protege `/empleado/**`, `/estadisticas/**`, `/reportes/**`, `/pedido/getall` y CRUD. | Aprobado |
| **CP-04** | Endpoints Públicos Cliente | Catálogo GET, `/api/auth/**`, `POST /pedido/insert`, `/pedido/cliente/**` y cancelación funcionan sin JWT de empleado. | Aprobado |
| **CP-05** | Sincronización SQL | `dbpolaris2025.sql` coincide con todas las entidades JPA (`cliente`, `stock`, `rol`, `estado`, `acompanamientos`). | Aprobado |
| **CP-06** | Validación de Pedidos | `PedidoBusiness.insert()` rechaza ítems vacíos, cantidades `<= 0` y stock insuficiente. | Aprobado |
| **CP-07** | Recálculo de Precios Backend | `PedidoBusiness` ignora totales manipulados del cliente y recalcula desde MySQL descontando `stock`. | Aprobado |
| **CP-08** | Carrito con Angular Signals | `CarritoService` actualiza ítems y totales con `signal()`/`computed()` sin polling `setInterval`. | Aprobado |
| **CP-09** | Gráficas Estadísticas MySQL 8 | `EstadisticaRepository` usa SQL MySQL 8 y `EstadisticaComponent` renderiza ventas y producto estrella. | Aprobado |
| **CP-10** | Monitor Cocina 360px | `PanelEmpleado` se adapta a 360px sin desbordamiento horizontal. | Aprobado |
| **CP-11** | Limpieza y Pruebas Unitarias | `JwtUtil` unificado en `JwtService`, `pom.xml` limpio, JUnit 5 y `app.spec.ts` en verde. | Aprobado |
| **CP-12** | Backend Predictivo (Sprint 5 - 50%) | `OpenMeteoService` (Abancay + fallback) y `RecomendacionBayesService` exponen `/api/recomendaciones/*`. | Aprobado |

---

## 4. Módulo Predictivo (Sprint 5 — Avance 50% Backend)

El backend expone la API REST predictiva lista para su integración visual en el cierre del Sprint 5:
- `GET /api/recomendaciones/carrito`: sugerencias ordenadas por probabilidad posterior de Bayes con Suavizado de Laplace y clima actual de Abancay.
- `GET /api/recomendaciones/prevision-insumos`: estimación de demanda de cocina y alertas de stock bajo.

---

## 5. Ejecución Local

```bash
npm install
npm start
npm run build
```
