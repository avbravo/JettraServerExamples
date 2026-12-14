package io.jettra.saseip.web;

import io.jettra.saseip.web.i18n.SaseipMessages;
import io.jettra.server.core.JettraServer;
import io.jettra.server.core.config.ServerConfig;
import io.jettra.test.annotation.AfterAll;
import io.jettra.test.annotation.BeforeAll;
import io.jettra.test.annotation.DisplayName;
import io.jettra.test.annotation.NotRequiresRunningServer;
import io.jettra.test.annotation.Test;

import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

import static io.jettra.test.core.JettraAssert.*;

@NotRequiresRunningServer
public class SaseipWebTest {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private static JettraServer mockBackend;
    private static App webApp;
    private static int webPort;

    @BeforeAll
    public static void setup() throws Exception {
        java.nio.file.Path tempDir = Files.createTempDirectory("saseip_web_test_");
        int backendPort = findFreePort();
        webPort = findFreePort();

        // Levantar backend simulado liviano con endpoints de SASEIPBACK
        ServerConfig bCfg = new ServerConfig()
                .setPort(backendPort)
                .setDataDir(tempDir.resolve("b-data").toString())
                .setSecurityDbPath(tempDir.resolve("b-sec").toString());
        mockBackend = JettraServer.create(bCfg);
        mockBackend.getSecurityService().registerUser("lsema.recepcion", "lsema2025", "cindy@utp.ac.pa", "926-0561",
                java.util.Set.of("USER", "SECRETARIA_RECEPCION"));
        mockBackend.getSecurityService().registerUser("operador2", "op2025", "op2@utp.ac.pa", "926-0563",
                java.util.Set.of("USER", "SECRETARIA_RECEPCION"));
        mockBackend.getSecurityService().registerUser("saseip.admin", "pass123", "admin@utp.ac.pa", "926-0560",
                java.util.Set.of("ADMIN", "ADMINISTRADOR"));
        mockBackend.getSecurityService().registerUser("visitante", "visita2025", "visitante@utp.ac.pa", "926-0564",
                java.util.Set.of("VISITANTE"));
        mockBackend.getSecurityService().registerUser("multi.user", "multi2025", "multi@utp.ac.pa", "926-0565",
                java.util.Set.of("ADMIN", "ADMINISTRADOR", "VISITANTE"));

        // Mock RF-26: Permisos granulares por rol
        java.util.concurrent.atomic.AtomicBoolean visitanteCanClientes = new java.util.concurrent.atomic.AtomicBoolean(false);
        mockBackend.get("/api/v1/permisos/catalogo", (req, res) -> res.json(Map.of(
                "hierarchyPolicy", "STRICT_CASCADE",
                "roles", List.of(
                        Map.of("id", "ADMINISTRADOR", "name", "ADMINISTRADOR", "description", "Acceso total"),
                        Map.of("id", "VISITANTE", "name", "VISITANTE", "description", "Solo consulta")
                ),
                "menus", List.of(
                        Map.of("menuCode", "MENU_OPERACION_LSEMA", "groupKey", "general", "label", "MENU OPERACION LSEMA",
                                "submenus", List.of(
                                        Map.of("submenuCode", "SUBMENU_CLIENTES", "menuCode", "MENU_OPERACION_LSEMA", "label", "Clientes", "route", "/clientes", "formCode", "clientes")
                                )),
                        Map.of("menuCode", "MENU_GEOGRAFIA", "groupKey", "geografia", "label", "MENU GEOGRAFIA",
                                "submenus", List.of(
                                        Map.of("submenuCode", "SUBMENU_PAISES", "menuCode", "MENU_GEOGRAFIA", "label", "Países", "route", "/paises", "formCode", "paises")
                                ))
                ),
                "forms", List.of(
                        Map.of("formCode", "clientes", "menuCode", "MENU_OPERACION_LSEMA", "submenuCode", "SUBMENU_CLIENTES", "label", "Clientes", "route", "/clientes", "supportsCrud", true),
                        Map.of("formCode", "paises", "menuCode", "MENU_GEOGRAFIA", "submenuCode", "SUBMENU_PAISES", "label", "Países", "route", "/paises", "supportsCrud", true)
                )
        )));
        mockBackend.get("/api/v1/permisos/roles/{roleId}", (req, res) -> {
            String rid = req.getPathParam("roleId");
            boolean allowCli = !"VISITANTE".equalsIgnoreCase(rid) || visitanteCanClientes.get();
            res.json(Map.of(
                    "roleId", rid, "roleName", rid,
                    "menus", List.of(
                            Map.of("menuCode", "MENU_OPERACION_LSEMA", "menuAccess", allowCli),
                            Map.of("menuCode", "MENU_GEOGRAFIA", "menuAccess", true)
                    ),
                    "submenus", List.of(
                            Map.of("submenuCode", "SUBMENU_CLIENTES", "menuCode", "MENU_OPERACION_LSEMA", "submenuAccess", allowCli),
                            Map.of("submenuCode", "SUBMENU_PAISES", "menuCode", "MENU_GEOGRAFIA", "submenuAccess", true)
                    ),
                    "forms", List.of(
                            Map.of("formCode", "clientes", "menuCode", "MENU_OPERACION_LSEMA", "submenuCode", "SUBMENU_CLIENTES",
                                    "canRead", allowCli, "canCreate", allowCli, "canEdit", false, "canDelete", false),
                            Map.of("formCode", "paises", "menuCode", "MENU_GEOGRAFIA", "submenuCode", "SUBMENU_PAISES",
                                    "canRead", true, "canCreate", false, "canEdit", false, "canDelete", false)
                    )
            ));
        });
        mockBackend.put("/api/v1/permisos/roles/{roleId}", (req, res) -> {
            String rid = req.getPathParam("roleId");
            String body = req.getBodyAsString();
            if ("VISITANTE".equalsIgnoreCase(rid) && body.contains("\"MENU_OPERACION_LSEMA\"") && body.contains("\"menuAccess\":true")) {
                visitanteCanClientes.set(true);
            }
            res.json(Map.of("roleId", rid, "updated", true));
        });
        mockBackend.get("/api/v1/permisos/efectivos", (req, res) -> {
            String auth = req.getHeader("Authorization");
            String uname = mockBackend.getSecurityService().validateTokenAndGetUser(auth)
                    .map(u -> u.username()).orElse("");
            String activeRole = req.getQueryParam("activeRole");
            boolean effectiveVisitante = "visitante".equalsIgnoreCase(uname)
                    || ("multi.user".equalsIgnoreCase(uname) && "VISITANTE".equalsIgnoreCase(activeRole));
            if (!effectiveVisitante) {
                res.json(Map.of()); // fallback allowAll para operadores existentes y ADMINISTRADOR
                return;
            }
            boolean allowCli = visitanteCanClientes.get();
            res.json(Map.of(
                    "username", uname,
                    "roles", List.of("VISITANTE"),
                    "activeRole", "VISITANTE",
                    "superAdmin", false,
                    "hierarchyPolicy", "STRICT_CASCADE",
                    "menuAccess", Map.of(
                            "MENU_ORGANIZACION", false,
                            "MENU_OPERACION_LSEMA", allowCli,
                            "MENU_GEOGRAFIA", true,
                            "MENU_CENTRO_EI", false,
                            "MENU_INFORMES", true,
                            "MENU_BACKEND", false
                    ),
                    "submenuAccess", Map.of(
                            "SUBMENU_CLIENTES", allowCli,
                            "SUBMENU_PAISES", true,
                            "SUBMENU_INFORMES", true,
                            "SUBMENU_BACKUP", false,
                            "SUBMENU_RESTORE", false
                    ),
                    "formPermissions", Map.of(
                            "clientes", Map.of("canRead", allowCli, "canCreate", allowCli, "canEdit", false, "canDelete", false),
                            "paises", Map.of("canRead", true, "canCreate", false, "canEdit", false, "canDelete", false),
                            "informes", Map.of("canRead", true, "canCreate", false, "canEdit", false, "canDelete", false),
                            "permisos", Map.of("canRead", false, "canCreate", false, "canEdit", false, "canDelete", false),
                            "backup", Map.of("canRead", false, "canCreate", false, "canEdit", false, "canDelete", false),
                            "restore", Map.of("canRead", false, "canCreate", false, "canEdit", false, "canDelete", false),
                            "jwt-status", Map.of("canRead", false, "canCreate", false, "canEdit", false, "canDelete", false)
                    )
            ));
        });
        mockBackend.get("/api/v1/system/ping", (req, res) -> res.json(Map.of(
                "status", "UP", "database", "saseip_lsema_db", "serverTimeUtc5", "2026-12-09 14:45:00 UTC-5")));
        mockBackend.get("/api/v1/system/backup", (req, res) -> {
            String auth = req.getHeader("Authorization");
            String uname = mockBackend.getSecurityService().validateTokenAndGetUser(auth)
                    .map(u -> u.username()).orElse("admin");
            res.json(Map.of(
                    "format", "SASEIP_JETTRASTORE_BACKUP",
                    "version", "1.0",
                    "database", "saseip_lsema_db",
                    "exportedAt", "2026-12-14T12:00:00",
                    "exportedBy", uname,
                    "bucketCount", 2,
                    "totalRecords", 3,
                    "countsByBucket", Map.of("clientes", 2, "paises", 1),
                    "buckets", Map.of(
                            "clientes", List.of(Map.of("id", "CLI-01", "nombreORazonSocial", "Instel Ing S.A.")),
                            "paises", List.of(Map.of("id", "PAIS-PA", "codigoIso", "PA", "nombre", "Panamá"))
                    )
            ));
        });
        mockBackend.get("/api/v1/system/backup/download", (req, res) -> {
            byte[] mockJettraback = "JTBK0001mockgzipdata".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            res.header("Content-Type", "application/x-jettraback")
                    .header("Content-Disposition", "attachment; filename=\"saseip_lsema_db20261214151500.jettraback\"")
                    .header("X-Jettraback-Filename", "saseip_lsema_db20261214151500.jettraback")
                    .header("X-Jettraback-Saved-Percent", "82.5")
                    .body(mockJettraback);
        });
        mockBackend.post("/api/v1/system/backup/save", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String dir = body != null && body.get("directory") != null ? String.valueOf(body.get("directory")) : "~/saseip-backups";
            res.status(201).json(Map.ofEntries(
                    Map.entry("ok", true),
                    Map.entry("format", "JETTRABACK_V1"),
                    Map.entry("database", "saseip_lsema_db"),
                    Map.entry("fileName", "saseip_lsema_db20261214151500.jettraback"),
                    Map.entry("directory", dir),
                    Map.entry("fullPath", dir + "/saseip_lsema_db20261214151500.jettraback"),
                    Map.entry("bucketCount", 2),
                    Map.entry("totalRecords", 3),
                    Map.entry("sizeBytes", 142),
                    Map.entry("rawJsonBytes", 812),
                    Map.entry("spaceSavedPercent", 82.5)
            ));
        });
        mockBackend.post("/api/v1/system/backup/migrate", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String fn = body != null && body.get("fileName") != null ? String.valueOf(body.get("fileName")) : "";
            if (!fn.isBlank() && !fn.toLowerCase().endsWith(".jettraback")) {
                res.status(400).json(Map.of("error", "Solo se permiten archivos .jettraback", "status", 400));
                return;
            }
            String mode = body != null && body.get("mode") != null ? String.valueOf(body.get("mode")) : "MERGE";
            res.json(Map.of(
                    "ok", true,
                    "restored", true,
                    "migrated", true,
                    "format", "JETTRABACK_V1",
                    "mode", mode,
                    "restoredBuckets", 2,
                    "restoredRecords", 3
            ));
        });
        mockBackend.post("/api/v1/system/restore", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String mode = body != null && body.get("mode") != null ? String.valueOf(body.get("mode")) : "MERGE";
            res.json(Map.of(
                    "restored", true,
                    "mode", mode,
                    "restoredBuckets", 2,
                    "restoredRecords", 3
            ));
        });
        mockBackend.get("/api/v1/usuario/actual", (req, res) -> {
            String auth = req.getHeader("Authorization");
            String uname = mockBackend.getSecurityService().validateTokenAndGetUser(auth)
                    .map(u -> u.username()).orElse("operador");
            String full = switch (uname) {
                case "saseip.admin" -> "Administrador SASEIP";
                case "lsema.recepcion" -> "Cindy Santamaría";
                case "operador2" -> "Roger Rodríguez";
                case "multi.user" -> "Usuario Multi Rol";
                default -> uname;
            };
            if ("multi.user".equalsIgnoreCase(uname)) {
                res.json(Map.of(
                        "username", uname,
                        "nombreCompleto", full,
                        "roles", List.of("ADMINISTRADOR", "VISITANTE"),
                        "institutionIds", List.of("INST-UTP"),
                        "campusIds", List.of("CAMP-AZUERO", "CAMP-VERAGUAS"),
                        "departamentIds", List.of("DEPT-AZUERO-LSEMA", "DEPT-VERAGUAS-FATLAB"),
                        "roleAssignments", List.of(
                                Map.of(
                                        "institutionId", "INST-UTP", "institutionCode", "UTP",
                                        "campusId", "CAMP-AZUERO", "campusName", "Azuero",
                                        "departamentId", "DEPT-AZUERO-LSEMA", "departamentName", "LSEMA",
                                        "role", "ADMINISTRADOR",
                                        "label", "UTP — Azuero — LSEMA — ADMINISTRADOR"),
                                Map.of(
                                        "institutionId", "INST-UTP", "institutionCode", "UTP",
                                        "campusId", "CAMP-VERAGUAS", "campusName", "Veraguas",
                                        "departamentId", "DEPT-VERAGUAS-FATLAB", "departamentName", "FATLAB",
                                        "role", "VISITANTE",
                                        "label", "UTP — Veraguas — FATLAB — VISITANTE")
                        )
                ));
            } else {
                res.json(Map.of("username", uname, "nombreCompleto", full));
            }
        });
        mockBackend.get("/api/v1/system/info", (req, res) -> res.json(Map.of(
                "clientesCount", 2, "proyectosCount", 2, "tecnicosCount", 4,
                "normasCount", 10, "cotizacionesCount", 1, "ordenesCount", 1, "facturasCount", 1)));

        // Mock RF-22: Institutions, Campuses, Departaments y Usuarios
        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockInstitutions = new java.util.concurrent.ConcurrentHashMap<>();
        mockInstitutions.put("INST-UTP", new java.util.LinkedHashMap<>(Map.of(
                "id", "INST-UTP", "code", "UTP", "name", "Universidad Tecnológica de Panamá",
                "ruc", "8-NT-1-12515", "dv", "59", "address", "Campus Víctor Levi Sasso", "active", true)));
        mockBackend.get("/api/v1/institutions", (req, res) -> res.json(mockInstitutions.values().stream()
                .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id")))).toList()));
        mockBackend.get("/api/v1/institutions/{id}", (req, res) -> {
            Map<String, Object> it = mockInstitutions.get(req.getPathParam("id"));
            if (it != null) res.json(it); else res.status(404).json(Map.of("error", "No encontrada"));
        });
        mockBackend.post("/api/v1/institutions", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "INST-" + (mockInstitutions.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            mockInstitutions.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.put("/api/v1/institutions/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> updated = new java.util.LinkedHashMap<>();
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            mockInstitutions.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/institutions/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockInstitutions.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrada"));
        });

        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockCampuses = new java.util.concurrent.ConcurrentHashMap<>();
        mockCampuses.put("CAMP-AZUERO", new java.util.LinkedHashMap<>(Map.of(
                "id", "CAMP-AZUERO", "institutionId", "INST-UTP", "code", "AZUERO", "name", "Azuero", "province", "Los Santos", "active", true)));
        mockCampuses.put("CAMP-VERAGUAS", new java.util.LinkedHashMap<>(Map.of(
                "id", "CAMP-VERAGUAS", "institutionId", "INST-UTP", "code", "VERAGUAS", "name", "Veraguas", "province", "Veraguas", "active", true)));
        mockBackend.get("/api/v1/campuses", (req, res) -> {
            String iid = req.getQueryParam("institutionId");
            res.json(mockCampuses.values().stream()
                    .filter(c -> iid == null || iid.isBlank() || iid.equalsIgnoreCase(String.valueOf(c.get("institutionId"))))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id")))).toList());
        });
        mockBackend.get("/api/v1/campuses/{id}", (req, res) -> {
            Map<String, Object> c = mockCampuses.get(req.getPathParam("id"));
            if (c != null) res.json(c); else res.status(404).json(Map.of("error", "No encontrado"));
        });
        mockBackend.post("/api/v1/campuses", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "CAMP-" + (mockCampuses.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            mockCampuses.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.delete("/api/v1/campuses/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockCampuses.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrado"));
        });

        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockDepartaments = new java.util.concurrent.ConcurrentHashMap<>();
        mockDepartaments.put("DEPT-AZUERO-LSEMA", new java.util.LinkedHashMap<>(Map.of(
                "id", "DEPT-AZUERO-LSEMA", "institutionId", "INST-UTP", "campusId", "CAMP-AZUERO", "code", "LSEMA", "name", "LSEMA", "description", "Lab Azuero", "active", true)));
        mockDepartaments.put("DEPT-AZUERO-TALLER", new java.util.LinkedHashMap<>(Map.of(
                "id", "DEPT-AZUERO-TALLER", "institutionId", "INST-UTP", "campusId", "CAMP-AZUERO", "code", "TALLER_PROD", "name", "TALLER DE PRODUCCION", "description", "Taller Azuero", "active", true)));
        mockDepartaments.put("DEPT-AZUERO-FATLAB", new java.util.LinkedHashMap<>(Map.of(
                "id", "DEPT-AZUERO-FATLAB", "institutionId", "INST-UTP", "campusId", "CAMP-AZUERO", "code", "FATLAB_AZ", "name", "FATLAB", "description", "FATLAB Azuero", "active", true)));
        mockDepartaments.put("DEPT-VERAGUAS-FATLAB", new java.util.LinkedHashMap<>(Map.of(
                "id", "DEPT-VERAGUAS-FATLAB", "institutionId", "INST-UTP", "campusId", "CAMP-VERAGUAS", "code", "FATLAB_VER", "name", "FATLAB", "description", "FATLAB Veraguas", "active", true)));
        mockBackend.get("/api/v1/departaments", (req, res) -> {
            String iid = req.getQueryParam("institutionId");
            String cid = req.getQueryParam("campusId");
            res.json(mockDepartaments.values().stream()
                    .filter(d -> iid == null || iid.isBlank() || iid.equalsIgnoreCase(String.valueOf(d.get("institutionId"))))
                    .filter(d -> cid == null || cid.isBlank() || cid.equalsIgnoreCase(String.valueOf(d.get("campusId"))))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id")))).toList());
        });
        mockBackend.get("/api/v1/departaments/{id}", (req, res) -> {
            Map<String, Object> d = mockDepartaments.get(req.getPathParam("id"));
            if (d != null) res.json(d); else res.status(404).json(Map.of("error", "No encontrado"));
        });
        mockBackend.post("/api/v1/departaments", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "DEPT-" + (mockDepartaments.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            mockDepartaments.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.delete("/api/v1/departaments/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockDepartaments.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrado"));
        });

        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockUsuarios = new java.util.concurrent.ConcurrentHashMap<>();
        mockUsuarios.put("UACC-ADMIN", new java.util.LinkedHashMap<>(Map.of(
                "id", "UACC-ADMIN", "username", "saseip.admin", "fullName", "Administrador SASEIP",
                "email", "admin@utp.ac.pa", "phone", "926-0560",
                "roles", List.of("ADMINISTRADOR"),
                "institutionIds", List.of("INST-UTP"),
                "campusIds", List.of("CAMP-AZUERO", "CAMP-VERAGUAS"),
                "departamentIds", List.of("DEPT-AZUERO-LSEMA", "DEPT-VERAGUAS-FATLAB"),
                "active", true)));
        mockBackend.get("/api/v1/usuarios", (req, res) -> res.json(mockUsuarios.values().stream()
                .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id")))).toList()));
        mockBackend.post("/api/v1/usuarios", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "UACC-" + (mockUsuarios.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            mockUsuarios.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.delete("/api/v1/usuarios/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockUsuarios.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrado"));
        });
        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockEmpresas = new java.util.concurrent.ConcurrentHashMap<>();
        mockEmpresas.put("EMP-01", new java.util.LinkedHashMap<>(Map.of(
                "id", "EMP-01", "nombre", "Universidad Tecnológica de Panamá", "siglas", "UTP",
                "ruc", "8-NT-1-12515", "dv", "59", "direccionSedeCentral", "Campus Víctor Levi Sasso")));
        for (int i = 2; i <= 7; i++) {
            String eid = String.format("EMP-%02d", i);
            mockEmpresas.put(eid, new java.util.LinkedHashMap<>(Map.of(
                    "id", eid, "nombre", "Empresa Paginada " + i, "siglas", "EMP" + i,
                    "ruc", "15500000" + i, "dv", "0", "direccionSedeCentral", "Ciudad de Panamá")));
        }
        mockBackend.get("/api/v1/empresas", (req, res) -> {
            String q = req.getQueryParam("q");
            res.json(mockEmpresas.values().stream()
                    .filter(e -> q == null || q.isBlank()
                            || String.valueOf(e.getOrDefault("nombre", "")).toLowerCase().contains(q.toLowerCase())
                            || String.valueOf(e.getOrDefault("siglas", "")).toLowerCase().contains(q.toLowerCase()))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id"))))
                    .toList());
        });
        mockBackend.get("/api/v1/empresas/{id}", (req, res) -> {
            Map<String, Object> e = mockEmpresas.get(req.getPathParam("id"));
            if (e != null) res.json(e);
            else res.status(404).json(Map.of("error", "No encontrada"));
        });
        mockBackend.post("/api/v1/empresas", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "EMP-NEW-" + (mockEmpresas.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            mockEmpresas.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.put("/api/v1/empresas/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> updated = new java.util.LinkedHashMap<>();
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            mockEmpresas.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/empresas/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockEmpresas.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrada"));
        });

        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockSucursales = new java.util.concurrent.ConcurrentHashMap<>();
        mockSucursales.put("SUC-01", new java.util.LinkedHashMap<>(Map.of(
                "id", "SUC-01", "empresaId", "EMP-01", "nombreSede", "Centro Regional de Azuero",
                "codigoCentro", "CRA-01", "provincia", "Los Santos", "direccion", "Vía Las Tablas", "telefono", "926-0561")));
        for (int i = 2; i <= 7; i++) {
            String sid = String.format("SUC-%02d", i);
            mockSucursales.put(sid, new java.util.LinkedHashMap<>(Map.of(
                    "id", sid, "empresaId", i % 2 == 0 ? "EMP-02" : "EMP-01", "nombreSede", "Sucursal Paginada " + i,
                    "codigoCentro", "SUC-0" + i, "provincia", "Herrera", "direccion", "Chitré", "telefono", "996-100" + i)));
        }
        mockBackend.get("/api/v1/sucursales", (req, res) -> {
            String eid = req.getQueryParam("empresaId");
            String q = req.getQueryParam("q");
            res.json(mockSucursales.values().stream()
                    .filter(s -> eid == null || eid.isBlank() || eid.equals(String.valueOf(s.get("empresaId"))))
                    .filter(s -> q == null || q.isBlank()
                            || String.valueOf(s.getOrDefault("nombreSede", "")).toLowerCase().contains(q.toLowerCase()))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id"))))
                    .toList());
        });
        mockBackend.get("/api/v1/sucursales/{id}", (req, res) -> {
            Map<String, Object> s = mockSucursales.get(req.getPathParam("id"));
            if (s != null) res.json(s);
            else res.status(404).json(Map.of("error", "No encontrada"));
        });
        mockBackend.post("/api/v1/sucursales", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "SUC-NEW-" + (mockSucursales.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            mockSucursales.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.put("/api/v1/sucursales/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> updated = new java.util.LinkedHashMap<>();
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            mockSucursales.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/sucursales/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockSucursales.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrada"));
        });

        // Mock División Territorial: Países, Provincias, Distritos y Corregimientos
        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockPaises = new java.util.concurrent.ConcurrentHashMap<>();
        mockPaises.put("PAIS-PA", new java.util.LinkedHashMap<>(Map.of(
                "id", "PAIS-PA", "codigoIso", "PA", "nombre", "Panamá", "codigoTelefonico", "+507", "activo", true)));
        mockBackend.get("/api/v1/paises", (req, res) -> {
            String q = req.getQueryParam("q");
            res.json(mockPaises.values().stream()
                    .filter(p -> q == null || q.isBlank()
                            || String.valueOf(p.getOrDefault("nombre", "")).toLowerCase().contains(q.toLowerCase()))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id"))))
                    .toList());
        });
        mockBackend.get("/api/v1/paises/{id}", (req, res) -> {
            Map<String, Object> p = mockPaises.get(req.getPathParam("id"));
            if (p != null) res.json(p); else res.status(404).json(Map.of("error", "No encontrado"));
        });
        mockBackend.post("/api/v1/paises", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "PAIS-" + (mockPaises.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            mockPaises.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.put("/api/v1/paises/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> updated = new java.util.LinkedHashMap<>();
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            mockPaises.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/paises/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockPaises.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrado"));
        });

        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockProvincias = new java.util.concurrent.ConcurrentHashMap<>();
        mockProvincias.put("PROV-LS", new java.util.LinkedHashMap<>(Map.of(
                "id", "PROV-LS", "paisId", "PAIS-PA", "codigo", "07", "nombre", "Los Santos", "activo", true)));
        mockBackend.get("/api/v1/provincias", (req, res) -> {
            String pid = req.getQueryParam("paisId");
            String q = req.getQueryParam("q");
            res.json(mockProvincias.values().stream()
                    .filter(p -> pid == null || pid.isBlank() || pid.equals(String.valueOf(p.get("paisId"))))
                    .filter(p -> q == null || q.isBlank()
                            || String.valueOf(p.getOrDefault("nombre", "")).toLowerCase().contains(q.toLowerCase()))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id"))))
                    .toList());
        });
        mockBackend.get("/api/v1/provincias/{id}", (req, res) -> {
            Map<String, Object> p = mockProvincias.get(req.getPathParam("id"));
            if (p != null) res.json(p); else res.status(404).json(Map.of("error", "No encontrada"));
        });
        mockBackend.post("/api/v1/provincias", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "PROV-" + (mockProvincias.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            mockProvincias.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.put("/api/v1/provincias/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> updated = new java.util.LinkedHashMap<>();
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            mockProvincias.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/provincias/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockProvincias.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrada"));
        });

        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockDistritos = new java.util.concurrent.ConcurrentHashMap<>();
        mockDistritos.put("DIST-LT", new java.util.LinkedHashMap<>(Map.of(
                "id", "DIST-LT", "provinciaId", "PROV-LS", "codigo", "0702", "nombre", "Las Tablas", "activo", true)));
        mockBackend.get("/api/v1/distritos", (req, res) -> {
            String prid = req.getQueryParam("provinciaId");
            String q = req.getQueryParam("q");
            res.json(mockDistritos.values().stream()
                    .filter(d -> prid == null || prid.isBlank() || prid.equals(String.valueOf(d.get("provinciaId"))))
                    .filter(d -> q == null || q.isBlank()
                            || String.valueOf(d.getOrDefault("nombre", "")).toLowerCase().contains(q.toLowerCase()))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id"))))
                    .toList());
        });
        mockBackend.get("/api/v1/distritos/{id}", (req, res) -> {
            Map<String, Object> d = mockDistritos.get(req.getPathParam("id"));
            if (d != null) res.json(d); else res.status(404).json(Map.of("error", "No encontrado"));
        });
        mockBackend.post("/api/v1/distritos", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "DIST-" + (mockDistritos.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            mockDistritos.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.put("/api/v1/distritos/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> updated = new java.util.LinkedHashMap<>();
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            mockDistritos.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/distritos/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockDistritos.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrado"));
        });

        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockCorregimientos = new java.util.concurrent.ConcurrentHashMap<>();
        mockCorregimientos.put("CORR-LTC", new java.util.LinkedHashMap<>(Map.of(
                "id", "CORR-LTC", "distritoId", "DIST-LT", "codigo", "070201", "nombre", "Las Tablas Cabecera", "activo", true)));
        mockBackend.get("/api/v1/corregimientos", (req, res) -> {
            String did = req.getQueryParam("distritoId");
            String q = req.getQueryParam("q");
            res.json(mockCorregimientos.values().stream()
                    .filter(c -> did == null || did.isBlank() || did.equals(String.valueOf(c.get("distritoId"))))
                    .filter(c -> q == null || q.isBlank()
                            || String.valueOf(c.getOrDefault("nombre", "")).toLowerCase().contains(q.toLowerCase()))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id"))))
                    .toList());
        });
        mockBackend.get("/api/v1/corregimientos/{id}", (req, res) -> {
            Map<String, Object> c = mockCorregimientos.get(req.getPathParam("id"));
            if (c != null) res.json(c); else res.status(404).json(Map.of("error", "No encontrado"));
        });
        mockBackend.post("/api/v1/corregimientos", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "CORR-" + (mockCorregimientos.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            mockCorregimientos.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.put("/api/v1/corregimientos/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> updated = new java.util.LinkedHashMap<>();
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            mockCorregimientos.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/corregimientos/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockCorregimientos.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrado"));
        });

        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockClientes = new java.util.concurrent.ConcurrentHashMap<>();
        mockClientes.put("CLI-01", new java.util.LinkedHashMap<>(Map.of(
                "id", "CLI-01", "empresaId", "EMP-01", "sucursalId", "SUC-01",
                "tipoCliente", "JURIDICO", "identificacion", "155650059-2-2017",
                "digitoVerificador", "25", "nombreORazonSocial", "Instel Ing S.A.",
                "correoElectronico", "proyectos@insteling.pa", "telefono", "994-1001", "direccionCompleta", "Las Tablas")));
        for (int i = 2; i <= 12; i++) {
            String cid = String.format("CLI-%02d", i);
            mockClientes.put(cid, new java.util.LinkedHashMap<>(Map.of(
                    "id", cid, "tipoCliente", "NATURAL",
                    "identificacion", "7-700-" + String.format("%04d", i),
                    "digitoVerificador", "0", "nombreORazonSocial", "Cliente Paginado " + i,
                    "apellido", "Pérez",
                    "correoElectronico", "cliente" + i + "@lsema.utp.pa",
                    "telefono", "6600-00" + String.format("%02d", i), "direccionCompleta", "Chitré")));
        }
        mockBackend.get("/api/v1/clientes", (req, res) -> {
            String q = req.getQueryParam("q");
            List<Map<String, Object>> ordered = mockClientes.values().stream()
                    .filter(c -> q == null || q.isBlank()
                            || String.valueOf(c.getOrDefault("nombreORazonSocial", "")).toLowerCase().contains(q.toLowerCase())
                            || String.valueOf(c.getOrDefault("identificacion", "")).toLowerCase().contains(q.toLowerCase()))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id"))))
                    .toList();
            res.json(ordered);
        });
        mockBackend.get("/api/v1/clientes/{id}", (req, res) -> {
            Map<String, Object> c = mockClientes.get(req.getPathParam("id"));
            if (c != null) res.json(c);
            else res.status(404).json(Map.of("error", "No encontrado"));
        });
        mockBackend.put("/api/v1/clientes/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> updated = new java.util.LinkedHashMap<>();
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            mockClientes.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/clientes/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            boolean removed = mockClientes.remove(id) != null;
            if (removed) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrado"));
        });
        mockBackend.get("/api/v1/ordenes", (req, res) -> res.json(List.of()));
        mockBackend.get("/api/v1/facturas", (req, res) -> res.json(List.of()));
        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockAcuerdos = new java.util.concurrent.ConcurrentHashMap<>();
        mockAcuerdos.put("ACU-01", new java.util.LinkedHashMap<>(Map.of(
                "id", "ACU-01", "acuerdo", "ACU-2026-001", "clienteId", "CLI-01",
                "cliente", mockClientes.get("CLI-01"),
                "descripcion", "Convenio Marco de Ensayos de Concreto", "monto", 8500.00,
                "fechainicio", "2026-01-01", "fechafin", "2026-12-31")));
        for (int i = 2; i <= 7; i++) {
            String aid = String.format("ACU-%02d", i);
            String cid = i % 2 == 0 ? "CLI-02" : "CLI-01";
            mockAcuerdos.put(aid, new java.util.LinkedHashMap<>(Map.of(
                    "id", aid, "acuerdo", String.format("ACU-2026-%03d", i), "clienteId", cid,
                    "cliente", mockClientes.get(cid),
                    "descripcion", "Acuerdo Paginado " + i, "monto", 1000.00 * i,
                    "fechainicio", "2026-01-01", "fechafin", "2026-12-31")));
        }
        mockBackend.get("/api/v1/acuerdos", (req, res) -> {
            String cid = req.getQueryParam("clienteId");
            String q = req.getQueryParam("q");
            res.json(mockAcuerdos.values().stream()
                    .filter(a -> cid == null || cid.isBlank() || cid.equals(String.valueOf(a.get("clienteId"))))
                    .filter(a -> q == null || q.isBlank()
                            || String.valueOf(a.getOrDefault("acuerdo", "")).toLowerCase().contains(q.toLowerCase())
                            || String.valueOf(a.getOrDefault("descripcion", "")).toLowerCase().contains(q.toLowerCase()))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id"))))
                    .toList());
        });
        mockBackend.get("/api/v1/acuerdos/{id}", (req, res) -> {
            Map<String, Object> a = mockAcuerdos.get(req.getPathParam("id"));
            if (a != null) res.json(a); else res.status(404).json(Map.of("error", "No encontrado"));
        });
        mockBackend.post("/api/v1/acuerdos", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "ACU-NEW-" + (mockAcuerdos.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            String cid = String.valueOf(created.getOrDefault("clienteId", "CLI-01"));
            if (mockClientes.containsKey(cid)) created.put("cliente", mockClientes.get(cid));
            mockAcuerdos.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.put("/api/v1/acuerdos/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> updated = new java.util.LinkedHashMap<>();
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            String cid = String.valueOf(updated.getOrDefault("clienteId", "CLI-01"));
            if (mockClientes.containsKey(cid)) updated.put("cliente", mockClientes.get(cid));
            mockAcuerdos.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/acuerdos/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockAcuerdos.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrado"));
        });

        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockProyectos = new java.util.concurrent.ConcurrentHashMap<>();
        mockProyectos.put("PRY-01", new java.util.LinkedHashMap<>(Map.of(
                "id", "PRY-01", "clienteId", "CLI-01", "numeroSecuencial", 1,
                "codigoProyecto", "PRY-0001", "nombreProyecto", "Sub Estación Las Tablas",
                "direccionUbicacion", "Las Tablas", "telefono", "994-1001",
                "email", "obra.lt@insteling.pa",
                "representante", Map.of(
                        "nombreCompleto", "Ing. Sheila Vargas",
                        "identificacion", "7-711-2348",
                        "digitoVerificador", "42",
                        "telefono", "6677-8375"))));
        for (int i = 2; i <= 7; i++) {
            String pid = String.format("PRY-%02d", i);
            mockProyectos.put(pid, new java.util.LinkedHashMap<>(Map.of(
                    "id", pid, "clienteId", i % 2 == 0 ? "CLI-02" : "CLI-01", "numeroSecuencial", i,
                    "codigoProyecto", String.format("PRY-%04d", i), "nombreProyecto", "Obra Paginada " + i,
                    "direccionUbicacion", "Chitré", "telefono", "996-000" + i)));
        }
        mockBackend.get("/api/v1/proyectos", (req, res) -> {
            String cid = req.getQueryParam("clienteId");
            List<Map<String, Object>> list = mockProyectos.values().stream()
                    .filter(p -> cid == null || cid.isBlank() || cid.equals(String.valueOf(p.get("clienteId"))))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id"))))
                    .toList();
            res.json(list);
        });
        mockBackend.put("/api/v1/proyectos/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> existing = mockProyectos.getOrDefault(id, new java.util.LinkedHashMap<>());
            Map<String, Object> updated = new java.util.LinkedHashMap<>(existing);
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            mockProyectos.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/proyectos/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockProyectos.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrado"));
        });

        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockTecnicos = new java.util.concurrent.ConcurrentHashMap<>();
        mockTecnicos.put("TEC-01", new java.util.LinkedHashMap<>(Map.of(
                "id", "TEC-01", "cedula", "7-701-1122", "nombreCompleto", "Roger Rodríguez",
                "cargo", "Técnico Senior", "esConductor", false, "esAyudante", false)));
        for (int i = 2; i <= 7; i++) {
            String tid = String.format("TEC-%02d", i);
            mockTecnicos.put(tid, new java.util.LinkedHashMap<>(Map.of(
                    "id", tid, "cedula", "7-702-000" + i, "nombreCompleto", "Técnico Paginado " + i,
                    "cargo", i % 2 == 0 ? "Conductor Logística" : "Analista Suelos",
                    "esConductor", i % 2 == 0, "esAyudante", i % 2 != 0)));
        }
        mockBackend.get("/api/v1/tecnicos", (req, res) -> res.json(mockTecnicos.values().stream()
                .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id")))).toList()));
        mockBackend.put("/api/v1/tecnicos/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> updated = new java.util.LinkedHashMap<>();
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            mockTecnicos.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/tecnicos/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockTecnicos.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrado"));
        });

        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockCategoriasEnsayo = new java.util.concurrent.ConcurrentHashMap<>();
        mockCategoriasEnsayo.put("CAT-01", new java.util.LinkedHashMap<>(Map.of(
                "id", "CAT-01", "codigo", "CONCRETO", "descripcion", "Concreto", "activo", true)));
        mockCategoriasEnsayo.put("CAT-02", new java.util.LinkedHashMap<>(Map.of(
                "id", "CAT-02", "codigo", "PERCOLACION", "descripcion", "Percolación", "activo", true)));
        for (int i = 3; i <= 7; i++) {
            String cid = String.format("CAT-%02d", i);
            mockCategoriasEnsayo.put(cid, new java.util.LinkedHashMap<>(Map.of(
                    "id", cid, "codigo", "CATEGORIA_" + i, "descripcion", "Categoría Paginada " + i, "activo", true)));
        }
        mockBackend.get("/api/v1/categorias-ensayo", (req, res) -> {
            String q = req.getQueryParam("q");
            res.json(mockCategoriasEnsayo.values().stream()
                    .filter(c -> q == null || q.isBlank()
                            || String.valueOf(c.getOrDefault("codigo", "")).toLowerCase().contains(q.toLowerCase())
                            || String.valueOf(c.getOrDefault("descripcion", "")).toLowerCase().contains(q.toLowerCase()))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id"))))
                    .toList());
        });
        mockBackend.get("/api/v1/categorias-ensayo/{id}", (req, res) -> {
            Map<String, Object> c = mockCategoriasEnsayo.get(req.getPathParam("id"));
            if (c != null) res.json(c);
            else res.status(404).json(Map.of("error", "No encontrada"));
        });
        mockBackend.post("/api/v1/categorias-ensayo", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "CAT-NEW-" + (mockCategoriasEnsayo.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            mockCategoriasEnsayo.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.put("/api/v1/categorias-ensayo/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> updated = new java.util.LinkedHashMap<>();
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            mockCategoriasEnsayo.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/categorias-ensayo/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockCategoriasEnsayo.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrada"));
        });

        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockNormas = new java.util.concurrent.ConcurrentHashMap<>();
        mockNormas.put("NRM-01", new java.util.LinkedHashMap<>(Map.of(
                "id", "NRM-01", "categoria", "CONCRETO", "codigoNorma", "ASTM C39",
                "descripcion", "Compresión Cilindros", "precioUnitario", 12.00)));
        for (int i = 2; i <= 7; i++) {
            String nid = String.format("NRM-%02d", i);
            mockNormas.put(nid, new java.util.LinkedHashMap<>(Map.of(
                    "id", nid, "categoria", i % 2 == 0 ? "PERCOLACION" : "CONCRETO",
                    "codigoNorma", "ASTM D10" + i, "descripcion", "Ensayo Norma " + i,
                    "precioUnitario", 20.00 + i)));
        }
        mockBackend.get("/api/v1/normas", (req, res) -> {
            String cat = req.getQueryParam("categoria");
            List<Map<String, Object>> list = mockNormas.values().stream()
                    .filter(n -> cat == null || cat.isBlank() || cat.equalsIgnoreCase(String.valueOf(n.get("categoria"))))
                    .sorted(java.util.Comparator.comparing(m -> String.valueOf(m.get("id"))))
                    .toList();
            res.json(list);
        });
        mockBackend.post("/api/v1/normas", (req, res) -> {
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            String id = "NRM-NEW-" + (mockNormas.size() + 1);
            Map<String, Object> created = new java.util.LinkedHashMap<>();
            created.put("id", id);
            body.forEach((k, v) -> created.put(String.valueOf(k), v));
            mockNormas.put(id, created);
            res.status(201).json(created);
        });
        mockBackend.put("/api/v1/normas/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            Map<?, ?> body = req.getBodyAsJson(Map.class);
            Map<String, Object> updated = new java.util.LinkedHashMap<>();
            updated.put("id", id);
            body.forEach((k, v) -> updated.put(String.valueOf(k), v));
            mockNormas.put(id, updated);
            res.json(updated);
        });
        mockBackend.delete("/api/v1/normas/{id}", (req, res) -> {
            String id = req.getPathParam("id");
            if (mockNormas.remove(id) != null) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "No encontrado"));
        });
        mockBackend.get("/api/v1/clausulas", (req, res) -> res.json(List.of(Map.of(
                "id", "CL-01", "orden", 1, "texto", "Presentar cotización", "esGeneral", true))));
        mockBackend.get("/api/v1/cotizaciones", (req, res) -> res.json(List.of(Map.of(
                "id", "COT-01", "codigoCotizacion", "1971-2026", "fechaEmision", "2026-12-09",
                "costoTotal", 795.00, "estado", "EMITIDO", "usuarioEmisorId", "lsema.recepcion"))));
        mockBackend.get("/api/v1/informes/matriz-anual", (req, res) -> {
            String auth = req.getHeader("Authorization");
            String op = mockBackend.getSecurityService().validateTokenAndGetUser(auth)
                    .map(u -> u.username()).orElse("anon");
            res.json(Map.of("codigoFormulario", "RA-LSEMA-0002", "emitidoPor", op, "totalAnual", 795.0, "filas", List.of()));
        });
        mockBackend.get("/api/v1/informes/mensual", (req, res) -> res.json(Map.of("filas", List.of())));
        mockBackend.start();

        System.setProperty("server.port", String.valueOf(webPort));
        System.setProperty("saseip.backend.url", "http://127.0.0.1:" + backendPort);
        System.setProperty("data.dir", tempDir.resolve("w-data").toString());
        System.setProperty("security.db.path", tempDir.resolve("w-sec").toString());

        webApp = new App();
        webApp.startApplication(new String[0]);
        webPort = webApp.getServer().getPort();
    }

    @AfterAll
    public static void teardown() {
        if (webApp != null) webApp.stop();
        if (mockBackend != null) mockBackend.stop();
        System.clearProperty("server.port");
        System.clearProperty("saseip.backend.url");
        System.clearProperty("data.dir");
        System.clearProperty("security.db.path");
    }

    @Test
    @DisplayName("SASEIP-WEB-1: Pantalla Login institucional y protección de rutas sin sesión")
    public void testLoginScreenAndAuthRedirect() throws Exception {
        HttpResponse<String> loginPage = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + webPort + "/login")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, loginPage.statusCode());
        assertTrue(loginPage.body().contains("Personal Autorizado"));
        assertTrue(loginPage.body().contains("Centro Regional de Azuero"));
        assertTrue(loginPage.body().contains("espresso-center"), "El login debe usar el componente JettraFlux Center");
        assertTrue(loginPage.body().contains("saseip-login-screen"), "El login debe centrarse a pantalla completa");
        assertTrue(loginPage.body().contains("#090d16"), "El login debe aplicar tema oscuro");
        // RF-27 Accion-1: El formulario inicial de /login es simplificado (solo Identificador y Contraseña,
        // sin mostrar Institución, Campus ni Departamento Operativo en el Paso 1)
        assertTrue(loginPage.body().contains("id=\"saseip-login-step1-form\"")
                        && loginPage.body().contains("id=\"login-username\"")
                        && loginPage.body().contains("id=\"login-password\"")
                        && loginPage.body().contains("id=\"login-btn-consultar\"")
                        && loginPage.body().contains("id=\"login-roles-panel\"")
                        && loginPage.body().contains("id=\"login-roles-radio-list\"")
                        && loginPage.body().contains("id=\"login-role-assignment\"")
                        && loginPage.body().contains("/login/consultar-roles")
                        && loginPage.body().contains("saseipLookupLoginRoles(event)"),
                "RF-30: LoginFluxView debe incluir el formulario username/password y el panel inline de consulta y selección de roles (Institución+Sede+Departamento+Rol)");
        assertFalse(loginPage.body().contains("id=\"login-institution\""),
                "RF-27: Paso 1 de LoginFluxView no debe mostrar selector de Institución");
        assertFalse(loginPage.body().contains("id=\"login-campus\""),
                "RF-27: Paso 1 de LoginFluxView no debe mostrar selector de Campus");
        assertFalse(loginPage.body().contains("id=\"login-departament\""),
                "RF-27: Paso 1 de LoginFluxView no debe mostrar selector de Departamento");
        assertTrue(loginPage.body().contains("select, select option, select optgroup"),
                "RF-09: Login debe declarar contraste explícito en select y option");
        assertFalse(loginPage.body().contains("cdn.tailwindcss.com"), "El login debe usar JettraFlux puro sin CDN externo");

        // Sin cookie de sesión -> redirige 302 a /login
        HttpResponse<String> unauthDash = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + webPort + "/dashboard")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(302, unauthDash.statusCode());
    }

    @Test
    @DisplayName("SASEIP-WEB-2: Concurrencia de 2 operadores simultáneos con firmas dinámicas y vistas JettraFlux")
    public void testConcurrentOperatorsAndJettraFluxViews() throws Exception {
        String cookieOp1 = loginAndGetCookie("lsema.recepcion", "lsema2025");
        String cookieOp2 = loginAndGetCookie("operador2", "op2025");
        assertTrue(webApp.getSessionManager().activeSessionCount() >= 2, "Debe soportar 2+ operadores simultáneos");

        // Dashboard con operador 1 — diseño responsivo JettraFlux puro con menú hamburguesa y JWT activo
        HttpResponse<String> dash1 = getWithCookie("/dashboard", cookieOp1);
        assertEquals(200, dash1.statusCode());
        assertTrue(dash1.body().contains("lsema.recepcion"), "Dashboard debe mostrar el operador autenticado");
        assertTrue(dash1.body().contains("SIPAF"), "Dashboard debe indicar módulos excluidos/delegados a SIPAF");
        assertTrue(dash1.body().contains("toggleSidebar()"), "Debe incluir el botón hamburguesa responsivo");
        // RF-21: Menú izquierdo colapsable por categorías (expandidas de manera predeterminada)
        for (String group : List.of("general", "geografia", "centro", "reportes", "backend")) {
            assertTrue(dash1.body().contains("id=\"nav-section-" + group + "\"")
                            && dash1.body().contains("id=\"nav-toggle-" + group + "\"")
                            && dash1.body().contains("id=\"nav-group-" + group + "\"")
                            && dash1.body().contains("toggleMenuCategory('" + group + "')"),
                    "RF-21: Categoría '" + group + "' del menú izquierdo debe ser colapsable");
        }
        assertTrue(dash1.body().contains("aria-expanded=\"true\"")
                        && !dash1.body().contains("flux-menu-section collapsed")
                        && dash1.body().contains("function toggleMenuCategory("),
                "RF-21: Las categorías del menú izquierdo deben iniciar expandidas por defecto");
        assertTrue(dash1.body().contains("sidebarBackdrop"), "Debe incluir el drawer móvil con backdrop");
        assertTrue(dash1.body().contains("btnThemeToggle"), "Debe incluir el selector de tema Claro/Oscuro");
        assertTrue(dash1.body().contains("flux-layout-left"), "Debe usar la plantilla JettraFlux responsiva");
        assertTrue(dash1.body().contains("JWT Activo"), "Debe mostrar el indicador de sesión JWT activa");
        assertTrue(dash1.body().contains("@media (max-width: 600px)"), "Debe incluir media queries para móvil 360x780");
        assertTrue(dash1.body().contains("min(268px, 84vw)"), "El drawer móvil debe ajustarse a pantallas estrechas de 360px");
        assertFalse(dash1.body().contains("cdn.tailwindcss.com"), "Las vistas autenticadas deben usar JettraFlux puro sin CDN externo");

        // Verificación en vivo de comunicación JWT Token con saseipback (/jwt-status y /api/jwt-status)
        HttpResponse<String> jwtPage = getWithCookie("/jwt-status", cookieOp1);
        assertEquals(200, jwtPage.statusCode());
        assertTrue(jwtPage.body().contains("EN LÍNEA"), "Debe verificar el estado del backend saseipback");
        assertTrue(jwtPage.body().contains("JWT VÁLIDO"), "Debe validar el token JWT contra /api/auth/me");
        assertTrue(jwtPage.body().contains("lsema.recepcion"), "Vista /jwt-status debe mostrar usuario autenticado");

        HttpResponse<String> jwtApi = getWithCookie("/api/jwt-status", cookieOp2);
        assertEquals(200, jwtApi.statusCode());
        assertTrue(jwtApi.body().contains("saseip_lsema_db"), "API /api/jwt-status debe retornar metadata de BD");
        assertTrue(jwtApi.body().contains("operador2"), "API /api/jwt-status debe reflejar operador2");

        // Clientes con JettraFlux Datatable paginado (12 clientes, tamaño 5 -> 3 páginas) y botones EDITAR / ELIMINAR
        HttpResponse<String> cliPage1 = getWithCookie("/clientes?size=5&page=1", cookieOp1);
        assertEquals(200, cliPage1.statusCode());
        assertTrue(cliPage1.body().contains("Registro de Cliente"));
        assertFalse(cliPage1.body().contains("DG-LSEMA-013"), "No debe mostrar código de documento en menús ni títulos");
        assertFalse(cliPage1.body().contains("Rev. 01"), "No debe mostrar número de revisión en títulos");
        assertFalse(cliPage1.body().contains("RC-LSEMA-001"), "No debe mostrar código de documento en menús");
        assertFalse(cliPage1.body().contains("RA-018"), "No debe mostrar código de documento en menús");
        assertFalse(cliPage1.body().contains("RA-0002"), "No debe mostrar código de documento en menús");
        assertTrue(cliPage1.body().contains("espresso-datatable"), "Directorio de clientes debe usar JettraFlux Datatable");
        assertTrue(cliPage1.body().contains("clientes-datatable-pagination"), "Debe incluir controles de paginación JettraFlux");
        assertTrue(cliPage1.body().contains("✏️ Editar"), "Debe mostrar botón Editar en cada fila de clientes");
        assertTrue(cliPage1.body().contains("🗑️ Eliminar"), "Debe mostrar botón Eliminar en cada fila de clientes");
        // RF-07 Accion-1: Registro de Cliente en diálogo JettraFluxModal abierto desde Nuevo y Editar
        assertTrue(cliPage1.body().contains("id=\"cliente-form-modal\"")
                        && cliPage1.body().contains("id=\"btn-nuevo-cliente\"")
                        && cliPage1.body().contains("saseipOpenClienteNuevo()")
                        && cliPage1.body().contains("saseipOpenClienteEditar(this)"),
                "RF-07 Accion-1: /clientes debe abrir Registro de Cliente en JettraFluxModal desde Nuevo y Editar");
        assertFalse(cliPage1.body().contains("class=\"espresso-div saseip-split\""),
                "RF-07 Accion-1: /clientes no debe mostrar el formulario incrustado lateralmente");
        // RF-10 Accion-0 y Accion-1: Selects de Empresa y Sucursal para Entidad Jurídica en Registro de Cliente
        assertTrue(cliPage1.body().contains("id=\"cli-juridico-org-row\"")
                        && cliPage1.body().contains("id=\"cli-empresa-select\"")
                        && cliPage1.body().contains("id=\"cli-sucursal-select\"")
                        && cliPage1.body().contains("onchange=\"saseipToggleClienteJuridicoFields()\"")
                        && cliPage1.body().contains("onchange=\"saseipCliOnEmpresaChange()\""),
                "RF-10: /clientes debe incluir selects en cascada de Empresa y Sucursal activados al elegir Entidad Jurídica");
        assertTrue(cliPage1.body().contains("data-empresa-id=\"EMP-01\"") && cliPage1.body().contains("data-sucursal-id=\"SUC-01\""));
        // RF-11: Verificar eliminación de Sede UTP / Regional y Fax en /clientes y record Cliente
        assertFalse(cliPage1.body().contains("Sede UTP / Regional"), "RF-11: /clientes no debe mostrar Sede UTP / Regional");
        assertFalse(cliPage1.body().contains("name=\"sedeInstitucional\""), "RF-11: /clientes no debe incluir input sedeInstitucional");
        assertFalse(cliPage1.body().contains("name=\"fax\""), "RF-11: /clientes no debe incluir input fax");
        // RF-13: Campo Apellido visible en Persona Natural y oculto en Entidad Jurídica
        assertTrue(cliPage1.body().contains("id=\"cli-apellido-group\"")
                        && cliPage1.body().contains("id=\"cli-nombres-row\"")
                        && cliPage1.body().contains("apGroup.style.display = show ? 'none' : 'block'"),
                "RF-13: /clientes debe ocultar el campo Apellido al seleccionar Entidad Jurídica y mostrarlo en Persona Natural");
        assertFalse(cliPage1.body().contains(">Corregir<"), "Accion-0: /clientes no debe mostrar el botón Corregir");
        assertFalse(cliPage1.body().contains("Corregir ID Histórico"), "Accion-0: /clientes no debe mostrar columna Corregir ID Histórico");
        assertFalse(cliPage1.body().contains("return confirm("), "Accion-1: no debe usar window.confirm() de JavaScript");
        assertTrue(cliPage1.body().contains("confirm-delete-cliente"), "Accion-1: /clientes debe usar JettraConfirmDialog");
        assertTrue(cliPage1.body().contains("JettraConfirmDialog.open("), "Accion-1: botón Eliminar debe abrir JettraConfirmDialog");
        assertTrue(cliPage1.body().contains("🖨️ Imprimir") && cliPage1.body().contains("📥 Exportar XLS"), "Accion-5: /clientes debe incluir Imprimir y Exportar XLS");
        HttpResponse<String> cliPrint = getWithCookie("/clientes/imprimir?q=Instel", cookieOp1);
        assertEquals(200, cliPrint.statusCode());
        assertTrue(cliPrint.body().contains("Instel Ing S.A.") && !cliPrint.body().contains("Cliente Paginado 2"));
        HttpResponse<String> cliXls = getWithCookie("/clientes/exportar-xls?q=Instel", cookieOp1);
        assertEquals(200, cliXls.statusCode());
        assertTrue(cliXls.headers().firstValue("Content-Type").orElse("").contains("application/vnd.ms-excel"));
        assertTrue(cliXls.body().contains("<Workbook") && cliXls.body().contains("Instel Ing S.A.") && !cliXls.body().contains("Cliente Paginado 2"));
        assertTrue(cliPage1.body().contains("Página 1 de 3"), "Con 12 clientes y tamaño 5 debe mostrar Página 1 de 3");
        assertTrue(cliPage1.body().contains("Mostrando 1–5 de 12 clientes"), "Página 1 debe mostrar rango 1–5 de 12");
        assertTrue(cliPage1.body().contains("Instel Ing S.A."), "Página 1 debe contener el primer cliente");
        assertTrue(cliPage1.body().contains("Cliente Paginado 5"), "Página 1 debe contener el cliente 5");
        assertFalse(cliPage1.body().contains("Cliente Paginado 6"), "Página 1 no debe mostrar clientes de la página 2");

        HttpResponse<String> cliPage2 = getWithCookie("/clientes?size=5&page=2", cookieOp1);
        assertEquals(200, cliPage2.statusCode());
        assertTrue(cliPage2.body().contains("Página 2 de 3"), "Página 2 debe mostrar Página 2 de 3");
        assertTrue(cliPage2.body().contains("Mostrando 6–10 de 12 clientes"), "Página 2 debe mostrar rango 6–10 de 12");
        assertTrue(cliPage2.body().contains("Cliente Paginado 6"), "Página 2 debe contener el cliente 6");
        assertFalse(cliPage2.body().contains("Instel Ing S.A."), "Página 2 no debe mostrar el cliente 1");

        HttpResponse<String> cliPage3 = getWithCookie("/clientes?size=5&page=3", cookieOp1);
        assertEquals(200, cliPage3.statusCode());
        assertTrue(cliPage3.body().contains("Página 3 de 3"));
        assertTrue(cliPage3.body().contains("Mostrando 11–12 de 12 clientes"));
        assertTrue(cliPage3.body().contains("Cliente Paginado 12"));

        // Flujo CRUD Editar: cargar formulario en modo edición y enviar POST /clientes/editar
        HttpResponse<String> editView = getWithCookie("/clientes?editId=CLI-01&page=1&size=5", cookieOp1);
        assertEquals(200, editView.statusCode());
        assertTrue(editView.body().contains("Editar Cliente"), "Debe activar el modo de edición de cliente");
        assertTrue(editView.body().contains("/clientes/editar"), "El formulario en modo edición debe apuntar a /clientes/editar");
        assertTrue(editView.body().contains("Instel Ing S.A."), "Debe precargar los datos del cliente a editar");
        assertTrue(editView.body().contains("id=\"cli-juridico-org-row\"") && editView.body().contains("display: grid;")
                        && editView.body().contains("value=\"EMP-01\" selected")
                        && editView.body().contains("value=\"SUC-01\" selected"),
                "RF-10: Al editar una Entidad Jurídica debe mostrar y precargar Empresa y Sucursal");
        int apGroupIdx = editView.body().indexOf("id=\"cli-apellido-group\"");
        assertTrue(apGroupIdx > 0 && editView.body().substring(apGroupIdx, Math.min(editView.body().length(), apGroupIdx + 120)).contains("display:none;"),
                "RF-13: Al editar una Entidad Jurídica debe mantener oculto el campo Apellido");

        HttpResponse<String> editPost = postFormWithCookie("/clientes/editar", cookieOp1,
                "clienteId=CLI-01&tipoCliente=JURIDICO&empresaId=EMP-01&sucursalId=SUC-01&identificacion=155650059-2-2017&digitoVerificador=25"
                        + "&nombreORazonSocial=Instel+Actualizado+S.A.&correoElectronico=nuevo@insteling.pa");
        assertEquals(302, editPost.statusCode());
        HttpResponse<String> afterEdit = getWithCookie("/clientes?size=5&page=1", cookieOp1);
        assertTrue(afterEdit.body().contains("Instel Actualizado S.A."), "El cliente editado debe reflejar el nuevo nombre");

        // Flujo CRUD Eliminar: enviar POST /clientes/eliminar y confirmar reducción de total a 11 clientes
        HttpResponse<String> delPost = postFormWithCookie("/clientes/eliminar", cookieOp1, "clienteId=CLI-12");
        assertEquals(302, delPost.statusCode());
        HttpResponse<String> afterDel = getWithCookie("/clientes?size=5&page=3", cookieOp1);
        assertTrue(afterDel.body().contains("Mostrando 11–11 de 11 clientes"), "Tras eliminar CLI-12 deben quedar 11 clientes");
        assertFalse(afterDel.body().contains("Cliente Paginado 12"), "El cliente eliminado no debe aparecer");

        // Proyectos, Técnicos, Normas, Órdenes y Facturas con JettraFlux Datatable puro
        for (String path : List.of("/proyectos", "/tecnicos", "/normas", "/centro-ei/ordenes", "/centro-ei/facturas")) {
            HttpResponse<String> pageResp = getWithCookie(path, cookieOp1);
            assertEquals(200, pageResp.statusCode());
            assertTrue(pageResp.body().contains("espresso-datatable"), path + " debe renderizar JettraFlux Datatable");
            assertFalse(pageResp.body().contains("return confirm("), path + " no debe usar confirm() de JavaScript");
        }

        // Accion-2: /proyectos con paginación, Editar, Eliminar (JettraConfirmDialog), Imprimir y Exportar XLS
        HttpResponse<String> pryPage1 = getWithCookie("/proyectos?size=5&page=1", cookieOp1);
        assertEquals(200, pryPage1.statusCode());
        assertTrue(pryPage1.body().contains("proyectos-datatable-pagination"), "/proyectos debe tener paginación");
        assertTrue(pryPage1.body().contains("Página 1 de 2"), "/proyectos debe mostrar 2 páginas con 7 registros y tamaño 5");
        assertTrue(pryPage1.body().contains("✏️ Editar") && pryPage1.body().contains("🗑️ Eliminar"));
        assertTrue(pryPage1.body().contains("confirm-delete-proyecto"), "/proyectos debe usar JettraConfirmDialog");
        assertTrue(pryPage1.body().contains("id=\"proyecto-form-modal\"")
                        && pryPage1.body().contains("id=\"btn-nuevo-proyecto\"")
                        && pryPage1.body().contains("saseipOpenProyectoNuevo(")
                        && pryPage1.body().contains("saseipOpenProyectoEditar(this)"),
                "RF-07 Accion-2: /proyectos debe abrir Registro de Proyecto en JettraFluxModal desde Nuevo y Editar");
        assertFalse(pryPage1.body().contains("class=\"espresso-div saseip-split\""),
                "RF-07 Accion-2: /proyectos no debe mostrar el formulario incrustado lateralmente");
        HttpResponse<String> pryEditView = getWithCookie("/proyectos?editId=PRY-01&size=5&page=1", cookieOp1);
        assertEquals(200, pryEditView.statusCode());
        assertTrue(pryEditView.body().contains("id=\"proyecto-form-modal\"") && pryEditView.body().contains("display:flex;")
                && pryEditView.body().contains("action=\"/proyectos/editar\""));
        assertTrue(pryPage1.body().contains("name=\"clienteId\"") && pryPage1.body().contains("onchange=\"this.form.submit()\""),
                "RF-16 Accion-0: SelectOne Clientes en /proyectos debe auto-filtrar al cambiar sin presionar Filtrar");
        assertFalse(pryPage1.body().contains(">Filtrar<"),
                "RF-18 Accion-0: /proyectos no debe mostrar el botón Filtrar");
        assertTrue(pryPage1.body().contains("id=\"pry-email\"") && pryPage1.body().contains("name=\"email\""),
                "RF-16: /proyectos debe mostrar el campo email en lugar de fax");
        assertFalse(pryPage1.body().contains("name=\"fax\""),
                "RF-16: /proyectos no debe incluir el campo fax");
        assertTrue(pryPage1.body().contains("obra.lt@insteling.pa"),
                "RF-16: /proyectos debe mostrar el email del proyecto");
        assertTrue(pryPage1.body().contains("🖨️ Imprimir") && pryPage1.body().contains("📥 Exportar XLS"));
        HttpResponse<String> pryPrintAll = getWithCookie("/proyectos/imprimir", cookieOp1);
        assertEquals(200, pryPrintAll.statusCode());
        assertTrue(pryPrintAll.body().contains("Cliente: ") && pryPrintAll.body().contains("Todos los clientes (listado completo)")
                        && !pryPrintAll.body().contains("Filtro aplicado: "),
                "RF-16 Accion-1: /proyectos/imprimir sin filtro debe mostrar Cliente: Todos los clientes (listado completo)");
        assertTrue(pryPrintAll.body().contains("Fecha y Hora: ")
                        && pryPrintAll.body().contains("display: table-header-group;")
                        && pryPrintAll.body().contains("counter(page)")
                        && pryPrintAll.body().contains("break-inside: avoid;"),
                "RF-16 Accion-1: /proyectos/imprimir debe incluir Fecha y Hora y estilos de paginación multipágina");
        assertTrue(pryPrintAll.body().contains("Emitido por: ")
                        && pryPrintAll.body().contains("Cindy Santamaría")
                        && !pryPrintAll.body().contains("lsema.recepcion"),
                "RF-19 Accion-0: /proyectos/imprimir debe imprimir el nombre completo del usuario logueado y no el username");
        HttpResponse<String> pryPrint = getWithCookie("/proyectos/imprimir?clienteId=CLI-01", cookieOp1);
        assertEquals(200, pryPrint.statusCode());
        assertTrue(pryPrint.body().contains("Sub Estación Las Tablas") && !pryPrint.body().contains("Obra Paginada 2"));
        assertTrue(pryPrint.body().contains("Cliente: ")
                        && pryPrint.body().contains("Instel Actualizado S.A.")
                        && pryPrint.body().contains("155650059-2-2017")
                        && !pryPrint.body().contains("Cliente ID:")
                        && !pryPrint.body().contains("Filtro aplicado: "),
                "RF-16 Accion-1: /proyectos/imprimir con cliente jurídico debe mostrar nombre y RUC sin Cliente ID");
        assertTrue(pryPrint.body().contains("Email")
                        && pryPrint.body().contains("Residente de Obra")
                        && !pryPrint.body().contains("DV Residente")
                        && !pryPrint.body().contains("Tel. Residente")
                        && pryPrint.body().contains("print-cell-stack")
                        && pryPrint.body().contains("obra.lt@insteling.pa")
                        && pryPrint.body().contains("Ing. Sheila Vargas")
                        && pryPrint.body().contains("ID: 7-711-2348")
                        && pryPrint.body().contains("DV: 42")
                        && pryPrint.body().contains("Tel: 6677-8375"),
                "RF-18 Accion-1: /proyectos/imprimir debe agrupar Nombre, ID, DV y Teléfono del residente en una sola columna apilada");
        HttpResponse<String> pryPrintNat = getWithCookie("/proyectos/imprimir?clienteId=CLI-02", cookieOp1);
        assertEquals(200, pryPrintNat.statusCode());
        assertTrue(pryPrintNat.body().contains("Cliente Paginado 2 Pérez") && pryPrintNat.body().contains("7-700-0002"),
                "RF-16 Accion-1: /proyectos/imprimir con cliente natural debe incluir apellido y cédula");
        HttpResponse<String> pryXlsAll = getWithCookie("/proyectos/exportar-xls", cookieOp1);
        assertEquals(200, pryXlsAll.statusCode());
        assertTrue(pryXlsAll.body().contains("Cliente: Todos los clientes (listado completo)")
                        && pryXlsAll.body().contains("Fecha y Hora: ")
                        && !pryXlsAll.body().contains("Filtro aplicado"),
                "RF-18 Accion-2: /proyectos/exportar-xls sin filtro debe mostrar Cliente y Fecha y Hora de emisión");
        HttpResponse<String> pryXls = getWithCookie("/proyectos/exportar-xls?clienteId=CLI-01", cookieOp1);
        assertEquals(200, pryXls.statusCode());
        assertTrue(pryXls.headers().firstValue("Content-Type").orElse("").contains("application/vnd.ms-excel"));
        assertTrue(pryXls.body().contains("<Workbook") && pryXls.body().contains("Sub Estación Las Tablas"));
        assertTrue(pryXls.body().contains("Cliente: Instel Actualizado S.A.")
                        && pryXls.body().contains("155650059-2-2017")
                        && pryXls.body().contains("Fecha y Hora: ")
                        && !pryXls.body().contains("Cliente ID:")
                        && !pryXls.body().contains("Filtro aplicado"),
                "RF-18 Accion-2: /proyectos/exportar-xls con cliente debe mostrar nombre, RUC y Fecha y Hora de emisión");
        assertTrue(pryXls.body().contains("Email")
                        && pryXls.body().contains("DV Residente")
                        && pryXls.body().contains("Tel. Residente")
                        && pryXls.body().contains("obra.lt@insteling.pa")
                        && pryXls.body().contains(">42<")
                        && pryXls.body().contains("6677-8375"),
                "RF-16 Accion-4: /proyectos/exportar-xls debe incluir Email, DV y Teléfono del residente de obra");
        HttpResponse<String> pryXlsNat = getWithCookie("/proyectos/exportar-xls?clienteId=CLI-02", cookieOp1);
        assertEquals(200, pryXlsNat.statusCode());
        assertTrue(pryXlsNat.body().contains("Cliente: Cliente Paginado 2 Pérez") && pryXlsNat.body().contains("7-700-0002"),
                "RF-16 Accion-2: /proyectos/exportar-xls con cliente natural debe incluir apellido y cédula");
        assertEquals(302, postFormWithCookie("/proyectos/editar", cookieOp1,
                "proyectoId=PRY-01&clienteId=CLI-01&nombreProyecto=Sub+Estacion+Editada&email=nuevo.proyecto@utp.ac.pa&representanteNombre=Ing+Test&representanteIdentificacion=7-1-1&representanteDv=19&representanteTelefono=6611-2233").statusCode());
        HttpResponse<String> pryAfterEdit = getWithCookie("/proyectos?size=5&page=1", cookieOp1);
        assertTrue(pryAfterEdit.body().contains("Sub Estacion Editada") && pryAfterEdit.body().contains("nuevo.proyecto@utp.ac.pa"));
        assertEquals(302, postFormWithCookie("/proyectos/eliminar", cookieOp1, "proyectoId=PRY-07").statusCode());
        assertFalse(getWithCookie("/proyectos?size=10&page=1", cookieOp1).body().contains("Obra Paginada 7"));

        // Accion-3: /tecnicos con paginación, Editar, Eliminar (JettraConfirmDialog), Imprimir y Exportar XLS
        HttpResponse<String> tecPage1 = getWithCookie("/tecnicos?size=5&page=1", cookieOp1);
        assertEquals(200, tecPage1.statusCode());
        assertTrue(tecPage1.body().contains("tecnicos-datatable-pagination"), "/tecnicos debe tener paginación");
        assertTrue(tecPage1.body().contains("Página 1 de 2"));
        assertTrue(tecPage1.body().contains("✏️ Editar") && tecPage1.body().contains("🗑️ Eliminar"));
        assertTrue(tecPage1.body().contains("confirm-delete-tecnico"), "/tecnicos debe usar JettraConfirmDialog");
        assertTrue(tecPage1.body().contains("id=\"tecnico-form-modal\"")
                        && tecPage1.body().contains("id=\"btn-nuevo-tecnico\"")
                        && tecPage1.body().contains("saseipOpenTecnicoNuevo()")
                        && tecPage1.body().contains("saseipOpenTecnicoEditar(this)"),
                "RF-07 Accion-3: /tecnicos debe abrir Registro Simplificado de Técnicos en JettraFluxModal desde Nuevo y Editar");
        assertFalse(tecPage1.body().contains("class=\"espresso-div saseip-split\""),
                "RF-07 Accion-3: /tecnicos no debe mostrar el formulario incrustado lateralmente");
        HttpResponse<String> tecEditView = getWithCookie("/tecnicos?editId=TEC-01&size=5&page=1", cookieOp1);
        assertEquals(200, tecEditView.statusCode());
        assertTrue(tecEditView.body().contains("id=\"tecnico-form-modal\"") && tecEditView.body().contains("display:flex;")
                && tecEditView.body().contains("action=\"/tecnicos/editar\""));
        assertTrue(tecPage1.body().contains("🖨️ Imprimir") && tecPage1.body().contains("📥 Exportar XLS"));
        HttpResponse<String> tecPrint = getWithCookie("/tecnicos/imprimir?q=Roger", cookieOp1);
        assertEquals(200, tecPrint.statusCode());
        assertTrue(tecPrint.body().contains("Roger Rodríguez") && !tecPrint.body().contains("Técnico Paginado 2"));
        HttpResponse<String> tecXls = getWithCookie("/tecnicos/exportar-xls?q=Roger", cookieOp1);
        assertEquals(200, tecXls.statusCode());
        assertTrue(tecXls.headers().firstValue("Content-Type").orElse("").contains("application/vnd.ms-excel"));
        assertTrue(tecXls.body().contains("<Workbook") && tecXls.body().contains("Roger Rodríguez"));
        assertEquals(302, postFormWithCookie("/tecnicos/editar", cookieOp1,
                "tecnicoId=TEC-01&cedula=7-701-1122&nombreCompleto=Roger+Editado&cargo=Jefe+Lab&esConductor=true").statusCode());
        assertTrue(getWithCookie("/tecnicos?size=5&page=1", cookieOp1).body().contains("Roger Editado"));
        assertEquals(302, postFormWithCookie("/tecnicos/eliminar", cookieOp1, "tecnicoId=TEC-07").statusCode());
        assertFalse(getWithCookie("/tecnicos?size=10&page=1", cookieOp1).body().contains("Técnico Paginado 7"));

        // Accion-4 & RF-15 Accion-1: /normas con diálogo modal (Nuevo/Editar), paginación, Eliminar (JettraConfirmDialog), Imprimir y Exportar XLS
        String cookieAdmin = loginAndGetCookie("saseip.admin", "pass123");
        HttpResponse<String> nrmPage1 = getWithCookie("/normas?size=5&page=1", cookieAdmin);
        assertEquals(200, nrmPage1.statusCode());
        assertTrue(nrmPage1.body().contains("normas-datatable-pagination"), "/normas debe tener paginación");
        assertTrue(nrmPage1.body().contains("name=\"categoria\"") && nrmPage1.body().contains("onchange=\"this.form.submit()\""),
                "RF-19 Accion-3: /normas debe actualizar el datatable automáticamente al cambiar el SelectOne");
        assertTrue(nrmPage1.body().contains("Página 1 de 2"));
        assertTrue(nrmPage1.body().contains("id=\"norma-form-modal\"")
                        && nrmPage1.body().contains("id=\"btn-nueva-norma\"")
                        && nrmPage1.body().contains("saseipOpenNormaNuevo()")
                        && nrmPage1.body().contains("saseipOpenNormaEditar(this)"),
                "RF-15 Accion-1: /normas debe abrir Mantenimiento de Normas y Tarifas en JettraFluxModal desde Nuevo y Editar");
        assertFalse(nrmPage1.body().contains("class=\"espresso-div saseip-split\""),
                "RF-15 Accion-1: /normas no debe mostrar el formulario incrustado lateralmente");
        assertTrue(nrmPage1.body().contains("action=\"/normas\"") && nrmPage1.body().contains("id=\"norma-modal-form\""));
        HttpResponse<String> nrmEditView = getWithCookie("/normas?editId=NRM-01&size=5&page=1", cookieAdmin);
        assertEquals(200, nrmEditView.statusCode());
        assertTrue(nrmEditView.body().contains("id=\"norma-form-modal\"") && nrmEditView.body().contains("display:flex;")
                && nrmEditView.body().contains("action=\"/normas/editar\""));
        assertTrue(nrmPage1.body().contains("✏️ Editar") && nrmPage1.body().contains("🗑️ Eliminar"));
        assertTrue(nrmPage1.body().contains("confirm-delete-norma"), "/normas debe usar JettraConfirmDialog");
        assertTrue(nrmPage1.body().contains("🖨️ Imprimir") && nrmPage1.body().contains("📥 Exportar XLS"));
        HttpResponse<String> nrmPrint = getWithCookie("/normas/imprimir?categoria=PERCOLACION", cookieAdmin);
        assertEquals(200, nrmPrint.statusCode());
        assertTrue(nrmPrint.body().contains("Ensayo Norma 2") && !nrmPrint.body().contains("ASTM C39"));
        assertTrue(nrmPrint.body().contains("Administrador SASEIP") && !nrmPrint.body().contains("saseip.admin"),
                "RF-19 Accion-0: /normas/imprimir debe mostrar el nombre completo del usuario logueado");
        HttpResponse<String> nrmXls = getWithCookie("/normas/exportar-xls?categoria=PERCOLACION", cookieAdmin);
        assertEquals(200, nrmXls.statusCode());
        assertTrue(nrmXls.headers().firstValue("Content-Type").orElse("").contains("application/vnd.ms-excel"));
        assertTrue(nrmXls.body().contains("<Workbook") && nrmXls.body().contains("Ensayo Norma 2"));
        assertEquals(302, postFormWithCookie("/normas/editar", cookieAdmin,
                "normaId=NRM-01&categoria=CONCRETO&codigoNorma=ASTM+C39&descripcion=Cilindros+Editados&precioUnitario=15.00").statusCode());
        assertTrue(getWithCookie("/normas?size=5&page=1", cookieAdmin).body().contains("Cilindros Editados"));
        assertEquals(302, postFormWithCookie("/normas/eliminar", cookieAdmin, "normaId=NRM-07").statusCode());
        assertFalse(getWithCookie("/normas?size=10&page=1", cookieAdmin).body().contains("Ensayo Norma 7"));

        // RF-15 Accion-2: /categoriaensayo con CRUD modal JettraFlux, paginación, JettraConfirmDialog, Imprimir y Exportar XLS
        assertTrue(dash1.body().contains("href=\"/categoriaensayo\""), "El menú lateral debe incluir el enlace /categoriaensayo");
        HttpResponse<String> catPage1 = getWithCookie("/categoriaensayo?size=5&page=1", cookieAdmin);
        assertEquals(200, catPage1.statusCode());
        assertTrue(catPage1.body().contains("categorias-ensayo-datatable-pagination"), "/categoriaensayo debe tener paginación");
        assertTrue(catPage1.body().contains("Página 1 de 2"));
        assertTrue(catPage1.body().contains("id=\"categoria-ensayo-form-modal\"")
                        && catPage1.body().contains("id=\"btn-nueva-categoria-ensayo\"")
                        && catPage1.body().contains("saseipOpenCategoriaEnsayoNuevo()")
                        && catPage1.body().contains("saseipOpenCategoriaEnsayoEditar(this)"),
                "RF-15 Accion-2: /categoriaensayo debe abrir el formulario en JettraFluxModal desde Nuevo y Editar");
        assertTrue(catPage1.body().contains("confirm-delete-categoria-ensayo") && !catPage1.body().contains("return confirm("));
        assertTrue(catPage1.body().contains("🖨️ Imprimir") && catPage1.body().contains("📥 Exportar XLS"));
        HttpResponse<String> catEditView = getWithCookie("/categoriaensayo?editId=CAT-01&size=5&page=1", cookieAdmin);
        assertEquals(200, catEditView.statusCode());
        assertTrue(catEditView.body().contains("id=\"categoria-ensayo-form-modal\"") && catEditView.body().contains("display:flex;")
                && catEditView.body().contains("action=\"/categoriaensayo/editar\""));
        assertEquals(302, postFormWithCookie("/categoriaensayo", cookieAdmin,
                "codigo=ASFALTO&descripcion=Ensayos+de+Asfalto&activo=true").statusCode());
        assertTrue(getWithCookie("/categoriaensayo?size=25&page=1", cookieAdmin).body().contains("Ensayos de Asfalto"));
        assertEquals(302, postFormWithCookie("/categoriaensayo/editar", cookieAdmin,
                "categoriaId=CAT-01&codigo=CONCRETO&descripcion=Concreto+Actualizado&activo=true").statusCode());
        assertTrue(getWithCookie("/categoriaensayo?size=5&page=1", cookieAdmin).body().contains("Concreto Actualizado"));
        assertEquals(302, postFormWithCookie("/categoriaensayo/eliminar", cookieAdmin, "categoriaId=CAT-07").statusCode());
        assertFalse(getWithCookie("/categoriaensayo?size=25&page=1", cookieAdmin).body().contains("Categoría Paginada 7"));
        HttpResponse<String> catPrint = getWithCookie("/categoriaensayo/imprimir?q=Asfalto", cookieAdmin);
        assertEquals(200, catPrint.statusCode());
        assertTrue(catPrint.body().contains("Ensayos de Asfalto"));
        assertTrue(catPrint.body().contains("Administrador SASEIP") && !catPrint.body().contains("saseip.admin"),
                "RF-19 Accion-0: /categoriaensayo/imprimir debe mostrar el nombre completo del usuario logueado");
        HttpResponse<String> catXls = getWithCookie("/categoriaensayo/exportar-xls?q=Asfalto", cookieAdmin);
        assertEquals(200, catXls.statusCode());
        assertTrue(catXls.headers().firstValue("Content-Type").orElse("").contains("application/vnd.ms-excel"));
        assertTrue(catXls.body().contains("<Workbook") && catXls.body().contains("Ensayos de Asfalto"));

        // RF-02 Accion-0: /empresas y /sucursales (asociadas a empresas) con JettraFlux CRUD, paginación, JettraConfirmDialog, Imprimir y Exportar XLS
        HttpResponse<String> empPage1 = getWithCookie("/empresas?size=5&page=1", cookieOp1);
        assertEquals(200, empPage1.statusCode());
        assertTrue(empPage1.body().contains("espresso-datatable") && empPage1.body().contains("empresas-datatable-pagination"));
        assertTrue(empPage1.body().contains("Página 1 de 2") && empPage1.body().contains("Universidad Tecnológica de Panamá"));
        assertTrue(empPage1.body().contains("confirm-delete-empresa") && !empPage1.body().contains("return confirm("));
        assertTrue(empPage1.body().contains("id=\"empresa-form-modal\"")
                        && empPage1.body().contains("id=\"btn-nueva-empresa\"")
                        && empPage1.body().contains("saseipOpenEmpresaNuevo()")
                        && empPage1.body().contains("saseipOpenEmpresaEditar(this)"),
                "RF-07 Accion-0: /empresas debe abrir Registro de Empresa en JettraFluxModal desde Nuevo y Editar");
        assertFalse(empPage1.body().contains("class=\"espresso-div saseip-split\""),
                "RF-07 Accion-0: /empresas no debe mostrar el formulario incrustado lateralmente");
        HttpResponse<String> empEditView = getWithCookie("/empresas?editId=EMP-01&size=5&page=1", cookieOp1);
        assertEquals(200, empEditView.statusCode());
        assertTrue(empEditView.body().contains("id=\"empresa-form-modal\"") && empEditView.body().contains("display:flex;")
                && empEditView.body().contains("action=\"/empresas/editar\""));
        assertTrue(empPage1.body().contains("🖨️ Imprimir") && empPage1.body().contains("📥 Exportar XLS"));
        HttpResponse<String> empPrint = getWithCookie("/empresas/imprimir?q=UTP", cookieOp1);
        assertEquals(200, empPrint.statusCode());
        assertTrue(empPrint.body().contains("Universidad Tecnológica de Panamá") && !empPrint.body().contains("Empresa Paginada 2"));
        HttpResponse<String> empXls = getWithCookie("/empresas/exportar-xls?q=UTP", cookieOp1);
        assertEquals(200, empXls.statusCode());
        assertTrue(empXls.headers().firstValue("Content-Type").orElse("").contains("application/vnd.ms-excel"));
        assertTrue(empXls.body().contains("<Workbook") && empXls.body().contains("Universidad Tecnológica de Panamá"));
        assertEquals(302, postFormWithCookie("/empresas", cookieOp1,
                "nombre=Constructora+Azuero&siglas=CAZ&ruc=155999&dv=12&direccionSedeCentral=Chitre").statusCode());
        assertTrue(getWithCookie("/empresas?size=20&page=1", cookieOp1).body().contains("Constructora Azuero"));
        assertEquals(302, postFormWithCookie("/empresas/editar", cookieOp1,
                "empresaId=EMP-01&nombre=UTP+Actualizada&siglas=UTP&ruc=8-NT-1-12515&dv=59&direccionSedeCentral=Campus").statusCode());
        assertTrue(getWithCookie("/empresas?size=5&page=1", cookieOp1).body().contains("UTP Actualizada"));
        assertEquals(302, postFormWithCookie("/empresas/eliminar", cookieOp1, "empresaId=EMP-07").statusCode());
        assertFalse(getWithCookie("/empresas?size=20&page=1", cookieOp1).body().contains("Empresa Paginada 7"));

        HttpResponse<String> sucPage1 = getWithCookie("/sucursales?size=5&page=1", cookieOp1);
        assertEquals(200, sucPage1.statusCode());
        assertTrue(sucPage1.body().contains("espresso-datatable") && sucPage1.body().contains("sucursales-datatable-pagination"));
        assertTrue(sucPage1.body().contains("Empresa Asociada") && sucPage1.body().contains("Centro Regional de Azuero"));
        assertTrue(sucPage1.body().contains("confirm-delete-sucursal") && !sucPage1.body().contains("return confirm("));
        assertTrue(sucPage1.body().contains("🖨️ Imprimir") && sucPage1.body().contains("📥 Exportar XLS"));
        // RF-06: Registro de Sucursal por Empresa en diálogo JettraFluxModal abierto desde Nuevo y Editar
        assertTrue(sucPage1.body().contains("id=\"sucursal-form-modal\""),
                "Debe renderizar el diálogo JettraFluxModal para Registro de Sucursal por Empresa");
        assertTrue(sucPage1.body().contains("jettra-flux-modal-overlay")
                        && sucPage1.body().contains("display:none;"),
                "El diálogo de sucursal debe renderizarse cerrado por defecto en /sucursales");
        assertTrue(sucPage1.body().contains("id=\"btn-nueva-sucursal\"")
                        && sucPage1.body().contains("➕ Nuevo")
                        && sucPage1.body().contains("saseipOpenSucursalNuevo("),
                "Debe mostrar el botón Nuevo para abrir el diálogo JettraFlux de registro");
        assertTrue(sucPage1.body().contains("saseipOpenSucursalEditar(this)")
                        && sucPage1.body().contains("data-id=\"SUC-01\"")
                        && sucPage1.body().contains("data-nombre=\"Centro Regional de Azuero\""),
                "El botón Editar debe abrir el mismo diálogo JettraFlux precargado con los datos de la sucursal");
        assertFalse(sucPage1.body().contains("class=\"espresso-div saseip-split\""),
                "El formulario de registro no debe mostrarse incrustado lateralmente sino en el diálogo");
        HttpResponse<String> sucEditPage = getWithCookie("/sucursales?editId=SUC-01&size=5&page=1", cookieOp1);
        assertEquals(200, sucEditPage.statusCode());
        assertTrue(sucEditPage.body().contains("id=\"sucursal-form-modal\"")
                        && sucEditPage.body().contains("display:flex;")
                        && sucEditPage.body().contains("action=\"/sucursales/editar\"")
                        && sucEditPage.body().contains("Centro Regional de Azuero"),
                "Navegar con ?editId debe abrir el diálogo JettraFluxModal en modo edición precargado");
        HttpResponse<String> sucFilteredPrint = getWithCookie("/sucursales/imprimir?empresaId=EMP-01", cookieOp1);
        assertEquals(200, sucFilteredPrint.statusCode());
        assertTrue(sucFilteredPrint.body().contains("Centro Regional de Azuero") && !sucFilteredPrint.body().contains("Sucursal Paginada 2"));
        HttpResponse<String> sucFilteredXls = getWithCookie("/sucursales/exportar-xls?empresaId=EMP-01", cookieOp1);
        assertEquals(200, sucFilteredXls.statusCode());
        assertTrue(sucFilteredXls.headers().firstValue("Content-Type").orElse("").contains("application/vnd.ms-excel"));
        assertTrue(sucFilteredXls.body().contains("<Workbook") && sucFilteredXls.body().contains("Centro Regional de Azuero"));
        assertEquals(302, postFormWithCookie("/sucursales", cookieOp1,
                "empresaId=EMP-01&nombreSede=Sede+Veraguas&codigoCentro=CRV-01&provincia=Veraguas&direccion=Santiago&telefono=998-0001").statusCode());
        assertTrue(getWithCookie("/sucursales?size=20&page=1&empresaId=EMP-01", cookieOp1).body().contains("Sede Veraguas"));
        assertEquals(302, postFormWithCookie("/sucursales/editar", cookieOp1,
                "sucursalId=SUC-01&empresaId=EMP-01&nombreSede=Centro+Azuero+Editado&codigoCentro=CRA-01&provincia=Los+Santos&direccion=Las+Tablas&telefono=926-0561").statusCode());
        assertTrue(getWithCookie("/sucursales?size=5&page=1", cookieOp1).body().contains("Centro Azuero Editado"));
        assertEquals(302, postFormWithCookie("/sucursales/eliminar", cookieOp1, "sucursalId=SUC-07").statusCode());
        assertFalse(getWithCookie("/sucursales?size=20&page=1", cookieOp1).body().contains("Sucursal Paginada 7"));

        // División Territorial: /paises, /provincias, /distritos, /corregimientos (CRUD JettraFluxModal + JettraConfirmDialog)
        HttpResponse<String> paisesPage = getWithCookie("/paises", cookieOp1);
        assertEquals(200, paisesPage.statusCode());
        assertTrue(paisesPage.body().contains("id=\"pais-form-modal\"") && paisesPage.body().contains("id=\"btn-nuevo-pais\""));
        assertTrue(paisesPage.body().contains("Panamá") && paisesPage.body().contains("confirm-delete-pais"));
        assertEquals(302, postFormWithCookie("/paises", cookieOp1, "codigoIso=CR&nombre=Costa+Rica&codigoTelefonico=%2B506&activo=true").statusCode());
        assertTrue(getWithCookie("/paises", cookieOp1).body().contains("Costa Rica"));
        assertEquals(302, postFormWithCookie("/paises/editar", cookieOp1, "paisId=PAIS-PA&codigoIso=PA&nombre=Rep%C3%BAblica+de+Panam%C3%A1&codigoTelefonico=%2B507&activo=true").statusCode());
        assertTrue(getWithCookie("/paises", cookieOp1).body().contains("República de Panamá"));
        assertEquals(200, getWithCookie("/paises/imprimir", cookieOp1).statusCode());
        assertEquals(200, getWithCookie("/paises/exportar-xls", cookieOp1).statusCode());

        // RF-09: Visibilidad de opciones SelectOne en tema oscuro/claro + Panamá por defecto y cascada reactiva
        assertTrue(dash1.body().contains("color-scheme: dark;")
                        && dash1.body().contains("color-scheme: light;")
                        && dash1.body().contains("[data-theme=\"dark\"] select option")
                        && dash1.body().contains("[data-theme=\"white\"] select option"),
                "RF-09: Todos los SelectOne deben definir contraste explícito en sus option para tema oscuro y claro");

        HttpResponse<String> provDefault = getWithCookie("/provincias", cookieOp1);
        assertEquals(200, provDefault.statusCode());
        assertTrue(provDefault.body().contains("value=\"PAIS-PA\" selected")
                        && provDefault.body().contains("onchange=\"this.form.submit()\"")
                        && provDefault.body().contains("Los Santos"),
                "RF-09: /provincias debe seleccionar Panamá por defecto, mostrar sus provincias y recargar al cambiar país");

        HttpResponse<String> distDefault = getWithCookie("/distritos", cookieOp1);
        assertEquals(200, distDefault.statusCode());
        assertTrue(distDefault.body().contains("value=\"PAIS-PA\" selected")
                        && distDefault.body().contains("value=\"PROV-LS\" selected")
                        && distDefault.body().contains("Las Tablas")
                        && distDefault.body().contains("paisSel.form.submit()")
                        && distDefault.body().contains("provSel.form.submit()"),
                "RF-09: /distritos debe seleccionar Panamá y su provincia por defecto y actualizar al cambiar SelectOne");

        HttpResponse<String> corrDefault = getWithCookie("/corregimientos", cookieOp1);
        assertEquals(200, corrDefault.statusCode());
        assertTrue(corrDefault.body().contains("value=\"PAIS-PA\" selected")
                        && corrDefault.body().contains("value=\"PROV-LS\" selected")
                        && corrDefault.body().contains("value=\"DIST-LT\" selected")
                        && corrDefault.body().contains("Las Tablas Cabecera")
                        && corrDefault.body().contains("distSel.form.submit()"),
                "RF-09: /corregimientos debe seleccionar Panamá, provincia y distrito por defecto y actualizar en cascada");

        HttpResponse<String> provPage = getWithCookie("/provincias?paisId=PAIS-PA", cookieOp1);
        assertEquals(200, provPage.statusCode());
        assertTrue(provPage.body().contains("id=\"provincia-form-modal\"") && provPage.body().contains("id=\"btn-nuevo-provincia\""));
        assertTrue(provPage.body().contains("Los Santos") && provPage.body().contains("confirm-delete-provincia"));
        assertEquals(302, postFormWithCookie("/provincias", cookieOp1, "paisId=PAIS-PA&codigo=06&nombre=Herrera&activo=true").statusCode());
        assertTrue(getWithCookie("/provincias?paisId=PAIS-PA", cookieOp1).body().contains("Herrera"));
        assertEquals(200, getWithCookie("/provincias/imprimir?paisId=PAIS-PA", cookieOp1).statusCode());
        assertEquals(200, getWithCookie("/provincias/exportar-xls?paisId=PAIS-PA", cookieOp1).statusCode());

        HttpResponse<String> distPage = getWithCookie("/distritos?provinciaId=PROV-LS", cookieOp1);
        assertEquals(200, distPage.statusCode());
        assertTrue(distPage.body().contains("id=\"distrito-form-modal\"") && distPage.body().contains("id=\"btn-nuevo-distrito\""));
        assertTrue(distPage.body().contains("Las Tablas") && distPage.body().contains("confirm-delete-distrito"));
        // RF-08 Accion-0 (/distritos): filtros en cascada País + Provincia + Distrito y diálogo País + Provincia
        assertTrue(distPage.body().contains("id=\"dist-filter-pais\"")
                        && distPage.body().contains("id=\"dist-filter-provincia\"")
                        && distPage.body().contains("id=\"dist-filter-distrito\""),
                "RF-08: /distritos debe incluir Select One País + Provincia + Distrito en el filtro principal");
        assertTrue(distPage.body().contains("id=\"distrito-pais-select\"")
                        && distPage.body().contains("id=\"distrito-parent-select\"")
                        && distPage.body().contains("saseipModalDistOnPaisChange()"),
                "RF-08: el diálogo de /distritos debe incluir Select One País y Provincia en cascada");
        assertTrue(distPage.body().contains("data-pais-id=\"PAIS-PA\"") && distPage.body().contains("data-parent-id=\"PROV-LS\""));
        HttpResponse<String> distCascadeFilter = getWithCookie("/distritos?paisId=PAIS-PA&provinciaId=PROV-LS&distritoId=DIST-LT", cookieOp1);
        assertEquals(200, distCascadeFilter.statusCode());
        assertTrue(distCascadeFilter.body().contains("Las Tablas"));
        assertEquals(302, postFormWithCookie("/distritos", cookieOp1, "provinciaId=PROV-LS&codigo=0703&nombre=Guarar%C3%A9&activo=true").statusCode());
        assertTrue(getWithCookie("/distritos?provinciaId=PROV-LS", cookieOp1).body().contains("Guararé"));
        assertEquals(200, getWithCookie("/distritos/imprimir?paisId=PAIS-PA&provinciaId=PROV-LS", cookieOp1).statusCode());
        assertEquals(200, getWithCookie("/distritos/exportar-xls?paisId=PAIS-PA&provinciaId=PROV-LS", cookieOp1).statusCode());

        HttpResponse<String> corrPage = getWithCookie("/corregimientos?distritoId=DIST-LT", cookieOp1);
        assertEquals(200, corrPage.statusCode());
        assertTrue(corrPage.body().contains("id=\"corregimiento-form-modal\"") && corrPage.body().contains("id=\"btn-nuevo-corregimiento\""));
        assertTrue(corrPage.body().contains("Las Tablas Cabecera") && corrPage.body().contains("confirm-delete-corregimiento"));
        // RF-08 Accion-0 (/corregimientos): filtros País + Provincia + Distrito + Corregimiento y diálogo País + Provincia + Distrito
        assertTrue(corrPage.body().contains("id=\"corr-filter-pais\"")
                        && corrPage.body().contains("id=\"corr-filter-provincia\"")
                        && corrPage.body().contains("id=\"corr-filter-distrito\"")
                        && corrPage.body().contains("id=\"corr-filter-corregimiento\""),
                "RF-08: /corregimientos debe incluir Select One País + Provincia + Distrito + Corregimiento en el filtro principal");
        assertTrue(corrPage.body().contains("id=\"corregimiento-pais-select\"")
                        && corrPage.body().contains("id=\"corregimiento-provincia-select\"")
                        && corrPage.body().contains("id=\"corregimiento-parent-select\"")
                        && corrPage.body().contains("saseipModalCorrOnPaisChange()")
                        && corrPage.body().contains("saseipModalCorrOnProvChange()"),
                "RF-08: el diálogo de /corregimientos debe incluir Select One País, Provincia y Distrito en cascada");
        assertTrue(corrPage.body().contains("data-pais-id=\"PAIS-PA\"")
                && corrPage.body().contains("data-provincia-id=\"PROV-LS\"")
                && corrPage.body().contains("data-parent-id=\"DIST-LT\""));
        HttpResponse<String> corrCascadeFilter = getWithCookie("/corregimientos?paisId=PAIS-PA&provinciaId=PROV-LS&distritoId=DIST-LT&corregimientoId=CORR-LTC", cookieOp1);
        assertEquals(200, corrCascadeFilter.statusCode());
        assertTrue(corrCascadeFilter.body().contains("Las Tablas Cabecera"));
        assertEquals(302, postFormWithCookie("/corregimientos", cookieOp1, "distritoId=DIST-LT&codigo=070202&nombre=Santo+Domingo&activo=true").statusCode());
        assertTrue(getWithCookie("/corregimientos?distritoId=DIST-LT", cookieOp1).body().contains("Santo Domingo"));
        assertEquals(302, postFormWithCookie("/corregimientos/editar", cookieOp1, "corregimientoId=CORR-LTC&distritoId=DIST-LT&codigo=070201&nombre=Las+Tablas+Centro&activo=true").statusCode());
        assertTrue(getWithCookie("/corregimientos?distritoId=DIST-LT", cookieOp1).body().contains("Las Tablas Centro"));
        assertEquals(302, postFormWithCookie("/corregimientos/eliminar", cookieOp1, "corregimientoId=CORR-LTC").statusCode());
        assertFalse(getWithCookie("/corregimientos?distritoId=DIST-LT", cookieOp1).body().contains("Las Tablas Centro"));
        assertEquals(200, getWithCookie("/corregimientos/imprimir?paisId=PAIS-PA&provinciaId=PROV-LS&distritoId=DIST-LT", cookieOp1).statusCode());
        assertEquals(200, getWithCookie("/corregimientos/exportar-xls?paisId=PAIS-PA&provinciaId=PROV-LS&distritoId=DIST-LT", cookieOp1).statusCode());

        HttpResponse<String> cotPage = getWithCookie("/centro-ei/cotizaciones", cookieOp1);
        assertEquals(200, cotPage.statusCode());
        assertTrue(cotPage.body().contains("Añadir nueva línea de ensayo"));
        assertTrue(cotPage.body().contains("1971-2026"));

        HttpResponse<String> infOp2 = getWithCookie("/informes", cookieOp2);
        assertEquals(200, infOp2.statusCode());
        assertTrue(infOp2.body().contains("Reporte Anual de Producción y Servicios"));
        assertFalse(infOp2.body().contains("RA-LSEMA-0002"), "No debe mostrar código de documento en informes");
        assertTrue(infOp2.body().contains("operador2"), "La firma del informe debe pertenecer al operador2 autenticado");
        assertTrue(infOp2.body().contains("Roger Rodríguez"),
                "RF-19 Accion-0: /informes debe mostrar el nombre completo del operador autenticado");

        // RF-19 Accion-1 y Accion-2: auto-filtrado en SelectOne de /sucursales y /provincias
        assertTrue(sucPage1.body().contains("name=\"empresaId\"") && sucPage1.body().contains("onchange=\"this.form.submit()\""),
                "RF-19 Accion-1: /sucursales debe actualizar el datatable automáticamente al cambiar el SelectOne de empresas");
        assertTrue(provPage.body().contains("name=\"paisId\"") && provPage.body().contains("onchange=\"this.form.submit()\""),
                "RF-19 Accion-2: /provincias debe actualizar el datatable automáticamente al cambiar el SelectOne de país");
        // RF-19 Accion-0: verificar nombre completo del usuario logueado en otros reportes imprimibles
        for (String printPath : List.of("/empresas/imprimir", "/sucursales/imprimir", "/clientes/imprimir",
                "/tecnicos/imprimir", "/paises/imprimir", "/provincias/imprimir")) {
            HttpResponse<String> pr = getWithCookie(printPath, cookieAdmin);
            assertEquals(200, pr.statusCode(), "Debe cargar " + printPath);
            assertTrue(pr.body().contains("Administrador SASEIP") && !pr.body().contains("saseip.admin"),
                    "RF-19 Accion-0: " + printPath + " debe imprimir el nombre completo del usuario logueado");
        }

        // RF-14 (Acciones 0..7): Validación de no duplicados en /sucursales, /clientes, /empresas, /tecnicos, /paises, /provincias, /distritos y /corregimientos
        HttpResponse<String> dupSucWeb = postFormWithCookie("/sucursales", cookieOp1,
                "empresaId=EMP-01&nombreSede=Sucursal+Repetida&codigoCentro=CRA-01&provincia=Los+Santos");
        assertEquals(302, dupSucWeb.statusCode());
        assertTrue(dupSucWeb.headers().firstValue("Location").orElse("").contains("err="),
                "RF-14 Accion-0: /sucursales debe rechazar código de sucursal repetido");

        HttpResponse<String> dupCliWeb = postFormWithCookie("/clientes", cookieOp1,
                "tipoCliente=JURIDICO&identificacion=155650059-2-2017&digitoVerificador=25&nombreORazonSocial=Dup&correoElectronico=dup@utp.pa");
        assertEquals(302, dupCliWeb.statusCode());
        assertTrue(dupCliWeb.headers().firstValue("Location").orElse("").contains("err="),
                "RF-14 Accion-1: /clientes debe rechazar cédula/RUC repetida");

        HttpResponse<String> dupEmpWeb = postFormWithCookie("/empresas", cookieOp1,
                "nombre=Empresa+Dup&siglas=DUP&ruc=8-NT-1-12515&dv=59&direccionSedeCentral=Panama");
        assertEquals(302, dupEmpWeb.statusCode());
        assertTrue(dupEmpWeb.headers().firstValue("Location").orElse("").contains("err="),
                "RF-14 Accion-2: /empresas debe rechazar RUC repetido");

        HttpResponse<String> dupTecWeb = postFormWithCookie("/tecnicos", cookieOp1,
                "cedula=7-701-1122&nombreCompleto=Tecnico+Dup&cargo=Analista");
        assertEquals(302, dupTecWeb.statusCode());
        assertTrue(dupTecWeb.headers().firstValue("Location").orElse("").contains("err="),
                "RF-14 Accion-3: /tecnicos debe rechazar cédula repetida");

        HttpResponse<String> dupPaisWeb = postFormWithCookie("/paises", cookieOp1,
                "id=PAIS-PA&codigoIso=ZZ&nombre=Pais+Dup&codigoTelefonico=%2B999&activo=true");
        assertEquals(302, dupPaisWeb.statusCode());
        assertTrue(dupPaisWeb.headers().firstValue("Location").orElse("").contains("err="),
                "RF-14 Accion-4: /paises debe rechazar ID repetido");

        HttpResponse<String> dupProvWeb = postFormWithCookie("/provincias", cookieOp1,
                "id=PROV-LS&paisId=PAIS-PA&codigo=99&nombre=Prov+Dup&activo=true");
        assertEquals(302, dupProvWeb.statusCode());
        assertTrue(dupProvWeb.headers().firstValue("Location").orElse("").contains("err="),
                "RF-14 Accion-5: /provincias debe rechazar ID repetido");

        HttpResponse<String> dupDistWeb = postFormWithCookie("/distritos", cookieOp1,
                "id=DIST-LT&provinciaId=PROV-LS&codigo=9999&nombre=Dist+Dup&activo=true");
        assertEquals(302, dupDistWeb.statusCode());
        assertTrue(dupDistWeb.headers().firstValue("Location").orElse("").contains("err="),
                "RF-14 Accion-6: /distritos debe rechazar ID repetido");

        HttpResponse<String> dupCorrWeb = postFormWithCookie("/corregimientos", cookieOp1,
                "id=CORR-2&distritoId=DIST-LT&codigo=999999&nombre=Corr+Dup&activo=true");
        assertEquals(302, dupCorrWeb.statusCode());
        assertTrue(dupCorrWeb.headers().firstValue("Location").orElse("").contains("err="),
                "RF-14 Accion-7: /corregimientos debe rechazar ID repetido");

        // RF-20: /acuerdos en menú lateral, CRUD modal estricto JettraFlux, paginación, unicidad, Imprimir y Exportar XLS
        assertTrue(dash1.body().contains("href=\"/acuerdos\""), "RF-20: El menú lateral debe incluir el enlace /acuerdos");
        HttpResponse<String> acuPage1 = getWithCookie("/acuerdos?size=5&page=1", cookieOp1);
        assertEquals(200, acuPage1.statusCode());
        assertTrue(acuPage1.body().contains("acuerdos-datatable-pagination") && acuPage1.body().contains("Página 1 de 2"),
                "RF-20: /acuerdos debe tener paginación");
        assertTrue(acuPage1.body().contains("id=\"acuerdo-form-modal\"")
                        && acuPage1.body().contains("id=\"btn-nuevo-acuerdo\"")
                        && acuPage1.body().contains("saseipOpenAcuerdoNuevo(")
                        && acuPage1.body().contains("saseipOpenAcuerdoEditar(this)")
                        && acuPage1.body().contains("confirm-delete-acuerdo"),
                "RF-20: /acuerdos debe abrir el formulario en JettraFluxModal y usar JettraConfirmDialog");
        assertFalse(acuPage1.body().contains("if(event.target===this){JettraFluxModal.close("),
                "RF-12/RF-20: El diálogo de /acuerdos debe ser estrictamente modal");
        assertTrue(acuPage1.body().contains("name=\"clienteId\"") && acuPage1.body().contains("onchange=\"this.form.submit()\""),
                "RF-20: /acuerdos debe auto-filtrar por cliente al cambiar el SelectOne");
        HttpResponse<String> acuEditView = getWithCookie("/acuerdos?editId=ACU-01&size=5&page=1", cookieOp1);
        assertEquals(200, acuEditView.statusCode());
        assertTrue(acuEditView.body().contains("id=\"acuerdo-form-modal\"") && acuEditView.body().contains("display:flex;")
                && acuEditView.body().contains("action=\"/acuerdos/editar\""));
        assertEquals(302, postFormWithCookie("/acuerdos", cookieOp1,
                "acuerdo=ACU-2026-999&clienteId=CLI-01&descripcion=Acuerdo+Nuevo+RF20&monto=4500.00&fechainicio=2026-02-01&fechafin=2026-11-30").statusCode());
        assertTrue(getWithCookie("/acuerdos?size=25&page=1", cookieOp1).body().contains("Acuerdo Nuevo RF20"));
        HttpResponse<String> dupAcuWeb = postFormWithCookie("/acuerdos", cookieOp1,
                "acuerdo=ACU-2026-001&clienteId=CLI-01&descripcion=Dup&monto=100&fechainicio=2026-01-01&fechafin=2026-12-31");
        assertTrue(dupAcuWeb.headers().firstValue("Location").orElse("").contains("err="),
                "RF-20: /acuerdos debe rechazar código de acuerdo duplicado");
        assertEquals(302, postFormWithCookie("/acuerdos/editar", cookieOp1,
                "acuerdoId=ACU-01&acuerdo=ACU-2026-001&clienteId=CLI-01&descripcion=Convenio+Editado+RF20&monto=9900.00&fechainicio=2026-01-01&fechafin=2027-01-01").statusCode());
        assertTrue(getWithCookie("/acuerdos?size=5&page=1", cookieOp1).body().contains("Convenio Editado RF20"));
        assertEquals(302, postFormWithCookie("/acuerdos/eliminar", cookieOp1, "acuerdoId=ACU-07").statusCode());
        assertFalse(getWithCookie("/acuerdos?size=25&page=1", cookieOp1).body().contains("Acuerdo Paginado 7"));
        HttpResponse<String> acuPrint = getWithCookie("/acuerdos/imprimir?clienteId=CLI-01", cookieOp1);
        assertEquals(200, acuPrint.statusCode());
        assertTrue(acuPrint.body().contains("Convenio Editado RF20") && acuPrint.body().contains("Cindy Santamaría")
                && acuPrint.body().contains("Cliente: "));
        HttpResponse<String> acuXls = getWithCookie("/acuerdos/exportar-xls?clienteId=CLI-01", cookieOp1);
        assertEquals(200, acuXls.statusCode());
        assertTrue(acuXls.body().contains("<Workbook") && acuXls.body().contains("Convenio Editado RF20")
                && acuXls.body().contains("Fecha y Hora: "));

        // RF-03: Verificar carga de message.properties y renderizado de etiquetas externalizadas
        for (String key : List.of(
                "login.title", "dashboard.kpi.clientes.title", "jwt.detail.title",
                "clientes.dir.title", "proyectos.list.title", "empresas.dir.title",
                "sucursales.dir.title", "paises.dir.title", "provincias.dir.title",
                "distritos.dir.title", "corregimientos.dir.title",
                "tecnicos.list.title", "categoriaensayo.dir.title", "normas.catalog.title",
                "cotizaciones.title", "ordenes.title", "facturas.title", "informes.title")) {
            assertTrue(SaseipMessages.containsKey(key), "message.properties debe contener la clave " + key);
            assertFalse(SaseipMessages.get(key).equals(key), "La clave " + key + " debe resolver a un texto válido");
        }
        assertTrue(cliPage1.body().contains(SaseipMessages.get("clientes.dir.title")));
        assertTrue(empPage1.body().contains(SaseipMessages.get("empresas.dir.title")));
        assertTrue(sucPage1.body().contains(SaseipMessages.get("sucursales.dir.title")));
        assertTrue(cotPage.body().contains(SaseipMessages.get("cotizaciones.title")));
        assertTrue(infOp2.body().contains(SaseipMessages.get("informes.title")));

        // RF-05 Problema A: Verificar iconos Unicode UTF-8 válidos (sin mojibake) y reglas CSS autocontenidas para fas fa-*
        assertEquals("💾 Guardar Cambios", SaseipMessages.get("common.btn.save_changes"));
        assertEquals("✏️ Editar", SaseipMessages.get("common.btn.edit"));
        assertEquals("🗑️ Eliminar", SaseipMessages.get("common.btn.delete"));
        assertEquals("🔍 Buscar", SaseipMessages.get("common.btn.search"));
        assertEquals("🏠 Inicio / Dashboard", SaseipMessages.get("layout.menu.dashboard"));
        assertEquals("🔐 JWT Activo", SaseipMessages.get("layout.jwt.active"));
        assertFalse(dash1.body().contains("Ã³"), "Dashboard no debe contener mojibake UTF-8");
        assertFalse(dash1.body().contains("ð\u009f"), "Dashboard no debe contener emojis corruptos");
        assertFalse(cliPage1.body().contains("Ã¡"), "Clientes no debe contener mojibake UTF-8");
        assertTrue(cliPage1.body().contains("i.fas.fa-exclamation-triangle::before"),
                "Debe incluir reglas CSS autocontenidas para los iconos FontAwesome de JettraConfirmDialog");
        assertTrue(cliPage1.body().contains("i.fas.fa-database::before"),
                "Debe incluir regla CSS autocontenida para fa-database en JettraConfirmDialog");
        assertTrue(cliPage1.body().contains("i.fas.fa-trash-alt::before"),
                "Debe incluir regla CSS autocontenida para fa-trash-alt en JettraConfirmDialog");
        assertTrue(dash1.body().contains("Noto Color Emoji"), "Debe incluir fuentes emoji de respaldo");
        int sansIdx = dash1.body().indexOf("sans-serif, 'Apple Color Emoji'");
        assertTrue(sansIdx > 0, "sans-serif debe preceder a las fuentes emoji para evitar espacios anchos de Noto Color Emoji en Linux");

        // RF-12: Todos los diálogos deben ser estrictamente modales (sin cierre por clic fuera ni Escape)
        assertTrue(dash1.body().contains("RF-12: Diálogos estrictamente modales")
                        && dash1.body().contains("window.JettraFluxModal ="),
                "RF-12: SaseipLayoutView debe preinicializar JettraFluxModal en modo modal estricto sin listener Escape");
        for (HttpResponse<String> modalPage : List.of(empPage1, sucPage1, cliPage1, pryPage1, tecPage1, nrmPage1, catPage1, paisesPage, provPage, distPage, corrPage)) {
            assertFalse(modalPage.body().contains("if(event.target===this){JettraFluxModal.close("),
                    "RF-12: Ningún diálogo modal debe cerrarse al hacer clic fuera del cuadro de diálogo");
        }

        // RF-22: Login con Institution/Campus/Departament específicos (UTP / Veraguas / FATLAB) + CRUD UI
        HttpResponse<String> loginVeraguas = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + "/login"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                "username=saseip.admin&password=pass123&institutionId=INST-UTP&campusId=CAMP-VERAGUAS&departamentId=DEPT-VERAGUAS-FATLAB"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(302, loginVeraguas.statusCode());
        String cookieVeraguas = loginVeraguas.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];

        HttpResponse<String> dashVeraguas = getWithCookie("/dashboard", cookieVeraguas);
        assertEquals(200, dashVeraguas.statusCode());
        assertTrue(dashVeraguas.body().contains("UTP • Veraguas • FATLAB"),
                "RF-22: La sesión debe conservar y mostrar Institution • Campus • Departament");
        assertTrue(dashVeraguas.body().contains("nav-section-organizacion")
                && dashVeraguas.body().contains("href=\"/institutions\"")
                && dashVeraguas.body().contains("href=\"/campus\"")
                && dashVeraguas.body().contains("href=\"/departaments\"")
                && dashVeraguas.body().contains("href=\"/usuarios\""));

        HttpResponse<String> jwtApiVeraguas = getWithCookie("/api/jwt-status", cookieVeraguas);
        assertEquals(200, jwtApiVeraguas.statusCode());
        assertTrue(jwtApiVeraguas.body().contains("DEPT-VERAGUAS-FATLAB")
                && jwtApiVeraguas.body().contains("CAMP-VERAGUAS")
                && jwtApiVeraguas.body().contains("INST-UTP"));

        HttpResponse<String> instPage = getWithCookie("/institutions", cookieVeraguas);
        assertEquals(200, instPage.statusCode());
        assertTrue(instPage.body().contains("institution-form-modal") && instPage.body().contains("Universidad Tecnológica de Panamá"));
        assertEquals(302, postFormWithCookie("/institutions", cookieVeraguas,
                "code=UP&name=Universidad+de+Panama&ruc=8-NT-999&dv=1&address=Panama&active=true").statusCode());
        assertTrue(getWithCookie("/institutions", cookieVeraguas).body().contains("Universidad de Panama"));

        HttpResponse<String> campPage = getWithCookie("/campus", cookieVeraguas);
        assertEquals(200, campPage.statusCode());
        assertTrue(campPage.body().contains("campus-form-modal") && campPage.body().contains("Azuero") && campPage.body().contains("Veraguas"));

        HttpResponse<String> deptPage = getWithCookie("/departaments", cookieVeraguas);
        assertEquals(200, deptPage.statusCode());
        assertTrue(deptPage.body().contains("departament-form-modal") && deptPage.body().contains("LSEMA") && deptPage.body().contains("TALLER DE PRODUCCION"));

        HttpResponse<String> usrPage = getWithCookie("/usuarios", cookieVeraguas);
        assertEquals(200, usrPage.statusCode());
        assertTrue(usrPage.body().contains("usuario-form-modal") && usrPage.body().contains("saseip.admin")
                && usrPage.body().contains("id=\"usr-assign-inst\"")
                && usrPage.body().contains("id=\"usr-assign-campus\"")
                && usrPage.body().contains("id=\"usr-assign-dept\"")
                && usrPage.body().contains("id=\"usr-assign-role\"")
                && usrPage.body().contains("id=\"btn-add-role-assignment\"")
                && usrPage.body().contains("name=\"roleAssignmentsJson\""));
        assertEquals(302, postFormWithCookie("/usuarios", cookieVeraguas,
                "username=multi.web&fullName=Carlos+Multi&email=carlos@utp.ac.pa&roles=SECRETARIA_RECEPCION&departamentIds=DEPT-AZUERO-LSEMA&departamentIds=DEPT-VERAGUAS-FATLAB&active=true").statusCode());
        assertTrue(getWithCookie("/usuarios", cookieVeraguas).body().contains("Carlos Multi"));
    }

    @Test
    @DisplayName("RF-26: Administración de permisos por rol (JettraFlux + JS nativo) y aplicación en navegación/formularios")
    public void testGestionGranularPermisosEnUiYNavegacion() throws Exception {
        String adminCookie = loginAndGetCookie("saseip.admin", "pass123");
        String visitanteCookie = loginAndGetCookie("visitante", "visita2025");

        // 1. Vista /permisos para ADMINISTRADOR construida con JettraFlux y JS nativo (sin jQuery)
        HttpResponse<String> permPage = getWithCookie("/permisos", adminCookie);
        assertEquals(200, permPage.statusCode());
        assertTrue(permPage.body().contains("id=\"perm-role-select\""), "Debe incluir selector de rol");
        assertTrue(permPage.body().contains("id=\"perm-menus-container\""), "Debe incluir sección de menús y submenús");
        assertTrue(permPage.body().contains("id=\"perm-forms-container\""), "Debe incluir matriz CRUD de formularios");
        assertTrue(permPage.body().contains("id=\"perm-btn-save\""), "Debe incluir botón Guardar cambios");
        assertTrue(permPage.body().contains("MENU OPERACION LSEMA"), "Debe listar MENU OPERACION LSEMA");
        assertFalse(permPage.body().contains("jquery"), "No debe depender de jQuery");
        // RF-25: Indicador de cambios sin guardar, botón Descartar y diálogo modal estricto al cambiar rol
        assertTrue(permPage.body().contains("id=\"perm-dirty-badge\"")
                        && permPage.body().contains("id=\"perm-btn-discard\"")
                        && permPage.body().contains("id=\"perm-unsaved-modal\"")
                        && permPage.body().contains("permConfirmRoleSwitch")
                        && permPage.body().contains("permCancelRoleSwitch"),
                "RF-25: /permisos debe advertir ante cambios sin guardar al cambiar de rol");
        assertFalse(permPage.body().contains("if(event.target===this){JettraFluxModal.close("),
                "RF-12/RF-25: El modal de cambios sin guardar en /permisos debe ser estrictamente modal");
        assertFalse(permPage.body().contains("thead.innerHTML"),
                "RF-25: /permisos debe construir la tabla con DOM API limpio sin raw innerHTML");
        // RF-25 / RF-29: /usuarios debe permitir asignar el rol VISITANTE junto a los roles institucionales en #usr-assign-role
        HttpResponse<String> usrRolesPage = getWithCookie("/usuarios", adminCookie);
        assertEquals(200, usrRolesPage.statusCode());
        assertTrue(usrRolesPage.body().contains("id=\"usr-assign-role\"") && usrRolesPage.body().contains("value=\"VISITANTE\""),
                "RF-25/RF-29: /usuarios debe incluir el rol VISITANTE en el selector de asignaciones por departamento");
        // RF-25: Alias proxy GET /api/permisos/rol/{rolId}
        HttpResponse<String> rolProxy = getWithCookie("/api/permisos/rol/VISITANTE", adminCookie);
        assertEquals(200, rolProxy.statusCode(), "RF-25: GET /api/permisos/rol/VISITANTE debe retornar 200");

        // 2. Navegación de VISITANTE: oculta MENU OPERACION LSEMA (nav-section-general) y mantiene MENU GEOGRAFIA
        HttpResponse<String> visitDash = getWithCookie("/dashboard", visitanteCookie);
        assertEquals(200, visitDash.statusCode());
        assertFalse(visitDash.body().contains("id=\"nav-section-general\""), "VISITANTE no debe ver MENU OPERACION LSEMA en el menú");
        assertFalse(visitDash.body().contains("id=\"nav-section-organizacion\""), "VISITANTE no debe ver MENU ORGANIZACION en el menú");
        assertTrue(visitDash.body().contains("id=\"nav-section-geografia\""), "VISITANTE debe ver MENU GEOGRAFIA permitido");

        // 3. Acceso directo de VISITANTE a /clientes y /permisos -> 403 Acceso Denegado
        HttpResponse<String> visitCliDenied = getWithCookie("/clientes", visitanteCookie);
        assertEquals(403, visitCliDenied.statusCode(), "Acceso directo a /clientes debe ser 403 cuando MENU OPERACION LSEMA está denegado");
        assertTrue(visitCliDenied.body().contains("Acceso Denegado"));

        HttpResponse<String> visitPermDenied = getWithCookie("/permisos", visitanteCookie);
        assertEquals(403, visitPermDenied.statusCode(), "VISITANTE no puede acceder a /permisos");

        // 4. Acceso de VISITANTE a /paises (solo lectura): 200 con banner solo lectura, SIN botones Nuevo/Editar/Eliminar en HTML, y POST/editId bloqueados (403)
        HttpResponse<String> visitPaises = getWithCookie("/paises", visitanteCookie);
        assertEquals(200, visitPaises.statusCode());
        assertTrue(visitPaises.body().contains("saseip-readonly-banner"), "Formulario solo lectura debe mostrar aviso de Modo Solo Lectura");
        assertTrue(visitPaises.body().contains("data-perm-read=\"true\"") && visitPaises.body().contains("data-perm-create=\"false\""));
        assertFalse(visitPaises.body().contains("id=\"btn-nuevo-pais\""), "RF-27: Sin canCreate no debe renderizar botón Nuevo en HTML");
        assertFalse(visitPaises.body().contains("✏️ Editar"), "RF-27: Sin canEdit no debe renderizar botón Editar en HTML");
        assertFalse(visitPaises.body().contains("🗑️ Eliminar"), "RF-27: Sin canDelete no debe renderizar botón Eliminar en HTML");
        assertFalse(visitPaises.body().contains("id=\"pais-form-modal\""), "RF-27: Sin canCreate/canEdit no debe renderizar modal de edición en HTML");

        // RF-27: Acceso directo sin sesión -> 302 a /login en páginas y 401 en /api/*
        HttpResponse<String> unauthEmp = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + webPort + "/empresas")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(302, unauthEmp.statusCode(), "RF-27: URL directa /empresas sin sesión debe redirigir a /login");
        HttpResponse<String> unauthApi = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + webPort + "/api/permisos/catalogo")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(401, unauthApi.statusCode(), "RF-27: API /api/permisos/catalogo sin sesión debe retornar 401");

        // RF-27: Acceso directo a /paises?editId=PAIS-PA sin permiso canEdit -> 403
        HttpResponse<String> visitEditPaisDenied = getWithCookie("/paises?editId=PAIS-PA", visitanteCookie);
        assertEquals(403, visitEditPaisDenied.statusCode(), "RF-27: URL directa con editId sin permiso canEdit debe retornar 403");

        // RF-27: Acceso directo a /empresas sin permiso -> 403
        HttpResponse<String> visitEmpDenied = getWithCookie("/empresas", visitanteCookie);
        assertEquals(403, visitEmpDenied.statusCode(), "RF-27: URL directa /empresas sin permiso debe retornar 403");

        // RF-27: Dashboard de VISITANTE oculta tarjetas de módulos denegados y muestra las permitidas
        assertFalse(visitDash.body().contains("href=\"/centro-ei/cotizaciones\""), "RF-27: Dashboard no debe mostrar tarjeta a módulo denegado");
        assertTrue(visitDash.body().contains("href=\"/informes\""), "RF-27: Dashboard debe mostrar tarjeta a módulo permitido");

        HttpResponse<String> visitCreatePaisDenied = postFormWithCookie("/paises", visitanteCookie,
                "codigoIso=XX&nombre=Bloqueado&codigoTelefonico=+999&activo=true");
        assertEquals(403, visitCreatePaisDenied.statusCode(), "POST /paises debe rechazarse con 403 en modo solo lectura");

        // 5. ADMIN guarda cambio de permisos vía PUT /api/permisos/roles/VISITANTE y se refleja de inmediato
        HttpResponse<String> putPerm = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + "/api/permisos/roles/VISITANTE"))
                        .header("Cookie", adminCookie)
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString("""
                                {"roleId":"VISITANTE","menus":[{"menuCode":"MENU_OPERACION_LSEMA","menuAccess":true}],"submenus":[{"submenuCode":"SUBMENU_CLIENTES","menuCode":"MENU_OPERACION_LSEMA","submenuAccess":true}],"forms":[{"formCode":"clientes","canRead":true,"canCreate":true,"canEdit":false,"canDelete":false}]}
                                """))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, putPerm.statusCode());

        // Reflejo inmediato sin relogin: VISITANTE ahora puede abrir /clientes (HTTP 200) con Nuevo visible, pero SIN Editar ni Eliminar en HTML
        HttpResponse<String> visitCliNowAllowed = getWithCookie("/clientes", visitanteCookie);
        assertEquals(200, visitCliNowAllowed.statusCode(), "Tras guardar permisos, VISITANTE debe poder acceder de inmediato a /clientes");
        assertTrue(visitCliNowAllowed.body().contains("data-perm-create=\"true\"") && visitCliNowAllowed.body().contains("data-perm-delete=\"false\""));
        assertTrue(visitCliNowAllowed.body().contains("id=\"btn-nuevo-cliente\""), "RF-27: Con canCreate=true debe renderizar botón Nuevo");
        assertFalse(visitCliNowAllowed.body().contains("✏️ Editar"), "RF-27: Con canEdit=false no debe renderizar botón Editar");
        assertFalse(visitCliNowAllowed.body().contains("🗑️ Eliminar"), "RF-27: Con canDelete=false no debe renderizar botón Eliminar");
    }

    @Test
    @DisplayName("RF-28: Sincronización de páginas de formularios con @JettraPageSincronized(SyncType.ALL) y diálogo no invasivo")
    public void testJettraPageSincronizedEnFormularios() throws Exception {
        // 1. Verificar anotación @JettraPageSincronized(SyncType.ALL) en todas las vistas de formularios
        for (Class<?> viewClass : List.of(
                io.jettra.saseip.web.flux.ClientesProyectosFluxView.class,
                io.jettra.saseip.web.flux.EmpresasSucursalesFluxView.class,
                io.jettra.saseip.web.flux.TecnicosNormasFluxView.class,
                io.jettra.saseip.web.flux.CotizacionOrdenFluxView.class,
                io.jettra.saseip.web.flux.FacturasInformesFluxView.class,
                io.jettra.saseip.web.flux.OrganizacionFluxView.class,
                io.jettra.saseip.web.flux.GeografiaFluxView.class,
                io.jettra.saseip.web.flux.AcuerdosFluxView.class,
                io.jettra.saseip.web.flux.CategoriaEnsayoFluxView.class,
                io.jettra.saseip.web.flux.PermisosFluxView.class,
                io.jettra.saseip.web.flux.BackupRestoreFluxView.class)) {
            io.jettra.flux.sync.JettraPageSincronized ann = viewClass.getAnnotation(io.jettra.flux.sync.JettraPageSincronized.class);
            assertNotNull(ann, viewClass.getSimpleName() + " debe tener @JettraPageSincronized");
            assertEquals(io.jettra.flux.sync.SyncType.ALL, ann.value(), viewClass.getSimpleName() + " debe usar SyncType.ALL");
        }

        // 2. Dos operadores simultáneos en la misma página (/clientes)
        String cookieOp1 = loginAndGetCookie("lsema.recepcion", "lsema2025");
        String cookieOp2 = loginAndGetCookie("operador2", "op2025");

        HttpResponse<String> cliOp2 = getWithCookie("/clientes", cookieOp2);
        assertEquals(200, cliOp2.statusCode());
        assertTrue(cliOp2.body().contains("id=\"j-sync-popup-container\""), "Debe incluir contenedor del diálogo no invasivo");
        assertTrue(cliOp2.body().contains("data-sync-entity=\"clientes\"") && cliOp2.body().contains("data-sync-type=\"ALL\""));
        assertTrue(cliOp2.body().contains("checkJettraSync") && cliOp2.body().contains("showJettraSyncPopup"));
        assertTrue(cliOp2.body().contains("Actualizar") && cliOp2.body().contains("Más tarde"));

        // 3. Operador 1 actualiza un registro en /clientes -> Operador 2 recibe notificación de cambio
        HttpResponse<String> editRes = postFormWithCookie("/clientes/editar", cookieOp1,
                "clienteId=CLI-02&tipoCliente=NATURAL&identificacion=7-700-0002"
                        + "&digitoVerificador=0&nombreORazonSocial=Cliente+Paginado+2&correoElectronico=sync2@lsema.utp.pa");
        assertEquals(302, editRes.statusCode());

        HttpResponse<String> syncApi = getWithCookie("/api/sync/check?entity=clientes", cookieOp2);
        assertEquals(200, syncApi.statusCode());
        assertTrue(syncApi.body().contains("\"synchronized\":true"));
        assertTrue(syncApi.body().contains("\"entity\":\"clientes\""));
        assertTrue(syncApi.body().contains("\"type\":\"UPDATE\""));
        assertTrue(syncApi.body().contains("\"actorUsername\":\"lsema.recepcion\""));
        assertTrue(syncApi.body().contains("Cindy"));

        // 4. También soporta ?_jtSyncCheck=true directamente sobre la ruta del formulario
        HttpResponse<String> syncDirect = getWithCookie("/clientes?_jtSyncCheck=true", cookieOp2);
        assertEquals(200, syncDirect.statusCode());
        assertTrue(syncDirect.body().contains("\"entity\":\"clientes\"") && syncDirect.body().contains("\"type\":\"UPDATE\""));
    }

    @Test
    @DisplayName("RF-27: Backup/Restore JettraFlux y Login en 2 pasos (1 rol -> Dashboard; múltiples roles -> selector Institución/Campus/Departamento/Rol)")
    public void testBackupRestoreAndTwoStepMultiRoleLoginRf27() throws Exception {
        // 1. RF-30: Consultar roles desde el formulario de login (POST /login/consultar-roles)
        HttpResponse<String> badLookup = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + "/login/consultar-roles"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"saseip.admin\",\"password\":\"wrong\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(401, badLookup.statusCode(), "RF-30: Credenciales incorrectas deben retornar 401 al consultar roles");
        assertTrue(badLookup.body().contains("\"ok\":false") || badLookup.body().contains("\"ok\": false"));

        HttpResponse<String> adminLookup = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + "/login/consultar-roles"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"saseip.admin\",\"password\":\"pass123\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, adminLookup.statusCode(), adminLookup.body());
        assertTrue(adminLookup.body().contains("\"ok\":true") || adminLookup.body().contains("\"ok\": true"));
        assertTrue(adminLookup.body().contains("UTP — Azuero — LSEMA — ADMINISTRADOR"),
                "RF-30: /login/consultar-roles debe retornar la lista Institución+Sede+Departamento+Rol para saseip.admin");
        Map<?, ?> adminLookupMap = new io.jettra.json.JettraJson().fromJson(adminLookup.body(), Map.class);
        String adminPendingId = String.valueOf(adminLookupMap.get("pendingLoginId"));

        // Iniciar sesión seleccionando el rol retornado en la lista
        String adminSelEnc = java.net.URLEncoder.encode(
                "INST-UTP|CAMP-AZUERO|DEPT-AZUERO-LSEMA|ADMINISTRADOR", java.nio.charset.StandardCharsets.UTF_8);
        HttpResponse<String> singleLoginRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + "/login/context"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString("pendingLoginId=" + adminPendingId + "&selectedAssignment=" + adminSelEnc))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(302, singleLoginRes.statusCode());
        assertEquals("/dashboard", singleLoginRes.headers().firstValue("Location").orElse(""),
                "RF-30: Tras seleccionar el rol de la lista debe redirigir a /dashboard");
        String adminCookie = singleLoginRes.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];

        // 1b. RF-30: Consultar roles vía AJAX para usuario multi-rol (multi.user) devuelve ambas combinaciones
        HttpResponse<String> multiLookup = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + "/login/consultar-roles"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"multi.user\",\"password\":\"multi2025\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, multiLookup.statusCode(), multiLookup.body());
        assertTrue(multiLookup.body().contains("UTP — Azuero — LSEMA — ADMINISTRADOR")
                && multiLookup.body().contains("UTP — Veraguas — FATLAB — VISITANTE"),
                "RF-30: /login/consultar-roles debe listar todos los roles (Institución+Sede+Departamento+Rol) del usuario");

        // 2. Flujo POST /login (sin JS) también consulta saseipback y muestra la lista en /login/context?token=...
        HttpResponse<String> multiStep1 = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + "/login"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString("username=multi.user&password=multi2025"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(302, multiStep1.statusCode());
        String ctxLoc = multiStep1.headers().firstValue("Location").orElse("");
        assertTrue(ctxLoc.startsWith("/login/context?token="),
                "RF-30: POST /login sin selección previa debe mostrar la lista de roles (/login/context), recibido: " + ctxLoc);
        assertTrue(multiStep1.headers().firstValue("Set-Cookie").isEmpty(),
                "RF-30: No debe emitir cookie de sesión antes de seleccionar el rol de la lista");

        // 3. Consultar Paso 2 (/login/context?token=...) y verificar lista Institución + Sede + Departamento + Rol (RF-29 Accion-2)
        HttpResponse<String> ctxPage = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + webPort + ctxLoc)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, ctxPage.statusCode());
        assertTrue(ctxPage.body().contains("id=\"saseip-login-step2-form\""));
        assertTrue(ctxPage.body().contains("id=\"login-role-assignment\"")
                && ctxPage.body().contains("name=\"selectedAssignment\""),
                "RF-29: Paso 2 debe mostrar el selector de lista Institución — Sede — Departamento — Rol");
        assertTrue(ctxPage.body().contains("UTP — Azuero — LSEMA — ADMINISTRADOR"),
                "RF-29: Lista del Paso 2 debe mostrar la asignación UTP — Azuero — LSEMA — ADMINISTRADOR");
        assertTrue(ctxPage.body().contains("UTP — Veraguas — FATLAB — VISITANTE"),
                "RF-29: Lista del Paso 2 debe mostrar la asignación UTP — Veraguas — FATLAB — VISITANTE");
        assertFalse(ctxPage.body().contains("TALLER DE PRODUCCION"),
                "RF-29: No debe mostrar departamentos a los que multi.user no pertenece");

        // Extraer token pendiente y completar Paso 2 eligiendo UTP — Veraguas — FATLAB — VISITANTE
        String pendingToken = ctxLoc.substring("/login/context?token=".length());
        String selectedVisit = java.net.URLEncoder.encode(
                "INST-UTP|CAMP-VERAGUAS|DEPT-VERAGUAS-FATLAB|VISITANTE", java.nio.charset.StandardCharsets.UTF_8);
        HttpResponse<String> multiStep2 = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + "/login/context"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                "pendingLoginId=" + pendingToken + "&selectedAssignment=" + selectedVisit))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(302, multiStep2.statusCode());
        assertEquals("/dashboard", multiStep2.headers().firstValue("Location").orElse(""));
        String multiVisitCookie = multiStep2.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];

        HttpResponse<String> multiDash = getWithCookie("/dashboard", multiVisitCookie);
        assertEquals(200, multiDash.statusCode());
        assertTrue(multiDash.body().contains("Veraguas") && multiDash.body().contains("FATLAB"),
                "RF-29: Dashboard debe reflejar el Campus y Departamento de la asignación elegida");
        assertFalse(multiDash.body().contains("id=\"nav-section-organizacion\""),
                "RF-32: Al elegir la asignación con rol VISITANTE, deben ocultarse los menús no permitidos");
        assertFalse(multiDash.body().contains("href=\"/backup\""),
                "RF-32: Con rol VISITANTE no debe mostrarse la opción de menú /backup");
        assertFalse(multiDash.body().contains("href=\"/restore\""),
                "RF-32: Con rol VISITANTE no debe mostrarse la opción de menú /restore");
        assertFalse(multiDash.body().contains("href=\"/jwt-status\""),
                "RF-32: Con rol VISITANTE no debe mostrarse enlace a /jwt-status");
        assertEquals(403, getWithCookie("/backup", multiVisitCookie).statusCode(),
                "RF-32: Con rol activo VISITANTE no debe poder acceder a /backup");
        assertEquals(403, getWithCookie("/restore", multiVisitCookie).statusCode(),
                "RF-32: Con rol activo VISITANTE no debe poder acceder a /restore");
        assertEquals(403, getWithCookie("/jwt-status", multiVisitCookie).statusCode(),
                "RF-32: Con rol activo VISITANTE no debe poder acceder a /jwt-status");

        // 3b. Segundo login de multi.user eligiendo UTP — Azuero — LSEMA — ADMINISTRADOR -> activa menús y formularios de Backup y Restore
        HttpResponse<String> multiStep1b = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + "/login"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString("username=multi.user&password=multi2025"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(302, multiStep1b.statusCode());
        String pendingTokenB = multiStep1b.headers().firstValue("Location").orElse("").substring("/login/context?token=".length());
        String selectedAdmin = java.net.URLEncoder.encode(
                "INST-UTP|CAMP-AZUERO|DEPT-AZUERO-LSEMA|ADMINISTRADOR", java.nio.charset.StandardCharsets.UTF_8);
        HttpResponse<String> multiStep2b = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + "/login/context"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                "pendingLoginId=" + pendingTokenB + "&selectedAssignment=" + selectedAdmin))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(302, multiStep2b.statusCode());
        String multiAdminCookie = multiStep2b.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
        HttpResponse<String> adminDash = getWithCookie("/dashboard", multiAdminCookie);
        assertEquals(200, adminDash.statusCode());
        assertTrue(adminDash.body().contains("id=\"nav-section-backup\"")
                && adminDash.body().contains("href=\"/backup\"")
                && adminDash.body().contains("href=\"/restore\""),
                "RF-32 ACCION-0/1: Con rol seleccionado ADMINISTRADOR deben mostrarse en el menú la sección Backup y Restore con /backup y /restore");
        assertEquals(200, getWithCookie("/backup", multiAdminCookie).statusCode(),
                "RF-32: Al elegir la asignación con rol ADMINISTRADOR, debe tener acceso a /backup");
        HttpResponse<String> restorePage = getWithCookie("/restore", multiAdminCookie);
        assertEquals(200, restorePage.statusCode(),
                "RF-32: Al elegir la asignación con rol ADMINISTRADOR, debe tener acceso a /restore");
        assertTrue(restorePage.body().contains("action=\"/restore/migrar\"") && restorePage.body().contains("MIGRAR")
                && restorePage.body().contains("id=\"restore-progress-bar\"")
                && restorePage.body().contains("role=\"progressbar\"")
                && restorePage.body().contains("accept=\".jettraback\"")
                && restorePage.body().contains("id=\"confirm-restore-modal\""),
                "RF-32: /restore debe mostrar progress bar, formato .jettraback, botón MIGRAR y modal estricto");

        // 3c. RF-29 Accion-0/1: POST /usuarios con roleAssignmentsJson válido vs departamento duplicado
        String validAssignmentsJson = java.net.URLEncoder.encode(
                "[{\"institutionId\":\"INST-UTP\",\"campusId\":\"CAMP-AZUERO\",\"departamentId\":\"DEPT-AZUERO-LSEMA\",\"role\":\"JEFE_LABORATORIO\"},"
                        + "{\"institutionId\":\"INST-UTP\",\"campusId\":\"CAMP-VERAGUAS\",\"departamentId\":\"DEPT-VERAGUAS-FATLAB\",\"role\":\"VISITANTE\"}]",
                java.nio.charset.StandardCharsets.UTF_8);
        HttpResponse<String> createRf29Usr = postFormWithCookie("/usuarios", adminCookie,
                "username=rf29.ui&fullName=Ana+RF29&email=ana@utp.ac.pa&active=true&roleAssignmentsJson=" + validAssignmentsJson);
        assertEquals(302, createRf29Usr.statusCode());
        assertTrue(createRf29Usr.headers().firstValue("Location").orElse("").startsWith("/usuarios?ok="),
                "RF-29: Creación con 2 asignaciones en distintos departamentos debe redirigir con ?ok=");
        HttpResponse<String> usrListAfter = getWithCookie("/usuarios", adminCookie);
        assertTrue(usrListAfter.body().contains("Ana RF29") && usrListAfter.body().contains("JEFE_LABORATORIO") && usrListAfter.body().contains("VISITANTE"));

        String dupDeptAssignmentsJson = java.net.URLEncoder.encode(
                "[{\"institutionId\":\"INST-UTP\",\"campusId\":\"CAMP-AZUERO\",\"departamentId\":\"DEPT-AZUERO-LSEMA\",\"role\":\"ADMINISTRADOR\"},"
                        + "{\"institutionId\":\"INST-UTP\",\"campusId\":\"CAMP-AZUERO\",\"departamentId\":\"DEPT-AZUERO-LSEMA\",\"role\":\"VISITANTE\"}]",
                java.nio.charset.StandardCharsets.UTF_8);
        HttpResponse<String> dupRf29Usr = postFormWithCookie("/usuarios", adminCookie,
                "username=rf29.dup&fullName=Dup+RF29&email=dup@utp.ac.pa&active=true&roleAssignmentsJson=" + dupDeptAssignmentsJson);
        assertEquals(302, dupRf29Usr.statusCode());
        assertTrue(dupRf29Usr.headers().firstValue("Location").orElse("").contains("err="),
                "RF-29: Asignar 2 roles en el mismo departamento debe rechazarse con ?err=");

        // 4. Vista /backup con progress bar y formato compacto .jettraback
        HttpResponse<String> backupPage = getWithCookie("/backup", adminCookie);
        assertEquals(200, backupPage.statusCode());
        assertTrue(backupPage.body().contains("id=\"btn-download-backup\"")
                && backupPage.body().contains("id=\"backup-progress-bar\"")
                && backupPage.body().contains("id=\"restore-progress-bar\"")
                && backupPage.body().contains("role=\"progressbar\"")
                && backupPage.body().contains("accept=\".jettraback\"")
                && backupPage.body().contains("id=\"backup-buckets-table\"")
                && backupPage.body().contains("id=\"saseip-restore-form\"")
                && backupPage.body().contains("id=\"confirm-restore-modal\"")
                && backupPage.body().contains("saseip_lsema_db"),
                "/backup debe renderizar progress bars, exportación .jettraback, tabla de buckets, formulario de restore y modal estricto");
        assertFalse(backupPage.body().contains("if(event.target===this){JettraFluxModal.close("),
                "El modal de confirmación de Restore debe ser estrictamente modal");

        HttpResponse<byte[]> dlRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + webPort + "/backup/descargar"))
                        .header("Cookie", adminCookie).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, dlRes.statusCode());
        assertTrue(dlRes.headers().firstValue("Content-Disposition").orElse("").contains(".jettraback"));
        assertTrue(dlRes.headers().firstValue("Content-Type").orElse("").contains("application/x-jettraback"));
        assertTrue(new String(dlRes.body(), java.nio.charset.StandardCharsets.UTF_8).startsWith("JTBK0001"));

        HttpResponse<String> saveDirRes = postFormWithCookie("/backup/guardar-directorio", adminCookie,
                "directory=%7E%2Fsaseip-backups");
        assertEquals(302, saveDirRes.statusCode());
        assertTrue(saveDirRes.headers().firstValue("Location").orElse("").startsWith("/backup?ok="));

        // API AJAX con progress bar: guardar en directorio y migrar .jettraback (rechazando .json)
        HttpResponse<String> apiSave = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + webPort + "/api/backup/guardar-directorio"))
                        .header("Cookie", adminCookie).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"directory\":\"~/saseip-backups\"}")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, apiSave.statusCode());
        assertTrue(apiSave.body().contains(".jettraback") && apiSave.body().contains("spaceSavedPercent"));

        String b64Mock = java.util.Base64.getEncoder().encodeToString(dlRes.body());
        HttpResponse<String> apiBadExt = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + webPort + "/api/restore/migrar"))
                        .header("Cookie", adminCookie).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"mode\":\"MERGE\",\"fileName\":\"bad.json\",\"backupBase64\":\"" + b64Mock + "\"}")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, apiBadExt.statusCode(), "Debe rechazar archivos sin extensión .jettraback");

        HttpResponse<String> apiMigOk = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + webPort + "/api/restore/migrar"))
                        .header("Cookie", adminCookie).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"mode\":\"MERGE\",\"fileName\":\"saseip_lsema_db20261214151500.jettraback\",\"backupBase64\":\"" + b64Mock + "\"}")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, apiMigOk.statusCode(), apiMigOk.body());
        assertTrue(apiMigOk.body().contains("\"migrated\":true") || apiMigOk.body().contains("\"migrated\": true"));

        String encodedB64 = java.net.URLEncoder.encode(b64Mock, java.nio.charset.StandardCharsets.UTF_8);
        HttpResponse<String> restoreRes = postFormWithCookie("/restore/migrar", adminCookie,
                "mode=MERGE&fileName=saseip_lsema_db20261214151500.jettraback&backupBase64=" + encodedB64);
        assertEquals(302, restoreRes.statusCode());
        assertTrue(restoreRes.headers().firstValue("Location").orElse("").startsWith("/restore?ok="),
                "POST /restore/migrar debe redirigir con ?ok=, recibido: " + restoreRes.headers().firstValue("Location").orElse(""));
    }

    private static String loginAndGetCookie(String user, String pass) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + webPort + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("username=" + user + "&password=" + pass))
                .build();
        HttpResponse<String> res;
        try {
            res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (java.io.IOException e) {
            res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        }
        assertEquals(302, res.statusCode());
        String loc = res.headers().firstValue("Location").orElse("");
        if (loc.startsWith("/login/context?token=")) {
            String token = loc.substring("/login/context?token=".length());
            HttpRequest step2Req = HttpRequest.newBuilder()
                    .uri(URI.create("http://127.0.0.1:" + webPort + "/login/context"))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("pendingLoginId=" + token))
                    .build();
            HttpResponse<String> step2Res = HTTP.send(step2Req, HttpResponse.BodyHandlers.ofString());
            assertEquals(302, step2Res.statusCode());
            return step2Res.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
        }
        return res.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
    }

    private static HttpResponse<String> getWithCookie(String path, String cookie) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + webPort + path))
                .header("Cookie", cookie)
                .GET().build();
        try {
            return HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (java.io.IOException e) {
            return HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        }
    }

    private static HttpResponse<String> postFormWithCookie(String path, String cookie, String formBody) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + webPort + path))
                .header("Cookie", cookie)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formBody))
                .build();
        try {
            return HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (java.io.IOException e) {
            return HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        }
    }

    private static int findFreePort() {
        try (ServerSocket ss = new ServerSocket(0)) {
            ss.setReuseAddress(true);
            return ss.getLocalPort();
        } catch (Exception e) {
            return 9585;
        }
    }
}
