# JettraStoreExampleWeb — Guía Completa de Desarrollo Paso a Paso

## Índice de Contenidos

1. [Visión General y Arquitectura](#1-visión-general-y-arquitectura)
2. [Requisitos Previos y Estructura del Proyecto](#2-requisitos-previos-y-estructura-del-proyecto)
3. [Paso 1: Creación del Proyecto y Configuración Maven (`pom.xml`)](#3-paso-1-creación-del-proyecto-y-configuración-maven-pomxml)
4. [Paso 2: Configuración MicroProfile, SPI e Internacionalización](#4-paso-2-configuración-microprofile-spi-e-internacionalización)
5. [Paso 3: Creación de Entidades JPA, Validaciones y Modelos/Records](#5-paso-3-creación-de-entidades-jpa-validaciones-y-modelosrecords)
6. [Paso 4: Capa de Persistencia, Servicios CDI y Repositorios](#6-paso-4-capa-de-persistencia-servicios-cdi-y-repositorios)
7. [Paso 5: Seguridad, Autenticación Web, `JettraSecurityDB` y `JettraJWT`](#7-paso-5-seguridad-autenticación-web-jettrasecuritydb-y-jettrajwt)
8. [Paso 6: Servicios RESTful y Clientes Eclipse MicroProfile Rest Client](#8-paso-6-servicios-restful-y-clientes-eclipse-microprofile-rest-client)
9. [Paso 7: Capas de Interfaz Web (PrimeFaces, JettraFlux y JettraAura)](#9-paso-7-capas-de-interfaz-web-primefaces-jettraflux-y-jettraaura)
10. [Paso 8: Ensamblaje Principal (`App.java`) y Swagger-UI](#10-paso-8-ensamblaje-principal-appjava-y-swagger-ui)
11. [Paso 9: Pruebas con `JettraTest`, Despliegue en Docker y Validación](#11-paso-9-pruebas-con-jettratest-despliegue-en-docker-y-validación)

---

## 1. Visión General y Arquitectura

`JettraStoreExampleWeb` es una aplicación web empresarial completa en **Java 25+** sobre **JettraServer** que integra en un mismo proyecto ejecutable:

| Módulo / Capacidad | Tecnología | Rol en la Aplicación |
| :--- | :--- | :--- |
| **Motor Web & Concurrencia** | `JettraServer` (NIO + Project Loom) | Servidor embebido de arranque en milisegundos con hilos virtuales y almacenamiento tri-modal (`OFF_HEAP`, `DISK_MEMORY`, `JVM_RAM`) |
| **Contenedor Empresarial** | `jettra-server-jakarta` (`JakartaContainer`) | CDI (`@ApplicationScoped`, `@SessionScoped`, `@RequestScoped`, `@Inject`), JPA (`@Entity`, `EntityManager`), JTA (`@Transactional`), Bean Validation, Servlet Bridge y JAX-RS (`RestDispatcher`) |
| **UI Clásica Empresarial** | **PrimeFaces 16** + `FacesRendererServlet` | Login, Dashboard, Catálogo JPA y Clientes sobre plantillas `.xhtml` (Top / Left / Center / Footer) |
| **UI Reactiva en Java Puro** | **JettraFlux** (`FluxModule`) | Vistas construidas con DSL Java sin HTML manual (`CatalogoFlux`, `CustomerFluxView`, `StorageMonitorFluxView`, `MetricsFluxView`, `HealthFluxView`) |
| **UI Componentes 1:1** | **JettraAura** (`AuraModule`) | Páginas `@AuraPath` con emparejamiento 1:1 entre `.java` y `.html`, `CompoundPropertyModel`, `AuraModal` y AJAX reactivo |
| **Integración Microservicios** | **Eclipse MicroProfile Rest Client 3.0** + `JettraJWT` | Consumo autenticado por Bearer JWT de microservicios REST externos con SPI `JettraRestClientBuilderResolver` |
| **Documentación API** | **Swagger-UI (JettraFlux)** | Panel `/swagger-ui` con acreditación JWT y especificación OpenAPI 3.0.0 en `/openapi.json` |
| **Contenedores** | `Dockerfile` (Liberica JRE 25 Musl) + `docker-compose.yml` | Empaquetado listo para producción con `HEALTHCHECK` sobre `/health` |

```mermaid
flowchart TB
    Browser["Navegador Web / Cliente HTTP"] --> Server["JettraServer (Puerto 8080, Virtual Threads)"]
    Server --> Faces["PrimeFaces / FacesRendererServlet (/login.xhtml, /dashboard.xhtml, /productos.xhtml)"]
    Server --> Flux["JettraFlux (/flux/*, /swagger-ui)"]
    Server --> Aura["JettraAura (/aura/*)"]
    Server --> Rest["JAX-RS RestDispatcher (/api/productos, /api/info)"]

    Faces --> Beans["Managed Beans CDI (LoginBean, ProductBean, CustomerBean)"]
    Flux --> Services["Servicios CDI (@ApplicationScoped)"]
    Aura --> Services
    Rest --> Services
    Beans --> Services

    Services --> JPA["Jakarta Persistence (EntityManager -> Almacenamiento Tri-Modal)"]
    Services --> MP["Eclipse MicroProfile Rest Client + JettraJwtAuthManager"]
    MP --> Micro["Microservicios Externos (JWT Bearer)"]
```

---

## 2. Requisitos Previos y Estructura del Proyecto

### Requisitos
- **JDK 25+** (`--enable-preview`).
- **Apache Maven 3.9+**.
- Artefactos locales de `jettraserver` (`1.0.0-SNAPSHOT`) instalados en `~/.m2/repository`.
- Opcional: **Docker** y **Docker Compose** para despliegue en contenedor.

### Estructura de Directorios

```text
JettraStoreExampleWeb/
├── pom.xml
├── Dockerfile
├── docker-compose.yml
├── microprofile-config.properties
├── guide/
│   └── book.md
└── src/
    ├── main/
    │   ├── java/io/jettra/server/example/
    │   │   ├── App.java
    │   │   ├── model/
    │   │   │   ├── User.java                      (@Entity JPA + Bean Validation)
    │   │   │   ├── Product.java                   (@Entity JPA + Bean Validation)
    │   │   │   └── Customer.java                  (Modelo de dominio / DTO REST)
    │   │   ├── service/
    │   │   │   ├── SecurityService.java           (@ApplicationScoped + JPA + @Transactional)
    │   │   │   ├── ProductService.java            (@ApplicationScoped + JPA + @Transactional)
    │   │   │   └── CustomerClientService.java     (Orquestador MP Rest Client + JWT + fallback)
    │   │   ├── rest/
    │   │   │   ├── ProductResource.java           (@Path("/api/productos"))
    │   │   │   └── ServerInfoResource.java        (@Path("/api/info"))
    │   │   ├── client/
    │   │   │   ├── CustomerRestClient.java        (@RegisterRestClient)
    │   │   │   ├── JettraJwtAuthManager.java      (Emisión, caché y renovación JWT)
    │   │   │   └── mp/
    │   │   │       ├── JettraRestClientBuilderResolver.java
    │   │   │       ├── JettraRestClientBuilder.java
    │   │   │       └── JettraRestClientProxy.java
    │   │   ├── bean/
    │   │   │   ├── LoginBean.java                 (@Named @SessionScoped)
    │   │   │   ├── DashboardBean.java
    │   │   │   ├── ProductBean.java               (@Named @RequestScoped)
    │   │   │   └── CustomerBean.java
    │   │   ├── faces/
    │   │   │   └── FacesRendererServlet.java
    │   │   ├── flux/
    │   │   │   ├── FluxTemplateView.java
    │   │   │   ├── CatalogoFlux.java
    │   │   │   ├── CustomerFluxView.java
    │   │   │   ├── StorageMonitorFluxView.java
    │   │   │   ├── TelemetryFluxView.java
    │   │   │   ├── InteractiveCounterFluxView.java
    │   │   │   ├── MetricsFluxView.java
    │   │   │   └── HealthFluxView.java
    │   │   ├── aura/
    │   │   │   ├── AuraTemplatePage.java
    │   │   │   ├── AuraPortalPage.java
    │   │   │   ├── AuraCatalogPage.java
    │   │   │   ├── CustomerAuraPage.java
    │   │   │   ├── AuraUserFormPage.java
    │   │   │   └── AuraCounterPage.java
    │   │   └── util/
    │   │       └── Messages.java
    │   └── resources/
    │       ├── messages.properties
    │       ├── META-INF/
    │       │   ├── microprofile-config.properties
    │       │   └── services/
    │       │       └── org.eclipse.microprofile.rest.client.spi.RestClientBuilderResolver
    │       ├── io/jettra/server/example/aura/*.html
    │       └── webapp/
    │           ├── WEB-INF/faces-config.xml
    │           ├── template.xhtml
    │           ├── login.xhtml
    │           ├── dashboard.xhtml
    │           ├── productos.xhtml
    │           └── clientes.xhtml
    └── test/
        └── java/io/jettra/server/example/
            └── WebExampleTest.java
```

---

## 3. Paso 1: Creación del Proyecto y Configuración Maven (`pom.xml`)

Cree el módulo `JettraStoreExampleWeb` heredando de `JettraServerExamples` y declarando las dependencias del servidor, Jakarta EE, PrimeFaces 16, JettraFlux, JettraAura, Eclipse MicroProfile Rest Client y `JettraTest`:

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

    <artifactId>JettraStoreExampleWeb</artifactId>
    <packaging>jar</packaging>
    <name>JettraStoreExampleWeb</name>

    <dependencies>
        <!-- JettraServer Core + Jakarta EE + Flux + Aura -->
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
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>JettraAura</artifactId>
            <version>${project.version}</version>
        </dependency>

        <!-- Eclipse MicroProfile Rest Client 3.0 & Jakarta REST 3.1 -->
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

        <!-- PrimeFaces 16 -->
        <dependency>
            <groupId>org.primefaces</groupId>
            <artifactId>primefaces</artifactId>
            <version>16.0.1</version>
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
            <artifactId>JettraRules</artifactId>
        </dependency>
        <dependency>
            <groupId>io.jettra</groupId>
            <artifactId>JettraFlux</artifactId>
        </dependency>

        <!-- Testing con JettraTest -->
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
                    <compilerArgs>
                        <arg>--enable-preview</arg>
                    </compilerArgs>
                </configuration>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-surefire-plugin</artifactId>
                <version>3.3.0</version>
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
                                    <mainClass>io.jettra.server.example.App</mainClass>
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
                <version>3.1.1</version>
                <configuration>
                    <mainClass>io.jettra.server.example.App</mainClass>
                    <cleanupDaemonThreads>false</cleanupDaemonThreads>
                </configuration>
                <executions>
                    <execution>
                        <id>jettra-test</id>
                        <phase>test</phase>
                        <goals>
                            <goal>java</goal>
                        </goals>
                        <configuration>
                            <mainClass>io.jettra.test.runner.JettraTestRunner</mainClass>
                            <classpathScope>test</classpathScope>
                            <arguments>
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

## 4. Paso 2: Configuración MicroProfile, SPI e Internacionalización

### 4.1 `src/main/resources/META-INF/microprofile-config.properties`

Configura red, modo de almacenamiento tri-modal (`OFF_HEAP`, `DISK_MEMORY` o `JVM_RAM`), JWT, métricas y los clientes MicroProfile Rest Client:

```properties
mp.config.profile=dev

# Servidor y Red
server.host=0.0.0.0
server.port=8080
server.contextpath=/
server.virtual-threads=true

# Almacenamiento Tri-Modal (OFF_HEAP, DISK_MEMORY, JVM_RAM)
storage.mode=OFF_HEAP
data.dir=./data/jettra-server-example

# Seguridad y JWT
server.jwt.secret=jettra_server_example_jwt_key_2026
server.jwt.expiration=86400000

# MicroProfile Telemetry & Metrics
mp.metrics.appName=WebExample
mp.metrics.tags=app=WebExample,env=dev,ui=PrimeFaces+JettraFlux

# Eclipse MicroProfile Rest Client 3.0
customer-client/mp-rest/url=http://localhost:8081
customer-client/mp-rest/scope=jakarta.enterprise.context.ApplicationScoped
customer-client/mp-rest/connectTimeout=5000
customer-client/mp-rest/readTimeout=5000

# Integración con Microservicios Backend (JWT)
backend.api.url=http://localhost:8081
backend.api.auth.user=admin
backend.api.auth.password=admin
backend.jwt.secret=jettra_backend_super_secret_jwt_key_2026
```

> **Sobreescritura dinámica:** Al arrancar `App.main`, se aceptan propiedades del sistema o variables de entorno como `-Dserver.port=8085`, `-Dstorage.mode=JVM_RAM`, `PORT` y `JETTRA_STORAGE_MODE`.

### 4.2 Registro SPI para Eclipse MicroProfile Rest Client

Cree el archivo `src/main/resources/META-INF/services/org.eclipse.microprofile.rest.client.spi.RestClientBuilderResolver`:

```text
io.jettra.server.example.client.mp.JettraRestClientBuilderResolver
```

Esto permite que `RestClientBuilder.newBuilder()` resuelva automáticamente `JettraRestClientBuilder` en tiempo de ejecución sin frameworks externos.

### 4.3 Internacionalización (`messages.properties`)

Centralice todas las etiquetas de la interfaz (PrimeFaces, JettraFlux y JettraAura) en `src/main/resources/messages.properties` y consúmalas mediante `Messages.get("clave")` para evitar cadenas fijas en las vistas.

---

## 5. Paso 3: Creación de Entidades JPA, Validaciones y Modelos/Records

En `JettraStoreExampleWeb` se combinan **entidades JPA** persistidas en el motor tri-modal de `JettraServer` con **modelos/DTOs** para el consumo de microservicios REST.

### 5.1 Entidad `User.java` (Seguridad y Control de Acceso)

Usa `@Entity`, `@Table`, `@Id` (de `PersistenceAnnotations`) y Bean Validation (`@NotNull`, `@Size`):

```java
package io.jettra.server.example.model;

import io.jettra.server.jakarta.persistence.PersistenceAnnotations.Entity;
import io.jettra.server.jakarta.persistence.PersistenceAnnotations.Id;
import io.jettra.server.jakarta.persistence.PersistenceAnnotations.Table;
import io.jettra.server.jakarta.validation.ValidationEngine.NotNull;
import io.jettra.server.jakarta.validation.ValidationEngine.Size;
import java.io.Serializable;

@Entity
@Table(name = "usuarios")
public class User implements Serializable {

    @Id
    @NotNull(message = "El nombre de usuario es obligatorio")
    @Size(min = 3, max = 30, message = "El usuario debe tener entre 3 y 30 caracteres")
    private String username;

    @NotNull(message = "La contraseña es obligatoria")
    @Size(min = 4, max = 64, message = "La contraseña debe tener al menos 4 caracteres")
    private String password;

    private String fullName;
    private String role;
    private String email;

    public User() {}

    public User(String username, String password, String fullName, String role, String email) {
        this.username = username;
        this.password = password;
        this.fullName = fullName;
        this.role = role;
        this.email = email;
    }

    // Getters y setters estándar...
}
```

### 5.2 Entidad `Product.java` (Catálogo JPA + Validaciones Numéricas)

```java
package io.jettra.server.example.model;

import io.jettra.server.jakarta.persistence.PersistenceAnnotations.Entity;
import io.jettra.server.jakarta.persistence.PersistenceAnnotations.Id;
import io.jettra.server.jakarta.persistence.PersistenceAnnotations.Table;
import io.jettra.server.jakarta.validation.ValidationEngine.Min;
import io.jettra.server.jakarta.validation.ValidationEngine.NotNull;
import io.jettra.server.jakarta.validation.ValidationEngine.Size;
import java.io.Serializable;

@Entity
@Table(name = "productos")
public class Product implements Serializable {

    @Id
    @NotNull(message = "El identificador del producto es requerido")
    private String id;

    @NotNull(message = "El nombre del producto no puede ser nulo")
    @Size(min = 2, max = 100, message = "El nombre debe tener entre 2 y 100 caracteres")
    private String name;

    private String category;

    @Min(value = 0, message = "El precio debe ser positivo")
    private double price;

    @Min(value = 0, message = "El stock debe ser cero o positivo")
    private int stock;

    public Product() {}

    public Product(String id, String name, String category, double price, int stock) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.price = price;
        this.stock = stock;
    }

    // Getters y setters estándar...
}
```

### 5.3 Modelo/DTO `Customer.java` (y uso de Java 25 `record` para DTOs Inmutables)

`Customer` representa la entidad consumida vía Eclipse MicroProfile Rest Client (con `id`, `name`, `email`, `company`, `tier`, `active` y constructor sin argumentos compatible con formularios mutables de PrimeFaces y `CompoundPropertyModel` de JettraAura).

Cuando necesite DTOs inmutables de solo lectura o intercambio directo con `JettraStoreExampleMicroservices`, puede definir `record` en Java 25 (por ejemplo, `ClienteRecord` o `FacturaRecord`):

```java
public record ClienteRecord(
        String jettraId,
        String ruc,
        String nombre,
        String email,
        String categoria,
        boolean activo
) {}
```

---

## 6. Paso 4: Capa de Persistencia, Servicios CDI y Repositorios

En `JettraStoreExampleWeb`, `JakartaContainer` provee un `EntityManagerFactory` respaldado por el motor de almacenamiento tri-modal de `JettraServer` (`OFF_HEAP`, `DISK_MEMORY` o `JVM_RAM`), más inyección de dependencias CDI (`@ApplicationScoped`, `@Inject`) y transacciones declarativas (`@Transactional`).

### 6.1 Servicio/Repositorio JPA de Productos (`ProductService.java`)

```java
package io.jettra.server.example.service;

import io.jettra.server.example.model.Product;
import io.jettra.server.jakarta.persistence.EntityManager;
import io.jettra.server.jakarta.persistence.EntityManagerFactory;
import io.jettra.server.jakarta.transaction.TransactionAnnotations.Transactional;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class ProductService {

    @Inject
    private EntityManagerFactory emf;
    private final List<String> registeredProductIds = new ArrayList<>();

    public ProductService() {}

    public ProductService(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public void initSampleCatalog() {
        EntityManager em = emf.createEntityManager();
        addProduct(em, new Product("PRD-01", "Servidor JettraEdge 1U", "Hardware", 2499.00, 15));
        addProduct(em, new Product("PRD-02", "Licencia JettraServer Enterprise", "Software", 899.00, 100));
        addProduct(em, new Product("PRD-03", "Módulo de Aceleración Off-Heap", "Add-on", 450.00, 50));
    }

    private void addProduct(EntityManager em, Product p) {
        em.persist(p);
        if (!registeredProductIds.contains(p.getId())) registeredProductIds.add(p.getId());
    }

    @Transactional
    public List<Product> listAll() {
        EntityManager em = emf.createEntityManager();
        List<Product> list = new ArrayList<>();
        for (String id : registeredProductIds) {
            Product p = em.find(Product.class, id);
            if (p != null) list.add(p);
        }
        return list;
    }

    @Transactional
    public Product save(Product p) {
        emf.createEntityManager().persist(p);
        if (!registeredProductIds.contains(p.getId())) registeredProductIds.add(p.getId());
        return p;
    }

    @Transactional
    public boolean delete(String id) {
        EntityManager em = emf.createEntityManager();
        Product p = em.find(Product.class, id);
        if (p != null) {
            em.remove(p);
            registeredProductIds.remove(id);
            return true;
        }
        return false;
    }

    public Product findById(String id) {
        return emf.createEntityManager().find(Product.class, id);
    }
}
```

### 6.2 Orquestador Remoto con Resiliencia (`CustomerClientService.java`)

`CustomerClientService` (`@ApplicationScoped`) construye el proxy `CustomerRestClient` con `RestClientBuilder`, adjunta el token Bearer obtenido por `JettraJwtAuthManager` y mantiene una caché local (`ConcurrentHashMap`) como *fallback* automático si el microservicio remoto no está disponible:

```java
@ApplicationScoped
public class CustomerClientService {

    private final CustomerRestClient restClient;
    private final JettraJwtAuthManager authManager;
    private final Map<Long, Customer> localFallbackCache = new ConcurrentHashMap<>();

    public CustomerClientService() {
        this.authManager = JettraJwtAuthManager.getInstance();
        this.restClient = RestClientBuilder.newBuilder()
                .baseUri(URI.create(resolveBackendUrl()))
                .build(CustomerRestClient.class);
        seedFallbackData();
    }

    public List<Customer> listAll() {
        String token = authManager.getBearerToken();
        try {
            List<Customer> remote = restClient.listCustomers(token);
            if (remote != null && !remote.isEmpty()) {
                remote.forEach(c -> { if (c.getId() != null) localFallbackCache.put(c.getId(), c); });
                return remote;
            }
        } catch (Exception ignored) {}
        return new ArrayList<>(localFallbackCache.values());
    }
}
```

---

## 7. Paso 5: Seguridad, Autenticación Web, `JettraSecurityDB` y `JettraJWT`

La seguridad en `JettraStoreExampleWeb` cubre **tres frentes**:

### 7.1 Autenticación de Sesión Web (`SecurityService` + `LoginBean`)

1. **`SecurityService.java`**: persiste usuarios por defecto en JPA (`admin` / `admin123` con rol `ADMIN` y `operador` / `op1234` con rol `OPERATOR`) y autentica dentro de `@Transactional`:

```java
@ApplicationScoped
public class SecurityService {

    @Inject
    private EntityManagerFactory emf;

    public void initDefaultUsers() {
        EntityManager em = emf.createEntityManager();
        if (em.find(User.class, "admin") == null) {
            em.persist(new User("admin", "admin123", "Administrador Principal", "ADMIN", "admin@jettra.io"));
        }
        if (em.find(User.class, "operador") == null) {
            em.persist(new User("operador", "op1234", "Operador de Planta", "OPERATOR", "operador@jettra.io"));
        }
    }

    @Transactional
    public Optional<User> authenticate(String username, String password) {
        if (username == null || password == null || username.isBlank() || password.isBlank()) {
            return Optional.empty();
        }
        User user = emf.createEntityManager().find(User.class, username.trim());
        return (user != null && password.equals(user.getPassword())) ? Optional.of(user) : Optional.empty();
    }
}
```

2. **`LoginBean.java`** (`@Named("loginBean")`, `@SessionScoped`): valida las restricciones `@NotNull` y `@Size` mediante `ValidationEngine.validate(this)`, delega en `securityService.authenticate(...)`, mantiene `currentUser` / `loggedIn` en sesión y redirige a `dashboard.xhtml?faces-redirect=true`.

### 7.2 Seguridad JWT Nativa de `JettraServer` (`JettraSecurityDB`)

Automáticamente disponible al iniciar `JettraServer`:
- `POST /api/auth/login` (credenciales por defecto en `JettraSecurityDB`: `admin` / `admin`).
- `GET /api/auth/me` (inspección del token Bearer).
- Administración de usuarios y roles (`/api/security/users`, `/api/security/roles`) accesible desde el panel administrativo integrado en `/swagger-ui`.

### 7.3 Autenticación Saliente hacia Microservicios (`JettraJwtAuthManager.java`)

Gestiona automáticamente el ciclo de vida del token JWT para los clientes MicroProfile Rest Client:
1. Reutiliza el token en caché si aún es válido (`isTokenValid`).
2. Si expiró o no existe, invoca `POST {backend.api.url}/api/auth/login` con las credenciales configuradas.
3. Si el backend remoto está fuera de línea en pruebas locales, firma un token de respaldo válido mediante `JettraJWT` con `backend.jwt.secret`.

---

## 8. Paso 6: Servicios RESTful y Clientes Eclipse MicroProfile Rest Client

### 8.1 Recursos REST Locales (JAX-RS en `JakartaContainer`)

Los recursos REST locales se registran en `jakarta.getRestDispatcher().registerResource(...)`:

#### `ProductResource.java` (`/api/productos`)
```java
package io.jettra.server.example.rest;

import io.jettra.server.example.model.Product;
import io.jettra.server.example.service.ProductService;
import io.jettra.server.jakarta.cdi.CdiAnnotations.Inject;
import io.jettra.server.jakarta.rest.RestAnnotations.*;
import java.util.List;
import java.util.Map;

@Path("/api/productos")
@Produces("application/json")
@Consumes("application/json")
public class ProductResource {

    @Inject
    private ProductService productService;

    public ProductResource(ProductService productService) {
        this.productService = productService;
    }

    @GET
    public List<Product> listarTodos() {
        return productService.listAll();
    }

    @GET
    @Path("/{id}")
    public Product obtenerPorId(@PathParam("id") String id) {
        return productService.findById(id);
    }

    @POST
    public Map<String, Object> crear(Product p) {
        Product saved = productService.save(p);
        return Map.of("status", "SUCCESS", "message", "Producto creado", "data", saved);
    }

    @DELETE
    @Path("/{id}")
    public Map<String, Object> eliminar(@PathParam("id") String id) {
        boolean ok = productService.delete(id);
        return Map.of("status", ok ? "SUCCESS" : "NOT_FOUND", "deletedId", id);
    }
}
```

#### `ServerInfoResource.java` (`/api/info`)
Expone metadatos del servidor, versión de JVM y métricas en vivo del motor de almacenamiento (`storageMode`, `storageRecords`, `storageMemoryUsed`, `cacheHitRate`).

### 8.2 Cliente Declarativo Eclipse MicroProfile Rest Client 3.0 (`CustomerRestClient.java`)

```java
package io.jettra.server.example.client;

import io.jettra.server.example.model.Customer;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;
import java.util.List;

@RegisterRestClient(configKey = "customer-client", baseUri = "http://localhost:8081")
@Path("/api/v1/customers")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public interface CustomerRestClient {

    @GET
    List<Customer> listCustomers(@HeaderParam("Authorization") String authHeader);

    @GET
    @Path("/{id}")
    Customer getCustomer(@HeaderParam("Authorization") String authHeader, @PathParam("id") Long id);

    @POST
    Customer createCustomer(@HeaderParam("Authorization") String authHeader, Customer customer);

    @DELETE
    @Path("/{id}")
    void deleteCustomer(@HeaderParam("Authorization") String authHeader, @PathParam("id") Long id);
}
```

El SPI `JettraRestClientBuilderResolver` -> `JettraRestClientBuilder` -> `JettraRestClientProxy` intercepta las llamadas a esta interfaz y las traduce automáticamente a peticiones `java.net.http.HttpClient` serializadas con `JettraJSON`.

---

## 9. Paso 7: Capas de Interfaz Web (PrimeFaces, JettraFlux y JettraAura)

`JettraStoreExampleWeb` demuestra cómo coexisten tres paradigmas de UI sobre el mismo contenedor CDI y servicios:

### 9.1 Jakarta Faces / PrimeFaces 16 (`bean/*`, `faces/FacesRendererServlet`, `webapp/*.xhtml`)
- Plantilla maestra `webapp/template.xhtml` (Top / Left / Center / Footer).
- Páginas `login.xhtml`, `dashboard.xhtml`, `productos.xhtml`, `clientes.xhtml` respaldadas por Managed Beans CDI (`LoginBean`, `DashboardBean`, `ProductBean`, `CustomerBean`).
- Despachadas mediante `jakarta.getServletBridge().registerServlet("/login.xhtml", facesServlet)`, `/dashboard.xhtml`, `/productos.xhtml`, `/clientes.xhtml`, `/logout`.

### 9.2 JettraFlux — UI Reactiva en Java Puro (`flux/*`)
Extiende `FluxView` y compone widgets tipados (`Card`, `Row`, `Column`, `Badge`, `Header`, `Datatable`, `Form`, `Button`) dentro de la plantilla `FluxTemplateView`, sin concatenación manual de HTML:

```java
public class CatalogoFlux extends FluxView {
    private final ProductService productService;

    public CatalogoFlux(ProductService productService) {
        this.productService = productService;
    }

    @Override
    public Widget build() {
        List<Product> currentProducts = productService.listAll();
        // Composición declarativa con Card, Row, Column, Datatable y Messages.get(...)
        ...
    }
}
```

Se registra en `App.java` con `FluxModule.attach(server).page("/flux/catalogo", "Título", () -> new FluxTemplateView(...))`.

### 9.3 JettraAura — Páginas de Componentes 1:1 HTML + Java con AJAX (`aura/*`)
Cada página `@AuraPath` (por ejemplo, `AuraCatalogPage.java` + `AuraCatalogPage.html` en `src/main/resources/io/jettra/server/example/aura/`) vincula directamente componentes Java (`AuraForm`, `AuraTextField`, `AuraDropDownChoice`, `AuraListView`, `AuraModal`, `AuraAjaxButton`, `AuraFeedbackPanel`) con su marca `aura:id` en HTML usando `CompoundPropertyModel`:

```java
@AuraPath("/aura/catalogo")
public class AuraCatalogPage extends AuraTemplatePage {

    @Inject
    private ProductService productService;

    private final Product newProduct = new Product("", "", "Hardware", 100.0, 10);

    public AuraCatalogPage() {
        AuraForm<Product> inlineForm = new AuraForm<>(
                "productForm",
                CompoundPropertyModel.of(newProduct),
                () -> saveProductModel(newProduct, false)
        );
        inlineForm.add(new AuraTextField<>("id"));
        inlineForm.add(new AuraTextField<>("name"));
        inlineForm.add(new AuraDropDownChoice<>("category", List.of("Hardware", "Software", "Redes")));
        inlineForm.add(new AuraTextField<>("price", Double.class));
        inlineForm.add(new AuraTextField<>("stock", Integer.class));
        inlineForm.add(new AuraButton("btnSaveProduct"));
        add(inlineForm);
    }
}
```

---

## 10. Paso 8: Ensamblaje Principal (`App.java`) y Swagger-UI

En `App.startApplication(ServerConfig config)` se conectan todas las capas en 7 pasos claros:

```java
JettraServer server = JettraServer.create(config);

// 1. Adjuntar Contenedor Jakarta EE (CDI, JPA, JTA, ServletBridge, RestDispatcher)
JakartaContainer jakarta = JakartaContainer.attach(server);

// 2. Inicializar servicios y registrarlos como singletons en CDI
SecurityService securityService = new SecurityService(jakarta.getEntityManagerFactory());
securityService.initDefaultUsers();
jakarta.getCdiContainer().registerSingleton(SecurityService.class, securityService);

ProductService productService = new ProductService(jakarta.getEntityManagerFactory());
productService.initSampleCatalog();
jakarta.getCdiContainer().registerSingleton(ProductService.class, productService);

CustomerClientService customerService = new CustomerClientService();
jakarta.getCdiContainer().registerSingleton(CustomerClientService.class, customerService);

// 3. Registrar Servlet PrimeFaces / Jakarta Faces
FacesRendererServlet facesServlet = new FacesRendererServlet(
        jakarta.getCdiContainer(), securityService, productService, customerService, server);
jakarta.getServletBridge().registerServlet("/", facesServlet);
jakarta.getServletBridge().registerServlet("/login.xhtml", facesServlet);
jakarta.getServletBridge().registerServlet("/dashboard.xhtml", facesServlet);
jakarta.getServletBridge().registerServlet("/productos.xhtml", facesServlet);
jakarta.getServletBridge().registerServlet("/clientes.xhtml", facesServlet);

// 4. Registrar Recursos RESTful (JAX-RS)
jakarta.getRestDispatcher().registerResource(new ProductResource(productService));
jakarta.getRestDispatcher().registerResource(new ServerInfoResource(server));

// 5. Adjuntar JettraFlux y sus vistas reactivas
FluxModule flux = FluxModule.attach(server);
flux.page("/flux/catalogo", "Catálogo JettraFlux", () -> new FluxTemplateView(..., new CatalogoFlux(productService)));
flux.page("/flux/customers", "Clientes MP-Rest Client", () -> new FluxTemplateView(..., new CustomerFluxView(customerService)));
flux.page("/flux/storage-monitor", "Monitor Almacenamiento", () -> new FluxTemplateView(..., new StorageMonitorFluxView(...)));

// 6. Exponer Swagger-UI con acreditación JWT y OpenAPI 3.0.0
flux.swagger("/swagger-ui", "WebExample - Catálogo & Microservicios API", List.of(
        ProductResource.class,
        ServerInfoResource.class
));

// 7. Adjuntar JettraAura conectado al mismo CDI
AuraModule aura = AuraModule.attach(server);
aura.getApplication().setCdiContainer(jakarta.getCdiContainer());
aura.page("/aura", AuraPortalPage.class);
aura.page("/aura/catalogo", AuraCatalogPage.class);
aura.page("/aura/customers", CustomerAuraPage.class);

server.start();
```

---

## 11. Paso 9: Pruebas con `JettraTest`, Despliegue en Docker y Validación

### 11.1 Compilación y Ejecución Local

```bash
# Compilar y empaquetar desde la raíz de JettraServerExamples
mvn -f JettraServerExamples/pom.xml clean install

# Ejecutar la aplicación web en puerto 8080 (o sobreescribir con -Dserver.port)
java --enable-preview --enable-native-access=ALL-UNNAMED \
     -Dserver.port=8080 \
     -Dstorage.mode=OFF_HEAP \
     -jar JettraStoreExampleWeb/target/JettraStoreExampleWeb-1.0.0-SNAPSHOT-uber.jar
```

### 11.2 Rutas Principales al Arrancar

| Sección | URL |
| :--- | :--- |
| **Login PrimeFaces** | `http://localhost:8080/login.xhtml` (usuarios: `admin`/`admin123`, `operador`/`op1234`) |
| **Dashboard PrimeFaces** | `http://localhost:8080/dashboard.xhtml` |
| **Catálogo JPA PrimeFaces** | `http://localhost:8080/productos.xhtml` |
| **Clientes MP Rest Client** | `http://localhost:8080/clientes.xhtml` |
| **JettraFlux (Reactivo)** | `http://localhost:8080/flux/catalogo`, `/flux/customers`, `/flux/storage-monitor`, `/flux/metrics`, `/flux/health` |
| **JettraAura (1:1 AJAX)** | `http://localhost:8080/aura`, `/aura/catalogo`, `/aura/customers`, `/aura/formulario`, `/aura/contador` |
| **API REST Local** | `http://localhost:8080/api/productos`, `http://localhost:8080/api/info` |
| **Swagger-UI & OpenAPI** | `http://localhost:8080/swagger-ui`, `http://localhost:8080/openapi.json` |
| **Salud y Métricas** | `http://localhost:8080/health`, `http://localhost:8080/metrics` |

### 11.3 Pruebas Rápidas con `curl`

```bash
# Verificar salud del servidor
curl http://localhost:8080/health

# Listar productos persistidos en JPA
curl http://localhost:8080/api/productos

# Crear un nuevo producto vía REST
curl -X POST http://localhost:8080/api/productos \
  -H "Content-Type: application/json" \
  -d '{"id":"PRD-99","name":"Nodo JettraStore Edge","category":"Hardware","price":1299.0,"stock":12}'

# Consultar telemetría y modo de almacenamiento activo
curl http://localhost:8080/api/info
```

### 11.4 Despliegue con Docker y Docker Compose

El proyecto incluye un `Dockerfile` basado en `bellsoft/liberica-runtime-container:jre-25-stream-musl` con usuario no-root (`1000:1000`), `ZGC`, *Compact Object Headers* y `HEALTHCHECK` automático en `/health`:

```bash
cd JettraStoreExampleWeb
docker compose up -d --build
docker compose ps
```

> **Nota sobre `Dockerfile`:** Si el artefacto generado por Maven se llama `JettraStoreExampleWeb-1.0.0-SNAPSHOT-uber.jar`, asegúrese de que la instrucción `COPY target/*-uber.jar /app/app.jar` en el `Dockerfile` coincida con el nombre del JAR generado.
