# JettraStoreExampleMicroservices — Guía Completa de Desarrollo Paso a Paso

## Índice de Contenidos

1. [Visión General y Arquitectura](#1-visión-general-y-arquitectura)
2. [Requisitos Previos y Estructura del Proyecto](#2-requisitos-previos-y-estructura-del-proyecto)
3. [Paso 1: Creación del Proyecto y Configuración Maven (`pom.xml`)](#3-paso-1-creación-del-proyecto-y-configuración-maven-pomxml)
4. [Paso 2: Configuración del Clúster JettraStore y MicroProfile](#4-paso-2-configuración-del-clúster-jettrastore-y-microprofile)
5. [Paso 3: Creación de Records y Entidades del Dominio](#5-paso-3-creación-de-records-y-entidades-del-dominio)
6. [Paso 4: Creación de Repositorios (`@Repository` y `@RestRepository`)](#6-paso-4-creación-de-repositorios-repository-y-restrepository)
7. [Paso 5: Capa de Servicios de Negocio](#7-paso-5-capa-de-servicios-de-negocio)
8. [Paso 6: Servicios REST y Clientes Eclipse MicroProfile Rest Client](#8-paso-6-servicios-rest-y-clientes-eclipse-microprofile-rest-client)
9. [Paso 7: Seguridad Declarativa, JWT y `JettraSecurityDB`](#9-paso-7-seguridad-declarativa-jwt-y-jettrasecuritydb)
10. [Paso 8: Ensamblaje Principal (`App.java`) y Swagger-UI (JettraFlux)](#10-paso-8-ensamblaje-principal-appjava-y-swagger-ui-jettraflux)
11. [Paso 9: Pruebas Automatizadas con `JettraTest`, Compilación y Validación con `curl`](#11-paso-9-pruebas-automatizadas-con-jettratest-compilación-y-validación-con-curl)

---

## 1. Visión General y Arquitectura

`JettraStoreExampleMicroservices` es una aplicación de microservicios en **Java 25+** sobre **JettraServer** con hilos virtuales (*Project Loom*), conectada directamente a un clúster **JettraStore** mediante **`JettraStoreDriver`** (`JettraClient`), operando sobre la base de datos **`example_factura_db`**.

Demuestra de forma integrada los pilares del ecosistema Jettra:

| Capa | Tecnología | Responsabilidad |
| :--- | :--- | :--- |
| **Servidor HTTP** | `JettraServer` (NIO + Virtual Threads) | Enrutamiento de alta concurrencia, filtros HTTP, `/health`, `/metrics`, `/api/auth/*` |
| **Persistencia Distribuida** | `JettraStoreDriver` (`JettraClient`) + `cluster.config` | Almacenamiento de documentos en buckets (`Clientes`, `Facturas`, `Personas`) con índices `BTREE` y replicación RAFT |
| **Generación en Compilación** | `JettraRest` (`@RestRepository` + `RestRepositoryProcessor`) | Genera `PersonaRestRepository` en tiempo de compilación con rutas y anotaciones de seguridad |
| **Clientes REST Tipados** | Eclipse MicroProfile Rest Client 3.0 (`@RegisterRestClient`) | Contratos `ClienteRestClient` / `FacturaRestClient` y clases `ClienteRest` / `FacturaRest` |
| **Servicios REST de Negocio** | `JettraRest` + OpenAPI 3.0.0 | Endpoints de negocio (`/api/v1/facturas`) y telemetría (`/api/v1/system/*`) |
| **Seguridad y Roles** | `JettraJWT` + `JettraSecurityDB` | Autenticación Bearer JWT y control de acceso por roles (`@PermitAll`, `@Secured`, `@RolesAllowed`, `@DeclareRoles`, `@DenyAll`) |
| **Documentación Interactiva** | `JettraFlux` (`FluxModule.swagger`) + `OpenApiGenerator` | Interfaz **Swagger-UI** en `/swagger-ui` y especificación JSON en `/openapi.json` |
| **Pruebas Automatizadas** | `JettraTest` (`JettraTestRunner`, 100% libre de JUnit) | Pruebas de integración con clúster embebido de 3 nodos y peticiones HTTP reales |

```mermaid
flowchart LR
    Client["Cliente HTTP / Swagger-UI / MP RestClient"] --> Server["JettraServer (Java 25 Loom)"]
    Server --> Auth["JettraSecurityDB + JettraJWT"]
    Server --> PersonaRest["PersonaRestRepository (@RestRepository generado)"]
    Server --> ClienteRest["ClienteRest (MP Rest Client)"]
    Server --> FacturaRest["FacturaRest (MP Rest Client)"]
    Server --> FacturaRes["FacturaResource (Reglas de negocio)"]
    PersonaRest --> RepoP["JettraPersonaRepository"]
    ClienteRest --> RepoC["JettraClienteRepository"]
    FacturaRest --> RepoF["JettraFacturaRepository"]
    FacturaRes --> SvcF["FacturaService"] --> RepoF
    RepoP --> Driver["JettraClient (JettraStoreDriver)"]
    RepoC --> Driver
    RepoF --> Driver
    Driver --> Cluster["Clúster JettraStore (RAFT: PRIMARY + SECONDARY)"]
```

---

## 2. Requisitos Previos y Estructura del Proyecto

### Requisitos
- **JDK 25+** (con soporte para `--enable-preview` y `--enable-native-access=ALL-UNNAMED`).
- **Apache Maven 3.9+**.
- Artefactos locales del ecosistema `jettraserver` (`1.0.0-SNAPSHOT`) y `jettrastorecontainers` (`1.0-SNAPSHOT`) instalados en `~/.m2/repository`.

### Estructura de Directorios

```text
JettraStoreExampleMicroservices/
├── pom.xml
├── guide/
│   └── book.md
└── src/
    ├── main/
    │   ├── java/io/jettra/example/microservices/
    │   │   ├── App.java
    │   │   ├── config/
    │   │   │   └── ClusterConfigLoader.java
    │   │   ├── model/
    │   │   │   ├── Persona.java
    │   │   │   ├── Cliente.java
    │   │   │   ├── DetalleFactura.java
    │   │   │   └── Factura.java
    │   │   ├── restrepository/
    │   │   │   ├── PersonaRepository.java        (@Repository + @RestRepository)
    │   │   │   └── JettraPersonaRepository.java  (Implementación JettraStore)
    │   │   ├── repository/
    │   │   │   ├── ClienteRepository.java
    │   │   │   ├── JettraClienteRepository.java
    │   │   │   ├── ClienteRestClient.java        (@RegisterRestClient)
    │   │   │   ├── ClienteRest.java              (MicroProfile Rest Client)
    │   │   │   ├── FacturaRepository.java
    │   │   │   ├── JettraFacturaRepository.java
    │   │   │   ├── FacturaRestClient.java        (@RegisterRestClient)
    │   │   │   └── FacturaRest.java              (MicroProfile Rest Client)
    │   │   ├── service/
    │   │   │   ├── ClienteService.java
    │   │   │   └── FacturaService.java
    │   │   └── rest/
    │   │       ├── FacturaResource.java
    │   │       └── SystemInfoResource.java
    │   └── resources/
    │       ├── cluster.config
    │       └── META-INF/
    │           └── microprofile-config.properties
    └── test/
        └── java/io/jettra/example/microservices/
            └── JettraStoreExampleMicroservicesTest.java
```

---

## 3. Paso 1: Creación del Proyecto y Configuración Maven (`pom.xml`)

Cree la carpeta `JettraStoreExampleMicroservices` dentro de `JettraServerExamples` (y asegúrese de declararla como `<module>JettraStoreExampleMicroservices</module>` en el `pom.xml` padre).

Puntos clave del `pom.xml`:
1. **Java 25 + `-parameters` + `--enable-preview`**: `-parameters` es obligatorio para que `RestRepositoryProcessor` preserve los nombres reales de los argumentos (`id`, `categoria`, etc.) al generar `@PathParam` y `@QueryParam`.
2. **Procesador de anotaciones**: registrar `io.jettra.rest.processor.RestRepositoryProcessor` en `<annotationProcessorPaths>` y `<annotationProcessors>`.
3. **Empaquetado Uber-JAR**: `maven-shade-plugin` produce `JettraStoreExampleMicroservices-1.0.0-SNAPSHOT-uber.jar`.
4. **Ejecución de pruebas `JettraTest`**: se desactiva Surefire y se configura `exec-maven-plugin` invocando `io.jettra.test.runner.JettraTestRunner`.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>io.jettra</groupId>
        <artifactId>JettraServerExamples</artifactId>
        <version>1.0.0-SNAPSHOT</version>
        <relativePath>../pom.xml</relativePath>
    </parent>

    <artifactId>JettraStoreExampleMicroservices</artifactId>
    <packaging>jar</packaging>
    <name>JettraStoreExampleMicroservices</name>

    <properties>
        <jettra.store.version>1.0-SNAPSHOT</jettra.store.version>
        <main.class>io.jettra.example.microservices.App</main.class>
    </properties>

    <dependencies>
        <!-- Servidor JettraServer Core + Jakarta + Flux (Swagger-UI) -->
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>jettra-server-core</artifactId>
            <version>${project.version}</version>
        </dependency>
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>jettra-server-jakarta</artifactId>
            <version>${project.version}</version>
        </dependency>
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>jettra-server-flux</artifactId>
            <version>${project.version}</version>
        </dependency>

        <!-- Eclipse MicroProfile Rest Client & Jakarta REST API -->
        <dependency>
            <groupId>org.eclipse.microprofile.rest.client</groupId>
            <artifactId>microprofile-rest-client-api</artifactId>
            <version>3.0.1</version>
        </dependency>
        <dependency>
            <groupId>jakarta.ws.rs</groupId>
            <artifactId>jakarta.ws.rs-api</artifactId>
            <version>3.1.0</version>
        </dependency>

        <!-- JettraRest (@RestRepository) & JettraAnnotation -->
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>JettraRest</artifactId>
            <version>${project.version}</version>
        </dependency>
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>JettraAnnotation</artifactId>
            <version>${project.version}</version>
        </dependency>

        <!-- JettraStoreDriver & Motor JettraStore -->
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>JettraStoreDriver</artifactId>
            <version>${jettra.store.version}</version>
        </dependency>
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>JettraStore</artifactId>
            <version>${jettra.store.version}</version>
        </dependency>
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>JettraMemory</artifactId>
            <version>${jettra.store.version}</version>
        </dependency>

        <!-- Ecosistema Jettra -->
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>JettraCollections</artifactId>
        </dependency>
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>JettraJSON</artifactId>
        </dependency>
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>JettraJWT</artifactId>
        </dependency>
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>JettraFlux</artifactId>
        </dependency>

        <!-- Testing con JettraTest (100% libre de JUnit) -->
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>JettraTest</artifactId>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <version>3.13.0</version>
                <configuration>
                    <release>25</release>
                    <parameters>true</parameters>
                    <compilerArgs>
                        <arg>--enable-preview</arg>
                    </compilerArgs>
                    <annotationProcessorPaths>
                        <path>
                            <groupId>io.jettra</groupId>
                            <artifactId>JettraRest</artifactId>
                            <version>${project.version}</version>
                        </path>
                    </annotationProcessorPaths>
                    <annotationProcessors>
                        <annotationProcessor>io.jettra.rest.processor.RestRepositoryProcessor</annotationProcessor>
                    </annotationProcessors>
                </configuration>
            </plugin>

            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-surefire-plugin</artifactId>
                <version>3.5.2</version>
                <configuration>
                    <skipTests>true</skipTests>
                </configuration>
            </plugin>

            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-shade-plugin</artifactId>
                <version>3.6.0</version>
                <executions>
                    <execution>
                        <phase>package</phase>
                        <goals>
                            <goal>shade</goal>
                        </goals>
                        <configuration>
                            <createDependencyReducedPom>false</createDependencyReducedPom>
                            <shadedArtifactAttached>true</shadedArtifactAttached>
                            <shadedClassifierName>uber</shadedClassifierName>
                            <transformers>
                                <transformer implementation="org.apache.maven.plugins.shade.resource.ManifestResourceTransformer">
                                    <mainClass>${main.class}</mainClass>
                                </transformer>
                                <transformer implementation="org.apache.maven.plugins.shade.resource.ServicesResourceTransformer"/>
                            </transformers>
                        </configuration>
                    </execution>
                </executions>
            </plugin>

            <plugin>
                <groupId>org.codehaus.mojo</groupId>
                <artifactId>exec-maven-plugin</artifactId>
                <version>3.5.1</version>
                <configuration>
                    <mainClass>${main.class}</mainClass>
                    <cleanupDaemonThreads>false</cleanupDaemonThreads>
                </configuration>
                <executions>
                    <execution>
                        <id>jettra-test</id>
                        <phase>test</phase>
                        <goals>
                            <goal>exec</goal>
                        </goals>
                        <configuration>
                            <executable>java</executable>
                            <classpathScope>test</classpathScope>
                            <arguments>
                                <argument>-Xms64m</argument>
                                <argument>-Xmx512m</argument>
                                <argument>--enable-preview</argument>
                                <argument>--enable-native-access=ALL-UNNAMED</argument>
                                <argument>-classpath</argument>
                                <classpath/>
                                <argument>io.jettra.test.runner.JettraTestRunner</argument>
                                <argument>${project.build.testOutputDirectory}</argument>
                                <argument>${project.build.outputDirectory}</argument>
                            </arguments>
                        </configuration>
                    </execution>
                </executions>
            </plugin>
        </plugins>
    </build>
</project>
```

---

## 4. Paso 2: Configuración del Clúster JettraStore y MicroProfile

### 4.1 Archivo `src/main/resources/cluster.config`

Declara la topología del clúster **JettraStore** (consenso `RAFT`, nodo `PRIMARY` y nodos `SECONDARY`), la base de datos por defecto (`example_factura_db`) y las credenciales de conexión para `JettraStoreDriver`:

```properties
cluster.name=jettra-microservices-cluster
cluster.multinode.active=on
cluster.consensus.protocol=RAFT
cluster.healthcheck.timeout.ms=500

# Base de datos y credenciales por defecto para JettraStoreDriver
jettra.database=example_factura_db
jettra.user=admin
jettra.password=admin-jettra
jettra.role=admin

# Nodos del clúster JettraStore (PRIMARY + SECONDARY)
cluster.node.1.id=node-01
cluster.node.1.role=PRIMARY
cluster.node.1.ip=127.0.0.1
cluster.node.1.grpc.port=50001
cluster.node.1.rest.port=60001

cluster.node.2.id=node-02
cluster.node.2.role=SECONDARY
cluster.node.2.ip=127.0.0.1
cluster.node.2.grpc.port=50002
cluster.node.2.rest.port=60002

cluster.node.3.id=node-03
cluster.node.3.role=SECONDARY
cluster.node.3.ip=127.0.0.1
cluster.node.3.grpc.port=50003
cluster.node.3.rest.port=60003
```

> **Sobreescritura en tiempo de ejecución:** Puede apuntar a otro archivo `cluster.config` o sobreescribir propiedades usando `-Djettra.cluster.config=/ruta/cluster.config`, `-Djettra.database=...`, `-Djettra.host=...` y `-Djettra.port=...`.

### 4.2 Archivo `src/main/resources/META-INF/microprofile-config.properties`

Configura `JettraServer`, hilos virtuales, `JettraSecurityDB`, tokens JWT y las URLs de los clientes Eclipse MicroProfile Rest Client:

```properties
mp.config.profile=microservices

# Configuración de Servidor y Red
server.host=0.0.0.0
server.port=8083
server.contextpath=/
server.virtual-threads=true

# Persistencia y Datos
storage.mode=JVM_RAM
data.dir=./data/jettra-microservices
security.db.path=./data/jettra-microservices/securitydb
jettra.database=example_factura_db

# Seguridad de Tokens JWT
server.jwt.secret=jettra_microservices_super_secret_jwt_key_2026
server.jwt.expiration=86400000

# MicroProfile Config & Metrics
mp.health.default.readiness.empty.response=UP
mp.metrics.appName=JettraStoreExampleMicroservices
mp.metrics.tags=service=facturacion-microservices,database=example_factura_db

# Eclipse MicroProfile Rest Client
cliente-rest-client/mp-rest/url=http://localhost:8083
factura-rest-client/mp-rest/url=http://localhost:8083
```

### 4.3 Cargador del Clúster (`ClusterConfigLoader.java`)

Esta clase utilitaria lee `cluster.config` mediante `JettraConfigValidator`, prioriza el nodo `PRIMARY` y retorna un `JettraClientConfig` listo para `JettraClient.connect(config)`:

```java
package io.jettra.example.microservices.config;

import io.jettra.driver.JettraClient;
import io.jettra.driver.config.JettraClientConfig;
import io.jettra.store.core.JettraConfigValidator;

import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

public final class ClusterConfigLoader {

    public static final String DEFAULT_DATABASE = "example_factura_db";

    private ClusterConfigLoader() {}

    public static Properties loadClusterProperties() {
        Path clusterFile = JettraConfigValidator.locateClusterConfigFile();
        return JettraConfigValidator.loadProperties(clusterFile, "/cluster.config", "/jettra.config");
    }

    public static String resolveDatabaseName(Properties props) {
        String sysDb = System.getProperty("jettra.database");
        if (sysDb != null && !sysDb.isBlank()) return sysDb.trim();
        String cfgDb = props != null ? props.getProperty("jettra.database") : null;
        return (cfgDb != null && !cfgDb.isBlank()) ? cfgDb.trim() : DEFAULT_DATABASE;
    }

    public static JettraClientConfig buildClientConfig() {
        Properties props = loadClusterProperties();
        String db = resolveDatabaseName(props);
        String user = System.getProperty("jettra.user", props.getProperty("jettra.user", "admin"));
        String pass = System.getProperty("jettra.password", props.getProperty("jettra.password", "admin-jettra"));
        String role = System.getProperty("jettra.role", props.getProperty("jettra.role", "admin"));

        JettraClientConfig.Builder builder = JettraClientConfig.builder()
                .credentials(user, pass)
                .role(role)
                .defaultDatabase(db);

        String hostOverride = System.getProperty("jettra.host");
        Integer portOverride = Integer.getInteger("jettra.port");
        if (hostOverride != null && !hostOverride.isBlank() && portOverride != null && portOverride > 0) {
            builder.addClusterNode(hostOverride.trim(), portOverride);
            return builder.build();
        }

        List<JettraConfigValidator.ClusterNodeInfo> nodes = JettraConfigValidator.parseClusterNodes(props);
        if (nodes.isEmpty()) {
            builder.addClusterNode("127.0.0.1", 50001);
        } else {
            nodes.sort((a, b) -> Boolean.compare("PRIMARY".equalsIgnoreCase(b.role()), "PRIMARY".equalsIgnoreCase(a.role())));
            for (var n : nodes) {
                if (n.ip() != null && !n.ip().isBlank() && n.grpcPort() > 0) {
                    builder.addClusterNode(n.ip().trim(), n.grpcPort());
                }
            }
        }
        return builder.build();
    }

    public static JettraClient connect() {
        JettraClientConfig config = buildClientConfig();
        JettraClient client = JettraClient.connect(config);
        client.createDatabase(config.getDefaultDatabase());
        return client;
    }
}
```

---

## 5. Paso 3: Creación de Records y Entidades del Dominio

Todas las entidades del dominio se definen como **`record` inmutables de Java 25** en el paquete `io.jettra.example.microservices.model`. Ventajas:
- Inmutabilidad y seguridad en hilos virtuales (*Project Loom*).
- Serialización automática a JSON con `JettraJSON`.
- Introspección automática por `OpenApiGenerator` para generar propiedades y cuerpos JSON de ejemplo en **Swagger-UI**.

### 5.1 `Persona.java`
```java
package io.jettra.example.microservices.model;

public record Persona(String id, String name) {
}
```

### 5.2 `Cliente.java`
```java
package io.jettra.example.microservices.model;

public record Cliente(
        String jettraId,
        String ruc,
        String nombre,
        String email,
        String categoria,
        boolean activo
) {
    public Cliente withJettraId(String id) {
        return new Cliente(id, ruc, nombre, email, categoria, activo);
    }
}
```

### 5.3 `DetalleFactura.java`
```java
package io.jettra.example.microservices.model;

public record DetalleFactura(
        String sku,
        String descripcion,
        int cantidad,
        double precioUnitario,
        double subtotal
) {
    public static DetalleFactura of(String sku, String descripcion, int cantidad, double precioUnitario) {
        double sub = Math.round(cantidad * precioUnitario * 100.0) / 100.0;
        return new DetalleFactura(sku, descripcion, cantidad, precioUnitario, sub);
    }
}
```

### 5.4 `Factura.java`
```java
package io.jettra.example.microservices.model;

import java.util.List;

public record Factura(
        String jettraId,
        String folio,
        String clienteId,
        String clienteNombre,
        String fechaEmision,
        String estado,
        List<DetalleFactura> detalles,
        double subtotal,
        double impuesto,
        double total
) {
    public Factura withJettraId(String id) {
        return new Factura(id, folio, clienteId, clienteNombre, fechaEmision, estado, detalles, subtotal, impuesto, total);
    }

    public Factura withEstado(String nuevoEstado) {
        return new Factura(jettraId, folio, clienteId, clienteNombre, fechaEmision, nuevoEstado, detalles, subtotal, impuesto, total);
    }
}
```

---

## 6. Paso 4: Creación de Repositorios (`@Repository` y `@RestRepository`)

En el proyecto coexisten dos modelos complementarios de repositorio sobre JettraStore:

### 6.1 Repositorio con Generación Automática de Recurso REST (`@RestRepository`)

Cree la interfaz `PersonaRepository` anotada con `@Repository` y `@RestRepository`:

```java
package io.jettra.example.microservices.restrepository;

import io.jettra.example.microservices.model.Persona;
import io.jettra.rest.annotations.PermitAll;
import io.jettra.rest.annotations.Repository;
import io.jettra.rest.annotations.RestRepository;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import java.util.List;

@Repository
@RestRepository(
        path = "/api/v1/persona",
        resourceName = "PersonaRestRepository",
        secured = true,
        rolesAllowed = {"ADMIN", "MANAGER", "USER"},
        declareRoles = {"ADMIN", "MANAGER", "USER"}
)
public interface PersonaRepository {

    Persona findById(String id);

    @PermitAll
    List<Persona> findAll();

    @RolesAllowed({"ADMIN", "MANAGER"})
    Persona save(Persona cliente);

    @RolesAllowed({"ADMIN", "MANAGER"})
    Persona update(String id, Persona cliente);

    @RolesAllowed({"ADMIN"})
    boolean deleteById(String id);

    List<Persona> findByCategoria(String categoria);

    long count();
}
```

#### ¿Qué genera `RestRepositoryProcessor` en tiempo de compilación?

Al ejecutar `mvn compile`, el procesador genera `target/generated-sources/annotations/io/jettra/example/microservices/restrepository/PersonaRestRepository.java` con las anotaciones de ruta, parámetros y seguridad propagadas:

| Método | Verbo y Ruta | Parámetros | Seguridad Efectiva |
| :--- | :--- | :--- | :--- |
| `findAll()` | `GET /api/v1/persona` | — | `@PermitAll` (**Público**, sin JWT) |
| `findById(String id)` | `GET /api/v1/persona/{id}` | `@PathParam("id")` | `@Secured` + `ADMIN, MANAGER, USER` |
| `findByCategoria(String categoria)` | `GET /api/v1/persona/find-by-categoria` | `@QueryParam("categoria")` | `@Secured` + `ADMIN, MANAGER, USER` |
| `count()` | `GET /api/v1/persona/count` | — | `@Secured` + `ADMIN, MANAGER, USER` |
| `save(Persona cliente)` | `POST /api/v1/persona` | Body JSON (`Persona`) | `@Secured` + `ADMIN, MANAGER` |
| `update(String id, Persona cliente)` | `PUT /api/v1/persona/{id}` | `@PathParam("id")` + Body JSON | `@Secured` + `ADMIN, MANAGER` |
| `deleteById(String id)` | `DELETE /api/v1/persona/{id}` | `@PathParam("id")` | `@Secured` + `ADMIN` |

#### Implementación Persistente en JettraStore (`JettraPersonaRepository.java`)

```java
package io.jettra.example.microservices.restrepository;

import io.jettra.driver.JettraClient;
import io.jettra.example.microservices.model.Persona;
import io.jettra.store.core.JettraBucketSchema;
import io.jettra.store.core.JettraId;

import java.util.*;

public class JettraPersonaRepository implements PersonaRepository {

    public static final String ENGINE = "DOCUMENT";
    public static final String BUCKET = "Personas";

    private final JettraClient client;
    private final String database;

    public JettraPersonaRepository(JettraClient client, String database) {
        this.client = client;
        this.database = database;
    }

    public void initBucketAndIndexes() {
        List<JettraBucketSchema.AttributeRule> schema = List.of(
                new JettraBucketSchema.AttributeRule("id", "String", "NOT_NULL", "Identificador único de la persona"),
                new JettraBucketSchema.AttributeRule("name", "String", "NOT_NULL", "Nombre de la persona")
        );
        client.createBucket(database, ENGINE, BUCKET, JettraBucketSchema.StructureType.DEFINED, schema);
    }

    public void seedDefaultsIfEmpty() {
        if (count() == 0) {
            save(new Persona(null, "Ana Pérez"));
            save(new Persona(null, "Carlos Gómez"));
        }
    }

    @Override
    public Persona findById(String id) {
        if (id == null || id.isBlank()) return null;
        Map<String, Object> doc = client.findBucketRecordById(database, BUCKET, id.trim());
        return doc != null ? toRecord(doc) : null;
    }

    @Override
    public List<Persona> findAll() {
        List<Map<String, Object>> docs = client.findAllBucketRecords(database, BUCKET);
        List<Persona> result = new ArrayList<>();
        for (Map<String, Object> doc : docs) {
            if (doc != null) result.add(toRecord(doc));
        }
        return result;
    }

    @Override
    public Persona save(Persona persona) {
        if (persona == null) throw new IllegalArgumentException("La persona no puede ser nula");
        String id = (persona.id() != null && !persona.id().isBlank())
                ? persona.id().trim()
                : JettraId.generate(database, BUCKET).toHexString();
        Persona toStore = new Persona(id, persona.name());
        String storedId = client.insertBucketRecord(database, ENGINE, BUCKET, id, toMap(toStore));
        String finalId = (storedId != null && !storedId.isBlank()) ? storedId : id;
        Persona saved = findById(finalId);
        return saved != null ? saved : new Persona(finalId, persona.name());
    }

    @Override
    public Persona update(String id, Persona persona) {
        if (id == null || id.isBlank() || persona == null) {
            throw new IllegalArgumentException("ID y datos de persona son obligatorios");
        }
        String cleanId = id.trim();
        Persona updated = new Persona(cleanId, persona.name());
        client.upsertBucketRecord(database, ENGINE, BUCKET, cleanId, toMap(updated));
        Persona reloaded = findById(cleanId);
        return reloaded != null ? reloaded : updated;
    }

    @Override
    public boolean deleteById(String id) {
        return id != null && !id.isBlank() && client.deleteBucketRecord(database, ENGINE, BUCKET, id.trim());
    }

    @Override
    public List<Persona> findByCategoria(String categoria) {
        if (categoria == null || categoria.isBlank()) return findAll();
        String needle = categoria.trim().toLowerCase();
        return findAll().stream()
                .filter(p -> p.name() != null && p.name().toLowerCase().contains(needle))
                .toList();
    }

    @Override
    public long count() {
        return findAll().size();
    }

    private static Map<String, Object> toMap(Persona p) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", p.id());
        map.put("name", p.name());
        return map;
    }

    private static Persona toRecord(Map<String, Object> doc) {
        Object idObj = doc.get("id") != null ? doc.get("id") : doc.get("_id");
        return new Persona(idObj != null ? String.valueOf(idObj) : null,
                doc.get("name") != null ? String.valueOf(doc.get("name")) : null);
    }
}
```

### 6.2 Repositorios con Esquema Definido e Índices `BTREE` (`Clientes` y `Facturas`)

#### `ClienteRepository.java` y `JettraClienteRepository.java`
`ClienteRepository` define las operaciones CRUD y de consulta sobre el bucket `Clientes`. En `JettraClienteRepository.initBucketAndIndexes()` se declara el esquema `DEFINED` y un índice único `BTREE` sobre `ruc`:

```java
public void initBucketAndIndexes() {
    List<JettraBucketSchema.AttributeRule> schema = List.of(
            new JettraBucketSchema.AttributeRule("jettraId", "String", "NOT_NULL", "Identificador único JettraId"),
            new JettraBucketSchema.AttributeRule("ruc", "String", "NOT_NULL", "RUC / Identificación fiscal"),
            new JettraBucketSchema.AttributeRule("nombre", "String", "NOT_NULL", "Nombre o razón social"),
            new JettraBucketSchema.AttributeRule("email", "String", "NOT_NULL", "Correo electrónico"),
            new JettraBucketSchema.AttributeRule("categoria", "String", "NONE", "Categoría comercial"),
            new JettraBucketSchema.AttributeRule("activo", "Boolean", "NONE", "Estado activo del cliente")
    );
    client.createBucket(database, "DOCUMENT", "Clientes", JettraBucketSchema.StructureType.DEFINED, schema);
    if (client.getBucketIndex(database, "idx_clientes_ruc") == null) {
        client.createBucketIndex(database, "Clientes", "idx_clientes_ruc", "ruc", "BTREE", true);
    }
}
```

Para generar identificadores distribuidos únicos en JettraStore se utiliza `JettraId.generate(database, BUCKET).toHexString()`, y las operaciones de persistencia usan:
- `client.insertBucketRecord(database, ENGINE, BUCKET, id, map)`
- `client.upsertBucketRecord(database, ENGINE, BUCKET, id, map)`
- `client.findBucketRecordById(database, BUCKET, id)`
- `client.findAllBucketRecords(database, BUCKET)`
- `client.deleteBucketRecord(database, BUCKET, id)`

De manera idéntica, `FacturaRepository` y `JettraFacturaRepository` operan sobre el bucket `Facturas` con su lista embebida de `DetalleFactura` e índice por `folio`.

---

## 7. Paso 5: Capa de Servicios de Negocio

La capa `service` centraliza las validaciones de dominio, los datos iniciales (*seed*) y los cálculos fiscales antes de persistir:

### 7.1 `ClienteService.java`
Valida `nombre`, `ruc` y formato de `email`, asigna categoría por defecto `"ESTANDAR"` y siembra clientes iniciales si el bucket está vacío:

```java
public Cliente crear(Cliente cliente) {
    if (cliente == null || cliente.nombre() == null || cliente.nombre().isBlank()) {
        throw new IllegalArgumentException("El nombre del cliente es obligatorio");
    }
    if (cliente.ruc() == null || cliente.ruc().isBlank()) {
        throw new IllegalArgumentException("El RUC del cliente es obligatorio");
    }
    if (cliente.email() == null || !cliente.email().contains("@")) {
        throw new IllegalArgumentException("El email del cliente es inválido");
    }
    String cat = (cliente.categoria() == null || cliente.categoria().isBlank())
            ? "ESTANDAR" : cliente.categoria().trim();
    return repository.save(new Cliente(
            cliente.jettraId(), cliente.ruc().trim(), cliente.nombre().trim(),
            cliente.email().trim(), cat, true));
}
```

### 7.2 `FacturaService.java`
Recalcula automáticamente cada línea de `DetalleFactura`, suma el `subtotal`, aplica el impuesto ITBMS/IVA del **7%**, genera folios secuenciales (`FAC-2026-1001`, ...) y controla la anulación (`estado = "ANULADA"`):

```java
private static final double TAX_RATE = 0.07;

public Factura emitirFactura(Factura entrada) {
    if (entrada == null || entrada.detalles() == null || entrada.detalles().isEmpty()) {
        throw new IllegalArgumentException("La factura debe contener al menos un ítem en detalles");
    }
    List<DetalleFactura> normalized = new ArrayList<>();
    double subtotal = 0.0;
    for (DetalleFactura d : entrada.detalles()) {
        DetalleFactura norm = DetalleFactura.of(
                d.sku(), d.descripcion(), Math.max(1, d.cantidad()), Math.max(0.0, d.precioUnitario()));
        normalized.add(norm);
        subtotal += norm.subtotal();
    }
    subtotal = Math.round(subtotal * 100.0) / 100.0;
    double impuesto = Math.round(subtotal * TAX_RATE * 100.0) / 100.0;
    double total = Math.round((subtotal + impuesto) * 100.0) / 100.0;
    // ... asignación de folio, fecha, clienteNombre y facturaRepository.save(...)
}
```

---

## 8. Paso 6: Servicios REST y Clientes Eclipse MicroProfile Rest Client

### 8.1 Exposición Automática de `PersonaRestRepository` (`@RestRepository`)

Con `JettraServer`, cualquier clase generada por `@RestRepository` se registra en una sola línea:

```java
this.personaRestRepository = new PersonaRestRepository(personaRepository);
server.registerRestResource(personaRestRepository);
```

`RestResourceRegistrar` inspecciona automáticamente las anotaciones de `PersonaRestRepository`, registra las rutas en `HttpRouter` (priorizando rutas estáticas como `/count` y `/find-by-categoria` antes de `/{id}`), aplica la validación JWT y de roles, y registra la clase para que **Swagger-UI** la documente automáticamente.

### 8.2 Recurso REST de Negocio (`FacturaResource.java`) y Telemetría (`SystemInfoResource.java`)

`FacturaResource` expone `/api/v1/facturas` con documentación OpenAPI (`@Tag`, `@Operation`, `@ApiResponse`, `@Parameter`) y control de roles (`@RolesAllowed`):

```java
@Path("/api/v1/facturas")
@Tag(name = "Microservicio de Facturación (example_factura_db)",
     description = "Emisión, consulta, actualización, anulación y eliminación de facturas")
public class FacturaResource {

    private final FacturaService facturaService;

    public FacturaResource(FacturaService facturaService) {
        this.facturaService = facturaService;
    }

    @GET
    @RolesAllowed({"ADMIN", "MANAGER", "USER"})
    @Operation(summary = "Listar facturas", description = "Permite filtrar opcionalmente por clienteId o estado.")
    public void listFacturas(@QueryParam("clienteId") String clienteId,
                             @QueryParam("estado") String estado,
                             HttpRequest req, HttpResponse res) {
        List<Factura> result;
        if (clienteId != null && !clienteId.isBlank()) {
            result = facturaService.findByClienteId(clienteId);
        } else if (estado != null && !estado.isBlank()) {
            result = facturaService.findByEstado(estado);
        } else {
            result = facturaService.findAll();
        }
        res.json(result);
    }

    @POST
    @RolesAllowed({"ADMIN", "MANAGER"})
    @Operation(summary = "Emitir nueva factura", description = "Calcula subtotal, impuesto (7%) y total.")
    public void createFactura(HttpRequest req, HttpResponse res) {
        try {
            Factura payload = req.getBodyAsJson(Factura.class);
            res.status(201).json(facturaService.emitirFactura(payload));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/{id}/anular")
    @RolesAllowed({"ADMIN", "MANAGER"})
    @Operation(summary = "Anular factura")
    public void anularFactura(@PathParam("id") String id, HttpRequest req, HttpResponse res) {
        facturaService.anularFactura(id)
                .ifPresentOrElse(res::json, () -> res.status(404).json(Map.of("error", "Factura no encontrada: " + id)));
    }
}
```

`SystemInfoResource` expone endpoints públicos en `/api/v1/system/ping` y `/api/v1/system/info` con estado del servicio, versión de Java, base de datos activa y cantidad de nodos configurados.

### 8.3 Clientes Eclipse MicroProfile Rest Client (`ClienteRest` y `FacturaRest`)

Para consumo tipado entre microservicios o pruebas HTTP, se declara el contrato con `@RegisterRestClient` y anotaciones Jakarta REST (`jakarta.ws.rs.*`):

```java
@RegisterRestClient(configKey = "cliente-rest-client")
@Path("/api/v1/clientes")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public interface ClienteRestClient extends AutoCloseable {
    @GET @Path("/{id}") Cliente findById(@PathParam("id") String id);
    @GET List<Cliente> findAll();
    @POST Cliente save(Cliente cliente);
    @PUT @Path("/{id}") Cliente update(@PathParam("id") String id, Cliente cliente);
    @DELETE @Path("/{id}") boolean deleteById(@PathParam("id") String id);
    @GET @Path("/find-by-categoria") List<Cliente> findByCategoria(@QueryParam("categoria") String categoria);
    @GET @Path("/count") long count();
    @Override default void close() {}
}
```

Las clases `ClienteRest implements ClienteRestClient` y `FacturaRest implements FacturaRestClient` soportan **modo dual**:
1. **Modo servidor (repositorio local):** `new ClienteRest(clienteRepository)` delega directamente en `JettraClienteRepository`.
2. **Modo cliente HTTP (MicroProfile Rest Client):** `ClienteRest.create(baseUri, jwtToken)` o `new ClienteRest()` (leyendo `cliente-rest-client/mp-rest/url` de `microprofile-config.properties`) envía peticiones HTTP/JSON autenticadas con `Authorization: Bearer <token>`.

```java
URI baseUri = URI.create("http://127.0.0.1:8083");
try (ClienteRest clienteClient = ClienteRest.create(baseUri, adminToken);
     FacturaRest facturaClient = FacturaRest.create(baseUri, adminToken)) {

    Cliente creado = clienteClient.save(new Cliente(
            null, "155-MP-9001", "Cliente MP RestClient", "mp@jettra.io", "ENTERPRISE", true));

    Factura emitida = facturaClient.save(new Factura(
            null, "FAC-MP-0001", creado.jettraId(), creado.nombre(), "2026-12-09", "EMITIDA",
            List.of(DetalleFactura.of("MP-01", "Servicio Rest Client", 2, 100.0)),
            200.0, 14.0, 214.0));
}
```

---

## 9. Paso 7: Seguridad Declarativa, JWT y `JettraSecurityDB`

Al iniciar `JettraServer`, se inicializa automáticamente **`JettraSecurityDB`** en el directorio definido por `security.db.path` con:
- **Roles por defecto:** `ADMIN`, `MANAGER`, `USER`, `DEMO`.
- **Usuario maestro:** `admin` / `admin` (con rol `ADMIN`).
- **Endpoints integrados:**
  - `POST /api/auth/login` — autentica credenciales y devuelve `token` (`Bearer ...`), `rawToken`, `username` y `roles`.
  - `GET /api/auth/me` — retorna el perfil y roles del token Bearer activo.
  - `/api/security/users` y `/api/security/roles` — gestión administrativa (solo rol `ADMIN`).

### Reglas de Precedencia de Seguridad en Endpoints

1. **`@PermitAll` en método**: el endpoint es **público** (no exige token JWT aunque la clase tenga `@Secured` y `@RolesAllowed`). Ejemplo: `GET /api/v1/persona` y `GET /api/v1/clientes`.
2. **`@DenyAll`**: siempre responde `403 Forbidden`.
3. **`@RolesAllowed({...})` en método**: sobreescribe los roles de la clase. Exige token Bearer válido (`401` si falta o es inválido) y que el usuario posea al menos uno de los roles indicados (`403` si no lo tiene).
4. **`@Secured` / `@RolesAllowed` a nivel de clase**: se hereda en todos los métodos que no declaren `@PermitAll` ni `@RolesAllowed` propio.

### Filtro HTTP de Seguridad en `App.java`

Para rutas registradas manualmente (`/api/v1/clientes`, `/api/v1/facturas`, `/api/v1/facturas-auto`), `setupSecurityFilter()` valida el encabezado `Authorization: Bearer <token>` mediante `server.getSecurityService().validateTokenAndGetUser(authHeader)`, respetando las rutas públicas (`@PermitAll`). Para recursos registrados con `server.registerRestResource(...)` (como `PersonaRestRepository`), `RestResourceRegistrar` aplica automáticamente tanto `401 Unauthorized` como `403 Forbidden` por cada rol declarado.

---

## 10. Paso 8: Ensamblaje Principal (`App.java`) y Swagger-UI (JettraFlux)

El método `startApplication(String[] args)` de `App.java` orquesta todo el arranque:

```java
// 1. Conectar al clúster JettraStore desde cluster.config
JettraClientConfig clientConfig = ClusterConfigLoader.buildClientConfig();
String database = clientConfig.getDefaultDatabase();
this.jettraClient = JettraClient.connect(clientConfig);
this.jettraClient.createDatabase(database);

// 2. Inicializar repositorios, buckets, índices y datos iniciales
this.clienteRepository = new JettraClienteRepository(jettraClient, database);
this.facturaRepository = new JettraFacturaRepository(jettraClient, database);
this.personaRepository = new JettraPersonaRepository(jettraClient, database);
this.clienteRepository.initBucketAndIndexes();
this.facturaRepository.initBucketAndIndexes();
this.personaRepository.initBucketAndIndexes();

this.clienteService = new ClienteService(clienteRepository);
this.facturaService = new FacturaService(facturaRepository, clienteRepository);
this.clienteService.seedDefaultsIfEmpty();
this.facturaService.seedDefaultsIfEmpty();
this.personaRepository.seedDefaultsIfEmpty();

this.clienteRest = new ClienteRest(clienteRepository);
this.facturaRest = new FacturaRest(facturaRepository);
this.personaRestRepository = new PersonaRestRepository(personaRepository);
this.facturaResource = new FacturaResource(facturaService);

// 3. Configurar JettraServer, seguridad y rutas
ServerConfig config = ServerConfig.load();
config.setPort(findAvailablePort(config.getPort()));
this.server = JettraServer.create(config);

setupSecurityFilter();
registerRoutes();

// Registro automático de PersonaRestRepository (rutas + seguridad + Swagger-UI)
server.registerRestResource(personaRestRepository);

// 4. Habilitar Swagger-UI interactivo con JettraFlux y OpenAPI 3.0.0
List<Class<?>> controllers = List.of(
        ClienteRest.class,
        FacturaRest.class,
        PersonaRestRepository.class,
        FacturaResource.class,
        SystemInfoResource.class
);
FluxModule.attach(server)
        .swagger("/swagger-ui", "JettraStoreExampleMicroservices API (example_factura_db)", controllers);

server.get("/", (req, res) -> res.header("Location", "/swagger-ui").status(302).body(""));
server.start();
```

### Swagger-UI (`/swagger-ui`) y OpenAPI (`/openapi.json`)

- `OpenApiGenerator` genera el esquema OpenAPI 3.0.0 respetando `@PermitAll` (`x-permit-all: true`, `security: []`), `@RolesAllowed` (`x-roles-allowed`, respuestas `401` y `403`), `@Secured` y `@DenyAll`.
- **SwaggerFluxView** renderiza un panel de acreditación JWT integrado (donde el usuario puede iniciar sesión con `admin`/`admin`), administración de usuarios/roles de `JettraSecurityDB`, badges de acceso (`🌐 Público` vs `🔒 Requiere: ...`) y el JSON de ejemplo autogenerado a partir de cada `record`.

---

## 11. Paso 9: Pruebas Automatizadas con `JettraTest`, Compilación y Validación con `curl`

### 11.1 Pruebas de Integración (`JettraStoreExampleMicroservicesTest.java`)

El proyecto utiliza **`JettraTest`** (`@BeforeAll`, `@AfterAll`, `@Test`, `@DisplayName`, `JettraAssert`) levantando un clúster real de 3 nodos JettraStore (`PRIMARY` + 2 `SECONDARY`) en directorios temporales y validando:

1. Conexión vía `cluster.config` hacia `example_factura_db` y replicación en los buckets.
2. Metadatos y seguridad de `ClienteRest` y `FacturaRest`.
3. CRUD completo y cálculo de ITBMS (7%) + anulación en `FacturaService`.
4. Seguridad JWT (`401` sin token / `200` con token) y carga de Swagger-UI.
5. Invocación HTTP real con Eclipse MicroProfile Rest Client (`ClienteRest.create(...)` y `FacturaRest.create(...)`).
6. Generación en compilación de `PersonaRestRepository`, acceso público en `GET /api/v1/persona`, control de roles (`401` anónimo, `403` rol `USER` en `POST` y rol `MANAGER` en `DELETE`, `200`/`201` con rol `ADMIN`) y presencia en `/openapi.json` y `/swagger-ui`.

### 11.2 Compilar, Probar y Ejecutar

```bash
# Compilar todo el reactor y ejecutar pruebas JettraTest
mvn -f JettraServerExamples/pom.xml clean install

# Ejecutar el microservicio (asegúrese de tener un clúster JettraStore activo según cluster.config)
java --enable-preview --enable-native-access=ALL-UNNAMED \
     -jar JettraStoreExampleMicroservices/target/JettraStoreExampleMicroservices-1.0.0-SNAPSHOT-uber.jar
```

### 11.3 Validación Manual con `curl`

```bash
# 1. Telemetría pública
curl http://localhost:8083/api/v1/system/ping

# 2. Endpoint @PermitAll de PersonaRestRepository (público, sin token -> 200 OK)
curl http://localhost:8083/api/v1/persona

# 3. Obtener token JWT
TOKEN=$(curl -s -X POST http://localhost:8083/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin"}' | sed -n 's/.*"rawToken":"\([^"]*\)".*/\1/p')

# 4. Crear persona (POST /api/v1/persona -> requiere ADMIN o MANAGER -> 201 Created)
curl -X POST http://localhost:8083/api/v1/persona \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"id":"p-01","name":"Elena Torres"}'

# 5. Consultar conteo (GET /api/v1/persona/count -> requiere JWT -> 200 OK)
curl http://localhost:8083/api/v1/persona/count \
  -H "Authorization: Bearer $TOKEN"

# 6. Emitir factura con cálculo automático de ITBMS 7%
curl -X POST http://localhost:8083/api/v1/facturas \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "folio": "FAC-2026-9001",
    "clienteNombre": "Acme Corporation S.A.",
    "detalles": [
      {"sku": "SRV-01", "descripcion": "Nodo JettraStore", "cantidad": 2, "precioUnitario": 500.0}
    ]
  }'

# 7. Abrir Swagger-UI en el navegador
# http://localhost:8083/swagger-ui
# Especificación OpenAPI JSON:
# http://localhost:8083/openapi.json
```
