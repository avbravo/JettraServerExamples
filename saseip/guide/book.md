# SASEIP — Manual Técnico y Guía de Operación del Frontend Web (JettraFlux)

**Sistema Automatizado de los Servicios Especializados de Ingeniería y Producción (SASEIP)**  
**Laboratorio de Suelos y Ensayo de Materiales (LSEMA) — Centro Regional de Azuero, Universidad Tecnológica de Panamá (UTP)**

---

## Índice de Contenidos

1. [Visión General y Arquitectura JettraFlux](#1-visión-general-y-arquitectura-jettraflux)
2. [Requisitos y Estructura del Proyecto](#2-requisitos-y-estructura-del-proyecto)
3. [Configuración Maven y MicroProfile](#3-configuración-maven-y-microprofile)
4. [Gestión de Sesiones Concurrentes y Comunicación con `SASEIPBACK`](#4-gestión-de-sesiones-concurrentes-y-comunicación-con-saseipback)
5. [Guía de Pantallas y Módulos Operativos](#5-guía-de-pantallas-y-módulos-operativos)
6. [Vistas Imprimibles en PDF (DG-LSEMA-003, RA-LSEMA-018 y Factura)](#6-vistas-imprimibles-en-pdf-dg-lsema-003-ra-lsema-018-y-factura)
7. [Informes RA-LSEMA-0002 y Descarga de Excel (`.xlsx`)](#7-informes-ra-lsema-0002-y-descarga-de-excel-xlsx)
8. [Pruebas con `JettraTest`, Ejecución Conjunta y Despliegue Docker](#8-pruebas-con-jettratest-ejecución-conjunta-y-despliegue-docker)

---

## 1. Visión General y Arquitectura JettraFlux

`saseip` es la aplicación web frontend del sistema **SASEIP / LSEMA**, construida **íntegramente con JettraFlux** (`FluxView`, `FluxRenderer` y el árbol de componentes `Div`, `Row`, `Column`, `Card`, `Button`, `Badge`, `Header`, `Link`, `Paragraph`, `Text`, `Modifier`), con diseño responsivo similar al de `JettraStoreExampleWeb`:

- **Interfaz Responsiva con Menú Hamburguesa:** Barra lateral colapsable en escritorio (`> 900px`) y panel deslizable (*drawer*) con fondo translúcido (`#sidebarBackdrop`) en dispositivos móviles (`<= 900px`), activable mediante el botón hamburguesa (`toggleSidebar()`).
- **Tema Oscuro / Claro Persistente:** Conmutador en la barra superior (`🌙 Oscuro` / `☀️ Claro`, `toggleTheme()`) guardado en `localStorage` con variables CSS propias (sin dependencias CDN externas en vistas autenticadas ni en documentos imprimibles).
- **Módulos Exclusivos de SASEIP / LSEMA:** Solo expone los módulos propios del dominio SASEIP / LSEMA (con *Acuerdo* y *Caja* marcados como excluidos por delegación a SIPAF) y conserva sin cambios la pantalla institucional de acceso (`LoginFluxView`).
- **Puerto por defecto:** `8085`
- **Backend conectado:** `saseipback` (`http://localhost:8084`) mediante **Eclipse MicroProfile Rest Client** (`@RegisterRestClient(configKey = "saseip-backend")`) y autenticación **Bearer JWT Token** en cada solicitud.
- **Concurrencia Multi-Operador:** Soporta múltiples operadores simultáneos (mínimo 2+) con sesiones inmutables aisladas (`UserSession`) respaldadas por cookie `HttpOnly` (`SASEIP_SESSION`) y token JWT individual por operador.
- **Trazabilidad en Reportes:** Ningún formulario ni reporte posee firmas en código duro; cada cotización, orden, factura, matriz anual o archivo Excel lleva la identidad del operador autenticado en sesión.

```mermaid
flowchart LR
    Op1["Operador 1 (lsema.recepcion)"] -->|Cookie SASEIP_SESSION #1| Web["saseip Frontend (JettraFlux :8085)"]
    Op2["Operador 2 (operador2)"] -->|Cookie SASEIP_SESSION #2| Web
    Web --> SM["SessionManager (ConcurrentHashMap)"]
    Web --> Views["Vistas JettraFlux Puras (Hamburger + Dark/Light)"]
    Web --> Client["SaseipApiClient (@RegisterRestClient)"]
    Client -->|Authorization: Bearer JWT| Back["saseipback (:8084)"]
```

---

## 2. Requisitos y Estructura del Proyecto

- **JDK 25+** (`--enable-preview`, `--enable-native-access=ALL-UNNAMED`)
- **Apache Maven 3.9+**
- **`SASEIPBACK`** ejecutándose (por defecto en `http://localhost:8084`).

```text
saseip/
├── pom.xml
├── Dockerfile
├── guide/book.md
└── src/
    ├── main/
    │   ├── java/io/jettra/saseip/web/
    │   │   ├── App.java                                  # Enrutador JettraServer + JettraFlux
    │   │   ├── security/
    │   │   │   ├── UserSession.java                      # Record inmutable de sesión + JWT
    │   │   │   └── SessionManager.java                   # Sesiones concurrentes HttpOnly
    │   │   ├── client/
    │   │   │   ├── SaseipBackendRestClient.java          # Contrato @RegisterRestClient
    │   │   │   └── SaseipApiClient.java                  # Cliente HTTP/JSON + Bearer JWT
    │   │   └── flux/
    │   │       ├── SaseipFluxUi.java                     # Fábrica pura JettraFlux (formularios, Datatable y paginación)
    │   │       ├── SaseipLayoutView.java                 # Plantilla JettraFlux responsiva (hamburger + Dark/Light)
    │   │       ├── LoginFluxView.java                    # Pantalla de acceso Personal Autorizado (JettraFlux puro)
    │   │       ├── DashboardFluxView.java                # KPIs JettraFlux y estado JWT en vivo
    │   │       ├── JwtStatusFluxView.java                # Diagnóstico de Token JWT (/api/auth/me) y backend
    │   │       ├── ClientesProyectosFluxView.java        # DG-LSEMA-013 (Datatable paginado) & Proyectos
    │   │       ├── TecnicosNormasFluxView.java           # Técnicos depurados & Normas ASTM
    │   │       ├── CotizacionOrdenFluxView.java          # RC-LSEMA-001 & RA-LSEMA-018
    │   │       ├── FacturasInformesFluxView.java         # Facturas, Reimpresión, RA-0002 & Excel
    │   │       └── PrintableDocumentViews.java           # Vistas PDF JettraFlux DG-003, RA-018 y Factura
    │   └── resources/META-INF/microprofile-config.properties
    └── test/java/io/jettra/saseip/web/SaseipWebTest.java
```

---

## 3. Configuración Maven y MicroProfile

### `src/main/resources/META-INF/microprofile-config.properties`
```properties
server.host=0.0.0.0
server.port=8085
server.virtual-threads=true

# URL del backend SASEIPBACK (Eclipse MicroProfile Rest Client)
saseip.backend.url=http://localhost:8084
saseip-backend/mp-rest/url=http://localhost:8084
saseip.sucursal=Centro Regional de Azuero - UTP
```

Puede sobreescribir la URL del backend o el puerto al ejecutar el JAR mediante `-Dsaseip.backend.url=http://host:8084` y `-Dserver.port=8085` (o variables de entorno `SASEIP_BACKEND_URL` y `PORT`).

---

## 4. Gestión de Sesiones Concurrentes y Comunicación JWT con `saseipback`

1. En `POST /login`, `SaseipApiClient.authenticate(username, password)` valida las credenciales contra `POST {backend}/api/auth/login` en `saseipback`.
2. Si la autenticación es exitosa, `SessionManager.createSession(...)` crea un `record UserSession` inmutable con el `jwtToken` y los `roles` del operador, y emite la cookie `SASEIP_SESSION` (`HttpOnly; SameSite=Lax`).
3. Todas las rutas protegidas pasan por `withSession(req, res, session -> ...)` redirigiendo a `/login` si la sesión expiró o no existe.
4. Cada llamada de lectura o escritura hacia `saseipback` (incluyendo `/api/v1/system/info`, `/api/v1/tecnicos`, `/api/v1/normas`, `/api/v1/clausulas`, clientes, proyectos, cotizaciones, órdenes, facturas e informes) inyecta automáticamente `Authorization: Bearer <jwtToken>`.
5. La vista **`/jwt-status`** (y el endpoint JSON **`/api/jwt-status`**) verifican en vivo la conectividad del backend (`GET /api/v1/system/ping`) y la validez del token Bearer actual (`GET /api/auth/me`).
6. Al hacer clic en **Cerrar Sesión** (`/logout`), se invalida la sesión en memoria y se limpia la cookie.

---

## 5. Guía de Pantallas y Módulos Operativos

| Ruta | Módulo | Descripción Funcional |
| :--- | :--- | :--- |
| `/login` | **Acceso Personal Autorizado** | Encabezado institucional UTP Azuero, selector de sucursal y login multi-operador |
| `/dashboard` | **Panel Operativo** | KPIs en vivo desde `SASEIPBACK`, sesiones activas y accesos rápidos a LSEMA, Producción y Reportes |
| `/clientes` | **Clientes (DG-LSEMA-013)** | Alta Natural/Jurídico, botón reactivo **Formatear** (`#-#-####`), DV predeterminado `0`, correo obligatorio, búsqueda y **Directorio y Corrección de Cédula/RUC** en `Datatable` JettraFlux con **paginación** (`?q=...&page=1&size=10`, selector de 5/10/20/50 filas y navegación Primera/Anterior/Páginas/Siguiente/Última) |
| `/proyectos` | **Proyectos de Obra** | Asignación secuencial automática por cliente, ficha de Ingeniero/Arquitecto residente y tabla histórica sincronizada |
| `/tecnicos` | **Técnicos y Logística** | Formulario simplificado (Cédula + Formatear, Nombre Completo, Cargo, Conductor/Ayudante; sin campos legados de salario) |
| `/normas` | **Normas ASTM y Tarifas** | Catálogo de las 8 categorías normadas, mantenimiento habilitado solo para `ADMINISTRADOR` / `JEFE_LABORATORIO` y visor de cláusulas DG-LSEMA-003 |
| `/centro-ei/cotizaciones` | **Cotización (RC-LSEMA-001)** | Filtro de proyecto por cliente, grilla dinámica de **N renglones ilimitados** con cálculo en vivo en `B/.`, entrega 15 días y enlace a PDF DG-LSEMA-003 |
| `/centro-ei/ordenes` | **Orden de Trabajo (RA-018)** | Conversión desde Cotización, técnicos múltiples + conductor, tipo de servicio/pago, abono 50%, custodia 60d/0d, código `LSEMA-00X-AÑO`, Ajuste y Anulación (roles privilegiados) |
| `/centro-ei/facturas` | **Facturación & Reimpresión** | Liquidación externa (Servicios + Transporte + Honorarios - Descuento = Gran Total) y búsqueda rápida por número para reimprimir Cotización, Orden o Factura |
| `/informes` | **Informes RA-0002 & Excel** | Matriz anual 12 meses x 8 categorías (Ingresos `B/.` vs Cantidad) y exportación directa `.xlsx` |
| `/produccion` | **Taller de Producción** | Órdenes filtradas para la unidad ejecutora `PRODUCCION` |
| `/agrimensura` | **Agrimensura** | Órdenes filtradas para la unidad ejecutora `AGRIMENSURA` |
| `/jwt-status` | **Estado Token JWT** | Verificación en tiempo real de `saseipback` (`/api/v1/system/ping`), validación de Bearer JWT (`/api/auth/me`), token enmascarado, roles y enlace a Swagger-UI |
| `/api/jwt-status` | **Diagnóstico JWT (JSON)** | Resumen JSON con `backendUrl`, `ping`, `jwtValidation` y `activeSessions` |

> **Módulos descartados:** *Acuerdo* y *Caja / Estado de Cuentas* se muestran desactivados en el menú lateral por delegación a **SIPAF**.

---

## 6. Vistas Imprimibles en PDF (DG-LSEMA-003, RA-LSEMA-018 y Factura)

Todas las vistas imprimibles incluyen el botón **🖨️ Imprimir / Guardar PDF** (`window.print()`) con estilos `@media print`:

- **Cotización DG-LSEMA-003 (`/centro-ei/cotizaciones/{id}/preview`):** Encabezado UTP RUC `8-NT-1-12515 DV: 59`, tabla de renglones, firma del operador autenticado y cláusulas obligatorias (`1–6`, `9–10`) más cláusulas específicas (`7` Percolación / `8` SPT).
- **Orden de Trabajo RA-LSEMA-018 (`/centro-ei/ordenes/{id}/preview`):** Consecutivo, código `LSEMA-00X-AÑO`, abono y saldo, nota de custodia de muestras (60 días / retiro inmediato), técnicos y conductor asignados.
- **Factura Externa (`/centro-ei/facturas/{id}/preview`):** Desglose completo de servicios, transporte, honorarios, descuento y Gran Total en Balboas.

---

## 7. Informes RA-LSEMA-0002 y Descarga de Excel (`.xlsx`)

En `/informes`:
1. Seleccione **Año Fiscal**, **Unidad Ejecutora** (`Centro Experimental`, `Producción`, `Agrimensura` o `Todas`), **Métrica** (`Ingresos B/.` o `Cantidad de Servicios`) y **Segmentación** (`Global`, `Interna`, `Externa`, `Convenio/Acuerdo`, `Apoyo`, `Anuladas`).
2. Verifique la firma de pie de página: siempre corresponde al **usuario autenticado en sesión**.
3. Use **📥 Excel Cotizaciones (`.xlsx`)** o **📥 Excel Órdenes (`.xlsx`)** para descargar la planilla Microsoft Excel generada desde `SASEIPBACK`.

---

## 8. Pruebas con `JettraTest`, Ejecución Conjunta y Despliegue Docker

### Compilar y probar `saseip` y `saseipback`
```bash
mvn -f pom.xml -pl saseipback,saseip clean install
```

### Arranque conjunto local (Terminal 1: Backend, Terminal 2: Frontend)
```bash
# Terminal 1 — saseipback (puerto 8084)
java --enable-preview --enable-native-access=ALL-UNNAMED \
     -jar saseipback/target/saseipback-1.0.0-SNAPSHOT-uber.jar

# Terminal 2 — saseip Frontend JettraFlux (puerto 8085)
java --enable-preview --enable-native-access=ALL-UNNAMED \
     -Dsaseip.backend.url=http://localhost:8084 \
     -jar saseip/target/saseip-1.0.0-SNAPSHOT-uber.jar
```

Abra su navegador en **`http://localhost:8085/login`** e inicie sesión con `lsema.recepcion` / `lsema2025` (o `saseip.admin` / `pass123`).

### Despliegue en Contenedor Docker
```bash
docker build -t utp-lsema/saseip-web:1.0.0 saseip/
docker run -d -p 8085:8085 -e SASEIP_BACKEND_URL=http://host.docker.internal:8084 --name saseip-web utp-lsema/saseip-web:1.0.0
```

---

## 9. Resolución RF-05: Renderizado de Iconos y Versionamiento Coherente

### Iconos en la interfaz web (`JettraFlux` sin CDN externos)
- **`message.properties` en UTF-8 puro:** Todas las etiquetas e iconos Unicode (`💾`, `✏️`, `🗑️`, `🔍`, `🏠`, `🔐`, etc.) se almacenan en UTF-8 puro sin doble escape `\u00xx`.
- **Autodefensa en `SaseipMessages`:** `SaseipMessages.loadMessages()` carga el archivo en UTF-8 con respaldo de `ContextClassLoader` (compatible con JPMS) e incluye reparación automática `repairMojibake(...)` si un archivo externo `-Dsaseip.messages.file=...` fuese guardado en ISO-8859-1.
- **Fuentes Emoji y CSS autocontenido para `JettraConfirmDialog`:** `SaseipLayoutView` y `LoginFluxView` declaran `Apple Color Emoji`, `Segoe UI Emoji` y `Noto Color Emoji` en `font-family`, y `SaseipLayoutView` provee reglas CSS autocontenidas para los selectores `i.fas.fa-*` usados por `JettraConfirmDialog` (`fa-exclamation-triangle`, `fa-database`, `fa-trash-alt`, `fa-times`), evitando errores 404 y dependencias externas.

### Coherencia de versiones al editar Clientes
- Cada operación `POST /clientes/editar` envía `PUT /api/v1/clientes/{id}` a `saseipback`, donde `JettraStore` (`JettraDatabase.upsertBucketRecord`, `DocumentEngine.update` y `JettraClusterTransportServer`) incrementa atómicamente `_version` (`v1 -> v2 -> v3`) y `_updatedAt`, replicando el documento versionado a los nodos secundarios y sincronizando `JettraVersionManager` y `JettraStoreExplorer`.

---

## 10. RF-06: Registro y Edición de Sucursales en Diálogo `JettraFluxModal`

En `/sucursales` (`EmpresasSucursalesFluxView.buildSucursales`), la sección **Registro de Sucursal por Empresa** se movió desde un panel lateral incrustado a un diálogo modal construido íntegramente con el componente **JettraFlux** `JettraFluxModal` (`id="sucursal-form-modal"`):

- **Directorio a ancho completo:** La vista principal `/sucursales` presenta el directorio paginado de sucursales con filtros por empresa/búsqueda, impresión y exportación XLS.
- **Botón `➕ Nuevo` (`id="btn-nueva-sucursal"`):** Restablece el formulario del diálogo a modo creación (`POST /sucursales`), preselecciona la empresa filtrada (si aplica) y abre `JettraFluxModal.open('sucursal-form-modal')`.
- **Botón `✏️ Editar` en cada fila:** Precarga los campos del formulario desde los atributos `data-*` de la fila, cambia el formulario a modo edición (`POST /sucursales/editar`) y abre el mismo `JettraFluxModal`. La navegación directa con `?editId=<id>` también abre el diálogo automáticamente en modo edición.
- **Temas Claro / Oscuro y móvil:** `SaseipLayoutView` mapea las variables `--j-bg-surface`, `--j-bg-subsurface`, `--j-border`, `--j-text-primary` y `--j-text-muted` para ambos temas y el diálogo se adapta al ancho móvil (`max-width: 95vw`, `max-height: 90vh`).

---

## 11. Administración Territorial (`País`, `Provincia`, `Distrito`, `Corregimiento`)

Se integró la sección **🌍 División Territorial** en el menú lateral de `SaseipLayoutView` con vistas 100% **JettraFlux** (`GeografiaFluxView`), cliente MicroProfile Rest Client (`SaseipBackendRestClient` / `SaseipApiClient`) autenticado con JWT y rutas CRUD completas en `App`:

- **`/paises`** (`🌎 Países`): catálogo paginado, búsqueda, impresión, exportación XLS, acceso directo a `🗺️ Provincias`, diálogo `JettraFluxModal` (`pais-form-modal`) abierto desde `➕ Nuevo` y `✏️ Editar`, y confirmación `JettraConfirmDialog`.
- **`/provincias`** (`🗺️ Provincias`): filtrado por `paisId` y búsqueda `q`, acceso directo a `🏘️ Distritos`, diálogo `JettraFluxModal` (`provincia-form-modal`) y confirmación `JettraConfirmDialog`.
- **`/distritos`** (`🏘️ Distritos`): filtrado por `provinciaId` y búsqueda `q`, acceso directo a `📍 Corregimientos`, diálogo `JettraFluxModal` (`distrito-form-modal`) y confirmación `JettraConfirmDialog`.
- **`/corregimientos`** (`📍 Corregimientos`): filtrado por `distritoId` y búsqueda `q`, diálogo `JettraFluxModal` (`corregimiento-form-modal`) y confirmación `JettraConfirmDialog`.

---

## 12. RF-07: Diálogos `JettraFluxModal` en `/empresas`, `/clientes`, `/proyectos` y `/tecnicos`

Siguiendo el mismo patrón de **RF-06**, se migraron los formularios de creación y edición desde paneles laterales incrustados a diálogos modales **JettraFlux** (`JettraFluxModal`), dejando los directorios paginados a ancho completo con botón **`➕ Nuevo`** y apertura en modo edición desde **`✏️ Editar`** (y compatibilidad directa con `?editId=<id>`):

- **Acción-0 (`/empresas`):** `EmpresasSucursalesFluxView.buildEmpresas` usa `empresa-form-modal` (`btn-nueva-empresa`, `saseipOpenEmpresaNuevo`, `saseipOpenEmpresaEditar`).
- **Acción-1 (`/clientes`):** `ClientesProyectosFluxView.buildClientes` usa `cliente-form-modal` (`btn-nuevo-cliente`, `saseipOpenClienteNuevo`, `saseipOpenClienteEditar`) preservando radio buttons Natural/Jurídico y formateo de Cédula/RUC.
- **Acción-2 (`/proyectos`):** `ClientesProyectosFluxView.buildProyectos` usa `proyecto-form-modal` (`btn-nuevo-proyecto`, `saseipOpenProyectoNuevo`, `saseipOpenProyectoEditar`) incluyendo la sección del Representante Técnico en Obra.
- **Acción-3 (`/tecnicos`):** `TecnicosNormasFluxView.buildTecnicos` usa `tecnico-form-modal` (`btn-nuevo-tecnico`, `saseipOpenTecnicoNuevo`, `saseipOpenTecnicoEditar`) incluyendo los checkboxes de Rol Conductor y Rol Ayudante.

---

## 13. RF-08: Select One en Cascada en `/distritos` y `/corregimientos`

En `GeografiaFluxView` y `App` se añadieron filtros y diálogos jerárquicos con `JettraFluxSelect` en cascada:

- **`/distritos`:**
  - **Filtro principal (`Catálogo de Distritos por Provincia`):** Select One **País** (`dist-filter-pais`) + Select One **Provincia** (`dist-filter-provincia`) + Select One **Distrito** (`dist-filter-distrito`) + búsqueda `q`, sincronizados en cascada y propagados en paginación, impresión y exportación XLS.
  - **Diálogo Crear / Editar (`distrito-form-modal`):** Select One **País** (`distrito-pais-select`) + Select One **Provincia** (`distrito-parent-select`), recargando automáticamente las provincias al cambiar de país y precargando ambos niveles al editar.
- **`/corregimientos`:**
  - **Filtro principal (`Catálogo de Corregimientos por Distrito`):** Select One **País** (`corr-filter-pais`) + Select One **Provincia** (`corr-filter-provincia`) + Select One **Distrito** (`corr-filter-distrito`) + Select One **Corregimiento** (`corr-filter-corregimiento`) + búsqueda `q`, sincronizados en cascada y propagados en paginación, impresión y exportación XLS.
  - **Diálogo Crear / Editar (`corregimiento-form-modal`):** Select One **País** (`corregimiento-pais-select`) + Select One **Provincia** (`corregimiento-provincia-select`) + Select One **Distrito** (`corregimiento-parent-select`), recargando automáticamente provincias y distritos al seleccionar el nivel superior.

---

## 14. RF-09: Contraste de Opciones en `SelectOne` y País por Defecto Panamá

- **Visibilidad de opciones en todos los `SelectOne`:** `SaseipLayoutView` y `LoginFluxView` ahora sincronizan `color-scheme`, `--surface-color`, `--on-surface-color` y declaran reglas explícitas para `select`, `select option` y `select optgroup` en `[data-theme="dark"]` (`#f8fafc` sobre `#0f172a`) y `[data-theme="white"]` (`#0f172a` sobre `#ffffff`), evitando que `ThemeData` de `JettraFlux` deje texto claro sobre fondo claro al desplegar el menú.
- **Carga rápida con Panamá por defecto y recarga reactiva al cambiar selección:**
  - `/provincias`: preselecciona **Panamá** si no se especifica `paisId` y recarga automáticamente al cambiar el SelectOne de País (`onchange="this.form.submit()"`), permitiendo elegir cualquier otro país o "Todos los países".
  - `/distritos`: preselecciona **Panamá** y su primera provincia por defecto, mostrando sus distritos y actualizando automáticamente al cambiar País, Provincia o Distrito.
  - `/corregimientos`: preselecciona **Panamá**, su primera provincia y su primer distrito por defecto, mostrando sus corregimientos y actualizando automáticamente en cascada al cambiar cualquier SelectOne.

---

## 15. RF-10: Empresa y Sucursal para Clientes de Tipo Entidad Jurídica

- **Record `Cliente` (`io.jettra.saseip.web.model.Cliente`):** Modela `empresaId` y `sucursalId` en el envío/carga del formulario de `/clientes`.
- **Diálogo Registro de Cliente (`ClientesProyectosFluxView.buildClientes`):** Al seleccionar el radio button **Entidad Jurídica** (`cli-tipo-juridico`), se despliega dinámicamente la fila `#cli-juridico-org-row` con el `JettraFluxSelect` de **Empresa** (`cli-empresa-select`) y el `JettraFluxSelect` en cascada de **Sucursal** (`cli-sucursal-select`), ocultándose automáticamente al seleccionar **Persona Natural** (`cli-tipo-natural`).
- **Depuración RF-11:** Se eliminaron los campos `sedeInstitucional` y `fax` del record `Cliente` (`saseip` y `saseipback`) y los controles **Sede UTP / Regional** y **Fax** del diálogo Registro de Cliente en `/clientes`.

---

## 16. RF-12: Diálogos Estrictamente Modales

Todos los diálogos `JettraFluxModal` (9 formularios CRUD en `/empresas`, `/sucursales`, `/clientes`, `/proyectos`, `/tecnicos`, `/paises`, `/provincias`, `/distritos`, `/corregimientos`) y `JettraConfirmDialog` operan en modo **modal estricto**:

- Se configuró `.closeOnClickOutside(false)` y `.closeOnEsc(false)` en cada `JettraFluxModal` para eliminar el cierre accidental al hacer clic fuera del cuadro de diálogo.
- `SaseipLayoutView` inicializa `window.JettraFluxModal` en `getScripts()` sin el manejador global de la tecla `Escape`, evitando que `Escape` cierre cualquier `JettraFluxModal` o `JettraConfirmDialog`.
- Los diálogos únicamente se cierran al presionar el botón **✕**, el botón **Cancelar / Cerrar** o mediante un evento explícito al concluir la acción del formulario.

---

## 17. RF-13: Visibilidad Condicional del Campo Apellido en `/clientes`

- En el diálogo **Registro de Cliente** (`ClientesProyectosFluxView.buildClientes`), el campo **Apellido (si Natural)** (`cli-apellido-group`) se oculta automáticamente y se limpia su valor al seleccionar **Entidad Jurídica** (`cli-tipo-juridico`), expandiendo el campo **Nombre o Razón Social** a ancho completo (`cli-nombres-row`).
- Al seleccionar **Persona Natural** (`cli-tipo-natural`), el campo **Apellido** se vuelve visible en su grilla de 2 columnas. En `io.jettra.saseip.web.model.Cliente`, `apellido` se normaliza a cadena vacía cuando `tipoCliente` es `JURIDICO`.

---

## 18. RF-15: Diálogo Modal en `/normas` y Formulario CRUD `/categoriaensayo`

- **`/normas` (`TecnicosNormasFluxView.buildNormas`):** La sección **Mantenimiento de Normas y Tarifas** se trasladó a un diálogo `JettraFluxModal` estrictamente modal (`norma-form-modal`, `closeOnClickOutside(false)`, `closeOnEsc(false)`) que se abre desde el botón **➕ Nuevo** (`btn-nueva-norma`) y desde el botón **✏️ Editar** de cada fila, cargando dinámicamente el catálogo de categorías desde `GET /api/v1/categorias-ensayo`.
- **`/categoriaensayo` (`CategoriaEnsayoFluxView.buildCategoriasEnsayo`):** Nuevo formulario CRUD 100% JettraFlux accesible desde el menú lateral (**🏷️ Categorías de Ensayo**) para administrar las categorías de ensayo de las normas con diálogo modal estricto (`categoria-ensayo-form-modal`), tabla paginada (`categorias-ensayo-datatable`), búsqueda, confirmación de eliminación (`JettraConfirmDialog`), impresión (`/categoriaensayo/imprimir`) y exportación a Excel (`/categoriaensayo/exportar-xls`).

---

## 19. RF-16: Campo `email` en `/proyectos` y DV / Teléfono del Residente en Imprimir y Exportar XLS

- **Formulario y directorio `/proyectos` (`ClientesProyectosFluxView.buildProyectos`):** Se reemplazó el campo `fax` por `email` (`pry-email`, `proyectos.field.email`) en el diálogo modal **Registro / Edición de Proyecto por Cliente**, en la columna de contacto de la tabla y en el payload enviado a `saseipback`. Además, el `SelectOne` de filtro por **Clientes** aplica el filtrado automáticamente mediante `onChange("this.form.submit()")` sin necesidad de presionar el botón **Filtrar**.
- **Imprimir (`/proyectos/imprimir`) y Exportar XLS (`/proyectos/exportar-xls`):** Ambos reportes (`toProyectoExportRows` y `formatProyectoClienteSummary` en `App.java`) incluyen las columnas **Email**, **DV Residente** y **Tel. Residente**, muestran la etiqueta **Cliente:** con **`Todos los clientes (listado completo)`** o el nombre del cliente (incluyendo apellido si es Persona Natural) junto a su RUC/Cédula en lugar del ID interno. El reporte imprimible (`PrintableDocumentViews.buildCatalogPrintView`) añade **Fecha y Hora** y soporte multipágina `@media print` (`thead { display: table-header-group; }`, `tr { break-inside: avoid; }`, numeración `Página X de Y`).

---

## 20. RF-18: Refinamiento de `/proyectos`, Reporte Imprimible Compacto y Fecha/Hora en Exportar XLS

- **Eliminación de botón Filtrar (`ClientesProyectosFluxView.buildProyectos`):** Se retiró el botón redundante **Filtrar** en `/proyectos`, conservando el filtrado inmediato al seleccionar un elemento en el `SelectOne` de Clientes.
- **Columna consolidada de Residente en `/proyectos/imprimir` (`PrintableDocumentViews.buildCatalogPrintViewWidgets`, `App.toProyectoPrintRows`):** El nombre del residente de obra, su cédula/ID, DV y teléfono se muestran apilados por filas dentro de una sola columna **Residente de Obra** (`print-cell-stack`) para lograr una impresión más limpia y organizada.
- **Fecha y hora de emisión en `/proyectos/exportar-xls` (`SaseipFluxUi.exportToXlsBytes`):** El archivo Excel generado añade una fila de encabezado `Fecha y Hora: dd/MM/yyyy HH:mm:ss` debajo del criterio `Cliente:`, conservando las columnas `Email`, `DV Residente` y `Tel. Residente`.

---

## 21. RF-19: Nombre Completo del Usuario en Todos los Reportes y Auto-filtrado en SelectOne

- **Nombre completo del usuario autenticado (`UserSession.displayName()`, `SaseipApiClient.authenticate`):** Al iniciar sesión se consulta `GET /api/v1/usuario/actual` para obtener el `nombreCompleto` del operador y se utiliza en todos los reportes imprimibles (`/proyectos/imprimir`, `/clientes/imprimir`, `/empresas/imprimir`, `/sucursales/imprimir`, `/tecnicos/imprimir`, `/normas/imprimir`, `/categoriaensayo/imprimir`, `/paises/imprimir`, `/provincias/imprimir`, `/distritos/imprimir`, `/corregimientos/imprimir`, cotizaciones, órdenes, facturas, reimpresiones e `/informes`) en lugar del `username`.
- **Filtrado automático por `SelectOne`:** Se habilitó `onChange("this.form.submit()")` con reinicio a `page=1` en los selectores de filtro de `/sucursales` (`empresaId`), `/provincias` (`paisId`) y `/normas` (`categoria`).

---

## 22. RF-14: Validación de Unicidad en Formularios CRUD

- En `App.java` se añadieron validaciones preventivas antes de persistir o actualizar registros (mostrando alerta de error `?err=...` cuando se detecta duplicado):
  - `/sucursales`: unicidad de `codigoCentro`.
  - `/clientes`: unicidad de `identificacion` (Cédula/RUC normalizada) en alta, edición y corrección de identificación.
  - `/empresas`: unicidad de `ruc`.
  - `/tecnicos`: unicidad de `cedula`.
  - `/paises`, `/provincias`, `/distritos`, `/corregimientos`: unicidad de `id` en creación y de `codigoIso`/`codigo` en su ámbito.

---

## 23. RF-20: Formulario CRUD de Acuerdos (`/acuerdos`)

- **Vista JettraFlux (`AcuerdosFluxView.buildAcuerdos`):** Nueva página `/acuerdos` añadida al menú lateral (**🤝 Acuerdos**) con diálogo estrictamente modal (`acuerdo-form-modal`) para registrar y editar acuerdos (`acuerdo`, `clienteId`, `descripcion`, `monto`, `fechainicio`, `fechafin`), filtro automático por cliente (`SelectOne`), búsqueda, tabla paginada (`acuerdos-datatable`), confirmación de eliminación (`JettraConfirmDialog`), impresión (`/acuerdos/imprimir`) y exportación Excel (`/acuerdos/exportar-xls`).

---

## 24. RF-21: Menú Izquierdo Colapsable por Categorías

- En `SaseipLayoutView.buildSidebar()` se encapsularon las 5 categorías del menú lateral (`general`, `geografia`, `centro`, `reportes`, `backend`) mediante `collapsibleMenuCategory(...)` usando componentes JettraFlux puros (`Div`, `Span`).
- Todas las categorías inician **expandidas por defecto** (`aria-expanded="true"`), cuentan con indicador visual (`▾` con rotación suave al colapsar), soporte de teclado (`Enter`/`Space`) y persistencia opcional del estado colapsado en `localStorage` (`saseip_collapsed_menu_groups`).

### RF-22 — Login en Cascada (`Institution → Campus → Departament`), Secuencias por Departamento y Administración de Usuarios
- **Login en Cascada (`LoginFluxView`):** Reemplaza el selector estático de sucursal por tres `JettraFluxSelect` encadenados dinámicamente:
  1. `Institution` (`#login-institution`, ej. `UTP`)
  2. `Campus` (`#login-campus`, ej. `Azuero`, `Veraguas`)
  3. `Departament` (`#login-departament`, ej. `LSEMA`, `TALLER DE PRODUCCION`, `FATLAB`)
- **Contexto de Sesión (`UserSession` / `SessionManager`):** Al autenticarse en `POST /login`, se valida el acceso del usuario al departamento seleccionado y se persisten `institutionId/Name`, `campusId/Name` y `departamentId/Code/Name` en la sesión activa, mostrándose en la barra lateral (`SaseipLayoutView`) y en `/jwt-status`.
- **Operaciones Aisladas por Departamento:** Los formularios `/proyectos`, `/centro-ei/cotizaciones`, `/centro-ei/ordenes`, `/centro-ei/facturas`, `/produccion`, `/agrimensura` y `/centro-ei/reimprimir` envían y filtran automáticamente por `session.departamentId()` para gestionar secuencias numéricas independientes por cada departamento.
- **Vistas CRUD JettraFlux (`OrganizacionFluxView`):** Nueva categoría colapsable **🏛️ Estructura Institucional** en el menú izquierdo con acceso a:
  - `/institutions`: CRUD modal estricto de Instituciones.
  - `/campus`: CRUD modal estricto de Campus filtrables por Institución.
  - `/departaments`: CRUD modal estricto de Departamentos con cascada `Institution → Campus`.
  - `/usuarios`: CRUD modal estricto de `UserAccount` con asignación múltiple de **Roles**, **Campus** y **Departamentos** (un usuario puede pertenecer a varios Campus y Departamentos simultáneamente).

---

## 25. RF-25 / RF-26: Gestión de Permisos por Rol, Menú, Submenú y Operaciones CRUD (`/permisos`)

- **Vista `/permisos` (`PermisosFluxView` — 100% JettraFlux):**
  - Selector de rol (`#perm-role-select`: `ADMINISTRADOR`, `VISITANTE`, roles institucionales y personalizados), filtro por menú principal (`#perm-menu-filter`) y búsqueda de formularios/rutas (`#perm-form-search`).
  - Panel jerárquico de **Menús y Submenús** + matriz **Formularios y Acciones CRUD** (`Lectura`, `Crear`, `Editar`, `Eliminar`), con botones masivos (`Permitir todo`, `Denegar todo`, `Solo Lectura`) y acciones por fila.
  - **Protección contra pérdida silenciosa de datos (RF-25):** indicador `#perm-dirty-badge` (`● Cambios sin guardar`), botón `#perm-btn-discard` (`↩ Descartar cambios`) y diálogo modal estricto `JettraFluxModal` (`#perm-unsaved-modal`) al intentar cambiar de rol con modificaciones pendientes.
- **Integración en el Shell de `saseip`:**
  - `SaseipLayoutView` filtra dinámicamente categorías del menú lateral, submenús y pestañas rápidas según `EffectivePermissions` del rol activo.
  - `App.withSession` bloquea acceso directo a rutas no autorizadas (`403 Acceso Denegado`) y mutaciones `CREATE/UPDATE/DELETE` sin permiso.
  - `/usuarios` (`OrganizacionFluxView`) incluye el rol `VISITANTE` junto a los roles institucionales para asignarlos a usuarios en múltiples Campus (`Azuero`, `Veraguas`) y Departamentos (`LSEMA`, `TALLER DE PRODUCCION`, `FATLAB`).
  - Endpoints proxy en `saseip`: `/api/permisos/catalogo`, `/api/permisos/roles`, `/api/permisos/roles/{roleId}`, `/api/permisos/rol/{rolId}`, `POST /api/permisos`, `DELETE /api/permisos/rol/{rolId}` y `/api/permisos/efectivos`.

---

## 26. RF-27: Backup/Restore de Base de Datos (`/backup`) y Login Simplificado en Dos Pasos (Multi-Rol)

- **Acción-0 — Backup y Restore de Base de Datos (`BackupRestoreFluxView`, 100% JettraFlux, `@JettraPageSincronized(SyncType.ALL)`):**
  - Nueva opción **💾 Backup y Restore** en el menú lateral (`SUBMENU_BACKUP` bajo **🏛️ Estructura Institucional**, restringida a roles con permiso sobre `backup`).
  - **Exportación (`GET /backup` y `GET /backup/descargar`):** muestra KPIs de la base de datos (`saseip_lsema_db`, total de buckets y registros), tabla paginada de registros por bucket (`#backup-buckets-table`) y botón `#btn-download-backup` para descargar el respaldo completo `saseip_backup_YYYYMMDD_HHMMSS.json`.
  - **Restauración (`POST /backup/restaurar`):** permite cargar un archivo `.json` local (`#restore-file-input`) o pegar el JSON (`#restore-json-payload`), seleccionar modo `MERGE` o `REPLACE` (`#restore-mode`) y confirmar mediante un diálogo estrictamente modal `JettraFluxModal` (`#confirm-restore-modal`, `.closeOnClickOutside(false).closeOnEsc(false)`).
- **Acción-1 — Login Simplificado en Dos Pasos (`LoginFluxView`, `SessionManager`, `App`):**
  - **Paso 1 (`GET /login` → `POST /login`):** El formulario inicial (`#saseip-login-step1-form`) muestra únicamente **Identificador (login)** y **Contraseña** (sin mostrar Institución, Campus ni Departamento Operativo) manteniendo el diseño centrado y tema oscuro.
  - Al pulsar **🔒 Entrar al Sistema**:
    - Si el usuario tiene **1 solo rol de negocio definido** (filtrando roles técnicos base mediante `SessionManager.resolveSelectableRoles`), resuelve automáticamente su Institución/Campus/Departamento asignado, crea la sesión y redirige directamente a `/dashboard`.
    - Si el usuario tiene **múltiples roles definidos**, crea un contexto temporal `SessionManager.PendingLogin` (TTL 10 min, sin emitir cookie aún) y redirige a **Paso 2** (`GET /login/context?token=...`).
  - **Paso 2 (`GET /login/context` → `POST /login/context`):** Muestra el formulario `#saseip-login-step2-form` con cuatro `JettraFluxSelect` filtrados exclusivamente a las entidades a las que pertenece el usuario:
    1. **Institución** (`#login-institution`)
    2. **Campus / Sede Regional** (`#login-campus`, en cascada desde Institución)
    3. **Departamento Operativo** (`#login-departament`, en cascada desde Campus)
    4. **Rol de Acceso** (`#login-role`, listando los roles configurados del usuario)
  - Al confirmar el Paso 2, la sesión almacena el contexto institucional y el rol seleccionado, y `App.withSession` consulta `GET /api/v1/permisos/efectivos?activeRole=<rolSeleccionado>` para aplicar dinámicamente el menú y permisos correspondientes a ese rol.
- **Verificación (`JettraTest`):** `SaseipWebTest.testLoginScreenAndAuthRedirect()` y `SaseipWebTest.testBackupRestoreAndTwoStepMultiRoleLoginRf27()` validan el Paso 1 simplificado, el redireccionamiento directo para 1 rol, el Paso 2 filtrado para usuarios multi-rol, la aplicación de permisos por rol seleccionado y el flujo completo de `/backup`, `/backup/descargar` y `/backup/restaurar`.

---

## 27. RF-29: Administración de Roles por Departamento (`/usuarios`) y Login por Lista `Institución + Sede + Departamento + Rol`

- **Acción-0 y Acción-1 — Formulario `/usuarios` (`OrganizacionFluxView.buildUsuarios` + `App.java`, 100% JettraFlux):**
  - Dentro del diálogo modal estricto `#usuario-form-modal`, el usuario se configura mediante un constructor interactivo de asignaciones con la estructura **`Institución + Sede + Departamento + Rol`**:
    - Cuatro `JettraFluxSelect` en cascada: `#usr-assign-inst` → `#usr-assign-campus` → `#usr-assign-dept` + `#usr-assign-role` (incluye roles institucionales, `VISITANTE` y roles personalizados de `/permisos`).
    - Botón **➕ Agregar Rol por Departamento** (`#btn-add-role-assignment`): añade la tupla a `#usr-assignments-list` validando en cliente y servidor que **solo exista un rol por departamento** (rechaza duplicar el mismo departamento y permite quitar/reemplazar asignaciones antes de guardar).
  - La tabla paginada de `/usuarios` muestra todas las combinaciones `Institución • Sede • Departamento — Rol` asignadas a cada usuario y las precarga al pulsar **✏️ Editar**.
- **Acción-2 — Validación de Login por Lista `Institución + Sede + Departamento + Rol` (`LoginFluxView`, `SessionManager`, `App.java`):**
  - Al pulsar **[🔒 Entrar al Sistema]** en `/login` con credenciales válidas:
    - Si el usuario tiene **una sola asignación/rol**, entra **directamente al Dashboard** (`/dashboard`) con esa Institución, Sede, Departamento y Rol activos.
    - Si el usuario tiene **varios roles/asignaciones**, redirige al Paso 2 (`/login/context`) mostrando el `JettraFluxSelect` `#login-role-assignment` (`name="selectedAssignment"`) con la lista de sus combinaciones **`Institución — Sede — Departamento — Rol`** (ej. `UTP — Azuero — LSEMA — ADMINISTRADOR`, `UTP — Veraguas — FATLAB — VISITANTE`) para que seleccione con cuál ingresar y se apliquen de inmediato el contexto departamental y los permisos efectivos de ese rol.
- **Verificación (`JettraTest`):** `SaseipWebTest` valida el constructor de asignaciones en `/usuarios`, el rechazo de departamentos duplicados, el acceso directo para 1 rol y la selección de la lista `Institución — Sede — Departamento — Rol` en `/login/context`.

---

## 28. RF-30: Consulta y Selección Inline de Roles en el Formulario de Login (`/login`)

- **Flujo Integrado en `/login` (`LoginFluxView` + `App.java`, 100% JettraFlux):**
  1. El usuario ingresa su `username` (`#login-username`) y `password` (`#login-password`) y pulsa **🔍 Consultar Roles y Continuar** (`#login-btn-consultar`).
  2. El formulario invoca `POST /login/consultar-roles` en `saseip`, el cual autentica contra `saseipback` (`POST /api/auth/login` + `GET /api/v1/usuario/actual`) y recibe la lista enriquecida de `roleAssignments` (`Institución — Sede — Departamento — Rol`) junto con un `pendingLoginId` temporal.
  3. Sin salir del formulario de `/login`, se muestra el panel `#login-roles-panel` con las tarjetas seleccionables (`#login-roles-radio-list`) sincronizadas con el selector `#login-role-assignment` (`name="selectedAssignment"`) listando todos los roles del usuario (`Institución — Sede — Departamento — Rol`).
  4. El usuario selecciona el rol con el que desea iniciar sesión y pulsa **🔒 Iniciar Sesión con Rol Seleccionado** (`POST /login/context`), ingresando al `/dashboard` con esa Institución, Sede, Departamento y Rol activos y sus permisos efectivos correspondientes.
  5. Si el cliente no ejecuta JavaScript, `POST /login` ofrece el respaldo completo redirigiendo a `/login/context?token=...` con la misma lista seleccionable.
- **Verificación (`JettraTest`):** `SaseipWebTest` verifica el renderizado del panel inline en `/login`, el rechazo `401` ante credenciales inválidas en `POST /login/consultar-roles`, el listado de roles para usuarios de 1 o múltiples roles y el inicio de sesión efectivo en `/login/context`.

---

## 29. RF-32: Opciones de Menú Backup/Restore y Activación Estricta por Perfil del Rol Seleccionado

- **Acción-0 — Opciones de Menú para Backup y Restore (`SaseipLayoutView`, `BackupRestoreFluxView`, `App`):**
  - En el menú izquierdo se expone la sección colapsable dedicada **💾 Backup y Restore** (`#nav-section-backup`) y las pestañas rápidas superiores **💾 Backup** y **♻️ Restore** con las dos opciones diferenciadas:
    - **💾 Backup de BD** (`/backup`, `SUBMENU_BACKUP`): creación de backup en directorio (`<base-de-dato><fecha-hora-minutos-segundos>.json`) y descarga `.json`.
    - **♻️ Restore / Migrar BD** (`/restore`, `SUBMENU_RESTORE`): carga de respaldo desde disco y ejecución con botón **`🚀 MIGRAR`** (`POST /restore/migrar`) con diálogo estrictamente modal.
  - Bajo **🔐 Backend JWT** (`MENU_BACKEND`) se añade el acceso **🗄️ Backup & Migrar (Backend)** apuntando al formulario de `saseipback` (`/backup`), visible solo si el rol tiene permiso sobre `backup` o `restore`.
- **Acción-1 — Activación Estricta por Perfil del Rol Seleccionado (`SaseipLayoutView`, `DashboardFluxView`, `EffectivePermissions`, `App`):**
  - `SaseipLayoutView.permittedLink(...)` valida conjuntamente `hasSubmenuAccess(submenuCode)` y `canRead(formCode)` para el rol seleccionado en sesión (`session.primaryRole()`).
  - Los enlaces de la barra superior (`/jwt-status`) y las tarjetas del Dashboard (`/backup`, `/restore`, `/jwt-status`, etc.) se activan **únicamente** si el rol seleccionado posee ese permiso; `EffectivePermissions.fromMap` aplica comportamiento **fail-closed** (`denyAll()`) ante errores de autorización y `App.withSession` responde `403 Acceso Denegado` ante cualquier acceso directo a rutas no autorizadas (`/backup`, `/restore`, `/jwt-status`, `/permisos`, etc.).
- **Verificación (`JettraTest`):** `SaseipWebTest` valida que un usuario multi-rol al elegir `VISITANTE` no visualiza `/backup`, `/restore` ni `/jwt-status` y recibe `403` en acceso directo, mientras que al elegir `ADMINISTRADOR` activa ambos menús y opera `/backup`, `/backup/guardar-directorio`, `/restore` y `/restore/migrar`.

---

## 30. Barras de Progreso y Formato Compacto `.jettraback` en Backup y Restore (`/backup`, `/restore`)

- **Formato `.jettraback` en Frontend (`SaseipApiClient`, `BackupRestoreFluxView`, `App`, `message.properties`):**
  - **Backup (`/backup`):**
    - Crea respaldos compactos `<base-de-dato><yyyyMMddHHmmss>.jettraback` en el directorio configurado (`POST /api/backup/guardar-directorio` y fallback `POST /backup/guardar-directorio`) mostrando tamaño final, tamaño JSON original y porcentaje de ahorro.
    - Descarga directa del archivo binario `.jettraback` (`GET /backup/descargar` → `application/x-jettraback` consumiendo `GET /api/v1/system/backup/download` en `saseipback`).
    - Lista exclusivamente respaldos `.jettraback` existentes en el directorio seleccionado.
  - **Restore (`/restore`):**
    - El selector de archivo limita la selección a `accept=".jettraback"`, valida en cliente la extensión `.jettraback` y la firma binaria `JTBK0001`, codifica el archivo en Base64 y ejecuta la migración vía `POST /api/restore/migrar` (y fallback `POST /restore/migrar`) hacia `POST /api/v1/system/backup/migrate`.
    - Rechaza con `400 Bad Request` cualquier archivo que no tenga extensión `.jettraback`.
- **Barras de Progreso JettraFlux (`BackupRestoreFluxView`):**
  - En `/backup`: barra de progreso `#backup-progress-box` / `#backup-progress-bar` (`role="progressbar"`) con etiqueta de etapa (`#backup-progress-label`), porcentaje (`#backup-progress-pct`) y estado final en vivo tanto al guardar en directorio como al descargar `.jettraback`.
  - En `/restore`: barra de progreso `#restore-progress-box` / `#restore-progress-bar` (`role="progressbar"`) con seguimiento desde la lectura y validación `JTBK0001` del archivo `.jettraback` hasta la confirmación de la migración en `saseipback`.
- **Verificación (`JettraTest`):** `SaseipWebTest` valida las barras de progreso y `accept=".jettraback"` en `/backup` y `/restore`, la descarga binaria `.jettraback` (`GET /backup/descargar`), la creación en directorio vía `POST /api/backup/guardar-directorio`, el rechazo `400` de archivos `.json` y la migración exitosa con archivos `.jettraback` en `POST /api/restore/migrar` y `POST /restore/migrar`.
