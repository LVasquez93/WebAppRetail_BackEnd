# AGENT GUIDE & ARCHITECTURAL BLUEPRINT (BACKEND)
> **Documento maestro para Agentes IA y Desarrolladores Senior**  
> Repositorio: `WebAppRetail_BackEnd`  
> Este documento contiene el contexto completo del sistema, decisiones de diseño, modelo de datos, seguridad, reglas de negocio y directrices para implementar cambios o nuevos módulos sin pérdida de contexto ni consumo excesivo de tokens.

---

## 1. Visión General del Dominio
El backend de **WebAppRetail** es una API REST empresarial desarrollada para el sector Retail / Equipamiento Comercial en **El Salvador**. Proporciona el soporte transaccional para:
1. **Cotizaciones Comerciales**: Creación, correlativos automáticos, cálculo legal de impuestos (13% IVA), conversión legal de montos a letras y generación de PDF de alta fidelidad.
2. **Multi-Sucursal / Multi-Empresa**: Soporte multi-tenant lógico donde cada sucursal tiene sus propios clientes, equipos, vendedores y membretes gráficos (cintillos y firmas).
3. **Catálogos y Carga Masiva**: CRUD completo e importación transaccional por lotes (CSV/Excel) de Clientes y Equipos.
4. **Control de Acceso Basado en Roles (RBAC)**: Autenticación JWT stateless con jerarquía de 4 niveles (`ROLE_ADMIN`, `ROLE_GERENTE_GENERAL`, `ROLE_GERENTE_SUCURSAL`, `ROLE_VENTAS`) y permisos granulares dinámicos por usuario.

---

## 2. Pila Tecnológica y Dependencias Críticas

