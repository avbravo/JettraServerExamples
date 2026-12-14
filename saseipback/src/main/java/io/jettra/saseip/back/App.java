package io.jettra.saseip.back;

import io.jettra.driver.JettraClient;
import io.jettra.driver.config.JettraClientConfig;
import io.jettra.saseip.back.config.ClusterConfigLoader;
import io.jettra.saseip.back.flux.BackupAdminFluxView;
import io.jettra.saseip.back.repository.SaseipJettraRepository;
import io.jettra.saseip.back.repository.TecnicoRestRepository;
import io.jettra.saseip.back.rest.AcuerdoResource;
import io.jettra.saseip.back.rest.CampusResource;
import io.jettra.saseip.back.rest.CategoriaEnsayoResource;
import io.jettra.saseip.back.rest.CorregimientoResource;
import io.jettra.saseip.back.rest.DepartamentResource;
import io.jettra.saseip.back.rest.DistritoResource;
import io.jettra.saseip.back.rest.InstitutionResource;
import io.jettra.saseip.back.rest.NormaEnsayoResource;
import io.jettra.saseip.back.rest.PaisResource;
import io.jettra.saseip.back.rest.ProvinciaResource;
import io.jettra.saseip.back.rest.RolePermissionResource;
import io.jettra.saseip.back.rest.SaseipCatalogResource;
import io.jettra.saseip.back.rest.SaseipOperacionesResource;
import io.jettra.saseip.back.rest.UserAccountResource;
import io.jettra.saseip.back.service.DataInitializer;
import io.jettra.saseip.back.service.DatabaseBackupService;
import io.jettra.saseip.back.service.InformeExcelService;
import io.jettra.saseip.back.service.RolePermissionService;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.server.core.JettraServer;
import io.jettra.server.core.config.ServerConfig;
import io.jettra.server.core.http.HttpFilter;
import io.jettra.server.core.security.entity.JRole;
import io.jettra.server.core.security.entity.JUser;
import io.jettra.server.flux.FluxModule;
import io.jettra.server.flux.FluxRenderer;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Aplicación principal de {@code SASEIPBACK} (Backend de Microservicios SASEIP / LSEMA - UTP Azuero).
 * <p>
 * Conecta con el clúster JettraStore vía {@link JettraClient} usando {@code cluster.config},
 * inicializa buckets/índices en {@code saseip_lsema_db}, registra {@link TecnicoRestRepository}
 * (generado en compilación por {@code @RestRepository}) y expone toda la API REST con seguridad JWT
 * y Swagger-UI en {@code /swagger-ui}.
 */
public class App {

    private static final Set<String> ADMIN_OR_LAB_ROLES = Set.of("ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO");
    private static final Set<String> ADMIN_ONLY_ROLES = Set.of("ADMIN", "ADMINISTRADOR");

    private JettraServer server;
    private JettraClient jettraClient;
    private SaseipJettraRepository repository;
    private SaseipService saseipService;
    private RolePermissionService rolePermissionService;
    private DatabaseBackupService databaseBackupService;
    private InformeExcelService informeService;
    private TecnicoRestRepository tecnicoRestRepository;

