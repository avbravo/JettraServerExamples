# SASEIPBACK — Manual Técnico y Guía Completa del Backend SASEIP / LSEMA

**Sistema Automatizado de los Servicios Especializados de Ingeniería y Producción (SASEIP)**  
**Laboratorio de Suelos y Ensayo de Materiales (LSEMA) — Centro Regional de Azuero, Universidad Tecnológica de Panamá (UTP)**

---

## Índice de Contenidos

1. [Visión General y Arquitectura](#1-visión-general-y-arquitectura)
2. [Requisitos y Estructura del Proyecto](#2-requisitos-y-estructura-del-proyecto)
3. [Configuración Maven, Clúster JettraStore y MicroProfile](#3-configuración-maven-clúster-jettrastore-y-microprofile)
4. [Modelo de Dominio en Java 25 (Records y Enumeraciones)](#4-modelo-de-dominio-en-java-25-records-y-enumeraciones)
5. [Persistencia en JettraStore y Generación `@RestRepository`](#5-persistencia-en-jettrastore-y-generación-restrepository)
6. [Reglas de Negocio y Flujos LSEMA](#6-reglas-de-negocio-y-flujos-lsema)
7. [Seguridad JWT, Concurrencia de Operadores y Roles (`JettraSecurityDB`)](#7-seguridad-jwt-concurrencia-de-operadores-y-roles-jettrasecuritydb)
8. [Catálogo Completo de Endpoints REST y Swagger-UI](#8-catálogo-completo-de-endpoints-rest-y-swagger-ui)
9. [Informes RA-LSEMA-0002 y Exportación Excel (`.xlsx`)](#9-informes-ra-lsema-0002-y-exportación-excel-xlsx)
10. [Pruebas con `JettraTest`, Compilación y Despliegue en Docker](#10-pruebas-con-jettratest-compilación-y-despliegue-en-docker)

---

## 1. Visión General y Arquitectura

`SASEIPBACK` es el servidor de microservicios del sistema **SASEIP / LSEMA** construido sobre el ecosistema **`io.jettra`** en **Java 25+**:

- **Servidor Reactivo:** `JettraServer` (NIO + *Virtual Threads* / Project Loom), puerto por defecto **`8084`**.
- **Persistencia Distribuida:** `JettraStoreDriver` (`JettraClient`) conectado a un clúster **JettraStore** (consenso RAFT) en la base de datos **`saseip_lsema_db`**.
- **Generación en Compilación:** `JettraRest` (`@RestRepository` + `RestRepositoryProcessor`) genera `TecnicoRestRepository` automáticamente al compilar.
- **Seguridad y Auditoría Dinámica:** `JettraSecurityDB` + `JettraJWT`. Toda cotización, orden de trabajo, ajuste, anulación, factura y reporte estampa estrictamente el identificador del operador autenticado (cero firmas en código duro).
- **Alcance Depurado LSEMA:** Los módulos heredados **Acuerdo** y **Caja / Estado de Cuentas** se mantienen excluidos del núcleo operacional por delegación total de cobros, ACH y depósitos al sistema centralizado **SIPAF**.

```mermaid
flowchart LR
    Frontend["SASEIP Frontend (JettraFlux :8085)"] -->|HTTP/JSON + Bearer JWT| Server["SASEIPBACK (JettraServer :8084)"]
    Server --> Sec["JettraSecurityDB + JettraJWT"]
    Server --> TecRest["TecnicoRestRepository (@RestRepository)"]
    Server --> CatRest["SaseipCatalogResource (/clientes, /proyectos, /normas, /clausulas)"]
    Server --> OpsRest["SaseipOperacionesResource (/cotizaciones, /ordenes, /facturas, /informes)"]
    TecRest --> Repo["SaseipJettraRepository"]
    CatRest --> Svc["SaseipService (Virtual Threads)"] --> Repo
    OpsRest --> Svc
    OpsRest --> Inf["InformeExcelService (RA-0002 + .xlsx)"] --> Repo
    Repo --> Driver["JettraClient (JettraStoreDriver)"]
    Driver --> Store["Clúster JettraStore (saseip_lsema_db)"]
```

---

## 2. Requisitos y Estructura del Proyecto

- **JDK 25+** (`--enable-preview`, `--enable-native-access=ALL-UNNAMED`)
- **Apache Maven 3.9+**

```text
SASEIPBACK/
├── pom.xml
├── Dockerfile
├── guide/book.md
└── src/
    ├── main/
    │   ├── java/io/jettra/saseip/
    │   │   ├── domain/                  # 8 Enums + 16 Records inmutables Java 25
    │   │   └── back/
    │   │       ├── App.java
    │   │       ├── config/ClusterConfigLoader.java
    │   │       ├── repository/
    │   │       │   ├── TecnicoRepository.java       (@Repository + @RestRepository)
    │   │       │   └── SaseipJettraRepository.java  (Persistencia JettraStore)
    │   │       ├── service/
    │   │       │   ├── DataInitializer.java         (Bootstrap UTP Azuero)
    │   │       │   ├── SaseipService.java           (Reglas de negocio LSEMA)
    │   │       │   └── InformeExcelService.java     (Matriz RA-0002 + OOXML .xlsx)
    │   │       ├── rest/
    │   │       │   ├── SaseipCatalogResource.java
    │   │       │   └── SaseipOperacionesResource.java
    │   │       └── util/DomainMapper.java
    │   └── resources/
    │       ├── cluster.config
    │       └── META-INF/microprofile-config.properties
    └── test/java/io/jettra/saseip/back/SaseipBackTest.java
```

---

## 3. Configuración Maven, Clúster JettraStore y MicroProfile

### 3.1 `src/main/resources/cluster.config`
```properties
cluster.name=saseip-lsema-cluster
cluster.multinode.active=on
cluster.consensus.protocol=RAFT
jettra.database=saseip_lsema_db
jettra.user=admin
jettra.password=admin-jettra
jettra.role=admin

cluster.node.1.id=node-01
cluster.node.1.role=PRIMARY
cluster.node.1.ip=127.0.0.1
cluster.node.1.grpc.port=50001
cluster.node.1.rest.port=60001
```

### 3.2 `src/main/resources/META-INF/microprofile-config.properties`
```properties
server.host=0.0.0.0
server.port=8084
server.virtual-threads=true
storage.mode=JVM_RAM
data.dir=./data/saseip-back
security.db.path=./data/saseip-back/securitydb
jettra.database=saseip_lsema_db
server.jwt.secret=saseip_utp_azuero_lsema_super_secret_jwt_key_2026
server.jwt.expiration=86400000
```

### 3.3 Compilación con `RestRepositoryProcessor`
En `pom.xml`, `maven-compiler-plugin` habilita `<release>25</release>`, `<parameters>true</parameters>`, `--enable-preview` y el procesador `io.jettra.rest.processor.RestRepositoryProcessor`, generando `TecnicoRestRepository` en `target/generated-sources/annotations/`.

---

## 4. Modelo de Dominio en Java 25 (Records y Enumeraciones)

Paquete `io.jettra.saseip.domain`:

- **Enumeraciones:**
  - `TipoCliente`: `NATURAL`, `JURIDICO`
  - `Departamento`: `PRODUCCION`, `CENTRO_EXPERIMENTAL`, `AGRIMENSURA`
  - `CategoriaEnsayo`: las 8 categorías normadas (`CAPACIDAD_SOPORTE_SUELO`, `COMPRESION_BLOQUES_CILINDROS_VIGUETAS`, `SUELO_SUBRASANTES_SUB_BASE_BASE`, `OTROS`, `PERCOLACION`, `CONCRETO`, `MATERIALES`, `AGRIMENSURA`)
  - `TipoServicioOrden`: `INTERNA`, `EXTERNA`, `APOYO`, `CONVENIO_ACUERDO`
  - `ModalidadPago`: `CONTADO`, `CREDITO`, `ACUERDO_CONVENIO`, `APOYO_EXONERACION`
  - `TipoMuestra`: `CONCRETO`, `SUELO`, `MATERIALES`, `ESTRUCTURA`, `TOPOGRAFIA`, `ALCANTARILLAS_SISTEMAS_ALTERNATIVOS`
  - `EstadoDocumento`: `BORRADOR`, `EMITIDO`, `APROBADO`, `EN_PROCESO`, `FINALIZADO`, `AJUSTADO`, `ANULADO`
  - `RolUsuario`: `ADMINISTRADOR`, `JEFE_LABORATORIO`, `SECRETARIA_RECEPCION`, `TECNICO_ANALISTA`
- **Records Inmutables:**
  - Organización y seguridad: `EmpresaInstitucion`, `Sucursal`, `UsuarioSistema`
  - Catálogos: `Tecnico` (sin campos legados `salario`, `rataHora`, `supervisar`, `resumen`), `NormaEnsayo`, `ClausulaCotizacion`
  - Clientes y Proyectos: `Cliente` (DG-LSEMA-013 con `digitoVerificador` predeterminado `"0"` y `correoElectronico` obligatorio), `RepresentanteProyecto`, `Proyecto`
  - Operaciones: `DetalleItemServicio` (con fábrica `calcular(...)`), `Cotizacion`, `AjusteOrden`, `OrdenTrabajo`, `Factura`
  - Informes: `FilaInformeMensualMatriz`, `FilaReporteCotizacionOrdenExcel`

---

## 5. Persistencia en JettraStore y Generación `@RestRepository`

`SaseipJettraRepository` administra los buckets en `saseip_lsema_db`:
`Empresas`, `Sucursales`, `Tecnicos`, `NormasEnsayo`, `Clausulas`, `Clientes`, `Proyectos`, `Cotizaciones`, `OrdenesTrabajo` y `Facturas`, junto con índices `BTREE` (`idx_clientes_identificacion`, `idx_proyectos_cliente`, `idx_normas_codigo`, `idx_cotizaciones_numero`, `idx_ordenes_numero`, `idx_facturas_numero`) y secuencias atómicas sincronizadas al arranque (`seqProyecto`, `seqCotizacion`, `seqOrden`, `seqFactura`, `seqInformeCei`).

`TecnicoRepository` está anotado con `@RestRepository(path = "/api/v1/tecnicos", resourceName = "TecnicoRestRepository", ...)`, y se registra en `App.java` con `server.registerRestResource(tecnicoRestRepository)`, exponiendo `GET /api/v1/tecnicos` (`@PermitAll`) y operaciones de escritura protegidas por rol.

---

## 6. Reglas de Negocio y Flujos LSEMA

1. **Clientes (DG-LSEMA-013):**
   - Formateo automático de cédula `#-#-####` (`DomainMapper.formatearIdentificacion`), DV por defecto `"0"` y correo electrónico obligatorio.
   - Endpoint `PUT /api/v1/clientes/{id}/corregir-identificacion` para corregir Cédulas/RUC históricos sin romper proyectos ni órdenes.
2. **Proyectos:**
   - Exige existencia previa del cliente, asigna número secuencial automático (`PRY-0001`, ...) y registra al Ingeniero/Arquitecto residente.
3. **Cotizaciones Dinámicas (RC-LSEMA-001 / DG-LSEMA-003):**
   - Elimina el límite legado de 10 renglones; soporta **N renglones ilimitados** recalculados mediante *Virtual Threads*.
   - Entrega predeterminada en 15 días hábiles.
   - Anexa automáticamente cláusulas obligatorias (`1–6`, `9–10`) más cláusulas específicas (`7` para Percolación y `8` para SPT ASTM D1586).
4. **Órdenes de Trabajo (RC-LSEMA-002 / RA-LSEMA-018):**
   - Conversión atómica desde Cotización aprobada (marca la cotización como `APROBADO`) o alta manual.
   - Calcula abono sugerido del 50%, saldo pendiente y código técnico `LSEMA-00X-AÑO`.
   - `APOYO` / `APOYO_EXONERACION` fija costo `B/. 0.00` y bloquea emisión de factura fiscal.
   - Custodia de muestras por defecto de **60 días** (`0 días` / retiro inmediato para `ALCANTARILLAS_SISTEMAS_ALTERNATIVOS`).
   - **Ajustes y Anulaciones:** exclusivos para `ADMINISTRADOR` o `JEFE_LABORATORIO`, registrando `AjusteOrden` inmutable sin borrado destructivo.
5. **Facturación Externa:**
   - Desglosa `subtotalServicios + cargoTransporte + cargoHonorariosTecnicos - descuento = totalAPagar`.

---

## 7. Seguridad JWT, Concurrencia de Operadores y Roles (`JettraSecurityDB`)

Al arrancar, `DataInitializer` siembra los operadores oficiales de UTP Azuero en `JettraSecurityDB`:

| Usuario | Contraseña | Roles | Uso |
| :--- | :--- | :--- | :--- |
| `saseip.admin` | `pass123` | `ADMIN`, `ADMINISTRADOR` | Auditoría, normas, ajustes y anulaciones |
| `ing.lab` | `lab2025` | `MANAGER`, `JEFE_LABORATORIO` | Jefe de laboratorio (normas, ajustes, anulaciones) |
| `lsema.recepcion` | `lsema2025` | `USER`, `SECRETARIA_RECEPCION` | Operador de recepción, cotizaciones y órdenes |
| `operador2` | `op2025` | `USER`, `SECRETARIA_RECEPCION`, `TECNICO_ANALISTA` | Segundo operador concurrente simultáneo |
| `admin` | `admin` | `ADMIN`, `ADMINISTRADOR`, `JEFE_LABORATORIO` | Cuenta maestra por defecto de JettraServer |

---

## 8. Catálogo Completo de Endpoints REST y Swagger-UI

- **Swagger-UI:** `http://localhost:8084/swagger-ui`
- **OpenAPI 3.0.0:** `http://localhost:8084/openapi.json`
- **Autenticación:** `POST /api/auth/login`, `GET /api/auth/me`
- **Sistema (público):** `GET /api/v1/system/ping`, `GET /api/v1/system/info`
- **Técnicos (`@RestRepository`):** `GET` (público), `GET /{id}`, `GET /count`, `GET /find-by-cargo`, `POST`, `PUT /{id}`, `DELETE /{id}` en `/api/v1/tecnicos`
- **Clientes:** `GET/POST /api/v1/clientes`, `GET/PUT/DELETE /api/v1/clientes/{id}`, `PUT /api/v1/clientes/{id}/corregir-identificacion` (todas las respuestas incluyen `_version` sincronizado con `JettraStore`)
- **Proyectos:** `GET/POST /api/v1/proyectos`, `GET /api/v1/proyectos/siguiente-numero`, `PUT /api/v1/proyectos/{id}`
- **Normas y Cláusulas:** `GET /api/v1/normas` (público), `POST/PUT/DELETE /api/v1/normas` (Admin/Jefe Lab), `GET /api/v1/clausulas` (público)
- **Cotizaciones:** `GET/POST /api/v1/cotizaciones`, `GET /api/v1/cotizaciones/{id}`
- **Órdenes de Trabajo:** `GET/POST /api/v1/ordenes`, `GET /api/v1/ordenes/{id}`, `POST /api/v1/ordenes/{id}/ajuste` (Admin/Jefe Lab), `POST /api/v1/ordenes/{id}/anular` (Admin/Jefe Lab)
- **Facturas y Reimpresión:** `GET/POST /api/v1/facturas`, `GET /api/v1/facturas/{id}`, `GET /api/v1/reimprimir/{tipo}/{numero}`
- **Informes:** `GET /api/v1/informes/matriz-anual`, `GET /api/v1/informes/mensual`, `GET /api/v1/informes/exportar-xlsx`

---

## 9. Informes RA-LSEMA-0002 y Exportación Excel (`.xlsx`)

- **`GET /api/v1/informes/matriz-anual?anio=2026&departamento=CENTRO_EXPERIMENTAL&metrica=INGRESOS&segmentacion=GLOBAL`**: devuelve las 12 filas cronológicas (Enero–Diciembre) cruzadas contra las 8 categorías normadas, total por mes, total anual y el campo `emitidoPor` extraído del token JWT activo.
- **`GET /api/v1/informes/exportar-xlsx?anio=2026&mes=0&tipo=ORDEN`**: genera un archivo binario **Microsoft Excel `.xlsx`** (OOXML SpreadsheetML puro sin dependencias pesadas) listo para descarga inmediata.

---

## 10. Pruebas con `JettraTest`, Compilación y Despliegue en Docker

```bash
# Compilar y ejecutar toda la suite JettraTest (0% JUnit)
mvn -f SASEIPBACK/pom.xml clean install

# Ejecutar localmente
java --enable-preview --enable-native-access=ALL-UNNAMED \
     -jar SASEIPBACK/target/SASEIPBACK-1.0.0-SNAPSHOT-uber.jar

# Construir imagen Docker (BellSoft Liberica JRE 25 Musl + ZGC + CompactObjectHeaders)
docker build -t utp-lsema/saseip-back:1.0.0 SASEIPBACK/
docker run -d -p 8084:8084 --name saseip-back utp-lsema/saseip-back:1.0.0
```

---

## 11. División Territorial: País, Provincia, Distrito y Corregimiento

Se añadieron los catálogos jerárquicos de división territorial respaldados por buckets DOCUMENT en JettraStore (`Paises`, `Provincias`, `Distritos`, `Corregimientos`) e índices B-Tree (`idx_provincias_pais`, `idx_distritos_provincia`, `idx_corregimientos_distrito`):

- **Records de dominio (`io.jettra.saseip.domain`):** `Pais`, `Provincia`, `Distrito`, `Corregimiento`.
- **Repositorios (`io.jettra.saseip.back.repository`):** `PaisRepository`, `ProvinciaRepository`, `DistritoRepository`, `CorregimientoRepository` implementados por `SaseipJettraRepository`.
- **Recursos REST (`io.jettra.saseip.back.rest`, expuestos en `/swagger-ui` y protegidos con JWT):**
  - `PaisResource`: `GET/POST /api/v1/paises`, `GET/PUT/DELETE /api/v1/paises/{id}`
  - `ProvinciaResource`: `GET/POST /api/v1/provincias` (`?paisId=&q=`), `GET/PUT/DELETE /api/v1/provincias/{id}`
  - `DistritoResource`: `GET/POST /api/v1/distritos` (`?provinciaId=&q=`), `GET/PUT/DELETE /api/v1/distritos/{id}`
  - `CorregimientoResource`: `GET/POST /api/v1/corregimientos` (`?distritoId=&q=`), `GET/PUT/DELETE /api/v1/corregimientos/{id}`
- **Integridad referencial (`SaseipService`):** Valida la existencia de la entidad padre antes de guardar y bloquea la eliminación de un País, Provincia o Distrito mientras posea registros hijos asociados.
- **Datos semilla (`DataInitializer.seedGeografia`):** Precarga Panamá, provincias (Los Santos, Herrera, Panamá), distritos (Las Tablas, Los Santos, Chitré, Panamá) y corregimientos base.

---

## 12. RF-10: Asociación de Empresa y Sucursal en `Cliente`

- **`Cliente` (`io.jettra.saseip.domain.Cliente`):** Se incorporó el campo `empresaId` junto con `sucursalId` para vincular clientes de tipo `JURIDICO` con su empresa e institución y sucursal operativa.
- **`DomainMapper`, `SaseipJettraRepository` y `SaseipService`:** Serializan, persisten y validan `empresaId` y `sucursalId` contra `BUCKET_EMPRESAS` y `BUCKET_SUCURSALES` cuando el cliente es `JURIDICO`, limpiando `empresaId` si el cliente es `NATURAL`.
- **Depuración RF-11:** Se eliminaron los campos obsoletos `sedeInstitucional` y `fax` del record `Cliente`, de `DomainMapper` y de los datos semilla.

---

## 13. RF-15: Repositorios y Endpoints CRUD de `CategoriaEnsayo` y `NormaEnsayo`

- **Entidad persistente `CategoriaEnsayo` (`io.jettra.saseip.domain.CategoriaEnsayo`):** Convertida a `record(id, codigo, descripcion, activo)` almacenado en el bucket `CategoriasEnsayo` (índice `idx_categorias_ensayo_codigo`), conservando las 8 constantes base LSEMA y precargándolas automáticamente en `DataInitializer.seedCategoriasEnsayo()`.
- **Repositorios dedicados (`io.jettra.saseip.back.repository`):**
  - `CategoriaEnsayoRepository` y `NormaEnsayoRepository`, implementados por `SaseipJettraRepository` con resolución por `_id` / `id` lógico.
- **Recursos REST dedicados (`io.jettra.saseip.back.rest`, expuestos en Swagger-UI):**
  - `CategoriaEnsayoResource`: `GET/POST /api/v1/categorias-ensayo` (`?q=`), `GET/PUT/DELETE /api/v1/categorias-ensayo/{id}`. Valida códigos únicos e integridad referencial (impide eliminar categorías en uso por normas).
  - `NormaEnsayoResource`: `GET/POST /api/v1/normas` (`?categoria=`), `GET/PUT/DELETE /api/v1/normas/{id}`. Enriquece `categoriaDescripcion` dinámicamente desde el catálogo persistido `CategoriasEnsayo`.
  - Seguridad JWT: lectura (`GET`) habilitada para consultas de catálogo; escritura (`POST`, `PUT`, `DELETE`) restringida a `ADMIN`, `ADMINISTRADOR` y `JEFE_LABORATORIO`.

---

## 14. RF-16: Reemplazo de `fax` por `email` en `Proyecto`

- **`Proyecto` (`io.jettra.saseip.domain.Proyecto`):** Se reemplazó el atributo `String fax` por `String email` y se actualizó su mapeo y persistencia en `DomainMapper`, `SaseipJettraRepository` y los datos semilla en `DataInitializer`.

---

## 15. RF-19: Perfil de Usuario Autenticado y Nombre Completo en Informes

- **Bucket `Usuarios` (`SaseipJettraRepository.BUCKET_USUARIOS`):** Persiste los perfiles `UsuarioSistema` (`nombreCompleto`, `login`, `correoElectronico`, `rol`) precargados por `DataInitializer.seedSecurityUsers()`.
- **Endpoint `GET /api/v1/usuario/actual` (`SaseipCatalogResource.currentUserProfile`):** Devuelve el `username`, `nombreCompleto`, `email` y `roles` del usuario autenticado por JWT, resolviendo primero `JUser.firstName()/lastName()` y luego el perfil persistido en `Usuarios`.
- **Informes (`SaseipOperacionesResource`):** Incluye `emitidoPorNombre` en `/api/v1/informes/matriz-anual` y `/api/v1/informes/mensual`, y firma la planilla `.xlsx` en `/api/v1/informes/exportar-xlsx` con el nombre completo del operador autenticado.

---

## 16. RF-14: Validación de Unicidad de Claves e Identificadores

- **`SaseipService` y `SaseipJettraRepository`:** Se agregaron validaciones estrictas de no duplicación (retornando HTTP 400 con mensaje descriptivo) al crear y editar:
  - **Sucursal:** `codigoCentro` único.
  - **Cliente:** `identificacion` (Cédula/RUC normalizada sin guiones/espacios) única en alta, edición y corrección histórica.
  - **Empresa:** `ruc` normalizado único.
  - **Técnico:** `cedula` normalizada única en `SaseipJettraRepository.save` y `update`.
  - **País, Provincia, Distrito y Corregimiento:** validación de unicidad de `id` en creación y de `codigoIso`/`codigo` dentro de su jerarquía.

---

## 17. RF-20: Módulo de Acuerdos (`Acuerdo`)

- **Record de dominio (`io.jettra.saseip.domain.Acuerdo`):** Modela `id`, `acuerdo`, `Cliente cliente`, `descripcion`, `monto` (`BigDecimal`), `fechainicio` (`LocalDate`) y `fechafin` (`LocalDate`).
- **Repositorio (`AcuerdoRepository` / `SaseipJettraRepository`):** Persistido en el bucket `Acuerdos` con índices `idx_acuerdos_codigo` y `idx_acuerdos_cliente`.
- **Lógica y REST (`SaseipService` / `AcuerdoResource`):** Endpoints `GET/POST /api/v1/acuerdos` (`?clienteId=&q=`) y `GET/PUT/DELETE /api/v1/acuerdos/{id}` expuestos en Swagger-UI, validando unicidad del código `acuerdo`, existencia del `Cliente`, monto no negativo y `fechafin >= fechainicio`.

### RF-22 — Estructura Institucional (`Institution`, `Campus`, `Departament`), Usuarios Multi-Departamento y Secuencias por Departamento
- **Nuevos Records del Dominio:**
  - `Institution` (`id, code, name, ruc, dv, address, active`)
  - `Campus` (`id, institutionId, code, name, province, address, phone, active`)
  - `Departament` (`id, institutionId, campusId, code, name, description, active`)
  - `UserAccount` (`id, username, fullName, email, phone, List<String> roles, List<String> institutionIds, List<String> campusIds, List<String> departamentIds, boolean active`) — soporta asignación multi-campus y multi-departamento.
- **Actualización de Documentos Operativos:** Los records `Proyecto`, `Cotizacion`, `OrdenTrabajo` y `Factura` reemplazan `String sucursalId` por `Departament departament`.
- **Secuencias Numéricas Independientes por Departamento (`SaseipJettraRepository`):** Los contadores atómicos (`seqProyectoByDept`, `seqCotizacionByDept`, `seqOrdenByDept`, `seqFacturaByDept`, `seqInformeCeiByDept`) operan de forma aislada por `departamentId`, permitiendo que cada departamento (ej. `UTP / Azuero / LSEMA`, `UTP / Azuero / TALLER DE PRODUCCION`, `UTP / Azuero / FATLAB`, `UTP / Veraguas / FATLAB`) mantenga su propia numeración secuencial sin colisiones.
- **Repositorios y Endpoints REST (Swagger-UI):**
  - `InstitutionRepository` / `InstitutionResource` (`/api/v1/institutions`, `GET` público para el Login en cascada; `POST/PUT/DELETE` protegidos por JWT).
  - `CampusRepository` / `CampusResource` (`/api/v1/campuses?institutionId=&q=`, `GET` público para Login).
  - `DepartamentRepository` / `DepartamentResource` (`/api/v1/departaments?institutionId=&campusId=&q=`, `GET` público para Login).
  - `UserAccountRepository` / `UserAccountResource` (`/api/v1/usuarios`, CRUD protegido por roles administrativos, sincronizado con `JettraSecurityService`).
  - Los listados `GET /api/v1/proyectos`, `/api/v1/cotizaciones`, `/api/v1/ordenes`, `/api/v1/facturas` y `/api/v1/reimprimir/{tipo}/{numero}` aceptan el filtro `?departamentId=`.
- **Datos Semilla (`DataInitializer`):** Se inicializan automáticamente `UTP`, los campus `Azuero` y `Veraguas`, y los departamentos `LSEMA`, `TALLER DE PRODUCCION`, `FATLAB (Azuero)` y `FATLAB (Veraguas)` junto con las asignaciones multi-campus/multi-departamento de los usuarios semilla.

---

## 18. RF-26: Gestión Granular de Permisos por Rol (Menús, Submenús y Acciones CRUD)

- **Modelado Inmutable con Java 25 `record` (`io.jettra.saseip.domain`):**
  - `RoleDefinition` (`id, name, description, systemRole, active`) — soporta `ADMINISTRADOR`, `VISITANTE`, `JEFE_LABORATORIO`, `SECRETARIA_RECEPCION`, `TECNICO_ANALISTA` y roles personalizados.
  - `MenuResource`, `SubmenuResource`, `FormResource` — árbol canónico de menús principales (`MENU_ORGANIZACION`, `MENU_OPERACION_LSEMA`, `MENU_GEOGRAFIA`, `MENU_CENTRO_EI`, `MENU_INFORMES`, `MENU_BACKEND`), submenús y formularios.
  - `MenuPermission`, `SubmenuPermission`, `FormPermission` (`canRead`, `canCreate`, `canEdit`, `canDelete`), `RolePermissionMatrix` y `EffectivePermissionsResponse`.
- **Persistencia (`RolePermissionRepository` / `SaseipJettraRepository`):**
  - Buckets dedicados `RoleDefinitions` y `RolePermissions` (índice `idx_role_permissions_role`) en `saseip_lsema_db`.
- **Reglas de Autorización (`RolePermissionService` — Política `STRICT_CASCADE`):**
  1. **Cascada Menú -> Submenú -> Formulario:** si un menú principal está **Denegado** (`menuAccess == false`), todos sus submenús y el acceso directo a sus formularios quedan efectivamente denegados en backend y frontend. Si un submenú está denegado, su formulario asociado queda denegado.
  2. **Dependencia de Lectura:** si `canRead == false` en un formulario, `canCreate`, `canEdit` y `canDelete` se fuerzan a `false` tanto en el constructor compacto de `FormPermission`, en `RolePermissionService.saveRoleMatrix(...)` y en la UI.
  3. **Modo Solo Lectura:** si `canRead == true` y `canCreate == canEdit == canDelete == false`, el formulario se muestra en modo solo lectura sin botones de creación, edición ni eliminación.
  4. **Unión Multi-Rol y Salvaguarda Anti-Lockout:** para usuarios con múltiples roles, los permisos efectivos se calculan como la unión lógica (OR) tras evaluar la cascada por rol; `ADMINISTRADOR` conserva siempre acceso al módulo `/permisos`.
- **Endpoints REST (`RolePermissionResource`, expuestos en Swagger-UI):**
  - `GET /api/v1/permisos/catalogo`: devuelve roles configurados, árbol de menús/submenús, formularios y política jerárquica (`STRICT_CASCADE`).
  - `GET /api/v1/permisos/roles`: lista los roles disponibles.
  - `GET /api/v1/permisos/roles/{roleId}`: consulta la matriz de permisos de un rol.
  - `PUT /api/v1/permisos/roles/{roleId}`: guarda/actualiza en lote la matriz completa del rol (restringido a `ADMIN` / `ADMINISTRADOR`).
  - `GET /api/v1/permisos/efectivos`: resuelve los permisos efectivos en tiempo real del usuario autenticado por JWT.

### RF-25 — Records de Permisos (`RolRecord`, `MenuPermisoRecord`, `PermisoRolRecord`), Validación de Existencia y Endpoints `/api/v1/permisos/rol/{rolId}`
- **Java Records adicionales (`io.jettra.saseip.domain`):** `RolRecord`, `MenuPermisoRecord`, `PermisoRolRecord`, `MatrizPermisosResponse` y `GuardarPermisosRequest`.
- **Validaciones en `RolePermissionService`:** Valida existencia del `rolId` antes de consultar o persistir cambios (retornando `404 Not Found` para roles inexistentes y `400 Bad Request` en solicitudes inválidas) y protege al rol maestro `ADMINISTRADOR` frente a borrado.
- **Operaciones REST adicionales (`RolePermissionResource`):**
  - `POST /api/v1/permisos/roles`: registra roles personalizados (`201 Created`).
  - `GET /api/v1/permisos/rol/{rolId}` y `PUT /api/v1/permisos/rol/{rolId}`: consulta/actualiza la `MatrizPermisosResponse` (soportando tanto formato jerárquico `menus/submenus/forms` como `permisos` CRUD por recurso).
  - `POST /api/v1/permisos`: persiste `GuardarPermisosRequest`.
  - `DELETE /api/v1/permisos/rol/{rolId}` / `DELETE /api/v1/permisos/roles/{roleId}`: elimina permisos de un rol en `JettraStore`.

---

## 19. RF-27: Backup y Restore de Base de Datos JettraStore y Selección de Rol Activo (`?activeRole=`)

- **Acción-0 — Exportación (Backup) y Restauración (Restore) de `saseip_lsema_db`:**
  - `SaseipJettraRepository.exportDatabaseBackup(String exportedBy)` recorre de forma ordenada los 23 buckets del modelo (`Institutions`, `Campuses`, `Departaments`, `UserAccounts`, `RoleDefinitions`, `RolePermissions`, `Paises`, `Provincias`, `Distritos`, `Corregimientos`, `Empresas`, `Sucursales`, `Clientes`, `Proyectos`, `Acuerdos`, `Tecnicos`, `CategoriasEnsayo`, `NormasEnsayo`, `Clausulas`, `Cotizaciones`, `OrdenesTrabajo`, `Facturas`, `Counters`) y construye el paquete JSON `SASEIP_JETTRASTORE_BACKUP` (`version: 1`, `countsByBucket`, `totalRecords`, `buckets`).
  - `SaseipJettraRepository.restoreDatabaseBackup(Map<?, ?> payload, String mode, String restoredBy)` soporta dos modos:
    - `MERGE` (por defecto): inserta o actualiza los registros contenidos en el respaldo sin borrar registros existentes fuera del archivo.
    - `REPLACE`: limpia cada bucket presente en el respaldo antes de importar los registros.
    - En ambos modos elimina metadatos internos `_version` antes de persistir, convierte de forma recursiva objetos `JsonObject`/`JsonArray` y resincroniza las secuencias autoincrementales por departamento mediante `syncSequencesFromPersistedData()`.
  - **Endpoints REST (`SaseipCatalogResource`, protegidos exclusivamente para `ADMIN` / `ADMINISTRADOR` en `App.setupSecurityFilter()` y expuestos en Swagger-UI):**
    - `GET /api/v1/system/backup` (admite `?download=true` para añadir `Content-Disposition: attachment; filename="saseip_backup_YYYYMMDD_HHMMSS.json"`).
    - `POST /api/v1/system/restore`: recibe el respaldo JSON y el parámetro `mode` (`MERGE` / `REPLACE`).
  - **Registro en el Árbol de Permisos (`RolePermissionService`):** Se registra `SUBMENU_BACKUP` (`/backup`, `formCode = "backup"`) bajo `MENU_ORGANIZACION` (habilitado por defecto únicamente para `ADMINISTRADOR`).
- **Acción-1 — Soporte de Rol Activo para Login Multi-Rol:**
  - `GET /api/v1/usuario/actual` devuelve los roles combinados de `JUser` y `UserAccount` junto con `institutionIds`, `campusIds` y `departamentIds` asignados al usuario.
  - `GET /api/v1/permisos/efectivos?activeRole=<ROL>` (`RolePermissionResource.effective(...)`) valida que `activeRole` pertenezca al usuario autenticado y calcula los permisos efectivos exclusivamente para ese rol seleccionado (incluyendo `activeRole` en la respuesta JSON).
- **Verificación (`JettraTest`):** `SaseipBackTest.testBackupRestoreAndActiveRoleRf27()` valida seguridad (`401`/`403`/`200`), ciclo completo de backup/eliminación/restore de `PAIS-BK27`, `?activeRole=` para usuarios multi-rol y exposición en `/swagger-ui`.

---

## 20. RF-29: Roles por Departamento (`Institución + Sede + Departamento + Rol`)

- **Nuevo Java Record (`io.jettra.saseip.domain.UserRoleAssignment`):**
  - Estructura inmutable `(institutionId, campusId, departamentId, role)` que asocia cada rol de usuario a una combinación institucional concreta `Institución + Sede (Campus) + Departamento + Rol`.
- **Evolución de `UserAccount` y Regla de Unicidad por Departamento:**
  - `UserAccount` incorpora `List<UserRoleAssignment> roleAssignments`.
  - **Validación estricta:** un usuario **solo puede tener un rol por departamento** (no se permite duplicar `departamentId` en `roleAssignments`, retornando HTTP `400 Bad Request` en `POST`/`PUT /api/v1/usuarios`), pero puede acumular múltiples asignaciones en distintos departamentos, sedes o instituciones.
  - Los campos `roles`, `institutionIds`, `campusIds` y `departamentIds` se derivan automáticamente de `roleAssignments` para mantener plena compatibilidad con `JettraSecurityService`, filtros de departamento y auditoría.
- **Migración y Perfil Enriquecido (`DataInitializer`, `SaseipCatalogResource`):**
  - `DataInitializer` siembra y migra automáticamente las cuentas semilla hacia `roleAssignments` (por ejemplo `saseip.admin` con 1 asignación para acceso directo y `admin` / `operador2` con múltiples asignaciones en distintos departamentos).
  - `GET /api/v1/usuario/actual` devuelve `roleAssignments` enriquecidos con `institutionCode`, `campusName`, `departamentName`, `role` y la etiqueta legible `label` (ej. `UTP — Azuero — LSEMA — ADMINISTRADOR`).
- **Verificación (`JettraTest`):** `SaseipBackTest.testUserRoleAssignmentsPerDepartamentRf29()` valida creación multi-departamento, rechazo `400` ante departamento duplicado, etiquetas enriquecidas en `/api/v1/usuario/actual` y migración de cuentas semilla.

---

## 21. RF-31: Formulario JettraFlux de Backup en Directorio y Migración (`MIGRAR`) en `saseipback`

- **Formulario Web Integrado (`/backup`, alias `/backup-restore`):**
  - Construido 100% con componentes **JettraFlux** (`BackupAdminFluxView`) en `saseipback` sin dependencias externas CDN.
  - **Autenticación Administrativa JWT:** Permite conectarse con credenciales de `ADMINISTRADOR` contra `POST /api/auth/login` para operar de forma segura.
  - **Creación de Backup en Directorio del Disco:**
    - Selector / ruta de directorio (`#bk-directory` y botón **📂 Seleccionar Directorio** `#btn-pick-directory`, con soporte para `~` y `$HOME` en el servidor y `showDirectoryPicker()` en navegadores modernos).
    - Genera el archivo de respaldo con la sintaxis exacta `<base-de-dato><fecha-hora-minutos-segundos>.json` (ej. `saseip_lsema_db20261214142530.json`).
    - Muestra la vista previa en vivo del nombre de archivo (`#bk-filename-preview`) y lista los respaldos `.json` existentes en el directorio seleccionado (`#bk-files-list`).
  - **Restauración desde Disco y Botón `MIGRAR`:**
    - Permite buscar y subir un archivo de respaldo `.json` desde el disco (`#bk-upload-file`), elegir modo `MERGE` o `REPLACE` (`#bk-migrate-mode`) y presionar el botón **`🚀 MIGRAR`** (`#btn-migrar-db`) con diálogo de confirmación estrictamente modal `JettraFluxModal` (`#confirm-migrate-modal`).
- **Servicio y Endpoints REST (`DatabaseBackupService` / `SaseipCatalogResource`, protegidos exclusivamente para `ADMIN` / `ADMINISTRADOR` y documentados en Swagger-UI):**
  - `POST /api/v1/system/backup/save`: crea el respaldo `<base-de-dato><yyyyMMddHHmmss>.json` en el directorio especificado y devuelve `fileName`, `fullPath`, `sizeBytes`, `bucketCount` y `totalRecords` (`201 Created`).
  - `GET /api/v1/system/backup/files?directory=...`: lista los archivos `.json` encontrados en el directorio.
  - `POST /api/v1/system/backup/migrate`: recibe el respaldo subido desde el disco (`backupJson`, `fileName`, `mode`) y ejecuta la migración hacia `saseip_lsema_db`.
- **Verificación (`JettraTest`):** `SaseipBackTest.testBackupDirectoryFormAndMigrateRf31()` valida el renderizado de `/backup`, seguridad `401`/`403`, generación en disco cumpliendo `^saseip_lsema_db\d{14}\.json$`, listado del directorio, migración completa con `MIGRAR` (restaurando `PAIS-RF31`) y exposición en `/swagger-ui`.

---

## 22. RF-32: Menús Independientes de Backup/Restore y Activación Estricta por Rol Seleccionado

- **Submenús y Formularios en el Catálogo (`RolePermissionService`):**
  - Se registran `SUBMENU_BACKUP` (`/backup`, `formCode = "backup"`) y `SUBMENU_RESTORE` (`/restore`, `formCode = "restore"`) bajo `MENU_ORGANIZACION`, habilitados por defecto para `ADMINISTRADOR` y denegados por defecto para roles operativos/consulta (`JEFE_LABORATORIO`, `SECRETARIA_RECEPCION`, `TECNICO_ANALISTA`, `VISITANTE`), configurables individualmente desde `/permisos`.
  - `alignMatrixWithCatalog` conserva los nuevos recursos del catálogo activos para `ADMINISTRADOR` incluso sobre bases de datos existentes sin perder exclusiones explícitas.
- **Resolución Estricta del Rol Seleccionado (`RolePermissionResource.effective`):**
  - Valida `?activeRole=<ROL>` contra la unión de `JUser.jRoles()`, `UserAccount.roles()` y `UserAccount.roleAssignments()`.
  - Si `activeRole` pertenece al usuario, calcula permisos **exclusivamente** para ese rol; si se solicita un rol que no le pertenece, aplica política **fail-closed** (deniega todos los menús y formularios sin escalar privilegios).
- **Verificación (`JettraTest`):** `SaseipBackTest.testMenuAndFormProfileEnforcementRf32()` valida `SUBMENU_BACKUP`/`SUBMENU_RESTORE`, aislamiento entre `?activeRole=ADMINISTRADOR` y `?activeRole=JEFE_LABORATORIO` y comportamiento fail-closed ante roles no asignados.

---

## 23. Formato Compacto `.jettraback` y Barras de Progreso en Backup y Restore

- **Códec Compacto `.jettraback` (`JettrabackCodec`):**
  - Reemplaza el respaldo JSON sin comprimir por archivos con extensión **`.jettraback`** y convención de nombre `<base-de-dato><yyyyMMddHHmmss>.jettraback` (ej. `saseip_lsema_db20261214151500.jettraback`).
  - **Estructura binaria para ahorro máximo de almacenamiento:**
    1. Encabezado mágico fijo de 8 bytes: `JTBK0001` (`Content-Type: application/x-jettraback`).
    2. Flujo comprimido **GZIP** de una representación tabular columnar simplificada (`{"f":"JTBK","v":1,"db":...,"ts":...,"by":...,"n":...,"b":{"<bucket>":{"k":[campos],"r":[[valores],...]}}}`), eliminando buckets vacíos, el metadato interno `_version` y evitando repetir los nombres de las propiedades en cada registro.
  - `DatabaseBackupService` retorna además las métricas `sizeBytes`, `rawJsonBytes` y `spaceSavedPercent` (ahorro porcentual respecto al JSON crudo).
- **Restauración Estricta basada en `.jettraback`:**
  - `GET /api/v1/system/backup/download` (y `GET /api/v1/system/backup?format=jettraback`) descarga directamente el archivo binario `.jettraback` con cabeceras `Content-Disposition`, `X-Jettraback-Filename`, `X-Jettraback-Raw-Bytes` y `X-Jettraback-Saved-Percent`.
  - `POST /api/v1/system/backup/save` guarda archivos `.jettraback` en el directorio elegido y `GET /api/v1/system/backup/files` lista únicamente archivos `.jettraback`.
  - `POST /api/v1/system/backup/migrate` acepta carga binaria directa o Base64 JSON (`backupBase64` + `fileName` + `mode`), exige estrictamente la extensión `.jettraback` y la firma `JTBK0001`, y responde `400 Bad Request` si se intenta subir otro formato (como `.json`).
- **Barras de Progreso en `BackupAdminFluxView` (`/backup`, 100% JettraFlux):**
  - Se incorporan barras de progreso accesibles (`role="progressbar"`, `#bk-create-progress` / `#bk-create-progress-bar` para generación/descarga y `#bk-migrate-progress` / `#bk-migrate-progress-bar` para lectura de archivo `.jettraback` y migración `MIGRAR`) con porcentaje en vivo y mensajes de etapa.
- **Verificación (`JettraTest`):** `SaseipBackTest.testBackupDirectoryFormAndMigrateRf31()` verifica el renderizado de ambas barras de progreso y `accept=".jettraback"`, generación en disco cumpliendo `^saseip_lsema_db\d{14}\.jettraback$`, cabecera `JTBK0001`, compresión efectiva (`sizeBytes < rawJsonBytes`), descarga binaria en `/api/v1/system/backup/download`, rechazo `400` para archivos `.json` y restauración íntegra de `PAIS-RF31` desde `.jettraback`.