| Tecnología | Versión | Propósito / Justificación |
| :--- | :--- | :--- |
| **Java** | 17 (LTS) | Runtime principal (Eclipse Temurin / OpenJDK). |
| **Spring Boot** | 3.3.4 | Framework base con `starter-web`, `starter-data-jpa`, `starter-security`, `starter-validation`, `starter-thymeleaf`. |
| **Spring Security** | 6.x | Seguridad perimetral y filtros de autorización sin estado (Stateless). |
| **JJWT** | 0.12.6 | Generación y validación de tokens JWT (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`). |
| **MySQL Connector** | 8.3+ | Driver JDBC para MySQL 8 (local o Aiven Cloud con SSL forzado). |
| **OpenHTMLtoPDF** | 1.0.10 | Renderizado HTML/CSS a PDF en modo rápido (`PdfRendererBuilder`). |
| **Apache PDFBox** | 2.0.31 | Manipulación binaria y estampado multi-página de cintillos y firmas sobre el PDF base. |
| **Lombok** | 1.18+ | Reducción de boilerplate en entidades y DTOs (`@Getter`, `@Setter`, `@Builder`). |

---

## 3. Topología de Paquetes (Arquitectura: Monolito Modular)

El proyecto sigue una estructura **Package-by-Feature** (empaquetado por dominio de negocio), desacoplada y lista para evolucionar hacia nuevos módulos (ej. Facturación, Inventario):

```text
src/main/java/com/retail/cotizador/
├── CotizadorApplication.java          # Punto de entrada de Spring Boot
│
├── common/                            # Componentes transversales
│   ├── config/
│   │   ├── CorsConfig.java            # Configuración CORS con orígenes dinámicos
│   │   └── DataInitializer.java       # Siembra y verificación inicial (usuarios y sucursales)
│   ├── dto/
│   │   └── PageResponseDto.java       # DTO genérico envolvente para respuestas paginadas
│   ├── exception/
│   │   ├── GlobalExceptionHandler.java# @RestControllerAdvice (400, 401, 403, 404, 500)
│   │   └── ResourceNotFoundException.java
│   └── util/
│       └── NumeroALetrasUtil.java     # Algoritmo de conversión a letras (Dólares salvadoreños)
│
├── auth/                              # Módulo 1: Seguridad y Autenticación
│   ├── controller/AuthController.java # Endpoints /login, /me, /health (UptimeRobot)
│   ├── dto/                           # LoginRequestDto, AuthResponseDto (incluye empresaId, empresaNombre)
│   ├── filter/JwtAuthenticationFilter.java # Filtro perimetral OncePerRequestFilter
│   ├── security/
│   │   ├── SecurityConfig.java        # Reglas de autorización HTTP, PasswordEncoder, CORS Source
│   │   └── UserPrincipal.java         # Implementación de UserDetails con empresaId y sucursalId
│   └── service/
│       └── JwtService.java            # Generación y parseo de claims (id, rol, sucursalId, empresaId)
│   # Nota: UserDetailsServiceImpl.java reside en auth/security/
│
├── empresas/                          # Módulo 2: Multi-Empresas (SaaS Multi-Tenant)
│   ├── controller/EmpresaController.java # CRUD /api/v1/empresas exclusivo para SuperAdmin (ROLE_ADMIN)
│   ├── dto/EmpresaDto.java            # DTO con soporte de aprovisionamiento de Gerente inicial
│   ├── entity/Empresa.java            # Entidad maestra de empresa (nombre, razón social, NIT, logo, activo)
│   ├── repository/EmpresaRepository.java
│   └── service/EmpresaService.java    # Lógica de negocio y creación automática de usuario Gerente
│
├── sucursales/                        # Módulo 3: Sucursales y Membretes (Gestionadas por Gerente o Admin)
│   ├── controller/SucursalController.java # Endpoints /api/v1/sucursales con filtro opcional de empresaId
│   ├── dto/SucursalDto.java
│   ├── entity/Sucursal.java           # Logos, banners y firmas en Base64 vinculados a empresaId
│   ├── repository/SucursalRepository.java
│   └── service/SucursalService.java   # CRUD y eliminación lógica (soft-delete)
│
├── clientes/                          # Módulo 4a: Gestión de Clientes y Carga Masiva
│   ├── controller/ClienteController.java
│   ├── dto/ClienteDto.java
│   ├── entity/Cliente.java
│   ├── repository/ClienteRepository.java
│   └── service/ClienteService.java
│
├── equipos/                           # Módulo 4b: Catálogo de Equipos y Carga Masiva
│   ├── controller/EquipoController.java
│   ├── dto/EquipoDto.java
│   ├── entity/Equipo.java
│   ├── repository/EquipoRepository.java
│   └── service/EquipoService.java
│
├── usuarios/                          # Módulo 4c: Administración de Usuarios
│   ├── controller/UsuarioController.java
│   ├── dto/UsuarioDto.java
│   ├── entity/Usuario.java
│   ├── repository/UsuarioRepository.java
│   └── service/UsuarioService.java
│
├── rbac/                              # Módulo 5: Roles y Permisos Dinámicos (RBAC)
│   ├── controller/RbacController.java # Endpoints /api/v1/rbac/matriz, /reset, /mis-permisos
│   ├── dto/                           # RbacMatrizDto, PermisoDefinicionDto, RolPermisosDto
│   ├── entity/RolPermisoConfig.java   # Configuración de permisos por rol persistida en BD
│   ├── repository/RolPermisoConfigRepository.java
│   └── service/RbacService.java       # Catálogo de permisos, defaults y cálculo de herencia en cascada
│
├── inventario/                        # Módulo 6: Inventario FIFO + Kardex Serializado
│   ├── controller/InventarioController.java # Endpoints GET paginados de solo lectura (/api/v1/inventario/**)
│   ├── dto/                           # Stock, Capas, Kardex, Series, SerieHistorial y comandos de Facturación
│   ├── entity/                        # InventarioCapaFifo, InventarioStock, EquipoSerie, KardexMovimiento + Enums
│   ├── repository/                    # Consultas FIFO ordenadas, filtros paginados y unicidad de series
│   └── service/
│       ├── InventarioMotorService.java    # Único punto transaccional que muta stock/FIFO/Kardex (vía Facturación)
│       └── InventarioConsultaService.java # Consultas paginadas de solo lectura e historial de series
│
├── facturacion/                       # Módulo 7: Facturación Electrónica DTE (El Salvador)
│   ├── controller/FacturaController.java  # /api/v1/facturas/** (Venta, Compra, NC, Invalidación, PDF/JSON)
│   ├── dto/                               # FacturaDto, FacturaVentaRequestDto, FacturaCompraRequestDto, etc.
│   ├── entity/                            # Factura, ItemFactura, DteBitacoraTransmision, TipoDte, EstadoDte
│   ├── repository/                        # FacturaRepository, DteBitacoraTransmisionRepository
│   └── service/                           # FacturacionService, FacturacionCalculoService, DteJsonBuilderService, MhDteTransmisionAdapter, DtePdfService
│
└── cotizaciones/                      # Módulo 8: Emisión de Cotizaciones y Motor PDF
    ├── controller/CotizacionController.java
    ├── dto/ (CotizacionRequestDto, CotizacionResponseDto, ItemDto)
    ├── entity/
    │   ├── Cotizacion.java            # Entidad maestra de cotización
    │   └── ItemCotizacion.java        # Detalle de línea
    ├── repository/CotizacionRepository.java
    └── service/
        ├── CotizacionService.java     # Lógica transaccional y correlativos
        └── PdfGeneratorService.java   # Pipeline de doble fase (HTML + PDFBox)
```

---

## 4. Modelo de Datos y Entidades

### Diagrama de Relaciones Clave:
```mermaid
erDiagram
    EMPRESA ||--o{ SUCURSAL : posee
    EMPRESA ||--o{ USUARIO : emplea
    EMPRESA ||--o{ CLIENTE : segrega
    EMPRESA ||--o{ EQUIPO : segrega
    EMPRESA ||--o{ COTIZACION : segrega
    SUCURSAL ||--o{ USUARIO : asigna
    SUCURSAL ||--o{ CLIENTE : asigna
    SUCURSAL ||--o{ EQUIPO : asigna
    SUCURSAL ||--o{ COTIZACION : emite
    COTIZACION ||--|{ ITEM_COTIZACION : contiene

    EMPRESA {
        Long id PK
        String nombre
        String razonSocial
        String nit
        String telefono
        String correo
        String direccion
        Text logoBase64
        Boolean activo
    }

    SUCURSAL {
        Long id PK
        Long empresaId FK
        String nombre
        String codigo
        Text headerBannerBase64
        Text footerBannerBase64
        Text firmaBase64
        String nombreFirmante
        String cargoFirmante
        BigDecimal porcentajeIva
        String monedaCodigo
        String monedaSimbolo
        String monedaNombre
        Integer diasValidezCotizacion
        String tiempoEntregaPredeterminado
        String garantiaPredeterminada
        Boolean mostrarIvaDesglosado
        Boolean activo
    }

    CLIENTE {
        Long id PK
        Long empresaId FK
        Long sucursalId FK
        String razonSocial
        String nombreComercial
        String contactoPrincipal
        Boolean activo
    }

    EQUIPO {
        Long id PK
        Long empresaId FK
        Long sucursalId FK
        String descripcion
        String partNumber
        BigDecimal precioReferencial
        Boolean activo
    }

    USUARIO {
        Long id PK
        String username
        String password
        String rol
        Long empresaId FK
        Long sucursalId FK
        Boolean activo
    }

    COTIZACION {
        Long id PK
        Long empresaId FK
        Long sucursalId FK
        String codigoCotizacion UK
        String usuarioEmisor
        LocalDate fechaEmision
        BigDecimal subtotalSinIva
        BigDecimal montoIva
        BigDecimal totalInversion
        String totalEnLetras
    }

    ITEM_COTIZACION {
        Long id PK
        Long cotizacion_id FK
        Integer itemNumero
        Text descripcionEquipo
        Integer cantidad
        BigDecimal precioUnitario
        BigDecimal totalLinea
    }
```

---

## 5. Matriz de Seguridad, Roles (RBAC) & Multi-Tenancy

### Jerarquía de Roles en Cascada (4 Niveles):
El sistema implementa una jerarquía en cascada donde cada rol superior hereda automáticamente todas las capacidades y permisos de los roles inferiores dentro de su alcance:

1. **`ROLE_ADMIN` (Administrador y dueño del SaaS)**:
   - Acceso root irrestricto sobre toda la plataforma.
   - `empresaId = null`, `sucursalId = null` (no está restringido a ningún inquilino).
   - Administra empresas (tenants), gestiona la matriz interactiva de roles y permisos (RBAC) y crea administradores globales.
2. **`ROLE_GERENTE_GENERAL` (Gerente General / Dueño de Empresa)**:
   - Vinculado a su organización (`empresaId`).
   - Crea, edita y da de baja sucursales de su empresa.
   - Nombra y administra Gerentes de Sucursal (`ROLE_GERENTE_SUCURSAL`) y Vendedores (`ROLE_VENTAS`).
   - Hereda control total sobre todos los catálogos y cotizaciones de todas las sucursales de su empresa.
3. **`ROLE_GERENTE_SUCURSAL` (Gerente de Sede)**:
   - Asignado a una sede (`empresaId` y `sucursalId`).
   - Configura los datos fiscales, membretes, notas y firma de SU propia sucursal (no de otras sucursales).
   - No puede crear nuevas sucursales ni eliminarlas.
   - Puede crear y gestionar usuarios vendedores (`ROLE_VENTAS`) únicamente para su sede.
   - Gestiona clientes y productos de su sede.
4. **`ROLE_VENTAS` (Vendedor / Emisor Final)**:
   - Asignado a su sucursal (`empresaId` y `sucursalId`).
   - Consulta catálogos y emite cotizaciones para su sucursal asignada.

*Compatibilidad hacia atrás y normalización robusta*: Usuarios legados con `ROLE_GERENTE` son normalizados automáticamente en `UserPrincipal` y mediante migración en caliente en `DataInitializer`: si su cargo especifica una sede ("SUCURSAL"/"SEDE") se tipifican como `ROLE_GERENTE_SUCURSAL`, y en caso contrario como `ROLE_GERENTE_GENERAL` (Dueño/Gerente de Empresa).

### Módulo Dinámico e Interactivo de RBAC (Roles y Permisos Granulares por Usuario):
- **Entidad `RolPermisoConfig`**: Persiste en base de datos la matriz de permisos por rol en formato JSON (`rbac_rol_permisos`).
- **Entidad `Usuario` (`permisos_personalizados_json`)**: Permite sobrescribir o ampliar los permisos de cualquier colaborador individual de manera granular (ej. supervisor de ventas con permisos de carga masiva de clientes/productos o creación de usuarios ventas).
- **Catálogo de Permisos**: Categorizado en Empresas, Sucursales, Usuarios, Catálogos, Cotizaciones y Seguridad & RBAC.
- **Resolución de Permisos Efectivos**:
  1. `ROLE_ADMIN`: Acceso root completo a todos los permisos.
  2. Si `usuario.permisosPersonalizados` está configurado en BD: Se aplican exactamente los permisos seleccionados para ese usuario (permitiendo tanto otorgar capacidades especiales como revocar permisos específicos del rol).
  3. Si es `null`: Hereda la lista de permisos predeterminada del rol base (`ROLE_VENTAS`, `ROLE_GERENTE_SUCURSAL`, `ROLE_GERENTE_GENERAL`).
- **Endpoints RBAC ([RbacController.java](file:///c:/Users/luizi/OneDrive/Escritorio/WebAppRetail_BackEnd/src/main/java/com/retail/cotizador/rbac/controller/RbacController.java))**:
  - `GET /api/v1/rbac/matriz`: Consulta matriz completa con definiciones y roles.
  - `PUT /api/v1/rbac/matriz`: Actualiza asignación de permisos por rol (solo `ROLE_ADMIN`).
  - `POST /api/v1/rbac/reset`: Restablece configuración a los presets recomendados por defecto (solo `ROLE_ADMIN`).
  - `GET /api/v1/rbac/catalogo`: Devuelve la lista de definiciones del catálogo de capacidades disponibles.
  - `GET /api/v1/rbac/usuarios/{id}/permisos`: Devuelve los permisos efectivos, predeterminados del rol y especiales del usuario (blindado contra IDOR: no-admin solo puede consultar usuarios de su propia empresa).
  - `PUT /api/v1/rbac/usuarios/{id}/permisos`: Guarda permisos especiales personalizados para un usuario específico (verificación estricta de pertenencia a `empresaId`).
  - `POST /api/v1/rbac/usuarios/{id}/permisos/reset`: Elimina permisos personalizados y restablece el usuario a su rol base (verificación estricta de pertenencia a `empresaId`).
  - `GET /api/v1/rbac/mis-permisos`: Devuelve los códigos de permisos efectivos asignados al usuario en sesión.

### Aislamiento Multi-Tenant y Prevención de IDOR en Backend:
- En `ClienteController`, `EquipoController`, `SucursalController`, `UsuarioController`, `EmpresaController` y `CotizacionController`, las consultas resuelven el `UserPrincipal`:
  - Si el usuario tiene `ROLE_ADMIN` y envía un `empresaId` o `sucursalId` opcional, se filtra por esa selección; si no lo envía, se consultan todas.
  - Para cualquier usuario regular, el servidor sobreescribe automáticamente cualquier parámetro entrante con `userPrincipal.getEmpresaId()`, impidiendo acceso cruzado entre organizaciones clientes.
  - **Aislamiento Estricto de Sucursales en Cotizaciones (`CotizacionController.java`)**:
    - Si el usuario no es `ROLE_ADMIN` ni `ROLE_GERENTE_GENERAL` (es decir, `ROLE_GERENTE_SUCURSAL` o `ROLE_VENTAS`), el backend **fuerza y sobrescribe** `sucursalId = userPrincipal.getSucursalId()` en `listar` y `crear`.
    - En `obtenerPorId` y `descargarPdf`, el backend invoca `validarAccesoCotizacion`: si la cotización no pertenece a la empresa del usuario (o a su sucursal si tiene sede fija), lanza de inmediato `403 AccessDeniedException`.
  - **Protección IDOR en Sucursales (`SucursalController.java`)**:
    - `POST /api/v1/sucursales`: Restringido a `ROLE_ADMIN` y `ROLE_GERENTE_GENERAL`.
    - `PUT /api/v1/sucursales/{id}`: Valida que la sucursal pertenezca a la empresa del solicitante. `ROLE_GERENTE_SUCURSAL` solo puede actualizar su propia sucursal (`id == userPrincipal.getSucursalId()`).
    - `DELETE /api/v1/sucursales/{id}`: Restringido a `ROLE_ADMIN` y `ROLE_GERENTE_GENERAL`, validando que pertenezca al `empresaId` del solicitante.
    - `GET /api/v1/sucursales/{id}`: Blindado contra consultas cruzadas entre inquilinos.
  - **Protección IDOR en Catálogos y Usuarios (`ClienteController.java`, `EquipoController.java`, `UsuarioController.java`)**:
    - En operaciones `POST` unitarias y `/lote`, se sobrescribe obligatoriamente el `empresaId` por el del usuario autenticado.
    - En `PUT`, `DELETE` y `GET /{id}`, se valida previamente que el registro existente pertenezca a la misma organización del operador.
  - **Jerarquía en Creación de Usuarios (`UsuarioController.java`)**:
    - `ROLE_ADMIN` puede crear cualquier rol (`ROLE_ADMIN`, `ROLE_GERENTE_GENERAL`, `ROLE_GERENTE_SUCURSAL`, `ROLE_VENTAS`).
    - `ROLE_GERENTE_GENERAL` puede crear `ROLE_GERENTE_SUCURSAL` y `ROLE_VENTAS` (forzando su `empresaId`).
    - `ROLE_GERENTE_SUCURSAL` solo puede crear `ROLE_VENTAS` (forzando su `empresaId` y su `sucursalId`).
    - `ROLE_VENTAS` tiene prohibida la creación o modificación de usuarios.

### Reglas de Acceso en Endpoints ([SecurityConfig.java](file:///c:/Users/luizi/OneDrive/Escritorio/WebAppRetail_BackEnd/src/main/java/com/retail/cotizador/auth/security/SecurityConfig.java)):
- `/api/v1/auth/**`: **Público**.
- `/api/v1/empresas/**`: Solo `ROLE_ADMIN`.
- `GET /api/v1/rbac/**`: Autenticados; `PUT` y `POST /reset`: Solo `ROLE_ADMIN`.
- `GET /api/v1/sucursales/**`: Cualquier autenticado (con segregación multi-tenant).
- `POST /api/v1/sucursales/**`, `DELETE`: Solo `ADMIN` y `GERENTE_GENERAL`.
- `PUT /api/v1/sucursales/**`: `ADMIN`, `GERENTE_GENERAL` y `GERENTE_SUCURSAL` (con validación de id de sede).
- `/api/v1/usuarios/**`: `ADMIN`, `GERENTE_GENERAL`, `GERENTE_SUCURSAL` (con jerarquía de creación).
- `/api/v1/clientes/lote`, `/api/v1/equipos/lote`: `ADMIN`, `GERENTE_GENERAL`, `GERENTE_SUCURSAL`.
- `DELETE /api/v1/clientes/**`, `DELETE /api/v1/equipos/**`: `ADMIN` y `GERENTE_GENERAL`.
- `/api/v1/cotizaciones/**`: Cualquier usuario autenticado.

---

## 6. Reglas de Negocio Críticas

### 1. Cálculos Financieros y Configuración Fiscal Multi-Moneda
- **Total por Línea**: `totalLinea = ROUND(cantidad * precioUnitario, 2)`.
- **Subtotal**: `subtotalSinIva = ROUND(SUM(totalLinea), 2)`.
- **Impuesto IVA Dinámico**: Calculado en base a `sucursal.porcentajeIva`:
  - `tasa = sucursal.porcentajeIva / 100` (por defecto 13.00% en El Salvador; configurable para 12% Guatemala, 15% Honduras/Nicaragua, o 0% Exento).
  - `montoIva = ROUND(subtotalSinIva * tasa, 2)`.
- **Total Inversión**: `totalInversion = ROUND(subtotalSinIva + montoIva, 2)`.
- **Símbolo de Moneda**: Resuelto dinámicamente según `sucursal.monedaSimbolo` (ej. `$`, `Q`, `L`, `C$`, `€`).
- **Monto en Letras**: Convertido a mayúsculas utilizando el nombre de moneda configurado en la sucursal (`sucursal.monedaNombre`):  
  - Ejemplo: `DOSCIENTOS DOLARES CON 08/100` o `DOSCIENTOS QUETZALES CON 08/100` mediante [NumeroALetrasUtil.java](file:///c:/Users/luizi/OneDrive/Escritorio/WebAppRetail_BackEnd/src/main/java/com/retail/cotizador/common/util/NumeroALetrasUtil.java).
- **Términos Comerciales Predeterminados**: Validez de oferta (`sucursal.diasValidezCotizacion`, default 15 días), tiempo de entrega (`tiempoEntregaPredeterminado`) y cláusula de garantía (`garantiaPredeterminada`) se inyectan dinámicamente en el documento final.

### 2. Generación del Código Correlativo
El código de cotización es autogenerado secuencialmente en base a la fecha de emisión:
- Formato: `#COT-YYYYMM###` o `#YYYYMMDD###`.
- Conteo atómico en base de datos mediante `countByCodigoCotizacionStartingWith(prefix)`.

### 3. Pipeline de Generación de PDF ([PdfGeneratorService.java](file:///c:/Users/luizi/OneDrive/Escritorio/WebAppRetail_BackEnd/src/main/java/com/retail/cotizador/cotizaciones/service/PdfGeneratorService.java))
1. **Fase 1 (Compilación HTML)**: Thymeleaf procesa `cotizacion-template.html` inyectando variables de cliente, ítems, totales, colores corporativos, símbolo de moneda, tasa de IVA, días de validez y condiciones de garantía de la sucursal. OpenHTMLtoPDF genera el PDF crudo con márgenes superior (130px) e inferior (120px) reservados.
2. **Fase 2 (Estampado PDFBox)**:
   - En **todas las páginas**: Estampa el cintillo de encabezado arriba a sangre (full-width) y el cintillo de pie abajo a sangre.
   - En la **última página**: Estampa la firma digitalizada sobre el bloque del firmante.
   - **Fallback**: Si la sucursal no tiene imágenes en BD, lee automáticamente las imágenes predeterminadas de `src/main/resources/templates/assets/`.
3. **Previsualización en Memoria**: `POST /api/v1/cotizaciones/preview-pdf` compila la cotización en memoria sin guardarla en la base de datos, devolviendo el binario PDF directamente.

---

## 7. Configuración de Entornos (Localhost vs. Producción)

El archivo [`application.yml`](file:///c:/Users/luizi/OneDrive/Escritorio/WebAppRetail_BackEnd/src/main/resources/application.yml) opera en modo híbrido con fallbacks:

| Variable | Valor por Defecto (Local) | Valor en Producción (Render / Aiven) |
| :--- | :--- | :--- |
| `PORT` | `8080` | Inyectado automáticamente por Render (ej. `10000`) |
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://localhost:3306/cotizador_db?...` | `jdbc:mysql://mysql-xxxx.aivencloud.com:PORT/defaultdb?sslMode=REQUIRED&...` |
| `SPRING_DATASOURCE_USERNAME` | `root` | `avnadmin` |
| `SPRING_DATASOURCE_PASSWORD` | `1234` | Clave asignada por Aiven |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | `https://tu-app.pages.dev,http://localhost:5173` |
| `JWT_SECRET` | Clave hex de 64 caracteres | Clave hex segura inyectada por variable |
| `HIKARI_MAX_POOL_SIZE` | `5` | `5` (óptimo para Aiven Free Tier) |
| `HIBERNATE_DDL_AUTO` | `update` | `update` |

### 4. Paginación y Rendimiento en Catálogos (Estrategia Híbrida: Tablas vs Typeaheads)
Para optimizar el rendimiento y la experiencia de usuario, las APIs maestras de catálogos implementan paginación estándar con Spring Data JPA y soporte para búsqueda directa:
- **Endpoints**: `GET /api/v1/clientes`, `GET /api/v1/equipos`, `GET /api/v1/usuarios`.
- **Parámetros**:
  - `q`: Término de búsqueda textual (opcional). Realiza consultas multicampo con SQL `LIKE %q%` (`ClienteRepository.buscarClientes`, `EquipoRepository.buscarEquipos`). Utilizado por los cuadros de búsqueda interactiva (*Typeahead*) en frontend con debounce (250ms) y tamaño acotado (ej. `size=30`), garantizando que se busquen coincidencias en el **100% de la base de datos** sin que ningún registro quede excluido por límites de página.
  - `page` (0-indexed, default 0), `size` (default 15), `sort` opcional: Utilizado por las tablas maestras administrativas para navegación eficiente de registros.
  - `empresaId`, `sucursalId`: Filtros de aislamiento multi-tenant verificados en base al `UserPrincipal` en sesión.
- **Respuesta Envolvente**: [`PageResponseDto<T>`](file:///c:/Users/luizi/OneDrive/Escritorio/WebAppRetail_BackEnd/src/main/java/com/retail/cotizador/common/dto/PageResponseDto.java) conteniendo:
  `{ content: T[], pageNumber: int, pageSize: int, totalElements: long, totalPages: int, first: boolean, last: boolean }`.
- **Compatibilidad**: Los servicios conservan métodos `listarOBuscar(...)` para llamadas directas internas y pruebas unitarias, junto a `listarOBuscarPaginado(...)`.

---

## 8. Guía para Nuevos Módulos (Ej. Facturación / Inventario)

Para añadir un nuevo módulo sin romper la arquitectura existente:
1. **Crear nuevo paquete**: `com.retail.cotizador.{nuevo_modulo}`.
2. **Reutilizar Entidades Maestras**: Relacionar las nuevas entidades con `Sucursal` (`sucursal_id`) y `Cliente` o `Equipo` de `catalogos`.
3. **Seguridad**: Si se necesitan nuevos roles (ej. `ROLE_CONTADOR` o `ROLE_BODEGUERO`), agregarlos en `SecurityConfig.java` y en los `requestMatchers`.
4. **Verificación**: Siempre ejecutar `mvn test` antes de hacer commit para mantener todas las pruebas unitarias y de integración en verde.