    public static void main(String[] args) {
        App app = new App();
        app.startApplication(args);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("[SASEIPBACK] Deteniendo servidor SASEIP / LSEMA...");
            app.stop();
        }));

        try {
            app.getServer().await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public synchronized void startApplication(String[] args) {
        // 1. Conectar al clúster JettraStore desde cluster.config
        JettraClientConfig clientConfig = ClusterConfigLoader.buildClientConfig();
        String database = clientConfig.getDefaultDatabase();
        this.jettraClient = JettraClient.connect(clientConfig);
        this.jettraClient.createDatabase(database);

        // 2. Configurar JettraServer y JettraSecurityDB
        ServerConfig config = ServerConfig.load();
        int activePort = findAvailablePort(config.getPort());
        config.setPort(activePort);
        this.server = JettraServer.create(config);

        // 3. Inicializar repositorio JettraStore, servicios de negocio y datos semilla
        this.repository = new SaseipJettraRepository(jettraClient, database);
        this.repository.initBucketsAndIndexes();
        this.saseipService = new SaseipService(repository);
        this.rolePermissionService = new RolePermissionService(repository);
        this.rolePermissionService.seedDefaultsIfEmpty();
        this.databaseBackupService = new DatabaseBackupService(repository, database);
        this.informeService = new InformeExcelService(repository);
        new DataInitializer(repository, saseipService, server.getSecurityService()).seedIfEmpty();

        // 4. Recurso generado en tiempo de compilación por @RestRepository
        this.tecnicoRestRepository = new TecnicoRestRepository(repository);

        int configuredNodes = Math.max(1, io.jettra.store.core.JettraConfigValidator
                .parseClusterNodes(ClusterConfigLoader.loadClusterProperties()).size());
        SaseipCatalogResource catalogResource = new SaseipCatalogResource(saseipService, databaseBackupService, database, configuredNodes);
        SaseipOperacionesResource opsResource = new SaseipOperacionesResource(saseipService, informeService);
        PaisResource paisResource = new PaisResource(saseipService);
        ProvinciaResource provinciaResource = new ProvinciaResource(saseipService);
        DistritoResource distritoResource = new DistritoResource(saseipService);
        CorregimientoResource corregimientoResource = new CorregimientoResource(saseipService);
        CategoriaEnsayoResource categoriaEnsayoResource = new CategoriaEnsayoResource(saseipService);
        NormaEnsayoResource normaEnsayoResource = new NormaEnsayoResource(saseipService);
        AcuerdoResource acuerdoResource = new AcuerdoResource(saseipService);
        InstitutionResource institutionResource = new InstitutionResource(saseipService);
        CampusResource campusResource = new CampusResource(saseipService);
        DepartamentResource departamentResource = new DepartamentResource(saseipService);
        UserAccountResource userAccountResource = new UserAccountResource(saseipService, server.getSecurityService());
        RolePermissionResource rolePermissionResource = new RolePermissionResource(rolePermissionService, repository);

        // 5. Configurar seguridad JWT y registrar rutas
        setupSecurityFilter();
        server.registerRestResource(tecnicoRestRepository);
        registerRoutes(catalogResource, opsResource, paisResource, provinciaResource, distritoResource,
                corregimientoResource, categoriaEnsayoResource, normaEnsayoResource, acuerdoResource,
                institutionResource, campusResource, departamentResource, userAccountResource, rolePermissionResource);

        // 6. Habilitar Swagger-UI interactivo con JettraFlux y OpenAPI 3.0.0
        List<Class<?>> controllers = List.of(
                TecnicoRestRepository.class,
                SaseipCatalogResource.class,
                SaseipOperacionesResource.class,
                InstitutionResource.class,
                CampusResource.class,
                DepartamentResource.class,
                UserAccountResource.class,
                RolePermissionResource.class,
                PaisResource.class,
                ProvinciaResource.class,
                DistritoResource.class,
                CorregimientoResource.class,
                CategoriaEnsayoResource.class,
                NormaEnsayoResource.class,
                AcuerdoResource.class
        );
        FluxModule.attach(server)
                .swagger("/swagger-ui", "SASEIP / LSEMA API (UTP Azuero - saseip_lsema_db)", controllers);

        // 7. RF-31: Formulario web JettraFlux integrado en saseipback para Backup en directorio y Migración (MIGRAR)
        FluxRenderer fluxRenderer = new FluxRenderer();
        server.get("/backup", (req, res) -> {
            BackupAdminFluxView view = new BackupAdminFluxView(
                    database,
                    databaseBackupService.getDefaultDirectoryDisplay(),
                    databaseBackupService.buildBackupFileName(),
                    SaseipJettraRepository.ALL_BUCKETS.size());
            res.html(fluxRenderer.render(view, "SASEIPBACK — Backup y Migración de Base de Datos"));
        });
        server.get("/backup-restore", (req, res) -> res.header("Location", "/backup").status(302).body(""));

        server.get("/", (req, res) -> res.header("Location", "/swagger-ui").status(302).body(""));
        server.get("/docs", (req, res) -> res.header("Location", "/swagger-ui").status(302).body(""));

        try {
            server.start();
            printBanner(activePort, database);
        } catch (IOException e) {
            throw new RuntimeException("Error iniciando SASEIPBACK en puerto " + activePort, e);
        }
    }

    private void setupSecurityFilter() {
        HttpFilter authFilter = (req, res, chain) -> {
            String path = req.getPath();
            String method = req.getMethod() != null ? req.getMethod().name() : "";

            // Rutas públicas y rutas gestionadas directamente por RestResourceRegistrar (/api/v1/tecnicos)
            boolean isBackupOrRestore = path.equals("/api/v1/system/backup")
                    || path.startsWith("/api/v1/system/backup/")
                    || path.equals("/api/v1/system/restore");
            boolean isPublic = !path.startsWith("/api/v1/")
                    || (path.startsWith("/api/v1/system/") && !isBackupOrRestore)
                    || path.startsWith("/api/v1/tecnicos")
                    || ("GET".equalsIgnoreCase(method) && (
                            path.equals("/api/v1/institutions")
                            || path.startsWith("/api/v1/institutions/")
                            || path.equals("/api/v1/campuses")
                            || path.startsWith("/api/v1/campuses/")
                            || path.equals("/api/v1/departaments")
                            || path.startsWith("/api/v1/departaments/")
                            || path.equals("/api/v1/normas")
                            || path.startsWith("/api/v1/normas/")
                            || path.equals("/api/v1/categorias-ensayo")
                            || path.startsWith("/api/v1/categorias-ensayo/")
                            || "/api/v1/clausulas".equals(path)));

            if (isPublic) {
                chain.doFilter(req, res);
                return;
            }

            String authHeader = req.getHeader("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                res.status(401).json(Map.of(
                        "error", "Acreditación requerida",
                        "message", "Debe proveer un token Bearer JWT válido en Authorization",
                        "status", 401
                ));
                return;
            }

            var userOpt = server.getSecurityService().validateTokenAndGetUser(authHeader);
            if (userOpt.isEmpty()) {
                res.status(401).json(Map.of("error", "Token inválido o expirado", "status", 401));
                return;
            }
            JUser user = userOpt.get();
            req.setAttribute("currentUser", user);

            // RF-25 / RF-26 / RF-27: Gestión de matriz de permisos, roles y Backup/Restore exclusiva de ADMINISTRADOR
            boolean isPermWrite = (path.equals("/api/v1/permisos")
                    || path.startsWith("/api/v1/permisos/roles")
                    || path.startsWith("/api/v1/permisos/rol/"))
                    && !"GET".equalsIgnoreCase(method);
            if ((isPermWrite || isBackupOrRestore) && !hasAnyRole(user, ADMIN_ONLY_ROLES)) {
                res.status(403).json(Map.of(
                        "error", "Permisos insuficientes",
                        "message", isBackupOrRestore
                                ? "Las operaciones de Backup y Restore están restringidas a ADMINISTRADOR"
                                : "La modificación de permisos por rol está restringida a ADMINISTRADOR",
                        "status", 403
                ));
                return;
            }

            // Privilegios administrativos estrictos: Normas, Categorías de Ensayo, Usuarios (POST/PUT/DELETE), Ajuste y Anulación
            boolean requiresAdminOrLab = ((path.startsWith("/api/v1/normas")
                            || path.startsWith("/api/v1/categorias-ensayo")
                            || path.startsWith("/api/v1/usuarios"))
                            && !"GET".equalsIgnoreCase(method))
                    || path.endsWith("/ajuste")
                    || path.endsWith("/anular");
            if (requiresAdminOrLab && !hasAnyRole(user, ADMIN_OR_LAB_ROLES)) {
                res.status(403).json(Map.of(
                        "error", "Permisos insuficientes",
                        "message", "Operación restringida a ADMINISTRADOR o JEFE_LABORATORIO",
                        "status", 403
                ));
                return;
            }

            chain.doFilter(req, res);
        };
        server.filter(authFilter);
    }

    private static boolean hasAnyRole(JUser user, Set<String> allowed) {
        if (user == null || user.jRoles() == null) return false;
        for (JRole r : user.jRoles()) {
            if (r != null && r.name() != null && allowed.contains(r.name().trim().toUpperCase())) {
                return true;
            }
        }
        return false;
    }

    private void registerRoutes(SaseipCatalogResource cat, SaseipOperacionesResource ops,
                                PaisResource pais, ProvinciaResource provincia,
                                DistritoResource distrito, CorregimientoResource corregimiento,
                                CategoriaEnsayoResource categoriaEnsayo, NormaEnsayoResource normaEnsayo,
                                AcuerdoResource acuerdo, InstitutionResource institution,
                                CampusResource campus, DepartamentResource departament,
                                UserAccountResource userAccount, RolePermissionResource rolePermission) {
        // Sistema, Backup/Restore/Migrar (.jettraback) y perfil del usuario autenticado
        server.get("/api/v1/system/ping", cat::ping);
        server.get("/api/v1/system/info", cat::info);
        server.get("/api/v1/system/backup", cat::exportBackup);
        server.get("/api/v1/system/backup/download", cat::downloadJettraback);
        server.post("/api/v1/system/backup/save", cat::createBackupOnDisk);
        server.get("/api/v1/system/backup/files", cat::listBackupFiles);
        server.post("/api/v1/system/backup/migrate", cat::migrateBackup);
        server.post("/api/v1/system/restore", cat::restoreBackup);
        server.get("/api/v1/usuario/actual", cat::currentUserProfile);

        // Gestión Granular de Permisos por Rol (RF-25 / RF-26)
        server.get("/api/v1/permisos/catalogo", rolePermission::catalog);
        server.get("/api/v1/permisos/roles", rolePermission::listRoles);
        server.post("/api/v1/permisos/roles", rolePermission::createRole);
        server.get("/api/v1/permisos/roles/{roleId}", rolePermission::getByRole);
        server.put("/api/v1/permisos/roles/{roleId}", rolePermission::saveByRole);
        server.delete("/api/v1/permisos/roles/{roleId}", rolePermission::deleteByRole);
        server.get("/api/v1/permisos/rol/{rolId}", rolePermission::getByRolRf25);
        server.put("/api/v1/permisos/rol/{rolId}", rolePermission::saveByRolRf25);
        server.delete("/api/v1/permisos/rol/{rolId}", rolePermission::deleteByRol);
        server.post("/api/v1/permisos", rolePermission::savePermissionsPost);
        server.get("/api/v1/permisos/efectivos", rolePermission::effective);

        // Estructura Institucional (RF-22): Institutions, Campuses, Departaments y Usuarios/Roles
        server.get("/api/v1/institutions", institution::list);
        server.post("/api/v1/institutions", institution::create);
        server.get("/api/v1/institutions/{id}", institution::getById);
        server.put("/api/v1/institutions/{id}", institution::update);
        server.delete("/api/v1/institutions/{id}", institution::delete);

        server.get("/api/v1/campuses", campus::list);
        server.post("/api/v1/campuses", campus::create);
        server.get("/api/v1/campuses/{id}", campus::getById);
        server.put("/api/v1/campuses/{id}", campus::update);
        server.delete("/api/v1/campuses/{id}", campus::delete);

        server.get("/api/v1/departaments", departament::list);
        server.post("/api/v1/departaments", departament::create);
        server.get("/api/v1/departaments/{id}", departament::getById);
        server.put("/api/v1/departaments/{id}", departament::update);
        server.delete("/api/v1/departaments/{id}", departament::delete);

        server.get("/api/v1/usuarios", userAccount::list);
        server.post("/api/v1/usuarios", userAccount::create);
        server.get("/api/v1/usuarios/{id}", userAccount::getById);
        server.put("/api/v1/usuarios/{id}", userAccount::update);
        server.delete("/api/v1/usuarios/{id}", userAccount::delete);

        // División Territorial: Países, Provincias, Distritos y Corregimientos
        server.get("/api/v1/paises", pais::list);
        server.post("/api/v1/paises", pais::create);
        server.get("/api/v1/paises/{id}", pais::getById);
        server.put("/api/v1/paises/{id}", pais::update);
        server.delete("/api/v1/paises/{id}", pais::delete);

        server.get("/api/v1/provincias", provincia::list);
        server.post("/api/v1/provincias", provincia::create);
        server.get("/api/v1/provincias/{id}", provincia::getById);
        server.put("/api/v1/provincias/{id}", provincia::update);
        server.delete("/api/v1/provincias/{id}", provincia::delete);

        server.get("/api/v1/distritos", distrito::list);
        server.post("/api/v1/distritos", distrito::create);
        server.get("/api/v1/distritos/{id}", distrito::getById);
        server.put("/api/v1/distritos/{id}", distrito::update);
        server.delete("/api/v1/distritos/{id}", distrito::delete);

        server.get("/api/v1/corregimientos", corregimiento::list);
        server.post("/api/v1/corregimientos", corregimiento::create);
        server.get("/api/v1/corregimientos/{id}", corregimiento::getById);
        server.put("/api/v1/corregimientos/{id}", corregimiento::update);
        server.delete("/api/v1/corregimientos/{id}", corregimiento::delete);

        // Empresas / Instituciones
        server.get("/api/v1/empresas", cat::listEmpresas);
        server.post("/api/v1/empresas", cat::createEmpresa);
        server.get("/api/v1/empresas/{id}", cat::getEmpresa);
        server.put("/api/v1/empresas/{id}", cat::updateEmpresa);
        server.delete("/api/v1/empresas/{id}", cat::deleteEmpresa);

        // Sucursales (asociadas a Empresas)
        server.get("/api/v1/sucursales", cat::listSucursales);
        server.post("/api/v1/sucursales", cat::createSucursal);
        server.get("/api/v1/sucursales/{id}", cat::getSucursal);
        server.put("/api/v1/sucursales/{id}", cat::updateSucursal);
        server.delete("/api/v1/sucursales/{id}", cat::deleteSucursal);

        // Clientes (DG-LSEMA-013)
        server.get("/api/v1/clientes", cat::listClientes);
        server.post("/api/v1/clientes", cat::createCliente);
        server.put("/api/v1/clientes/{id}/corregir-identificacion", cat::corregirIdentificacion);
        server.get("/api/v1/clientes/{id}", cat::getCliente);
        server.put("/api/v1/clientes/{id}", cat::updateCliente);
        server.delete("/api/v1/clientes/{id}", cat::deleteCliente);

        // Acuerdos con Clientes
        server.get("/api/v1/acuerdos", acuerdo::list);
        server.post("/api/v1/acuerdos", acuerdo::create);
        server.get("/api/v1/acuerdos/{id}", acuerdo::getById);
        server.put("/api/v1/acuerdos/{id}", acuerdo::update);
        server.delete("/api/v1/acuerdos/{id}", acuerdo::delete);

        // Proyectos
        server.get("/api/v1/proyectos", cat::listProyectos);
        server.get("/api/v1/proyectos/siguiente-numero", cat::nextProyectoNumero);
        server.post("/api/v1/proyectos", cat::createProyecto);
        server.put("/api/v1/proyectos/{id}", cat::updateProyecto);
        server.delete("/api/v1/proyectos/{id}", cat::deleteProyecto);

        // Categorías de Ensayo, Normas y Cláusulas
        server.get("/api/v1/categorias-ensayo", categoriaEnsayo::list);
        server.post("/api/v1/categorias-ensayo", categoriaEnsayo::create);
        server.get("/api/v1/categorias-ensayo/{id}", categoriaEnsayo::getById);
        server.put("/api/v1/categorias-ensayo/{id}", categoriaEnsayo::update);
        server.delete("/api/v1/categorias-ensayo/{id}", categoriaEnsayo::delete);

        server.get("/api/v1/normas", normaEnsayo::list);
        server.post("/api/v1/normas", normaEnsayo::create);
        server.get("/api/v1/normas/{id}", normaEnsayo::getById);
        server.put("/api/v1/normas/{id}", normaEnsayo::update);
        server.delete("/api/v1/normas/{id}", normaEnsayo::delete);
        server.get("/api/v1/clausulas", cat::listClausulas);

        // Cotizaciones (RC-LSEMA-001 / DG-LSEMA-003)
        server.get("/api/v1/cotizaciones", ops::listCotizaciones);
        server.post("/api/v1/cotizaciones", ops::createCotizacion);
        server.get("/api/v1/cotizaciones/{id}", ops::getCotizacion);

        // Órdenes de Trabajo (RC-LSEMA-002 / RA-LSEMA-018)
        server.get("/api/v1/ordenes", ops::listOrdenes);
        server.post("/api/v1/ordenes", ops::createOrden);
        server.post("/api/v1/ordenes/{id}/ajuste", ops::ajustarOrden);
        server.post("/api/v1/ordenes/{id}/anular", ops::anularOrden);
        server.get("/api/v1/ordenes/{id}", ops::getOrden);

        // Facturación Externa & Reimpresión
        server.get("/api/v1/facturas", ops::listFacturas);
        server.post("/api/v1/facturas", ops::createFactura);
        server.get("/api/v1/facturas/{id}", ops::getFactura);
        server.get("/api/v1/reimprimir/{tipo}/{numero}", ops::reimprimir);

        // Informes RA-LSEMA-0002 y Excel (.xlsx)
        server.get("/api/v1/informes/matriz-anual", ops::matrizAnual);
        server.get("/api/v1/informes/mensual", ops::reporteMensual);
        server.get("/api/v1/informes/exportar-xlsx", ops::exportarXlsx);
    }

    private void printBanner(int port, String database) {
        System.out.println("==================================================================================");
        System.out.println(" [SASEIPBACK] UTP Azuero - LSEMA | Java 25+ | DB: " + database);
        System.out.println("==================================================================================");
        System.out.println(" -> Swagger-UI (JettraFlux)     : http://localhost:" + port + "/swagger-ui");
        System.out.println(" -> Formulario Backup & MIGRAR  : http://localhost:" + port + "/backup");
        System.out.println(" -> Auth JWT (Login)            : http://localhost:" + port + "/api/auth/login");
        System.out.println(" -> Técnicos (@RestRepository)  : http://localhost:" + port + "/api/v1/tecnicos");
        System.out.println(" -> Estructura Institucional    : http://localhost:" + port + "/api/v1/institutions | /campuses | /departaments | /usuarios");
        System.out.println(" -> Empresas & Sucursales       : http://localhost:" + port + "/api/v1/empresas | /api/v1/sucursales");
        System.out.println(" -> Clientes & Acuerdos         : http://localhost:" + port + "/api/v1/clientes | /api/v1/acuerdos");
        System.out.println(" -> Proyectos                   : http://localhost:" + port + "/api/v1/proyectos");
        System.out.println(" -> Categorías & Normas ASTM    : http://localhost:" + port + "/api/v1/categorias-ensayo | /api/v1/normas");
        System.out.println(" -> Cotizaciones (RC-LSEMA-001) : http://localhost:" + port + "/api/v1/cotizaciones");
        System.out.println(" -> Órdenes (RA-LSEMA-018)      : http://localhost:" + port + "/api/v1/ordenes");
        System.out.println(" -> Facturas / Reimpresión      : http://localhost:" + port + "/api/v1/facturas");
        System.out.println(" -> Informes / Excel (.xlsx)    : http://localhost:" + port + "/api/v1/informes/matriz-anual");
        System.out.println("==================================================================================");
    }

    public synchronized void stop() {
        if (server != null) server.stop();
        if (jettraClient != null) {
            try { jettraClient.close(); } catch (Exception ignored) {}
        }
    }

    public JettraServer getServer() { return server; }
    public SaseipJettraRepository getRepository() { return repository; }
    public SaseipService getSaseipService() { return saseipService; }
    public RolePermissionService getRolePermissionService() { return rolePermissionService; }
    public InformeExcelService getInformeService() { return informeService; }
    public TecnicoRestRepository getTecnicoRestRepository() { return tecnicoRestRepository; }

    private int findAvailablePort(int preferredPort) {
        if (isPortAvailable(preferredPort)) return preferredPort;
        for (int p = preferredPort + 1; p < preferredPort + 50; p++) {
            if (isPortAvailable(p)) return p;
        }
        return preferredPort;
    }

    private boolean isPortAvailable(int port) {
        try (ServerSocket ss = new ServerSocket(port)) {
            ss.setReuseAddress(true);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
