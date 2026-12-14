package io.jettra.saseip.web;

import io.jettra.saseip.web.flux.dashboard.JwtStatusFluxView;
import io.jettra.saseip.web.flux.dashboard.SaseipLayoutView;
import io.jettra.saseip.web.flux.dashboard.DashboardFluxView;
import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.sync.SyncType;
import io.jettra.flux.widgets.Alert;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Text;
import io.jettra.json.JettraJson;
import io.jettra.saseip.web.client.SaseipApiClient;
import io.jettra.saseip.web.flux.*;
import io.jettra.saseip.web.model.Cliente;
import io.jettra.saseip.web.security.EffectivePermissions;
import io.jettra.saseip.web.security.PermissionContext;
import io.jettra.saseip.web.security.SessionManager;
import io.jettra.saseip.web.security.UserSession;
import io.jettra.server.core.JettraServer;
import io.jettra.server.core.config.ServerConfig;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.flux.FluxRenderer;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Aplicación principal del Frontend Web {@code SASEIP} basado íntegramente en **JettraFlux**
 * (diseño responsivo con menú hamburguesa, tema Claro/Oscuro y cero dependencias CDN externas
 * en vistas autenticadas) conectado a {@code SASEIPBACK} mediante Eclipse MicroProfile Rest Client
 * y autenticación Bearer JWT Token.
 */
public class App {

    private static final JettraJson JSON = new JettraJson();

    private JettraServer server;
    private SaseipApiClient apiClient;
    private SessionManager sessionManager;
    private FluxRenderer fluxRenderer;

    public static void main(String[] args) {
        App app = new App();
        app.startApplication(args);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("[SASEIP] Deteniendo Frontend Web JettraFlux...");
            app.stop();
        }));

        try {
            app.getServer().await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public synchronized void startApplication(String[] args) {
        this.apiClient = new SaseipApiClient();
        this.sessionManager = new SessionManager();
        this.fluxRenderer = new FluxRenderer();

        ServerConfig config = ServerConfig.load();
        String portProp = System.getProperty("server.port", System.getenv("PORT"));
        if (portProp != null && !portProp.isBlank()) {
            try { config.setPort(Integer.parseInt(portProp.trim())); } catch (Exception ignored) {}
        }
        int activePort = findAvailablePort(config.getPort());
        config.setPort(activePort);

        this.server = JettraServer.create(config);
        registerRoutes();

        try {
            server.start();
            printBanner(activePort);
        } catch (IOException e) {
            throw new RuntimeException("Error iniciando SASEIP Frontend en puerto " + activePort, e);
        }
    }

    private void registerRoutes() {
        // ---- Login & Logout (RF-27 Accion-1: Login en 2 pasos según roles asignados + RF-22 contexto) ----
        server.get("/login", (req, res) -> {
            String err = req.getQueryParam("err");
            String html = fluxRenderer.render(
                    new LoginFluxView(err, apiClient.getBaseUrl()),
                    "SASEIP — Acceso Personal Autorizado");
            res.html(html);
        });

        // ---- RF-30: Consulta AJAX de roles (Institución + Sede + Departamento + Rol) desde el formulario de login ----
        server.post("/login/consultar-roles", (req, res) -> {
            String contentType = req.getHeader("Content-Type");
            String user;
            String pass;
            if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("application/json")) {
                Map<String, Object> body = SaseipApiClient.toStringKeyMap(JSON.fromJson(req.getBodyAsString(), Map.class));
                user = String.valueOf(body.getOrDefault("username", "")).trim();
                pass = String.valueOf(body.getOrDefault("password", "")).trim();
            } else {
                Map<String, List<String>> form = parseForm(req);
                user = first(form, "username", "");
                pass = first(form, "password", "");
            }

            if (user.isBlank() || pass.isBlank()) {
                res.status(400).json(Map.of("ok", false, "error", "Ingrese su usuario y contraseña para consultar sus roles."));
                return;
            }

            var login = apiClient.authenticate(user, pass);
            if (!login.ok()) {
                res.status(401).json(Map.of("ok", false, "error", login.error() != null ? login.error() : "Credenciales inválidas"));
                return;
            }

            List<String> selectableRoles = SessionManager.resolveSelectableRoles(login.roles());
            List<Map<String, Object>> assignments = resolveLoginAssignments(login, selectableRoles);
            SessionManager.PendingLogin pending = sessionManager.createPendingLogin(
                    login.username(), login.fullName(), login.jwtToken(),
                    selectableRoles,
                    login.institutionIds(), login.campusIds(), login.departamentIds(),
                    assignments);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("ok", true);
            payload.put("pendingLoginId", pending.pendingId());
            payload.put("username", pending.username());
            payload.put("fullName", pending.fullName());
            payload.put("roleAssignments", assignments);
            res.json(payload);
        });

        server.post("/login", (req, res) -> {
            Map<String, List<String>> form = parseForm(req);
            String user = first(form, "username", "");
            String pass = first(form, "password", "");
            String explicitInstId = first(form, "institutionId", "");
            String explicitCampId = first(form, "campusId", "");
            String explicitDeptId = first(form, "departamentId", "");
            String explicitSelectedRole = first(form, "selectedRole", "");
            String explicitAssignment = first(form, "selectedAssignment", "");

            var login = apiClient.authenticate(user, pass);
            if (!login.ok()) {
                redirect(res, "/login?err=" + enc(login.error()));
                return;
            }

            List<String> selectableRoles = SessionManager.resolveSelectableRoles(login.roles());
            List<Map<String, Object>> assignments = resolveLoginAssignments(login, selectableRoles);

            // RF-30: Tras consultar credenciales y roles en saseipback, mostrar la lista
            // (Institución + Sede + Departamento + Rol) para que el usuario seleccione con cuál rol iniciar sesión,
            // salvo que ya venga una selección explícita en el POST.
            boolean hasExplicitSelection = !explicitAssignment.isBlank()
                    || !explicitSelectedRole.isBlank()
                    || !explicitDeptId.isBlank();
            if (!hasExplicitSelection && !assignments.isEmpty()) {
                SessionManager.PendingLogin pending = sessionManager.createPendingLogin(
                        login.username(), login.fullName(), login.jwtToken(),
                        selectableRoles,
                        login.institutionIds(), login.campusIds(), login.departamentIds(),
                        assignments);
                redirect(res, "/login/context?token=" + enc(pending.pendingId()));
                return;
            }

            // Selección explícita recibida: iniciar sesión directo hacia /dashboard
            Map<String, Object> chosenAssignment = null;
            if (!explicitAssignment.isBlank()) {
                chosenAssignment = matchAssignment(assignments, explicitAssignment, explicitDeptId, explicitSelectedRole);
            } else if (assignments.size() == 1) {
                chosenAssignment = assignments.get(0);
            } else if (!assignments.isEmpty()) {
                chosenAssignment = matchAssignment(assignments, "", explicitDeptId, explicitSelectedRole);
            }

            String chosenRole;
            String departamentId;
            String institutionId;
            String campusId;

            if (chosenAssignment != null) {
                chosenRole = String.valueOf(chosenAssignment.getOrDefault("role", selectableRoles.get(0))).trim().toUpperCase(Locale.ROOT);
                departamentId = !explicitDeptId.isBlank()
                        ? explicitDeptId
                        : String.valueOf(chosenAssignment.getOrDefault("departamentId", UserSession.DEFAULT_DEPARTAMENT_ID)).trim();
                institutionId = !explicitInstId.isBlank()
                        ? explicitInstId
                        : String.valueOf(chosenAssignment.getOrDefault("institutionId", UserSession.DEFAULT_INSTITUTION_ID)).trim();
                campusId = !explicitCampId.isBlank()
                        ? explicitCampId
                        : String.valueOf(chosenAssignment.getOrDefault("campusId", UserSession.DEFAULT_CAMPUS_ID)).trim();
            } else {
                chosenRole = selectableRoles.get(0);
                if (!explicitSelectedRole.isBlank()) {
                    for (String r : selectableRoles) {
                        if (r.equalsIgnoreCase(explicitSelectedRole)) {
                            chosenRole = r;
                            break;
                        }
                    }
                }
                departamentId = !explicitDeptId.isBlank()
                        ? explicitDeptId
                        : (!login.departamentIds().isEmpty() ? login.departamentIds().get(0) : UserSession.DEFAULT_DEPARTAMENT_ID);
                institutionId = !explicitInstId.isBlank()
                        ? explicitInstId
                        : (!login.institutionIds().isEmpty() ? login.institutionIds().get(0) : UserSession.DEFAULT_INSTITUTION_ID);
                campusId = !explicitCampId.isBlank()
                        ? explicitCampId
                        : (!login.campusIds().isEmpty() ? login.campusIds().get(0) : UserSession.DEFAULT_CAMPUS_ID);
            }

            boolean isAdmin = "ADMIN".equalsIgnoreCase(chosenRole) || "ADMINISTRADOR".equalsIgnoreCase(chosenRole);
            if (!isAdmin && !login.departamentIds().isEmpty()) {
                final String targetDept = departamentId;
                boolean allowed = login.departamentIds().stream().anyMatch(d -> d.equalsIgnoreCase(targetDept));
                if (!allowed) {
                    redirect(res, "/login?err=" + enc("El usuario '" + login.username() + "' no tiene permiso asignado para el departamento seleccionado."));
                    return;
                }
            }

            completeLoginSession(
                    res, login.username(), login.fullName(), login.jwtToken(),
                    institutionId, campusId, departamentId,
                    login.departamentIds(), List.of(chosenRole));
        });

        server.get("/login/context", (req, res) -> {
            String token = req.getQueryParam("token");
            String err = req.getQueryParam("err");
            SessionManager.PendingLogin pending = sessionManager.getPendingLogin(token);
            if (pending == null) {
                redirect(res, "/login?err=" + enc("La sesión de selección de rol ha expirado. Ingrese sus credenciales nuevamente."));
                return;
            }

            String html = fluxRenderer.render(
                    LoginFluxView.forRoleAssignmentSelection(
                            pending.pendingId(), pending.username(), pending.fullName(),
                            pending.roleAssignments(), err, apiClient.getBaseUrl()),
                    "SASEIP — Selección de Rol por Departamento");
            res.html(html);
        });

        server.post("/login/context", (req, res) -> {
            Map<String, List<String>> form = parseForm(req);
            String pendingId = first(form, "pendingLoginId", "");
            String selectedAssignment = first(form, "selectedAssignment", "");
            String fallbackDeptId = first(form, "departamentId", "");
            String fallbackRole = first(form, "selectedRole", "");

            SessionManager.PendingLogin pending = sessionManager.getPendingLogin(pendingId);
            if (pending == null) {
                redirect(res, "/login?err=" + enc("La sesión de selección de rol ha expirado. Ingrese sus credenciales nuevamente."));
                return;
            }

            Map<String, Object> matched = matchAssignment(
                    pending.roleAssignments(), selectedAssignment, fallbackDeptId, fallbackRole);
            if (matched == null && !pending.roleAssignments().isEmpty()) {
                matched = pending.roleAssignments().get(0);
            }
            if (matched == null) {
                redirect(res, "/login/context?token=" + enc(pending.pendingId())
                        + "&err=" + enc("Seleccione una combinación válida de Institución, Sede, Departamento y Rol."));
                return;
            }

            String institutionId = String.valueOf(matched.getOrDefault("institutionId", UserSession.DEFAULT_INSTITUTION_ID)).trim();
            String campusId = String.valueOf(matched.getOrDefault("campusId", UserSession.DEFAULT_CAMPUS_ID)).trim();
            String departamentId = String.valueOf(matched.getOrDefault("departamentId", UserSession.DEFAULT_DEPARTAMENT_ID)).trim();
            String chosenRole = String.valueOf(matched.getOrDefault("role", "OPERADOR")).trim().toUpperCase(Locale.ROOT);

            sessionManager.consumePendingLogin(pendingId);
            completeLoginSession(
                    res, pending.username(), pending.fullName(), pending.jwtToken(),
                    institutionId, campusId, departamentId,
                    pending.departamentIds(), List.of(chosenRole));
        });

        server.get("/logout", (req, res) -> {
            sessionManager.invalidate(req, res);
            redirect(res, "/login");
        });

        // ---- Inicio / Dashboard ----
        server.get("/", (req, res) -> {
            UserSession s = sessionManager.resolve(req);
            redirect(res, s != null ? "/dashboard" : "/login");
        });

        server.get("/dashboard", (req, res) -> withSession(req, res, session -> {
            Map<String, Object> info = apiClient.getSystemInfo(session.jwtToken());
            Map<String, Object> jwtMe = apiClient.verifyJwtToken(session.jwtToken());
            Widget content = DashboardFluxView.buildContent(
                    info, jwtMe, session, apiClient.getBaseUrl(), sessionManager.activeSessionCount());
            renderPage(res, "Panel Operativo SASEIP / LSEMA", "dashboard", session, req, content);
        }));

        // ---- Estado JWT y Conectividad con SASEIPBACK ----
        server.get("/jwt-status", (req, res) -> withSession(req, res, session -> {
            Map<String, Object> ping = apiClient.pingBackend();
            Map<String, Object> jwtMe = apiClient.verifyJwtToken(session.jwtToken());
            Widget content = JwtStatusFluxView.buildContent(session, apiClient.getBaseUrl(), ping, jwtMe);
            renderPage(res, "Estado Token JWT y Conexión Backend", "jwt-status", session, req, content);
        }));

        // ---- RF-26: Gestión Granular de Permisos por Rol (JettraFlux + JS Nativo) ----
        server.get("/permisos", (req, res) -> withSession(req, res, session -> {
            EffectivePermissions perms = getRequestPermissions(req);
            String roleId = req.getQueryParam("role");
            if (roleId == null || roleId.isBlank()) roleId = "VISITANTE";
            Map<String, Object> catalog = apiClient.getPermissionsCatalog(session.jwtToken());
            Map<String, Object> matrix = apiClient.getRolePermissions(session.jwtToken(), roleId);
            boolean canSave = perms.superAdmin() || perms.canEdit("permisos");
            Widget content = PermisosFluxView.buildPermisosAdmin(catalog, roleId, matrix, canSave);
            renderPage(res, "Gestión Granular de Permisos por Rol", "permisos", session, req, content);
        }));

        server.get("/api/permisos/catalogo", (req, res) -> withSession(req, res, session ->
                res.json(apiClient.getPermissionsCatalog(session.jwtToken()))));

        server.get("/api/permisos/roles", (req, res) -> withSession(req, res, session ->
                res.json(apiClient.listRoleDefinitions(session.jwtToken()))));

        server.get("/api/permisos/roles/{roleId}", (req, res) -> withSession(req, res, session ->
                sendApiMapResponse(res, apiClient.getRolePermissions(session.jwtToken(), req.getPathParam("roleId")))));

        server.get("/api/permisos/rol/{rolId}", (req, res) -> withSession(req, res, session ->
                sendApiMapResponse(res, apiClient.getRolePermissions(session.jwtToken(), req.getPathParam("rolId")))));

        server.put("/api/permisos/roles/{roleId}", (req, res) -> withSession(req, res, session ->
                handleSaveRolePermissionsProxy(req, res, session, req.getPathParam("roleId"))));

        server.put("/api/permisos/rol/{rolId}", (req, res) -> withSession(req, res, session ->
                handleSaveRolePermissionsProxy(req, res, session, req.getPathParam("rolId"))));

        server.post("/api/permisos", (req, res) -> withSession(req, res, session -> {
            EffectivePermissions perms = getRequestPermissions(req);
            if (perms.enforced() && !perms.superAdmin() && !perms.canEdit("permisos")) {
                res.status(403).json(Map.of("error", "Solo ADMINISTRADOR puede modificar permisos por rol", "status", 403));
                return;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> body = JSON.fromJson(req.getBodyAsString(), Map.class);
            Map<String, Object> saved = apiClient.savePermissionsPost(session.jwtToken(), body);
            if (saved != null && !saved.containsKey("error")) {
                PageSyncSupport.notifyChange("permisos", SyncType.UPDATE, session.username(), session.displayName());
            }
            sendApiMapResponse(res, saved);
        }));

        server.delete("/api/permisos/rol/{rolId}", (req, res) -> withSession(req, res, session -> {
            EffectivePermissions perms = getRequestPermissions(req);
            if (perms.enforced() && !perms.superAdmin() && !perms.canDelete("permisos")) {
                res.status(403).json(Map.of("error", "Solo ADMINISTRADOR puede eliminar permisos por rol", "status", 403));
                return;
            }
            Map<String, Object> deleted = apiClient.deleteRolePermissions(session.jwtToken(), req.getPathParam("rolId"));
            if (deleted != null && !deleted.containsKey("error")) {
                PageSyncSupport.notifyChange("permisos", SyncType.DELETE, session.username(), session.displayName());
            }
            sendApiMapResponse(res, deleted);
        }));

        server.get("/api/permisos/efectivos", (req, res) -> withSession(req, res, session -> {
            String activeRole = req.getQueryParam("activeRole");
            if (activeRole == null || activeRole.isBlank()) {
                activeRole = session.primaryRole();
            }
            res.json(apiClient.getEffectivePermissions(session.jwtToken(), activeRole));
        }));

        // ---- RF-27 / RF-31 / RF-32: Backup y Restore / Migrar de Base de Datos (JettraStore) ----
        server.get("/backup", (req, res) -> withSession(req, res, session -> {
            EffectivePermissions perms = getRequestPermissions(req);
            Map<String, Object> preview = apiClient.exportBackup(session.jwtToken());
            boolean canRestore = perms.superAdmin() || perms.canCreate("restore") || perms.canEdit("restore")
                    || perms.canCreate("backup") || perms.canEdit("backup");
            Widget content = BackupRestoreFluxView.buildBackupRestore(preview, canRestore);
            renderPage(res, "Backup de Base de Datos", "backup", session, req, content);
        }));

        server.post("/backup/guardar-directorio", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String directory = first(form, "directory", "~/saseip-backups");
            Map<String, Object> result = apiClient.saveBackupToDirectory(session.jwtToken(), directory);
            if (result != null && result.containsKey("error")) {
                redirectError(res, "/backup", String.valueOf(result.get("error")));
                return;
            }
            String fullPath = result != null ? String.valueOf(result.getOrDefault("fullPath", "")) : "";
            Object total = result != null ? result.getOrDefault("totalRecords", 0) : 0;
            redirect(res, "/backup?ok=" + enc("Backup .jettraback creado en disco: " + fullPath + " (" + total + " registros)."));
        }));

        server.post("/api/backup/guardar-directorio", (req, res) -> withSession(req, res, session -> {
            EffectivePermissions perms = getRequestPermissions(req);
            if (perms.enforced() && !perms.superAdmin() && !perms.canCreate("backup") && !perms.canRead("backup")) {
                res.status(403).json(Map.of("error", "Sin permiso para crear backup .jettraback", "status", 403));
                return;
            }
            Map<String, Object> body = SaseipApiClient.toStringKeyMap(JSON.fromJson(req.getBodyAsString(), Map.class));
            String directory = String.valueOf(body.getOrDefault("directory", "~/saseip-backups")).trim();
            sendApiMapResponse(res, apiClient.saveBackupToDirectory(session.jwtToken(), directory));
        }));

        server.get("/backup/descargar", (req, res) -> withSession(req, res, session -> {
            SaseipApiClient.JettrabackDownload dl = apiClient.downloadJettraback(session.jwtToken());
            if (!dl.ok() || dl.bytes() == null || dl.bytes().length == 0) {
                redirectError(res, "/backup", dl.error() != null ? dl.error() : "Error descargando archivo .jettraback");
                return;
            }
            String fn = (dl.fileName() != null && !dl.fileName().isBlank())
                    ? dl.fileName()
                    : ("saseip_lsema_db" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".jettraback");
            res.header("Content-Type", "application/x-jettraback")
                    .header("Content-Disposition", "attachment; filename=\"" + fn + "\"");
            if (dl.savedPercent() != null && !dl.savedPercent().isBlank()) {
                res.header("X-Jettraback-Saved-Percent", dl.savedPercent());
            }
            res.body(dl.bytes());
        }));

        server.get("/restore", (req, res) -> withSession(req, res, session -> {
            EffectivePermissions perms = getRequestPermissions(req);
            Map<String, Object> preview = apiClient.exportBackup(session.jwtToken());
            boolean canRestore = perms.superAdmin() || perms.canCreate("restore") || perms.canEdit("restore");
            Widget content = BackupRestoreFluxView.buildRestoreView(preview, canRestore);
            renderPage(res, "Restore / Migrar Base de Datos (.jettraback)", "restore", session, req, content);
        }));

        server.post("/restore/migrar", (req, res) -> withSession(req, res, session ->
                handleRestoreOrMigratePost(req, res, session, "/restore")));

        server.post("/api/restore/migrar", (req, res) -> withSession(req, res, session -> {
            EffectivePermissions perms = getRequestPermissions(req);
            if (perms.enforced() && !perms.superAdmin()
                    && !perms.canCreate("restore") && !perms.canEdit("restore")
                    && !perms.canCreate("backup") && !perms.canEdit("backup")) {
                res.status(403).json(Map.of("error", "Sin permiso para ejecutar MIGRAR", "status", 403));
                return;
            }
            Map<String, Object> body = SaseipApiClient.toStringKeyMap(JSON.fromJson(req.getBodyAsString(), Map.class));
            String fileName = String.valueOf(body.getOrDefault("fileName", "")).trim();
            if (!fileName.isBlank() && !fileName.toLowerCase(Locale.ROOT).endsWith(".jettraback")) {
                res.status(400).json(Map.of("error", "Solo se permiten archivos con extensión .jettraback para restaurar.", "status", 400));
                return;
            }
            Map<String, Object> result = apiClient.migrateBackup(session.jwtToken(), body);
            if (result != null && !result.containsKey("error")) {
                PageSyncSupport.notifyChange("restore", SyncType.UPDATE, session.username(), session.displayName());
            }
            sendApiMapResponse(res, result);
        }));

        server.post("/backup/restaurar", (req, res) -> withSession(req, res, session ->
                handleRestoreOrMigratePost(req, res, session, "/backup")));

        // ---- RF-28: Endpoint de verificación de sincronización @JettraPageSincronized ----
        server.get("/api/sync/check", (req, res) -> withSession(req, res, session -> {
            String entity = req.getQueryParam("entity");
            res.json(PageSyncSupport.buildSyncStatus(entity));
        }));

        server.get("/api/jwt-status", (req, res) -> withSession(req, res, session -> {
            Map<String, Object> ping = apiClient.pingBackend();
            Map<String, Object> jwtMe = apiClient.verifyJwtToken(session.jwtToken());
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("backendUrl", apiClient.getBaseUrl());
            payload.put("username", session.username());
            payload.put("fullName", session.displayName());
            payload.put("institutionId", session.institutionId());
            payload.put("institutionName", session.institutionName());
            payload.put("campusId", session.campusId());
            payload.put("campusName", session.campusName());
            payload.put("departamentId", session.departamentId());
            payload.put("departamentCode", session.departamentCode());
            payload.put("departamentName", session.departamentName());
            payload.put("roles", session.roles());
            payload.put("activeSessions", sessionManager.activeSessionCount());
            payload.put("ping", ping);
            payload.put("jwtValidation", jwtMe);
            res.json(payload);
        }));

        // ---- Estructura Institucional & Usuarios (RF-22): /institutions, /campus, /departaments, /usuarios ----
        server.get("/institutions", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> institutions = apiClient.listInstitutions(session.jwtToken(), q);
            Map<String, Object> editing = findById(institutions, editId);
            renderPage(res, "Instituciones", "institutions", session, req,
                    OrganizacionFluxView.buildInstitutions(institutions, editing, q, page, size));
        }));

        server.post("/institutions", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> result = apiClient.createInstitution(session.jwtToken(), buildInstitutionPayload(form));
            redirectResult(res, "/institutions", result, "Institución registrada correctamente.");
        }));

        server.post("/institutions/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "institutionId", "");
            Map<String, Object> result = apiClient.updateInstitution(session.jwtToken(), id, buildInstitutionPayload(form));
            redirectResult(res, "/institutions", result, "Institución actualizada correctamente.");
        }));

        server.post("/institutions/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> result = apiClient.deleteInstitution(session.jwtToken(), first(form, "institutionId", ""));
            redirectResult(res, "/institutions", result, "Institución eliminada correctamente.");
        }));

        server.get("/campus", (req, res) -> withSession(req, res, session -> {
            String instId = req.getQueryParam("institutionId");
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> institutions = apiClient.listInstitutions(session.jwtToken(), null);
            List<Map<String, Object>> campuses = apiClient.listCampuses(session.jwtToken(), instId, q);
            Map<String, Object> editing = findById(campuses, editId);
            renderPage(res, "Campus / Sedes Regionales", "campus", session, req,
                    OrganizacionFluxView.buildCampuses(institutions, campuses, instId, editing, q, page, size));
        }));

        server.post("/campus", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = buildCampusPayload(form);
            String iid = String.valueOf(payload.getOrDefault("institutionId", ""));
            String target = iid.isBlank() ? "/campus" : "/campus?institutionId=" + enc(iid);
            Map<String, Object> result = apiClient.createCampus(session.jwtToken(), payload);
            redirectResult(res, target, result, "Campus registrado correctamente.");
        }));

        server.post("/campus/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "campusId", "");
            Map<String, Object> payload = buildCampusPayload(form);
            Map<String, Object> result = apiClient.updateCampus(session.jwtToken(), id, payload);
            redirectResult(res, "/campus", result, "Campus actualizado correctamente.");
        }));

        server.post("/campus/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> result = apiClient.deleteCampus(session.jwtToken(), first(form, "campusId", ""));
            redirectResult(res, "/campus", result, "Campus eliminado correctamente.");
        }));

        server.get("/departaments", (req, res) -> withSession(req, res, session -> {
            String instId = req.getQueryParam("institutionId");
            String campId = req.getQueryParam("campusId");
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> institutions = apiClient.listInstitutions(session.jwtToken(), null);
            List<Map<String, Object>> campuses = apiClient.listCampuses(session.jwtToken(), null, null);
            List<Map<String, Object>> departaments = apiClient.listDepartaments(session.jwtToken(), instId, campId, q);
            Map<String, Object> editing = findById(departaments, editId);
            renderPage(res, "Departamentos por Campus", "departaments", session, req,
                    OrganizacionFluxView.buildDepartaments(institutions, campuses, departaments, instId, campId, editing, q, page, size));
        }));

        server.post("/departaments", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = buildDepartamentPayload(form);
            Map<String, Object> result = apiClient.createDepartament(session.jwtToken(), payload);
            redirectResult(res, "/departaments", result, "Departamento registrado correctamente.");
        }));

        server.post("/departaments/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "departamentId", "");
            Map<String, Object> result = apiClient.updateDepartament(session.jwtToken(), id, buildDepartamentPayload(form));
            redirectResult(res, "/departaments", result, "Departamento actualizado correctamente.");
        }));

        server.post("/departaments/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> result = apiClient.deleteDepartament(session.jwtToken(), first(form, "departamentId", ""));
            redirectResult(res, "/departaments", result, "Departamento eliminado correctamente.");
        }));

        server.get("/usuarios", (req, res) -> withSession(req, res, session -> {
            String deptId = req.getQueryParam("departamentId");
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> institutions = apiClient.listInstitutions(session.jwtToken(), null);
            List<Map<String, Object>> campuses = apiClient.listCampuses(session.jwtToken(), null, null);
            List<Map<String, Object>> departaments = apiClient.listDepartaments(session.jwtToken(), null, null, null);
            List<Map<String, Object>> usuarios = apiClient.listUsuarios(session.jwtToken(), deptId, q);
            List<String> availableRoles = new ArrayList<>();
            try {
                for (Map<String, Object> rd : apiClient.listRoleDefinitions(session.jwtToken())) {
                    String rid = String.valueOf(rd.getOrDefault("id", rd.getOrDefault("name", ""))).trim();
                    if (!rid.isBlank()) availableRoles.add(rid);
                }
            } catch (Exception ignored) {}
            Map<String, Object> editing = findById(usuarios, editId);
            renderPage(res, "Usuarios, Roles y Asignación de Departamentos", "usuarios", session, req,
                    OrganizacionFluxView.buildUsuarios(institutions, campuses, departaments, usuarios, availableRoles, deptId, editing, q, page, size));
        }));

        server.post("/usuarios", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            try {
                Map<String, Object> result = apiClient.createUsuario(session.jwtToken(), buildUsuarioPayload(form));
                redirectResult(res, "/usuarios", result, "Usuario y asignaciones registrados correctamente.");
            } catch (IllegalArgumentException ex) {
                redirectError(res, "/usuarios", ex.getMessage());
            }
        }));

        server.post("/usuarios/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "usuarioId", "");
            try {
                Map<String, Object> result = apiClient.updateUsuario(session.jwtToken(), id, buildUsuarioPayload(form));
                redirectResult(res, "/usuarios", result, "Usuario actualizado correctamente.");
            } catch (IllegalArgumentException ex) {
                redirectError(res, "/usuarios", ex.getMessage());
            }
        }));

        server.post("/usuarios/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> result = apiClient.deleteUsuario(session.jwtToken(), first(form, "usuarioId", ""));
            redirectResult(res, "/usuarios", result, "Usuario eliminado correctamente.");
        }));

        // ---- Producción & Agrimensura (Vistas de Unidad Ejecutora) ----
        server.get("/produccion", (req, res) -> withSession(req, res, session -> {
            List<Map<String, Object>> ordenes = apiClient.listOrdenes(session.jwtToken(), "PRODUCCION", session.departamentId());
            List<Map<String, Object>> cots = apiClient.listCotizaciones(session.jwtToken(), session.departamentId());
            List<Map<String, Object>> tecs = apiClient.listTecnicos(session.jwtToken());
            Widget content = CotizacionOrdenFluxView.buildOrdenes(cots, tecs, ordenes, "", session);
            renderPage(res, "Taller de Producción — " + session.departamentName(), "produccion", session, req, content);
        }));

        server.get("/agrimensura", (req, res) -> withSession(req, res, session -> {
            List<Map<String, Object>> ordenes = apiClient.listOrdenes(session.jwtToken(), "AGRIMENSURA", session.departamentId());
            List<Map<String, Object>> cots = apiClient.listCotizaciones(session.jwtToken(), session.departamentId());
            List<Map<String, Object>> tecs = apiClient.listTecnicos(session.jwtToken());
            Widget content = CotizacionOrdenFluxView.buildOrdenes(cots, tecs, ordenes, "", session);
            renderPage(res, "Servicios de Agrimensura — " + session.departamentName(), "agrimensura", session, req, content);
        }));

        // ---- División Territorial: Países, Provincias, Distritos y Corregimientos (CRUD JettraFluxModal) ----
        server.get("/paises", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> paises = apiClient.listPaises(session.jwtToken(), q);
            Map<String, Object> editingPais = findById(paises, editId);
            if (editingPais == null && editId != null && !editId.isBlank()) {
                Map<String, Object> fetched = apiClient.getPais(session.jwtToken(), editId);
                if (fetched != null && !fetched.containsKey("error") && fetched.get("id") != null) {
                    editingPais = fetched;
                }
            }
            renderPage(res, "Países", "paises", session, req,
                    GeografiaFluxView.buildPaises(paises, editingPais, q, page, size));
        }));

        server.post("/paises", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = buildPaisPayload(form);
            String customId = first(form, "id", first(form, "paisId", ""));
            if (!customId.isBlank()) {
                payload.put("id", customId);
            }
            List<Map<String, Object>> existing = apiClient.listPaises(session.jwtToken(), null);
            if (!customId.isBlank() && hasDuplicateField(existing, "id", customId, null, false)) {
                redirectError(res, "/paises", "Ya existe un país registrado con el ID: " + customId);
                return;
            }
            String iso = String.valueOf(payload.getOrDefault("codigoIso", "")).trim();
            if (!iso.isBlank() && hasDuplicateField(existing, "codigoIso", iso, null, false)) {
                redirectError(res, "/paises", "Ya existe un país registrado con el código ISO: " + iso);
                return;
            }
            Map<String, Object> result = apiClient.createPais(session.jwtToken(), payload);
            redirectResult(res, "/paises", result, "País registrado correctamente.");
        }));

        server.post("/paises/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "paisId", "");
            Map<String, Object> payload = buildPaisPayload(form);
            String iso = String.valueOf(payload.getOrDefault("codigoIso", "")).trim();
            if (!iso.isBlank() && hasDuplicateField(apiClient.listPaises(session.jwtToken(), null), "codigoIso", iso, id, false)) {
                redirectError(res, "/paises", "Ya existe un país registrado con el código ISO: " + iso);
                return;
            }
            Map<String, Object> result = apiClient.updatePais(session.jwtToken(), id, payload);
            redirectResult(res, "/paises", result, "País actualizado correctamente.");
        }));

        server.post("/paises/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "paisId", "");
            Map<String, Object> result = apiClient.deletePais(session.jwtToken(), id);
            redirectResult(res, "/paises", result, "País eliminado correctamente.");
        }));

        server.get("/paises/imprimir", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            List<Map<String, Object>> paises = apiClient.listPaises(session.jwtToken(), q);
            List<String> headers = List.of("Código ISO", "País", "Código Telefónico", "Estado");
            List<List<String>> rows = toPaisExportRows(paises);
            String filterSummary = (q != null && !q.isBlank()) ? "Filtro aplicado — Búsqueda: " + q : "Listado completo de países";
            Widget doc = PrintableDocumentViews.buildCatalogPrintView(
                    "CATÁLOGO DE PAÍSES", "División Territorial SASEIP", filterSummary, headers, rows, session.displayName());
            res.html(fluxRenderer.render(doc, "SASEIP — Listado de Países"));
        }));

        server.get("/paises/exportar-xls", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            List<Map<String, Object>> paises = apiClient.listPaises(session.jwtToken(), q);
            List<String> headers = List.of("Código ISO", "País", "Código Telefónico", "Estado");
            List<List<String>> rows = toPaisExportRows(paises);
            String filterSummary = (q != null && !q.isBlank()) ? "Filtro aplicado — Búsqueda: " + q : "Listado completo de países";
            byte[] xls = SaseipFluxUi.exportToXlsBytes("Paises", "Catálogo de Países — SASEIP", filterSummary, headers, rows);
            res.contentType("application/vnd.ms-excel; charset=UTF-8")
                    .header("Content-Disposition", "attachment; filename=\"SASEIP_Paises.xls\"")
                    .body(xls);
        }));

        server.get("/provincias", (req, res) -> withSession(req, res, session -> {
            boolean hasExplicitPais = req.getQueryParams().containsKey("paisId");
            String rawPaisId = req.getQueryParam("paisId");
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> paises = apiClient.listPaises(session.jwtToken(), null);
            String effectivePaisId = hasExplicitPais
                    ? (rawPaisId != null ? rawPaisId.trim() : "")
                    : findDefaultPanamaPaisId(paises);
            List<Map<String, Object>> provincias = apiClient.listProvincias(session.jwtToken(), effectivePaisId, q);
            Map<String, Object> editingProvincia = findById(provincias, editId);
            if (editingProvincia == null && editId != null && !editId.isBlank()) {
                Map<String, Object> fetched = apiClient.getProvincia(session.jwtToken(), editId);
                if (fetched != null && !fetched.containsKey("error") && fetched.get("id") != null) {
                    editingProvincia = fetched;
                }
            }
            renderPage(res, "Provincias por País", "provincias", session, req,
                    GeografiaFluxView.buildProvincias(paises, provincias, effectivePaisId, editingProvincia, q, page, size));
        }));

        server.post("/provincias", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = buildProvinciaPayload(form);
            String pid = String.valueOf(payload.getOrDefault("paisId", ""));
            String target = pid.isBlank() ? "/provincias" : "/provincias?paisId=" + enc(pid);
            String customId = first(form, "id", first(form, "provinciaId", ""));
            if (!customId.isBlank()) {
                payload.put("id", customId);
            }
            List<Map<String, Object>> allProv = apiClient.listProvincias(session.jwtToken(), null, null);
            if (!customId.isBlank() && hasDuplicateField(allProv, "id", customId, null, false)) {
                redirectError(res, target, "Ya existe una provincia registrada con el ID: " + customId);
                return;
            }
            String codigo = String.valueOf(payload.getOrDefault("codigo", "")).trim();
            if (!codigo.isBlank() && hasDuplicateFieldInScope(allProv, "paisId", pid, "codigo", codigo, null)) {
                redirectError(res, target, "Ya existe una provincia registrada con el código: " + codigo);
                return;
            }
            Map<String, Object> result = apiClient.createProvincia(session.jwtToken(), payload);
            redirectResult(res, target, result, "Provincia registrada correctamente.");
        }));

        server.post("/provincias/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "provinciaId", "");
            Map<String, Object> payload = buildProvinciaPayload(form);
            String pid = String.valueOf(payload.getOrDefault("paisId", ""));
            String target = pid.isBlank() ? "/provincias" : "/provincias?paisId=" + enc(pid);
            String codigo = String.valueOf(payload.getOrDefault("codigo", "")).trim();
            if (!codigo.isBlank() && hasDuplicateFieldInScope(
                    apiClient.listProvincias(session.jwtToken(), null, null), "paisId", pid, "codigo", codigo, id)) {
                redirectError(res, target, "Ya existe una provincia registrada con el código: " + codigo);
                return;
            }
            Map<String, Object> result = apiClient.updateProvincia(session.jwtToken(), id, payload);
            redirectResult(res, target, result, "Provincia actualizada correctamente.");
        }));

        server.post("/provincias/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "provinciaId", "");
            Map<String, Object> result = apiClient.deleteProvincia(session.jwtToken(), id);
            redirectResult(res, "/provincias", result, "Provincia eliminada correctamente.");
        }));

        server.get("/provincias/imprimir", (req, res) -> withSession(req, res, session -> {
            String paisId = req.getQueryParam("paisId");
            String q = req.getQueryParam("q");
            List<Map<String, Object>> paises = apiClient.listPaises(session.jwtToken(), null);
            List<Map<String, Object>> provincias = apiClient.listProvincias(session.jwtToken(), paisId, q);
            List<String> headers = List.of("Código", "País", "Provincia", "Estado");
            List<List<String>> rows = toProvinciaExportRows(paises, provincias);
            String filterSummary = buildGeoFilterSummary("País ID", paisId, q, "Listado completo de provincias");
            Widget doc = PrintableDocumentViews.buildCatalogPrintView(
                    "CATÁLOGO DE PROVINCIAS", "División Territorial SASEIP", filterSummary, headers, rows, session.displayName());
            res.html(fluxRenderer.render(doc, "SASEIP — Listado de Provincias"));
        }));

        server.get("/provincias/exportar-xls", (req, res) -> withSession(req, res, session -> {
            String paisId = req.getQueryParam("paisId");
            String q = req.getQueryParam("q");
            List<Map<String, Object>> paises = apiClient.listPaises(session.jwtToken(), null);
            List<Map<String, Object>> provincias = apiClient.listProvincias(session.jwtToken(), paisId, q);
            List<String> headers = List.of("Código", "País", "Provincia", "Estado");
            List<List<String>> rows = toProvinciaExportRows(paises, provincias);
            String filterSummary = buildGeoFilterSummary("País ID", paisId, q, "Listado completo de provincias");
            byte[] xls = SaseipFluxUi.exportToXlsBytes("Provincias", "Catálogo de Provincias — SASEIP", filterSummary, headers, rows);
            res.contentType("application/vnd.ms-excel; charset=UTF-8")
                    .header("Content-Disposition", "attachment; filename=\"SASEIP_Provincias.xls\"")
                    .body(xls);
        }));

        server.get("/distritos", (req, res) -> withSession(req, res, session -> {
            boolean hasExplicitPais = req.getQueryParams().containsKey("paisId");
            boolean hasExplicitProv = req.getQueryParams().containsKey("provinciaId");
            String rawPaisId = req.getQueryParam("paisId");
            String rawProvId = req.getQueryParam("provinciaId");
            String rawDistId = req.getQueryParam("distritoId");
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> paises = apiClient.listPaises(session.jwtToken(), null);
            List<Map<String, Object>> provincias = apiClient.listProvincias(session.jwtToken(), null, null);
            List<Map<String, Object>> allDistritos = apiClient.listDistritos(session.jwtToken(), null, null);

            String effDistId = (rawDistId != null) ? rawDistId.trim() : "";
            String effProvId = (rawProvId != null) ? rawProvId.trim() : "";
            if (effProvId.isBlank() && !effDistId.isBlank()) {
                effProvId = findParentId(allDistritos, effDistId, "provinciaId");
            }
            String effPaisId;
            if (hasExplicitPais) {
                effPaisId = (rawPaisId != null) ? rawPaisId.trim() : "";
            } else if (!effProvId.isBlank()) {
                effPaisId = findParentId(provincias, effProvId, "paisId");
            } else {
                effPaisId = findDefaultPanamaPaisId(paises);
            }
            if (!hasExplicitProv && effProvId.isBlank() && !effPaisId.isBlank()) {
                effProvId = findFirstChildId(provincias, "paisId", effPaisId);
            }

            List<Map<String, Object>> filteredDistritos = filterDistritosCascade(
                    provincias, allDistritos, effPaisId, effProvId, effDistId, q);
            Map<String, Object> editingDistrito = findById(filteredDistritos, editId);
            if (editingDistrito == null) {
                editingDistrito = findById(allDistritos, editId);
            }
            if (editingDistrito == null && editId != null && !editId.isBlank()) {
                Map<String, Object> fetched = apiClient.getDistrito(session.jwtToken(), editId);
                if (fetched != null && !fetched.containsKey("error") && fetched.get("id") != null) {
                    editingDistrito = fetched;
                }
            }
            renderPage(res, "Distritos por Provincia", "distritos", session, req,
                    GeografiaFluxView.buildDistritos(
                            paises, provincias, allDistritos, filteredDistritos,
                            effPaisId, effProvId, effDistId, editingDistrito, q, page, size));
        }));

        server.post("/distritos", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = buildDistritoPayload(form);
            String prid = String.valueOf(payload.getOrDefault("provinciaId", ""));
            String target = prid.isBlank() ? "/distritos" : "/distritos?provinciaId=" + enc(prid);
            String customId = first(form, "id", first(form, "distritoId", ""));
            if (!customId.isBlank()) {
                payload.put("id", customId);
            }
            List<Map<String, Object>> allDist = apiClient.listDistritos(session.jwtToken(), null, null);
            if (!customId.isBlank() && hasDuplicateField(allDist, "id", customId, null, false)) {
                redirectError(res, target, "Ya existe un distrito registrado con el ID: " + customId);
                return;
            }
            String codigo = String.valueOf(payload.getOrDefault("codigo", "")).trim();
            if (!codigo.isBlank() && hasDuplicateFieldInScope(allDist, "provinciaId", prid, "codigo", codigo, null)) {
                redirectError(res, target, "Ya existe un distrito registrado con el código: " + codigo);
                return;
            }
            Map<String, Object> result = apiClient.createDistrito(session.jwtToken(), payload);
            redirectResult(res, target, result, "Distrito registrado correctamente.");
        }));

        server.post("/distritos/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "distritoId", "");
            Map<String, Object> payload = buildDistritoPayload(form);
            String prid = String.valueOf(payload.getOrDefault("provinciaId", ""));
            String target = prid.isBlank() ? "/distritos" : "/distritos?provinciaId=" + enc(prid);
            String codigo = String.valueOf(payload.getOrDefault("codigo", "")).trim();
            if (!codigo.isBlank() && hasDuplicateFieldInScope(
                    apiClient.listDistritos(session.jwtToken(), null, null), "provinciaId", prid, "codigo", codigo, id)) {
                redirectError(res, target, "Ya existe un distrito registrado con el código: " + codigo);
                return;
            }
            Map<String, Object> result = apiClient.updateDistrito(session.jwtToken(), id, payload);
            redirectResult(res, target, result, "Distrito actualizado correctamente.");
        }));

        server.post("/distritos/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "distritoId", "");
            Map<String, Object> result = apiClient.deleteDistrito(session.jwtToken(), id);
            redirectResult(res, "/distritos", result, "Distrito eliminado correctamente.");
        }));

        server.get("/distritos/imprimir", (req, res) -> withSession(req, res, session -> {
            String paisId = req.getQueryParam("paisId");
            String provinciaId = req.getQueryParam("provinciaId");
            String distritoId = req.getQueryParam("distritoId");
            String q = req.getQueryParam("q");
            List<Map<String, Object>> provincias = apiClient.listProvincias(session.jwtToken(), null, null);
            List<Map<String, Object>> allDistritos = apiClient.listDistritos(session.jwtToken(), null, null);
            List<Map<String, Object>> distritos = filterDistritosCascade(
                    provincias, allDistritos, paisId, provinciaId, distritoId, q);
            List<String> headers = List.of("Código", "Provincia", "Distrito", "Estado");
            List<List<String>> rows = toDistritoExportRows(provincias, distritos);
            String filterSummary = buildGeoMultiFilterSummary(paisId, provinciaId, distritoId, null, q, "Listado completo de distritos");
            Widget doc = PrintableDocumentViews.buildCatalogPrintView(
                    "CATÁLOGO DE DISTRITOS", "División Territorial SASEIP", filterSummary, headers, rows, session.displayName());
            res.html(fluxRenderer.render(doc, "SASEIP — Listado de Distritos"));
        }));

        server.get("/distritos/exportar-xls", (req, res) -> withSession(req, res, session -> {
            String paisId = req.getQueryParam("paisId");
            String provinciaId = req.getQueryParam("provinciaId");
            String distritoId = req.getQueryParam("distritoId");
            String q = req.getQueryParam("q");
            List<Map<String, Object>> provincias = apiClient.listProvincias(session.jwtToken(), null, null);
            List<Map<String, Object>> allDistritos = apiClient.listDistritos(session.jwtToken(), null, null);
            List<Map<String, Object>> distritos = filterDistritosCascade(
                    provincias, allDistritos, paisId, provinciaId, distritoId, q);
            List<String> headers = List.of("Código", "Provincia", "Distrito", "Estado");
            List<List<String>> rows = toDistritoExportRows(provincias, distritos);
            String filterSummary = buildGeoMultiFilterSummary(paisId, provinciaId, distritoId, null, q, "Listado completo de distritos");
            byte[] xls = SaseipFluxUi.exportToXlsBytes("Distritos", "Catálogo de Distritos — SASEIP", filterSummary, headers, rows);
            res.contentType("application/vnd.ms-excel; charset=UTF-8")
                    .header("Content-Disposition", "attachment; filename=\"SASEIP_Distritos.xls\"")
                    .body(xls);
        }));

        server.get("/corregimientos", (req, res) -> withSession(req, res, session -> {
            boolean hasExplicitPais = req.getQueryParams().containsKey("paisId");
            boolean hasExplicitProv = req.getQueryParams().containsKey("provinciaId");
            boolean hasExplicitDist = req.getQueryParams().containsKey("distritoId");
            String rawPaisId = req.getQueryParam("paisId");
            String rawProvId = req.getQueryParam("provinciaId");
            String rawDistId = req.getQueryParam("distritoId");
            String rawCorrId = req.getQueryParam("corregimientoId");
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> paises = apiClient.listPaises(session.jwtToken(), null);
            List<Map<String, Object>> provincias = apiClient.listProvincias(session.jwtToken(), null, null);
            List<Map<String, Object>> distritos = apiClient.listDistritos(session.jwtToken(), null, null);
            List<Map<String, Object>> allCorregimientos = apiClient.listCorregimientos(session.jwtToken(), null, null);

            String effCorrId = (rawCorrId != null) ? rawCorrId.trim() : "";
            String effDistId = (rawDistId != null) ? rawDistId.trim() : "";
            if (effDistId.isBlank() && !effCorrId.isBlank()) {
                effDistId = findParentId(allCorregimientos, effCorrId, "distritoId");
            }
            String effProvId = (rawProvId != null) ? rawProvId.trim() : "";
            if (effProvId.isBlank() && !effDistId.isBlank()) {
                effProvId = findParentId(distritos, effDistId, "provinciaId");
            }
            String effPaisId;
            if (hasExplicitPais) {
                effPaisId = (rawPaisId != null) ? rawPaisId.trim() : "";
            } else if (!effProvId.isBlank()) {
                effPaisId = findParentId(provincias, effProvId, "paisId");
            } else {
                effPaisId = findDefaultPanamaPaisId(paises);
            }
            if (!hasExplicitProv && effProvId.isBlank() && !effPaisId.isBlank()) {
                effProvId = findFirstChildId(provincias, "paisId", effPaisId);
            }
            if (!hasExplicitDist && effDistId.isBlank() && !effProvId.isBlank()) {
                effDistId = findFirstChildId(distritos, "provinciaId", effProvId);
            }

            List<Map<String, Object>> filteredCorregimientos = filterCorregimientosCascade(
                    provincias, distritos, allCorregimientos, effPaisId, effProvId, effDistId, effCorrId, q);
            Map<String, Object> editingCorregimiento = findById(filteredCorregimientos, editId);
            if (editingCorregimiento == null) {
                editingCorregimiento = findById(allCorregimientos, editId);
            }
            if (editingCorregimiento == null && editId != null && !editId.isBlank()) {
                Map<String, Object> fetched = apiClient.getCorregimiento(session.jwtToken(), editId);
                if (fetched != null && !fetched.containsKey("error") && fetched.get("id") != null) {
                    editingCorregimiento = fetched;
                }
            }
            renderPage(res, "Corregimientos por Distrito", "corregimientos", session, req,
                    GeografiaFluxView.buildCorregimientos(
                            paises, provincias, distritos, allCorregimientos, filteredCorregimientos,
                            effPaisId, effProvId, effDistId, effCorrId, editingCorregimiento, q, page, size));
        }));

        server.post("/corregimientos", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = buildCorregimientoPayload(form);
            String did = String.valueOf(payload.getOrDefault("distritoId", ""));
            String target = did.isBlank() ? "/corregimientos" : "/corregimientos?distritoId=" + enc(did);
            String customId = first(form, "id", first(form, "corregimientoId", ""));
            if (!customId.isBlank()) {
                payload.put("id", customId);
            }
            List<Map<String, Object>> allCorr = apiClient.listCorregimientos(session.jwtToken(), null, null);
            if (!customId.isBlank() && hasDuplicateField(allCorr, "id", customId, null, false)) {
                redirectError(res, target, "Ya existe un corregimiento registrado con el ID: " + customId);
                return;
            }
            String codigo = String.valueOf(payload.getOrDefault("codigo", "")).trim();
            if (!codigo.isBlank() && hasDuplicateFieldInScope(allCorr, "distritoId", did, "codigo", codigo, null)) {
                redirectError(res, target, "Ya existe un corregimiento registrado con el código: " + codigo);
                return;
            }
            Map<String, Object> result = apiClient.createCorregimiento(session.jwtToken(), payload);
            redirectResult(res, target, result, "Corregimiento registrado correctamente.");
        }));

        server.post("/corregimientos/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "corregimientoId", "");
            Map<String, Object> payload = buildCorregimientoPayload(form);
            String did = String.valueOf(payload.getOrDefault("distritoId", ""));
            String target = did.isBlank() ? "/corregimientos" : "/corregimientos?distritoId=" + enc(did);
            String codigo = String.valueOf(payload.getOrDefault("codigo", "")).trim();
            if (!codigo.isBlank() && hasDuplicateFieldInScope(
                    apiClient.listCorregimientos(session.jwtToken(), null, null), "distritoId", did, "codigo", codigo, id)) {
                redirectError(res, target, "Ya existe un corregimiento registrado con el código: " + codigo);
                return;
            }
            Map<String, Object> result = apiClient.updateCorregimiento(session.jwtToken(), id, payload);
            redirectResult(res, target, result, "Corregimiento actualizado correctamente.");
        }));

        server.post("/corregimientos/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "corregimientoId", "");
            Map<String, Object> result = apiClient.deleteCorregimiento(session.jwtToken(), id);
            redirectResult(res, "/corregimientos", result, "Corregimiento eliminado correctamente.");
        }));

        server.get("/corregimientos/imprimir", (req, res) -> withSession(req, res, session -> {
            String paisId = req.getQueryParam("paisId");
            String provinciaId = req.getQueryParam("provinciaId");
            String distritoId = req.getQueryParam("distritoId");
            String corregimientoId = req.getQueryParam("corregimientoId");
            String q = req.getQueryParam("q");
            List<Map<String, Object>> provincias = apiClient.listProvincias(session.jwtToken(), null, null);
            List<Map<String, Object>> distritos = apiClient.listDistritos(session.jwtToken(), null, null);
            List<Map<String, Object>> allCorregimientos = apiClient.listCorregimientos(session.jwtToken(), null, null);
            List<Map<String, Object>> corregimientos = filterCorregimientosCascade(
                    provincias, distritos, allCorregimientos, paisId, provinciaId, distritoId, corregimientoId, q);
            List<String> headers = List.of("Código", "Distrito", "Corregimiento", "Estado");
            List<List<String>> rows = toCorregimientoExportRows(distritos, corregimientos);
            String filterSummary = buildGeoMultiFilterSummary(paisId, provinciaId, distritoId, corregimientoId, q, "Listado completo de corregimientos");
            Widget doc = PrintableDocumentViews.buildCatalogPrintView(
                    "CATÁLOGO DE CORREGIMIENTOS", "División Territorial SASEIP", filterSummary, headers, rows, session.displayName());
            res.html(fluxRenderer.render(doc, "SASEIP — Listado de Corregimientos"));
        }));

        server.get("/corregimientos/exportar-xls", (req, res) -> withSession(req, res, session -> {
            String paisId = req.getQueryParam("paisId");
            String provinciaId = req.getQueryParam("provinciaId");
            String distritoId = req.getQueryParam("distritoId");
            String corregimientoId = req.getQueryParam("corregimientoId");
            String q = req.getQueryParam("q");
            List<Map<String, Object>> provincias = apiClient.listProvincias(session.jwtToken(), null, null);
            List<Map<String, Object>> distritos = apiClient.listDistritos(session.jwtToken(), null, null);
            List<Map<String, Object>> allCorregimientos = apiClient.listCorregimientos(session.jwtToken(), null, null);
            List<Map<String, Object>> corregimientos = filterCorregimientosCascade(
                    provincias, distritos, allCorregimientos, paisId, provinciaId, distritoId, corregimientoId, q);
            List<String> headers = List.of("Código", "Distrito", "Corregimiento", "Estado");
            List<List<String>> rows = toCorregimientoExportRows(distritos, corregimientos);
            String filterSummary = buildGeoMultiFilterSummary(paisId, provinciaId, distritoId, corregimientoId, q, "Listado completo de corregimientos");
            byte[] xls = SaseipFluxUi.exportToXlsBytes("Corregimientos", "Catálogo de Corregimientos — SASEIP", filterSummary, headers, rows);
            res.contentType("application/vnd.ms-excel; charset=UTF-8")
                    .header("Content-Disposition", "attachment; filename=\"SASEIP_Corregimientos.xls\"")
                    .body(xls);
        }));

        // ---- Empresas / Instituciones (CRUD, Paginación, Imprimir y Exportar XLS) ----
        server.get("/empresas", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> empresas = apiClient.listEmpresas(session.jwtToken(), q);
            Map<String, Object> editingEmpresa = findById(empresas, editId);
            if (editingEmpresa == null && editId != null && !editId.isBlank()) {
                Map<String, Object> fetched = apiClient.getEmpresa(session.jwtToken(), editId);
                if (fetched != null && !fetched.containsKey("error") && fetched.get("id") != null) {
                    editingEmpresa = fetched;
                }
            }
            renderPage(res, "Empresas e Instituciones", "empresas", session, req,
                    EmpresasSucursalesFluxView.buildEmpresas(empresas, editingEmpresa, q, page, size));
        }));

        server.post("/empresas", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = buildEmpresaPayload(form);
            String ruc = String.valueOf(payload.getOrDefault("ruc", "")).trim();
            if (!ruc.isBlank() && hasDuplicateField(apiClient.listEmpresas(session.jwtToken(), null), "ruc", ruc, null, true)) {
                redirectError(res, "/empresas", "Ya existe una empresa registrada con el RUC: " + ruc);
                return;
            }
            Map<String, Object> result = apiClient.createEmpresa(session.jwtToken(), payload);
            redirectResult(res, "/empresas", result, "Empresa registrada correctamente.");
        }));

        server.post("/empresas/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "empresaId", "");
            Map<String, Object> payload = buildEmpresaPayload(form);
            String ruc = String.valueOf(payload.getOrDefault("ruc", "")).trim();
            if (!ruc.isBlank() && hasDuplicateField(apiClient.listEmpresas(session.jwtToken(), null), "ruc", ruc, id, true)) {
                redirectError(res, "/empresas", "Ya existe una empresa registrada con el RUC: " + ruc);
                return;
            }
            Map<String, Object> result = apiClient.updateEmpresa(session.jwtToken(), id, payload);
            redirectResult(res, "/empresas", result, "Empresa actualizada correctamente.");
        }));

        server.post("/empresas/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "empresaId", "");
            Map<String, Object> result = apiClient.deleteEmpresa(session.jwtToken(), id);
            redirectResult(res, "/empresas", result, "Empresa eliminada correctamente.");
        }));

        server.get("/empresas/imprimir", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            List<Map<String, Object>> empresas = apiClient.listEmpresas(session.jwtToken(), q);
            List<String> headers = List.of("RUC", "DV", "Siglas", "Nombre / Institución", "Sede Central");
            List<List<String>> rows = toEmpresaExportRows(empresas);
            String filterSummary = (q != null && !q.isBlank()) ? "Búsqueda: " + q : "Listado completo de empresas";
            Widget doc = PrintableDocumentViews.buildCatalogPrintView(
                    "DIRECTORIO DE EMPRESAS E INSTITUCIONES",
                    "Catálogo Maestro de Empresas SASEIP",
                    filterSummary, headers, rows, session.displayName());
            res.html(fluxRenderer.render(doc, "SASEIP — Listado de Empresas"));
        }));

        server.get("/empresas/exportar-xls", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            List<Map<String, Object>> empresas = apiClient.listEmpresas(session.jwtToken(), q);
            List<String> headers = List.of("RUC", "DV", "Siglas", "Nombre / Institución", "Sede Central");
            List<List<String>> rows = toEmpresaExportRows(empresas);
            String filterSummary = (q != null && !q.isBlank()) ? "Filtro aplicado — Búsqueda: " + q : "Listado completo de empresas";
            byte[] xls = SaseipFluxUi.exportToXlsBytes("Empresas", "Directorio de Empresas e Instituciones — SASEIP", filterSummary, headers, rows);
            res.contentType("application/vnd.ms-excel; charset=UTF-8")
                    .header("Content-Disposition", "attachment; filename=\"SASEIP_Empresas.xls\"")
                    .body(xls);
        }));

        // ---- Sucursales asociadas a Empresas (CRUD, Paginación, Imprimir y Exportar XLS) ----
        server.get("/sucursales", (req, res) -> withSession(req, res, session -> {
            String empresaId = req.getQueryParam("empresaId");
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> empresas = apiClient.listEmpresas(session.jwtToken(), null);
            List<Map<String, Object>> sucursales = apiClient.listSucursales(session.jwtToken(), empresaId, q);
            Map<String, Object> editingSucursal = findById(sucursales, editId);
            if (editingSucursal == null && editId != null && !editId.isBlank()) {
                Map<String, Object> fetched = apiClient.getSucursal(session.jwtToken(), editId);
                if (fetched != null && !fetched.containsKey("error") && fetched.get("id") != null) {
                    editingSucursal = fetched;
                }
            }
            renderPage(res, "Sucursales por Empresa", "sucursales", session, req,
                    EmpresasSucursalesFluxView.buildSucursales(empresas, sucursales, empresaId, editingSucursal, q, page, size));
        }));

        server.post("/sucursales", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = buildSucursalPayload(form);
            String codigoCentro = String.valueOf(payload.getOrDefault("codigoCentro", "")).trim();
            if (!codigoCentro.isBlank() && hasDuplicateField(
                    apiClient.listSucursales(session.jwtToken(), null, null), "codigoCentro", codigoCentro, null, false)) {
                redirectError(res, "/sucursales", "Ya existe una sucursal registrada con el código: " + codigoCentro);
                return;
            }
            Map<String, Object> result = apiClient.createSucursal(session.jwtToken(), payload);
            redirectResult(res, "/sucursales", result, "Sucursal registrada correctamente.");
        }));

        server.post("/sucursales/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "sucursalId", "");
            Map<String, Object> payload = buildSucursalPayload(form);
            String codigoCentro = String.valueOf(payload.getOrDefault("codigoCentro", "")).trim();
            if (!codigoCentro.isBlank() && hasDuplicateField(
                    apiClient.listSucursales(session.jwtToken(), null, null), "codigoCentro", codigoCentro, id, false)) {
                redirectError(res, "/sucursales", "Ya existe una sucursal registrada con el código: " + codigoCentro);
                return;
            }
            Map<String, Object> result = apiClient.updateSucursal(session.jwtToken(), id, payload);
            redirectResult(res, "/sucursales", result, "Sucursal actualizada correctamente.");
        }));

        server.post("/sucursales/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "sucursalId", "");
            Map<String, Object> result = apiClient.deleteSucursal(session.jwtToken(), id);
            redirectResult(res, "/sucursales", result, "Sucursal eliminada correctamente.");
        }));

        server.get("/sucursales/imprimir", (req, res) -> withSession(req, res, session -> {
            String empresaId = req.getQueryParam("empresaId");
            String q = req.getQueryParam("q");
            List<Map<String, Object>> empresas = apiClient.listEmpresas(session.jwtToken(), null);
            List<Map<String, Object>> sucursales = apiClient.listSucursales(session.jwtToken(), empresaId, q);
            List<String> headers = List.of("Código", "Empresa Asociada", "Sucursal / Sede", "Provincia", "Dirección", "Teléfono");
            List<List<String>> rows = toSucursalExportRows(empresas, sucursales);
            String filterSummary = buildSucursalesFilterSummary(empresaId, q);
            Widget doc = PrintableDocumentViews.buildCatalogPrintView(
                    "DIRECTORIO DE SUCURSALES POR EMPRESA",
                    "Catálogo Maestro de Sucursales SASEIP",
                    filterSummary, headers, rows, session.displayName());
            res.html(fluxRenderer.render(doc, "SASEIP — Listado de Sucursales"));
        }));

        server.get("/sucursales/exportar-xls", (req, res) -> withSession(req, res, session -> {
            String empresaId = req.getQueryParam("empresaId");
            String q = req.getQueryParam("q");
            List<Map<String, Object>> empresas = apiClient.listEmpresas(session.jwtToken(), null);
            List<Map<String, Object>> sucursales = apiClient.listSucursales(session.jwtToken(), empresaId, q);
            List<String> headers = List.of("Código", "Empresa Asociada", "Sucursal / Sede", "Provincia", "Dirección", "Teléfono");
            List<List<String>> rows = toSucursalExportRows(empresas, sucursales);
            String filterSummary = buildSucursalesFilterSummary(empresaId, q);
            byte[] xls = SaseipFluxUi.exportToXlsBytes("Sucursales", "Directorio de Sucursales por Empresa — SASEIP", filterSummary, headers, rows);
            res.contentType("application/vnd.ms-excel; charset=UTF-8")
                    .header("Content-Disposition", "attachment; filename=\"SASEIP_Sucursales.xls\"")
                    .body(xls);
        }));

        // ---- Clientes (DG-LSEMA-013) con Datatable Paginado y CRUD completo ----
        server.get("/clientes", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> clientes = apiClient.listClientes(session.jwtToken(), q);
            List<Map<String, Object>> empresas = apiClient.listEmpresas(session.jwtToken(), null);
            List<Map<String, Object>> sucursales = apiClient.listSucursales(session.jwtToken(), null, null);
            Map<String, Object> editingCliente = null;
            if (editId != null && !editId.isBlank()) {
                for (Map<String, Object> c : clientes) {
                    if (editId.equals(String.valueOf(c.get("id")))) {
                        editingCliente = c;
                        break;
                    }
                }
                if (editingCliente == null) {
                    Map<String, Object> fetched = apiClient.getCliente(session.jwtToken(), editId);
                    if (fetched != null && !fetched.containsKey("error") && fetched.get("id") != null) {
                        editingCliente = fetched;
                    }
                }
            }
            renderPage(res, "Clientes", "clientes", session, req,
                    ClientesProyectosFluxView.buildClientes(clientes, empresas, sucursales, editingCliente, q, page, size));
        }));

        server.post("/clientes", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = buildClientePayload(form);
            String ident = String.valueOf(payload.getOrDefault("identificacion", "")).trim();
            if (!ident.isBlank() && hasDuplicateField(
                    apiClient.listClientes(session.jwtToken(), null), "identificacion", ident, null, true)) {
                redirectError(res, "/clientes", "Ya existe un cliente registrado con la Cédula/RUC: " + ident);
                return;
            }
            Map<String, Object> result = apiClient.createCliente(session.jwtToken(), payload);
            redirectResult(res, "/clientes", result, "Cliente registrado correctamente.");
        }));

        server.post("/clientes/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "clienteId", "");
            Map<String, Object> payload = buildClientePayload(form);
            String ident = String.valueOf(payload.getOrDefault("identificacion", "")).trim();
            if (!ident.isBlank() && hasDuplicateField(
                    apiClient.listClientes(session.jwtToken(), null), "identificacion", ident, id, true)) {
                redirectError(res, "/clientes", "Ya existe un cliente registrado con la Cédula/RUC: " + ident);
                return;
            }
            Map<String, Object> result = apiClient.updateCliente(session.jwtToken(), id, payload);
            redirectResult(res, "/clientes", result, "Cliente actualizado correctamente.");
        }));

        server.post("/clientes/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "clienteId", "");
            Map<String, Object> result = apiClient.deleteCliente(session.jwtToken(), id);
            redirectResult(res, "/clientes", result, "Cliente eliminado correctamente.");
        }));

        server.get("/clientes/imprimir", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            List<Map<String, Object>> clientes = apiClient.listClientes(session.jwtToken(), q);
            List<String> headers = List.of("Cédula / RUC", "DV", "Tipo", "Nombre / Razón Social", "Correo", "Teléfono", "Dirección");
            List<List<String>> rows = toClienteExportRows(clientes);
            String filterSummary = (q != null && !q.isBlank()) ? "Búsqueda: " + q : "Listado completo de clientes";
            Widget doc = PrintableDocumentViews.buildCatalogPrintView(
                    "DIRECTORIO DE CLIENTES",
                    "Catálogo Maestro de Clientes LSEMA",
                    filterSummary, headers, rows, session.displayName());
            res.html(fluxRenderer.render(doc, "SASEIP — Listado de Clientes"));
        }));

        server.get("/clientes/exportar-xls", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            List<Map<String, Object>> clientes = apiClient.listClientes(session.jwtToken(), q);
            List<String> headers = List.of("Cédula / RUC", "DV", "Tipo", "Nombre / Razón Social", "Correo", "Teléfono", "Dirección");
            List<List<String>> rows = toClienteExportRows(clientes);
            String filterSummary = (q != null && !q.isBlank()) ? "Filtro aplicado — Búsqueda: " + q : "Listado completo de clientes";
            byte[] xls = SaseipFluxUi.exportToXlsBytes("Clientes", "Directorio de Clientes — SASEIP", filterSummary, headers, rows);
            res.contentType("application/vnd.ms-excel; charset=UTF-8")
                    .header("Content-Disposition", "attachment; filename=\"SASEIP_Clientes.xls\"")
                    .body(xls);
        }));

        server.post("/clientes/corregir-id", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "clienteId", "");
            String nuevaIdent = first(form, "identificacionCorrecta", "");
            if (!nuevaIdent.isBlank() && hasDuplicateField(
                    apiClient.listClientes(session.jwtToken(), null), "identificacion", nuevaIdent, id, true)) {
                redirectError(res, "/clientes", "Ya existe un cliente registrado con la Cédula/RUC: " + nuevaIdent);
                return;
            }
            Map<String, Object> result = apiClient.corregirIdentificacion(session.jwtToken(), id, Map.of(
                    "identificacionCorrecta", nuevaIdent,
                    "digitoVerificador", first(form, "digitoVerificador", "0")
            ));
            redirectResult(res, "/clientes", result, "Cédula/RUC histórico corregido exitosamente.");
        }));

        // ---- Acuerdos con Clientes (/acuerdos — paginación, CRUD modal, Imprimir y Exportar XLS) ----
        server.get("/acuerdos", (req, res) -> withSession(req, res, session -> {
            String clienteId = req.getQueryParam("clienteId");
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> clientes = apiClient.listClientes(session.jwtToken(), null);
            List<Map<String, Object>> acuerdos = apiClient.listAcuerdos(session.jwtToken(), clienteId, q);
            Map<String, Object> editingAcuerdo = findById(acuerdos, editId);
            if (editingAcuerdo == null && editId != null && !editId.isBlank()) {
                Map<String, Object> fetched = apiClient.getAcuerdo(session.jwtToken(), editId);
                if (fetched != null && !fetched.containsKey("error") && fetched.get("id") != null) {
                    editingAcuerdo = fetched;
                }
            }
            renderPage(res, "Acuerdos con Clientes", "acuerdos", session, req,
                    AcuerdosFluxView.buildAcuerdos(clientes, acuerdos, clienteId, editingAcuerdo, q, page, size));
        }));

        server.post("/acuerdos", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = buildAcuerdoPayload(form);
            String codigo = String.valueOf(payload.getOrDefault("acuerdo", "")).trim();
            if (!codigo.isBlank() && hasDuplicateField(
                    apiClient.listAcuerdos(session.jwtToken(), null, null), "acuerdo", codigo, null, false)) {
                redirectError(res, "/acuerdos", "Ya existe un acuerdo registrado con el código: " + codigo);
                return;
            }
            Map<String, Object> result = apiClient.createAcuerdo(session.jwtToken(), payload);
            redirectResult(res, "/acuerdos", result, "Acuerdo registrado correctamente.");
        }));

        server.post("/acuerdos/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "acuerdoId", "");
            Map<String, Object> payload = buildAcuerdoPayload(form);
            String codigo = String.valueOf(payload.getOrDefault("acuerdo", "")).trim();
            if (!codigo.isBlank() && hasDuplicateField(
                    apiClient.listAcuerdos(session.jwtToken(), null, null), "acuerdo", codigo, id, false)) {
                redirectError(res, "/acuerdos", "Ya existe un acuerdo registrado con el código: " + codigo);
                return;
            }
            Map<String, Object> result = apiClient.updateAcuerdo(session.jwtToken(), id, payload);
            redirectResult(res, "/acuerdos", result, "Acuerdo actualizado correctamente.");
        }));

        server.post("/acuerdos/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "acuerdoId", "");
            Map<String, Object> result = apiClient.deleteAcuerdo(session.jwtToken(), id);
            redirectResult(res, "/acuerdos", result, "Acuerdo eliminado correctamente.");
        }));

        server.get("/acuerdos/imprimir", (req, res) -> withSession(req, res, session -> {
            String clienteId = req.getQueryParam("clienteId");
            String q = req.getQueryParam("q");
            List<Map<String, Object>> acuerdos = apiClient.listAcuerdos(session.jwtToken(), clienteId, q);
            List<String> headers = List.of("Acuerdo", "Cliente", "Descripción", "Monto (B/.)", "Fecha Inicio", "Fecha Fin");
            List<List<String>> rows = toAcuerdoExportRows(acuerdos);
            String clienteSummary = formatProyectoClienteSummary(session.jwtToken(), clienteId);
            if (q != null && !q.isBlank()) clienteSummary += " | Búsqueda: " + q;
            Widget doc = PrintableDocumentViews.buildCatalogPrintView(
                    "CATÁLOGO DE ACUERDOS CON CLIENTES",
                    "Control de Acuerdos y Convenios SASEIP",
                    "Cliente: ",
                    clienteSummary, headers, rows, session.displayName());
            res.html(fluxRenderer.render(doc, "SASEIP — Listado de Acuerdos"));
        }));

        server.get("/acuerdos/exportar-xls", (req, res) -> withSession(req, res, session -> {
            String clienteId = req.getQueryParam("clienteId");
            String q = req.getQueryParam("q");
            List<Map<String, Object>> acuerdos = apiClient.listAcuerdos(session.jwtToken(), clienteId, q);
            List<String> headers = List.of("Acuerdo", "Cliente", "Descripción", "Monto (B/.)", "Fecha Inicio", "Fecha Fin");
            List<List<String>> rows = toAcuerdoExportRows(acuerdos);
            String clienteSummary = "Cliente: " + formatProyectoClienteSummary(session.jwtToken(), clienteId);
            if (q != null && !q.isBlank()) clienteSummary += " | Búsqueda: " + q;
            String emittedAt = "Fecha y Hora: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
            byte[] xls = SaseipFluxUi.exportToXlsBytes(
                    "Acuerdos", "Catálogo de Acuerdos con Clientes — SASEIP", clienteSummary, emittedAt, headers, rows);
            res.contentType("application/vnd.ms-excel; charset=UTF-8")
                    .header("Content-Disposition", "attachment; filename=\"SASEIP_Acuerdos.xls\"")
                    .body(xls);
        }));

        // ---- Proyectos (con paginación, CRUD, Imprimir, Exportar XLS y secuencia por Departament RF-22) ----
        server.get("/proyectos", (req, res) -> withSession(req, res, session -> {
            String clienteId = req.getQueryParam("clienteId");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> clientes = apiClient.listClientes(session.jwtToken(), null);
            List<Map<String, Object>> proyectos = apiClient.listProyectos(session.jwtToken(), clienteId, session.departamentId());
            Map<String, Object> editingProyecto = findById(proyectos, editId);
            if (editingProyecto == null && editId != null && !editId.isBlank() && clienteId != null && !clienteId.isBlank()) {
                editingProyecto = findById(apiClient.listProyectos(session.jwtToken(), null, session.departamentId()), editId);
            }
            renderPage(res, "Proyectos — " + session.departamentName(), "proyectos", session, req,
                    ClientesProyectosFluxView.buildProyectos(clientes, proyectos, clienteId, editingProyecto, page, size));
        }));

        server.post("/proyectos", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = buildProyectoPayload(form);
            payload.put("departamentId", session.departamentId());
            Map<String, Object> result = apiClient.createProyecto(session.jwtToken(), payload);
            redirectResult(res, "/proyectos", result, "Proyecto registrado con número secuencial de " + session.departamentName() + ".");
        }));

        server.post("/proyectos/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "proyectoId", "");
            Map<String, Object> payload = buildProyectoPayload(form);
            payload.put("departamentId", session.departamentId());
            Map<String, Object> result = apiClient.updateProyecto(session.jwtToken(), id, payload);
            redirectResult(res, "/proyectos", result, "Proyecto actualizado correctamente.");
        }));

        server.post("/proyectos/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "proyectoId", "");
            Map<String, Object> result = apiClient.deleteProyecto(session.jwtToken(), id);
            redirectResult(res, "/proyectos", result, "Proyecto eliminado correctamente.");
        }));

        server.get("/proyectos/imprimir", (req, res) -> withSession(req, res, session -> {
            String clienteId = req.getQueryParam("clienteId");
            List<Map<String, Object>> proyectos = apiClient.listProyectos(session.jwtToken(), clienteId, session.departamentId());
            List<String> headers = List.of(
                    "Código", "No.", "Proyecto", "Ubicación", "Teléfono", "Email", "Residente de Obra");
            List<List<Widget>> rows = toProyectoPrintRows(proyectos);
            String clienteSummary = formatProyectoClienteSummary(session.jwtToken(), clienteId);
            Widget doc = PrintableDocumentViews.buildCatalogPrintViewWidgets(
                    "HISTORIAL DE PROYECTOS POR CLIENTE (" + session.departamentName() + ")",
                    "Catálogo Maestro de Proyectos de Obra — " + session.departamentContext(),
                    "Cliente: ",
                    clienteSummary, headers, rows, session.displayName());
            res.html(fluxRenderer.render(doc, "SASEIP — Listado de Proyectos"));
        }));

        server.get("/proyectos/exportar-xls", (req, res) -> withSession(req, res, session -> {
            String clienteId = req.getQueryParam("clienteId");
            List<Map<String, Object>> proyectos = apiClient.listProyectos(session.jwtToken(), clienteId, session.departamentId());
            List<String> headers = List.of(
                    "Código", "No.", "Proyecto", "Ubicación", "Teléfono", "Email",
                    "Residente de Obra", "ID Residente", "DV Residente", "Tel. Residente");
            List<List<String>> rows = toProyectoExportRows(proyectos);
            String clienteSummary = "Cliente: " + formatProyectoClienteSummary(session.jwtToken(), clienteId)
                    + " | Departamento: " + session.departamentContext();
            String emittedAt = "Fecha y Hora: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
            byte[] xls = SaseipFluxUi.exportToXlsBytes(
                    "Proyectos", "Historial de Proyectos por Cliente — " + session.departamentName(), clienteSummary, emittedAt, headers, rows);
            res.contentType("application/vnd.ms-excel; charset=UTF-8")
                    .header("Content-Disposition", "attachment; filename=\"SASEIP_Proyectos.xls\"")
                    .body(xls);
        }));

        // ---- Técnicos (con paginación, CRUD, Imprimir y Exportar XLS) ----
        server.get("/tecnicos", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> allTecnicos = apiClient.listTecnicos(session.jwtToken());
            List<Map<String, Object>> filtered = filterTecnicos(allTecnicos, q);
            Map<String, Object> editingTecnico = findById(allTecnicos, editId);
            renderPage(res, "Personal Técnico y Logística", "tecnicos", session, req,
                    TecnicosNormasFluxView.buildTecnicos(filtered, editingTecnico, q, page, size));
        }));

        server.post("/tecnicos", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = buildTecnicoPayload(form, "TEC-" + System.currentTimeMillis());
            String cedula = String.valueOf(payload.getOrDefault("cedula", "")).trim();
            if (!cedula.isBlank() && hasDuplicateField(
                    apiClient.listTecnicos(session.jwtToken()), "cedula", cedula, null, true)) {
                redirectError(res, "/tecnicos", "Ya existe un técnico registrado con la cédula: " + cedula);
                return;
            }
            Map<String, Object> result = apiClient.createTecnico(session.jwtToken(), payload);
            redirectResult(res, "/tecnicos", result, "Técnico guardado correctamente.");
        }));

        server.post("/tecnicos/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "tecnicoId", "");
            Map<String, Object> payload = buildTecnicoPayload(form, id);
            String cedula = String.valueOf(payload.getOrDefault("cedula", "")).trim();
            if (!cedula.isBlank() && hasDuplicateField(
                    apiClient.listTecnicos(session.jwtToken()), "cedula", cedula, id, true)) {
                redirectError(res, "/tecnicos", "Ya existe un técnico registrado con la cédula: " + cedula);
                return;
            }
            Map<String, Object> result = apiClient.updateTecnico(session.jwtToken(), id, payload);
            redirectResult(res, "/tecnicos", result, "Técnico actualizado correctamente.");
        }));

        server.post("/tecnicos/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "tecnicoId", "");
            Map<String, Object> result = apiClient.deleteTecnico(session.jwtToken(), id);
            redirectResult(res, "/tecnicos", result, "Técnico eliminado correctamente.");
        }));

        server.get("/tecnicos/imprimir", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            List<Map<String, Object>> filtered = filterTecnicos(apiClient.listTecnicos(session.jwtToken()), q);
            List<String> headers = List.of("Cédula", "Nombre Completo", "Cargo Operativo", "Rol Logístico");
            List<List<String>> rows = toTecnicoExportRows(filtered);
            String filterSummary = (q != null && !q.isBlank()) ? "Búsqueda: " + q : "Listado completo de técnicos";
            Widget doc = PrintableDocumentViews.buildCatalogPrintView(
                    "PERSONAL TÉCNICO Y LOGÍSTICA ACTIVO",
                    "Catálogo de Técnicos LSEMA",
                    filterSummary, headers, rows, session.displayName());
            res.html(fluxRenderer.render(doc, "SASEIP — Listado de Técnicos"));
        }));

        server.get("/tecnicos/exportar-xls", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            List<Map<String, Object>> filtered = filterTecnicos(apiClient.listTecnicos(session.jwtToken()), q);
            List<String> headers = List.of("Cédula", "Nombre Completo", "Cargo Operativo", "Rol Logístico");
            List<List<String>> rows = toTecnicoExportRows(filtered);
            String filterSummary = (q != null && !q.isBlank()) ? "Filtro aplicado — Búsqueda: " + q : "Listado completo de técnicos";
            byte[] xls = SaseipFluxUi.exportToXlsBytes("Tecnicos", "Personal Técnico y Logística — SASEIP", filterSummary, headers, rows);
            res.contentType("application/vnd.ms-excel; charset=UTF-8")
                    .header("Content-Disposition", "attachment; filename=\"SASEIP_Tecnicos.xls\"")
                    .body(xls);
        }));

        // ---- Categorías de Ensayo (/categoriaensayo — paginación, CRUD modal, Imprimir y Exportar XLS) ----
        server.get("/categoriaensayo", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> categorias = apiClient.listCategoriasEnsayo(session.jwtToken(), q);
            Map<String, Object> editingCat = findById(categorias, editId);
            if (editingCat == null && editId != null && !editId.isBlank() && q != null && !q.isBlank()) {
                editingCat = findById(apiClient.listCategoriasEnsayo(session.jwtToken(), null), editId);
            }
            renderPage(res, "Categorías de Ensayo", "categoriaensayo", session, req,
                    CategoriaEnsayoFluxView.buildCategoriasEnsayo(categorias, session, editingCat, q, page, size));
        }));

        server.post("/categoriaensayo", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> result = apiClient.createCategoriaEnsayo(session.jwtToken(), buildCategoriaEnsayoPayload(form));
            redirectResult(res, "/categoriaensayo", result, "Categoría de ensayo registrada correctamente.");
        }));

        server.post("/categoriaensayo/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "categoriaId", "");
            Map<String, Object> result = apiClient.updateCategoriaEnsayo(session.jwtToken(), id, buildCategoriaEnsayoPayload(form));
            redirectResult(res, "/categoriaensayo", result, "Categoría de ensayo actualizada correctamente.");
        }));

        server.post("/categoriaensayo/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "categoriaId", "");
            Map<String, Object> result = apiClient.deleteCategoriaEnsayo(session.jwtToken(), id);
            redirectResult(res, "/categoriaensayo", result, "Categoría de ensayo eliminada del catálogo.");
        }));

        server.get("/categoriaensayo/imprimir", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            List<Map<String, Object>> filtered = apiClient.listCategoriasEnsayo(session.jwtToken(), q);
            List<String> headers = List.of("Código", "Descripción", "Estado");
            List<List<String>> rows = toCategoriaEnsayoExportRows(filtered);
            String filterSummary = (q != null && !q.isBlank()) ? "Filtro aplicado — Búsqueda: " + q : "Catálogo completo de categorías de ensayo";
            Widget doc = PrintableDocumentViews.buildCatalogPrintView(
                    "CATÁLOGO DE CATEGORÍAS DE ENSAYO",
                    "Clasificación de Normas ASTM / AASHTO — LSEMA",
                    filterSummary, headers, rows, session.displayName());
            res.html(fluxRenderer.render(doc, "SASEIP — Categorías de Ensayo"));
        }));

        server.get("/categoriaensayo/exportar-xls", (req, res) -> withSession(req, res, session -> {
            String q = req.getQueryParam("q");
            List<Map<String, Object>> filtered = apiClient.listCategoriasEnsayo(session.jwtToken(), q);
            List<String> headers = List.of("Código", "Descripción", "Estado");
            List<List<String>> rows = toCategoriaEnsayoExportRows(filtered);
            String filterSummary = (q != null && !q.isBlank()) ? "Filtro aplicado — Búsqueda: " + q : "Catálogo completo de categorías de ensayo";
            byte[] xls = SaseipFluxUi.exportToXlsBytes("Categorias_Ensayo", "Catálogo de Categorías de Ensayo — SASEIP", filterSummary, headers, rows);
            res.contentType("application/vnd.ms-excel; charset=UTF-8")
                    .header("Content-Disposition", "attachment; filename=\"SASEIP_CategoriasEnsayo.xls\"")
                    .body(xls);
        }));

        // ---- Normas ASTM / AASHTO (con paginación, CRUD modal, Imprimir y Exportar XLS) ----
        server.get("/normas", (req, res) -> withSession(req, res, session -> {
            String categoria = req.getQueryParam("categoria");
            String q = req.getQueryParam("q");
            String editId = req.getQueryParam("editId");
            int page = parseIntOr(req.getQueryParam("page"), 1);
            int size = parseIntOr(req.getQueryParam("size"), 10);
            List<Map<String, Object>> categorias = apiClient.listCategoriasEnsayo(session.jwtToken(), null);
            List<Map<String, Object>> normas = apiClient.listNormas(session.jwtToken(), categoria);
            List<Map<String, Object>> filtered = filterNormas(normas, q);
            Map<String, Object> editingNorma = findById(normas, editId);
            if (editingNorma == null && editId != null && !editId.isBlank() && categoria != null && !categoria.isBlank()) {
                editingNorma = findById(apiClient.listNormas(session.jwtToken(), null), editId);
            }
            List<Map<String, Object>> clausulas = apiClient.listClausulas(session.jwtToken());
            renderPage(res, "Normas ASTM / AASHTO y Tarifas", "normas", session, req,
                    TecnicosNormasFluxView.buildNormas(filtered, categorias, clausulas, session, editingNorma, categoria, q, page, size));
        }));

        server.post("/normas", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> result = apiClient.createNorma(session.jwtToken(), buildNormaPayload(form));
            redirectResult(res, "/normas", result, "Norma y tarifa guardadas en el catálogo.");
        }));

        server.post("/normas/editar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "normaId", "");
            Map<String, Object> result = apiClient.updateNorma(session.jwtToken(), id, buildNormaPayload(form));
            redirectResult(res, "/normas", result, "Norma y tarifa actualizadas correctamente.");
        }));

        server.post("/normas/eliminar", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String id = first(form, "normaId", "");
            Map<String, Object> result = apiClient.deleteNorma(session.jwtToken(), id);
            redirectResult(res, "/normas", result, "Norma eliminada del catálogo.");
        }));

        server.get("/normas/imprimir", (req, res) -> withSession(req, res, session -> {
            String categoria = req.getQueryParam("categoria");
            String q = req.getQueryParam("q");
            List<Map<String, Object>> filtered = filterNormas(apiClient.listNormas(session.jwtToken(), categoria), q);
            List<String> headers = List.of("Norma", "Categoría", "Descripción del Ensayo", "Tarifa (B/.)");
            List<List<String>> rows = toNormaExportRows(filtered);
            String filterSummary = buildNormasFilterSummary(categoria, q);
            Widget doc = PrintableDocumentViews.buildCatalogPrintView(
                    "CATÁLOGO VIGENTE DE NORMAS ASTM / AASHTO",
                    "Tarifario Oficial de Ensayos LSEMA",
                    filterSummary, headers, rows, session.displayName());
            res.html(fluxRenderer.render(doc, "SASEIP — Catálogo de Normas"));
        }));

        server.get("/normas/exportar-xls", (req, res) -> withSession(req, res, session -> {
            String categoria = req.getQueryParam("categoria");
            String q = req.getQueryParam("q");
            List<Map<String, Object>> filtered = filterNormas(apiClient.listNormas(session.jwtToken(), categoria), q);
            List<String> headers = List.of("Norma", "Categoría", "Descripción del Ensayo", "Tarifa (B/.)");
            List<List<String>> rows = toNormaExportRows(filtered);
            String filterSummary = buildNormasFilterSummary(categoria, q);
            byte[] xls = SaseipFluxUi.exportToXlsBytes("Normas_ASTM", "Catálogo Vigente de Normas ASTM / AASHTO — SASEIP", filterSummary, headers, rows);
            res.contentType("application/vnd.ms-excel; charset=UTF-8")
                    .header("Content-Disposition", "attachment; filename=\"SASEIP_Normas.xls\"")
                    .body(xls);
        }));

        // ---- Centro E. I.: Cotizaciones (RC-LSEMA-001 / DG-LSEMA-003) por Departament RF-22 ----
        server.get("/centro-ei/cotizaciones", (req, res) -> withSession(req, res, session -> {
            List<Map<String, Object>> clientes = apiClient.listClientes(session.jwtToken(), null);
            List<Map<String, Object>> proyectos = apiClient.listProyectos(session.jwtToken(), null, session.departamentId());
            List<Map<String, Object>> normas = apiClient.listNormas(session.jwtToken(), null);
            List<Map<String, Object>> cots = apiClient.listCotizaciones(session.jwtToken(), session.departamentId());
            renderPage(res, "Cotizaciones — " + session.departamentName(), "cotizaciones", session, req,
                    CotizacionOrdenFluxView.buildCotizaciones(clientes, proyectos, normas, cots));
        }));

        server.post("/centro-ei/cotizaciones", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            String itemsJson = first(form, "itemsJson", "[]");
            List<?> rawItems = JSON.fromJson(itemsJson, List.class);
            List<Map<String, Object>> items = new ArrayList<>();
            if (rawItems != null) {
                for (Object it : rawItems) {
                    if (it instanceof io.jettra.json.JsonObject jo) items.add(SaseipApiClient.toStringKeyMap(jo.getMap()));
                    else if (it instanceof Map<?, ?> m) items.add(SaseipApiClient.toStringKeyMap(m));
                }
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("departamentId", session.departamentId());
            payload.put("clienteId", first(form, "clienteId", ""));
            payload.put("proyectoId", first(form, "proyectoId", ""));
            payload.put("categoriaEnsayo", first(form, "categoriaEnsayo", "OTROS"));
            payload.put("lugarEnsayo", first(form, "lugarEnsayo", ""));
            payload.put("diasHabilesEntrega", parseIntOr(first(form, "diasHabilesEntrega", "15"), 15));
            payload.put("observacion", first(form, "observacion", ""));
            payload.put("items", items);

            Map<String, Object> result = apiClient.createCotizacion(session.jwtToken(), payload);
            redirectResult(res, "/centro-ei/cotizaciones", result, "Cotización emitida con número secuencial de " + session.departamentName() + ".");
        }));

        server.get("/centro-ei/cotizaciones/{id}/preview", (req, res) -> withSession(req, res, session -> {
            Map<String, Object> cot = apiClient.getCotizacion(session.jwtToken(), req.getPathParam("id"));
            String title = "Cotización #" + cot.getOrDefault("codigoCotizacion", "");
            res.html(fluxRenderer.render(PrintableDocumentViews.buildCotizacionDg003(cot, session.displayName()), title));
        }));

        // ---- Centro E. I.: Órdenes de Trabajo (RC-LSEMA-002 / RA-LSEMA-018) por Departament RF-22 ----
        server.get("/centro-ei/ordenes", (req, res) -> withSession(req, res, session -> {
            String fromCot = req.getQueryParam("fromCotizacion");
            List<Map<String, Object>> cots = apiClient.listCotizaciones(session.jwtToken(), session.departamentId());
            List<Map<String, Object>> tecs = apiClient.listTecnicos(session.jwtToken());
            List<Map<String, Object>> ordenes = apiClient.listOrdenes(session.jwtToken(), null, session.departamentId());
            renderPage(res, "Órdenes de Trabajo — " + session.departamentName(), "ordenes", session, req,
                    CotizacionOrdenFluxView.buildOrdenes(cots, tecs, ordenes, fromCot, session));
        }));

        server.post("/centro-ei/ordenes", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("departamentId", session.departamentId());
            payload.put("cotizacionId", first(form, "cotizacionId", ""));
            payload.put("departamento", first(form, "departamento", "CENTRO_EXPERIMENTAL"));
            payload.put("tecnicosAsignadosIds", form.getOrDefault("tecnicoId", List.of()));
            payload.put("conductorAyudanteId", first(form, "conductorAyudanteId", ""));
            payload.put("tipoServicio", first(form, "tipoServicio", "EXTERNA"));
            payload.put("modalidadPago", first(form, "modalidadPago", "CREDITO"));
            payload.put("numeroConvenio", first(form, "numeroConvenio", ""));
            payload.put("notaSolicitud", first(form, "notaSolicitud", ""));
            payload.put("tipoMuestra", first(form, "tipoMuestra", "CONCRETO"));
            payload.put("diasConservacionMuestra", parseIntOr(first(form, "diasConservacionMuestra", "60"), 60));
            payload.put("especificacionesMuestra", first(form, "especificacionesMuestra", "Informe a los 28 días"));
            String abono = first(form, "abonoRegistrado", "");
            if (!abono.isBlank()) payload.put("abonoRegistrado", parseDoubleOr(abono, 0.0));

            Map<String, Object> result = apiClient.createOrden(session.jwtToken(), payload);
            redirectResult(res, "/centro-ei/ordenes", result, "Orden de Trabajo generada correctamente en " + session.departamentName() + ".");
        }));

        server.post("/centro-ei/ordenes/ajuste", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> result = apiClient.ajustarOrden(
                    session.jwtToken(),
                    first(form, "ordenId", ""),
                    parseDoubleOr(first(form, "costoNuevo", "0"), 0.0),
                    first(form, "motivo", ""));
            redirectResult(res, "/centro-ei/ordenes", result, "Ajuste auditable registrado en la Orden.");
        }));

        server.post("/centro-ei/ordenes/anular", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> result = apiClient.anularOrden(
                    session.jwtToken(), first(form, "ordenId", ""), first(form, "motivo", ""));
            redirectResult(res, "/centro-ei/ordenes", result, "Orden de Trabajo anulada con traza de auditoría.");
        }));

        server.get("/centro-ei/ordenes/{id}/preview", (req, res) -> withSession(req, res, session -> {
            Map<String, Object> ord = apiClient.getOrden(session.jwtToken(), req.getPathParam("id"));
            String title = "Orden de Trabajo " + ord.getOrDefault("codigoOrden", "");
            res.html(fluxRenderer.render(PrintableDocumentViews.buildOrdenRa018(ord, session.displayName()), title));
        }));

        // ---- Facturación Externa & Reimpresión Universal por Departament RF-22 ----
        server.get("/centro-ei/facturas", (req, res) -> withSession(req, res, session -> {
            String ordenId = req.getQueryParam("ordenId");
            List<Map<String, Object>> ordenes = apiClient.listOrdenes(session.jwtToken(), null, session.departamentId());
            List<Map<String, Object>> facturas = apiClient.listFacturas(session.jwtToken(), session.departamentId());
            renderPage(res, "Facturación — " + session.departamentName(), "facturas", session, req,
                    FacturasInformesFluxView.buildFacturasYReimpresion(ordenes, facturas, ordenId));
        }));

        server.post("/centro-ei/facturas", (req, res) -> withSession(req, res, session -> {
            Map<String, List<String>> form = parseForm(req);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("departamentId", session.departamentId());
            payload.put("ordenTrabajoId", first(form, "ordenTrabajoId", ""));
            payload.put("cargoTransporte", parseDoubleOr(first(form, "cargoTransporte", "0"), 0.0));
            payload.put("cargoHonorariosTecnicos", parseDoubleOr(first(form, "cargoHonorariosTecnicos", "0"), 0.0));
            payload.put("descuento", parseDoubleOr(first(form, "descuento", "0"), 0.0));
            Map<String, Object> result = apiClient.createFactura(session.jwtToken(), payload);
            redirectResult(res, "/centro-ei/facturas", result, "Comprobante de Factura emitido en " + session.departamentName() + ".");
        }));

        server.get("/centro-ei/facturas/{id}/preview", (req, res) -> withSession(req, res, session -> {
            Map<String, Object> fac = apiClient.getFactura(session.jwtToken(), req.getPathParam("id"));
            String title = "Factura #" + fac.getOrDefault("numeroFacturaFiscal", "");
            res.html(fluxRenderer.render(PrintableDocumentViews.buildFactura(fac, session.displayName()), title));
        }));

        server.get("/centro-ei/reimprimir", (req, res) -> withSession(req, res, session -> {
            String tipo = req.getQueryParam("tipo");
            String numero = req.getQueryParam("numero");
            Map<String, Object> doc = apiClient.reimprimir(session.jwtToken(), tipo, numero, session.departamentId());
            if (doc.containsKey("error")) {
                redirect(res, "/centro-ei/facturas?err=" + enc(String.valueOf(doc.get("error"))));
                return;
            }
            if ("COTIZACION".equalsIgnoreCase(tipo)) {
                res.html(fluxRenderer.render(
                        PrintableDocumentViews.buildCotizacionDg003(doc, session.displayName()),
                        "Cotización #" + numero));
            } else if ("ORDEN".equalsIgnoreCase(tipo)) {
                res.html(fluxRenderer.render(
                        PrintableDocumentViews.buildOrdenRa018(doc, session.displayName()),
                        "Orden de Trabajo " + numero));
            } else {
                res.html(fluxRenderer.render(
                        PrintableDocumentViews.buildFactura(doc, session.displayName()),
                        "Factura #" + numero));
            }
        }));

        // ---- Informes RA-LSEMA-0002 & Exportación Excel (.xlsx) ----
        server.get("/informes", (req, res) -> withSession(req, res, session -> {
            int anio = parseIntOr(req.getQueryParam("anio"), LocalDate.now().getYear());
            int mes = parseIntOr(req.getQueryParam("mes"), 0);
            String depto = req.getQueryParam("departamento") != null ? req.getQueryParam("departamento") : "TODOS";
            String metrica = req.getQueryParam("metrica") != null ? req.getQueryParam("metrica") : "INGRESOS";
            String seg = req.getQueryParam("segmentacion") != null ? req.getQueryParam("segmentacion") : "GLOBAL";
            String tipo = req.getQueryParam("tipo") != null ? req.getQueryParam("tipo") : "ORDEN";

            Map<String, Object> matriz = apiClient.getMatrizAnual(session.jwtToken(), anio, depto, metrica, seg);
            Map<String, Object> mensual = apiClient.getReporteMensual(session.jwtToken(), anio, mes, tipo);
            renderPage(res, "Informes Administrativos & Excel", "informes", session, req,
                    FacturasInformesFluxView.buildInformes(matriz, mensual, anio, mes, depto, metrica, seg, tipo, session));
        }));

        server.get("/informes/exportar-xlsx", (req, res) -> withSession(req, res, session -> {
            int anio = parseIntOr(req.getQueryParam("anio"), LocalDate.now().getYear());
            int mes = parseIntOr(req.getQueryParam("mes"), 0);
            String tipo = req.getQueryParam("tipo") != null ? req.getQueryParam("tipo") : "COTIZACION";
            byte[] xlsx = apiClient.downloadExcelXlsx(session.jwtToken(), anio, mes, tipo);
            String filename = String.format("SASEIP_%s_%d_%02d.xlsx", tipo.toUpperCase(Locale.ROOT), anio, Math.max(0, mes));
            res.contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                    .header("Content-Disposition", "attachment; filename=\"" + filename + "\"")
                    .body(xlsx);
        }));
    }

    @FunctionalInterface
    private interface AuthenticatedHandler {
        void handle(UserSession session) throws Exception;
    }

    private void withSession(HttpRequest req, HttpResponse res, AuthenticatedHandler handler) {
        UserSession session = sessionManager.resolve(req);
        if (session == null) {
            String p = req.getPath() != null ? req.getPath() : "";
            if (p.startsWith("/api/")) {
                res.status(401).json(Map.of("error", "Sesión requerida", "status", 401));
            } else {
                redirect(res, "/login");
            }
            return;
        }
        try {
            String reqPath = req.getPath() != null ? req.getPath() : "";
            String reqMethod = req.getMethod() != null ? req.getMethod().name() : "GET";
            String reqFormCode = resolveFormCodeForPath(reqPath);

            // RF-28: Soportar ?_jtSyncCheck=true directamente sobre cualquier ruta de formulario
            if ("GET".equalsIgnoreCase(reqMethod) && "true".equalsIgnoreCase(req.getQueryParam("_jtSyncCheck"))) {
                res.json(PageSyncSupport.buildSyncStatus(reqFormCode));
                return;
            }

            EffectivePermissions perms = EffectivePermissions.fromMap(
                    apiClient.getEffectivePermissions(session.jwtToken(), session.primaryRole()));
            req.setAttribute("effectivePermissions", perms);
            PermissionContext.set(perms);

            if (perms.enforced()) {
                if (reqFormCode != null && !"dashboard".equals(reqFormCode)) {
                    boolean allowed;
                    if ("GET".equalsIgnoreCase(reqMethod)) {
                        String editId = req.getQueryParam("editId");
                        if (editId != null && !editId.isBlank()) {
                            allowed = perms.canRead(reqFormCode) && perms.canEdit(reqFormCode);
                        } else {
                            allowed = perms.canRead(reqFormCode);
                        }
                    } else if (reqPath.endsWith("/editar") || reqPath.endsWith("/ajuste")) {
                        allowed = perms.canEdit(reqFormCode);
                    } else if (reqPath.endsWith("/eliminar") || reqPath.endsWith("/anular")) {
                        allowed = perms.canDelete(reqFormCode);
                    } else {
                        allowed = perms.canCreate(reqFormCode);
                    }
                    if (!allowed) {
                        if ("GET".equalsIgnoreCase(reqMethod)) {
                            Widget denied = PermisosFluxView.buildAccessDenied(reqFormCode, reqPath);
                            SaseipLayoutView layout = new SaseipLayoutView(
                                    "Acceso Denegado", reqFormCode, session, apiClient.getBaseUrl(), null, null, denied, perms);
                            res.status(403).html(fluxRenderer.render(layout, "SASEIP — Acceso Denegado"));
                        } else {
                            req.getBodyAsString();
                            res.status(403).json(Map.of(
                                    "error", "Acceso Denegado",
                                    "message", "Su rol no tiene permiso para esta acción sobre '" + reqFormCode + "'",
                                    "status", 403));
                        }
                        return;
                    }
                }
            }

            handler.handle(session);

            // RF-28: Emitir notificación @JettraPageSincronized tras mutación POST en formularios sincronizados
            if ("POST".equalsIgnoreCase(reqMethod) && reqFormCode != null && PageSyncSupport.isSynchronized(reqFormCode)) {
                SyncType syncType;
                if (reqPath.endsWith("/editar") || reqPath.endsWith("/ajuste")
                        || reqPath.endsWith("/corregir-identificacion") || reqPath.endsWith("/restaurar")
                        || reqPath.endsWith("/migrar")) {
                    syncType = SyncType.UPDATE;
                } else if (reqPath.endsWith("/eliminar") || reqPath.endsWith("/anular")) {
                    syncType = SyncType.DELETE;
                } else {
                    syncType = SyncType.CREATE;
                }
                PageSyncSupport.notifyChange(reqFormCode, syncType, session.username(), session.displayName());
            }
        } catch (Exception e) {
            Widget errWidget = Alert.of(Text.of("Error interno en SASEIP Frontend: " + e.getMessage())).severity("danger");
            res.status(500).html(fluxRenderer.render(errWidget, "Error SASEIP"));
        } finally {
            PermissionContext.clear();
        }
    }

    private void handleRestoreOrMigratePost(HttpRequest req, HttpResponse res, UserSession session, String redirectBase) {
        Map<String, List<String>> form = parseForm(req);
        String mode = first(form, "mode", "MERGE").toUpperCase(Locale.ROOT);
        if (!"REPLACE".equals(mode)) {
            mode = "MERGE";
        }
        String fileName = first(form, "fileName", "");
        String backupBase64 = first(form, "backupBase64", "");
        if (!fileName.isBlank() && !fileName.toLowerCase(Locale.ROOT).endsWith(".jettraback")) {
            redirectError(res, redirectBase, "Extensión no permitida. Solo se aceptan archivos .jettraback.");
            return;
        }
        if (backupBase64.isBlank()) {
            redirectError(res, redirectBase, "Debe seleccionar un archivo .jettraback válido antes de ejecutar MIGRAR.");
            return;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("mode", mode);
        payload.put("fileName", fileName);
        payload.put("backupBase64", backupBase64);
        Map<String, Object> result = apiClient.migrateBackup(session.jwtToken(), payload);
        if (result != null && result.containsKey("error")) {
            redirectError(res, redirectBase, String.valueOf(result.get("error")));
            return;
        }
        Object restoredRecords = result != null ? result.getOrDefault("restoredRecords", 0) : 0;
        Object restoredBuckets = result != null ? result.getOrDefault("restoredBuckets", 0) : 0;
        redirect(res, redirectBase + "?ok=" + enc("Migración .jettraback completada en modo " + mode
                + ": " + restoredRecords + " registro(s) en " + restoredBuckets + " bucket(s)."));
    }

    private void handleSaveRolePermissionsProxy(HttpRequest req, HttpResponse res, UserSession session, String roleId) {
        EffectivePermissions perms = getRequestPermissions(req);
        if (perms.enforced() && !perms.superAdmin() && !perms.canEdit("permisos")) {
            res.status(403).json(Map.of("error", "Solo ADMINISTRADOR puede modificar permisos por rol", "status", 403));
            return;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> body = JSON.fromJson(req.getBodyAsString(), Map.class);
        Map<String, Object> saved = apiClient.saveRolePermissions(session.jwtToken(), roleId, body);
        if (saved != null && !saved.containsKey("error")) {
            PageSyncSupport.notifyChange("permisos", SyncType.UPDATE, session.username(), session.displayName());
        }
        sendApiMapResponse(res, saved);
    }

    private static void sendApiMapResponse(HttpResponse res, Map<String, Object> body) {
        if (body == null) {
            res.json(Map.of("ok", true));
            return;
        }
        if (body.containsKey("error")) {
            int status = 400;
            Object st = body.get("status");
            if (st instanceof Number n && n.intValue() >= 400 && n.intValue() < 600) {
                status = n.intValue();
            }
            res.status(status).json(body);
        } else {
            res.json(body);
        }
    }

    private static EffectivePermissions getRequestPermissions(HttpRequest req) {
        Object attr = req.getAttribute("effectivePermissions");
        return attr instanceof EffectivePermissions ep ? ep : EffectivePermissions.allowAll();
    }

    private static String resolveFormCodeForPath(String path) {
        if (path == null || path.isBlank() || path.startsWith("/api/")) return null;
        if (path.equals("/dashboard")) return "dashboard";
        if (path.equals("/permisos") || path.startsWith("/permisos/")) return "permisos";
        if (path.equals("/backup") || path.startsWith("/backup/")) return "backup";
        if (path.equals("/restore") || path.startsWith("/restore/")) return "restore";
        if (path.equals("/institutions") || path.startsWith("/institutions/")) return "institutions";
        if (path.equals("/campus") || path.startsWith("/campus/")) return "campus";
        if (path.equals("/departaments") || path.startsWith("/departaments/")) return "departaments";
        if (path.equals("/usuarios") || path.startsWith("/usuarios/")) return "usuarios";
        if (path.equals("/empresas") || path.startsWith("/empresas/")) return "empresas";
        if (path.equals("/sucursales") || path.startsWith("/sucursales/")) return "sucursales";
        if (path.equals("/produccion") || path.startsWith("/produccion/")) return "produccion";
        if (path.equals("/clientes") || path.startsWith("/clientes/")) return "clientes";
        if (path.equals("/proyectos") || path.startsWith("/proyectos/")) return "proyectos";
        if (path.equals("/acuerdos") || path.startsWith("/acuerdos/")) return "acuerdos";
        if (path.equals("/tecnicos") || path.startsWith("/tecnicos/")) return "tecnicos";
        if (path.equals("/paises") || path.startsWith("/paises/")) return "paises";
        if (path.equals("/provincias") || path.startsWith("/provincias/")) return "provincias";
        if (path.equals("/distritos") || path.startsWith("/distritos/")) return "distritos";
        if (path.equals("/corregimientos") || path.startsWith("/corregimientos/")) return "corregimientos";
        if (path.equals("/centro-ei/cotizaciones") || path.startsWith("/centro-ei/cotizaciones/")) return "cotizaciones";
        if (path.equals("/centro-ei/ordenes") || path.startsWith("/centro-ei/ordenes/")) return "ordenes";
        if (path.equals("/categoriaensayo") || path.startsWith("/categoriaensayo/")) return "categoriaensayo";
        if (path.equals("/normas") || path.startsWith("/normas/")) return "normas";
        if (path.equals("/centro-ei/facturas") || path.startsWith("/centro-ei/facturas/") || path.equals("/centro-ei/reimprimir")) return "facturas";
        if (path.equals("/informes") || path.startsWith("/informes/")) return "informes";
        if (path.equals("/agrimensura") || path.startsWith("/agrimensura/")) return "agrimensura";
        if (path.equals("/jwt-status")) return "jwt-status";
        return null;
    }

    private void renderPage(HttpResponse res, String title, String activeMenu,
                            UserSession session, HttpRequest req, Widget contentWidget) {
        String ok = req.getQueryParam("ok");
        String err = req.getQueryParam("err");
        EffectivePermissions perms = getRequestPermissions(req);
        SaseipLayoutView layout = new SaseipLayoutView(
                title, activeMenu, session, apiClient.getBaseUrl(), ok, err, contentWidget, perms);
        res.html(fluxRenderer.render(layout, "SASEIP — " + title));
    }

    private static Map<String, Object> buildInstitutionPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("code", first(form, "code", ""));
        payload.put("name", first(form, "name", ""));
        payload.put("ruc", first(form, "ruc", ""));
        payload.put("dv", first(form, "dv", "0"));
        payload.put("address", first(form, "address", ""));
        payload.put("active", !"false".equalsIgnoreCase(first(form, "active", "true")));
        return payload;
    }

    private static Map<String, Object> buildCampusPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("institutionId", first(form, "institutionId", ""));
        payload.put("code", first(form, "code", ""));
        payload.put("name", first(form, "name", ""));
        payload.put("province", first(form, "province", ""));
        payload.put("address", first(form, "address", ""));
        payload.put("phone", first(form, "phone", ""));
        payload.put("active", !"false".equalsIgnoreCase(first(form, "active", "true")));
        return payload;
    }

    private static Map<String, Object> buildDepartamentPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("institutionId", first(form, "institutionId", ""));
        payload.put("campusId", first(form, "campusId", ""));
        payload.put("code", first(form, "code", ""));
        payload.put("name", first(form, "name", ""));
        payload.put("description", first(form, "description", ""));
        payload.put("active", !"false".equalsIgnoreCase(first(form, "active", "true")));
        return payload;
    }

    private static Map<String, Object> buildUsuarioPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("username", first(form, "username", ""));
        payload.put("fullName", first(form, "fullName", ""));
        String pwd = first(form, "password", "");
        if (!pwd.isBlank()) payload.put("password", pwd);
        payload.put("email", first(form, "email", ""));
        payload.put("phone", first(form, "phone", ""));
        payload.put("active", !"false".equalsIgnoreCase(first(form, "active", "true")));

        // RF-29: Parsear asignaciones estructuradas Institución + Sede + Departamento + Rol (1 rol por departamento)
        String rawAssignmentsJson = first(form, "roleAssignmentsJson", "");
        if (!rawAssignmentsJson.isBlank()) {
            List<?> rawList;
            try {
                rawList = JSON.fromJson(rawAssignmentsJson, List.class);
            } catch (Exception e) {
                throw new IllegalArgumentException("Formato inválido de asignaciones de rol por departamento.");
            }
            List<Map<String, Object>> assignments = new ArrayList<>();
            Set<String> seenDepts = new LinkedHashSet<>();
            Set<String> roles = new LinkedHashSet<>();
            Set<String> instIds = new LinkedHashSet<>();
            Set<String> campIds = new LinkedHashSet<>();
            Set<String> deptIds = new LinkedHashSet<>();
            for (Object item : SaseipApiClient.asList(rawList)) {
                Map<String, Object> m = item instanceof io.jettra.json.JsonObject jo
                        ? SaseipApiClient.toStringKeyMap(jo.getMap())
                        : (item instanceof Map<?, ?> map ? SaseipApiClient.toStringKeyMap(map) : Map.of());
                String depId = String.valueOf(m.getOrDefault("departamentId", "")).trim();
                String role = String.valueOf(m.getOrDefault("role", "")).trim().toUpperCase(Locale.ROOT);
                String instId = String.valueOf(m.getOrDefault("institutionId", "")).trim();
                String campId = String.valueOf(m.getOrDefault("campusId", "")).trim();
                if (depId.isBlank() || role.isBlank()) continue;
                if (!seenDepts.add(depId.toUpperCase(Locale.ROOT))) {
                    throw new IllegalArgumentException("Solo se permite asignar un rol por departamento. Departamento duplicado: " + depId);
                }
                Map<String, Object> clean = new LinkedHashMap<>();
                clean.put("institutionId", instId);
                clean.put("campusId", campId);
                clean.put("departamentId", depId);
                clean.put("role", role);
                assignments.add(clean);
                roles.add(role);
                if (!instId.isBlank()) instIds.add(instId);
                if (!campId.isBlank()) campIds.add(campId);
                deptIds.add(depId);
            }
            if (assignments.isEmpty()) {
                throw new IllegalArgumentException("Debe agregar al menos una asignación Institución + Sede + Departamento + Rol.");
            }
            payload.put("roleAssignments", assignments);
            payload.put("roles", new ArrayList<>(roles));
            payload.put("institutionIds", new ArrayList<>(instIds));
            payload.put("campusIds", new ArrayList<>(campIds));
            payload.put("departamentIds", new ArrayList<>(deptIds));
        } else {
            // Compatibilidad legacy (roles + departamentIds)
            List<String> roles = form.getOrDefault("roles", List.of("SECRETARIA_RECEPCION"));
            List<String> deptIds = form.getOrDefault("departamentIds", List.of());
            payload.put("roles", roles);
            payload.put("departamentIds", deptIds);
            if (!deptIds.isEmpty()) {
                String primaryRole = roles.isEmpty() ? "SECRETARIA_RECEPCION" : roles.get(0);
                List<Map<String, Object>> derived = new ArrayList<>();
                Set<String> seen = new LinkedHashSet<>();
                for (String d : deptIds) {
                    if (d != null && !d.isBlank() && seen.add(d.trim().toUpperCase(Locale.ROOT))) {
                        derived.add(Map.of(
                                "institutionId", UserSession.DEFAULT_INSTITUTION_ID,
                                "campusId", UserSession.DEFAULT_CAMPUS_ID,
                                "departamentId", d.trim(),
                                "role", primaryRole.trim().toUpperCase(Locale.ROOT)
                        ));
                    }
                }
                payload.put("roleAssignments", derived);
            }
        }
        return payload;
    }

    private static Map<String, Object> buildEmpresaPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("nombre", first(form, "nombre", ""));
        payload.put("siglas", first(form, "siglas", ""));
        payload.put("ruc", first(form, "ruc", ""));
        payload.put("dv", first(form, "dv", "0"));
        payload.put("direccionSedeCentral", first(form, "direccionSedeCentral", ""));
        return payload;
    }

    private static Map<String, Object> buildSucursalPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("empresaId", first(form, "empresaId", ""));
        payload.put("nombreSede", first(form, "nombreSede", ""));
        payload.put("codigoCentro", first(form, "codigoCentro", ""));
        payload.put("provincia", first(form, "provincia", ""));
        payload.put("direccion", first(form, "direccion", ""));
        payload.put("telefono", first(form, "telefono", ""));
        return payload;
    }

    private static List<List<String>> toEmpresaExportRows(List<Map<String, Object>> empresas) {
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> e : empresas) {
            rows.add(List.of(
                    String.valueOf(e.getOrDefault("ruc", "")),
                    String.valueOf(e.getOrDefault("dv", "0")),
                    String.valueOf(e.getOrDefault("siglas", "")),
                    String.valueOf(e.getOrDefault("nombre", "")),
                    String.valueOf(e.getOrDefault("direccionSedeCentral", ""))
            ));
        }
        return rows;
    }

    private static List<List<String>> toSucursalExportRows(List<Map<String, Object>> empresas,
                                                           List<Map<String, Object>> sucursales) {
        Map<String, String> empresaNames = new LinkedHashMap<>();
        for (Map<String, Object> e : empresas) {
            String eid = String.valueOf(e.getOrDefault("id", ""));
            String siglas = String.valueOf(e.getOrDefault("siglas", ""));
            String nombre = String.valueOf(e.getOrDefault("nombre", ""));
            empresaNames.put(eid, siglas.isBlank() ? nombre : (siglas + " — " + nombre));
        }
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> s : sucursales) {
            String eid = String.valueOf(s.getOrDefault("empresaId", ""));
            rows.add(List.of(
                    String.valueOf(s.getOrDefault("codigoCentro", "")),
                    empresaNames.getOrDefault(eid, eid),
                    String.valueOf(s.getOrDefault("nombreSede", "")),
                    String.valueOf(s.getOrDefault("provincia", "")),
                    String.valueOf(s.getOrDefault("direccion", "")),
                    String.valueOf(s.getOrDefault("telefono", ""))
            ));
        }
        return rows;
    }

    private static String buildSucursalesFilterSummary(String empresaId, String q) {
        List<String> parts = new ArrayList<>();
        if (empresaId != null && !empresaId.isBlank()) parts.add("Empresa ID: " + empresaId);
        if (q != null && !q.isBlank()) parts.add("Búsqueda: " + q);
        return parts.isEmpty() ? "Listado completo de sucursales" : String.join(" | ", parts);
    }

    private static Map<String, Object> buildPaisPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("codigoIso", first(form, "codigoIso", ""));
        payload.put("nombre", first(form, "nombre", ""));
        payload.put("codigoTelefonico", first(form, "codigoTelefonico", ""));
        payload.put("activo", !"false".equalsIgnoreCase(first(form, "activo", "true")));
        return payload;
    }

    private static Map<String, Object> buildProvinciaPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("paisId", first(form, "paisId", ""));
        payload.put("codigo", first(form, "codigo", ""));
        payload.put("nombre", first(form, "nombre", ""));
        payload.put("activo", !"false".equalsIgnoreCase(first(form, "activo", "true")));
        return payload;
    }

    private static Map<String, Object> buildDistritoPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("provinciaId", first(form, "provinciaId", ""));
        payload.put("codigo", first(form, "codigo", ""));
        payload.put("nombre", first(form, "nombre", ""));
        payload.put("activo", !"false".equalsIgnoreCase(first(form, "activo", "true")));
        return payload;
    }

    private static Map<String, Object> buildCorregimientoPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("distritoId", first(form, "distritoId", ""));
        payload.put("codigo", first(form, "codigo", ""));
        payload.put("nombre", first(form, "nombre", ""));
        payload.put("activo", !"false".equalsIgnoreCase(first(form, "activo", "true")));
        return payload;
    }

    private static List<List<String>> toPaisExportRows(List<Map<String, Object>> paises) {
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> p : paises) {
            boolean activo = !"false".equalsIgnoreCase(String.valueOf(p.getOrDefault("activo", "true")));
            rows.add(List.of(
                    String.valueOf(p.getOrDefault("codigoIso", "")),
                    String.valueOf(p.getOrDefault("nombre", "")),
                    String.valueOf(p.getOrDefault("codigoTelefonico", "")),
                    activo ? "Activo" : "Inactivo"
            ));
        }
        return rows;
    }

    private static List<List<String>> toProvinciaExportRows(List<Map<String, Object>> paises,
                                                            List<Map<String, Object>> provincias) {
        Map<String, String> paisNames = new LinkedHashMap<>();
        for (Map<String, Object> p : paises) {
            paisNames.put(String.valueOf(p.getOrDefault("id", "")), String.valueOf(p.getOrDefault("nombre", "")));
        }
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> pr : provincias) {
            String pid = String.valueOf(pr.getOrDefault("paisId", ""));
            boolean activo = !"false".equalsIgnoreCase(String.valueOf(pr.getOrDefault("activo", "true")));
            rows.add(List.of(
                    String.valueOf(pr.getOrDefault("codigo", "")),
                    paisNames.getOrDefault(pid, pid),
                    String.valueOf(pr.getOrDefault("nombre", "")),
                    activo ? "Activo" : "Inactivo"
            ));
        }
        return rows;
    }

    private static List<List<String>> toDistritoExportRows(List<Map<String, Object>> provincias,
                                                           List<Map<String, Object>> distritos) {
        Map<String, String> provNames = new LinkedHashMap<>();
        for (Map<String, Object> pr : provincias) {
            provNames.put(String.valueOf(pr.getOrDefault("id", "")), String.valueOf(pr.getOrDefault("nombre", "")));
        }
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> d : distritos) {
            String prid = String.valueOf(d.getOrDefault("provinciaId", ""));
            boolean activo = !"false".equalsIgnoreCase(String.valueOf(d.getOrDefault("activo", "true")));
            rows.add(List.of(
                    String.valueOf(d.getOrDefault("codigo", "")),
                    provNames.getOrDefault(prid, prid),
                    String.valueOf(d.getOrDefault("nombre", "")),
                    activo ? "Activo" : "Inactivo"
            ));
        }
        return rows;
    }

    private static List<List<String>> toCorregimientoExportRows(List<Map<String, Object>> distritos,
                                                                List<Map<String, Object>> corregimientos) {
        Map<String, String> distNames = new LinkedHashMap<>();
        for (Map<String, Object> d : distritos) {
            distNames.put(String.valueOf(d.getOrDefault("id", "")), String.valueOf(d.getOrDefault("nombre", "")));
        }
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> c : corregimientos) {
            String did = String.valueOf(c.getOrDefault("distritoId", ""));
            boolean activo = !"false".equalsIgnoreCase(String.valueOf(c.getOrDefault("activo", "true")));
            rows.add(List.of(
                    String.valueOf(c.getOrDefault("codigo", "")),
                    distNames.getOrDefault(did, did),
                    String.valueOf(c.getOrDefault("nombre", "")),
                    activo ? "Activo" : "Inactivo"
            ));
        }
        return rows;
    }

    private static String buildGeoFilterSummary(String parentLabel, String parentId, String q, String defaultMsg) {
        List<String> parts = new ArrayList<>();
        if (parentId != null && !parentId.isBlank()) parts.add(parentLabel + ": " + parentId);
        if (q != null && !q.isBlank()) parts.add("Búsqueda: " + q);
        return parts.isEmpty() ? defaultMsg : String.join(" | ", parts);
    }

    private static String buildGeoMultiFilterSummary(String paisId, String provinciaId, String distritoId,
                                                     String corregimientoId, String q, String defaultMsg) {
        List<String> parts = new ArrayList<>();
        if (paisId != null && !paisId.isBlank()) parts.add("País: " + paisId);
        if (provinciaId != null && !provinciaId.isBlank()) parts.add("Provincia: " + provinciaId);
        if (distritoId != null && !distritoId.isBlank()) parts.add("Distrito: " + distritoId);
        if (corregimientoId != null && !corregimientoId.isBlank()) parts.add("Corregimiento: " + corregimientoId);
        if (q != null && !q.isBlank()) parts.add("Búsqueda: " + q);
        return parts.isEmpty() ? defaultMsg : String.join(" | ", parts);
    }

    private static List<Map<String, Object>> filterDistritosCascade(List<Map<String, Object>> provincias,
                                                                    List<Map<String, Object>> distritos,
                                                                    String paisId,
                                                                    String provinciaId,
                                                                    String distritoId,
                                                                    String q) {
        Map<String, String> provToPais = new LinkedHashMap<>();
        for (Map<String, Object> pr : provincias) {
            provToPais.put(String.valueOf(pr.getOrDefault("id", "")), String.valueOf(pr.getOrDefault("paisId", "")));
        }
        String needle = (q != null && !q.isBlank()) ? q.trim().toLowerCase(Locale.ROOT) : "";
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> d : distritos) {
            String did = String.valueOf(d.getOrDefault("id", ""));
            String prid = String.valueOf(d.getOrDefault("provinciaId", ""));
            String pid = provToPais.getOrDefault(prid, "");
            if (paisId != null && !paisId.isBlank() && !paisId.equalsIgnoreCase(pid)) continue;
            if (provinciaId != null && !provinciaId.isBlank() && !provinciaId.equalsIgnoreCase(prid)) continue;
            if (distritoId != null && !distritoId.isBlank() && !distritoId.equalsIgnoreCase(did)) continue;
            if (!needle.isEmpty()) {
                String nom = String.valueOf(d.getOrDefault("nombre", "")).toLowerCase(Locale.ROOT);
                String cod = String.valueOf(d.getOrDefault("codigo", "")).toLowerCase(Locale.ROOT);
                if (!nom.contains(needle) && !cod.contains(needle)) continue;
            }
            out.add(d);
        }
        return out;
    }

    private static List<Map<String, Object>> filterCorregimientosCascade(List<Map<String, Object>> provincias,
                                                                         List<Map<String, Object>> distritos,
                                                                         List<Map<String, Object>> corregimientos,
                                                                         String paisId,
                                                                         String provinciaId,
                                                                         String distritoId,
                                                                         String corregimientoId,
                                                                         String q) {
        Map<String, String> provToPais = new LinkedHashMap<>();
        for (Map<String, Object> pr : provincias) {
            provToPais.put(String.valueOf(pr.getOrDefault("id", "")), String.valueOf(pr.getOrDefault("paisId", "")));
        }
        Map<String, String> distToProv = new LinkedHashMap<>();
        for (Map<String, Object> d : distritos) {
            distToProv.put(String.valueOf(d.getOrDefault("id", "")), String.valueOf(d.getOrDefault("provinciaId", "")));
        }
        String needle = (q != null && !q.isBlank()) ? q.trim().toLowerCase(Locale.ROOT) : "";
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> c : corregimientos) {
            String cid = String.valueOf(c.getOrDefault("id", ""));
            String did = String.valueOf(c.getOrDefault("distritoId", ""));
            String prid = distToProv.getOrDefault(did, "");
            String pid = provToPais.getOrDefault(prid, "");
            if (paisId != null && !paisId.isBlank() && !paisId.equalsIgnoreCase(pid)) continue;
            if (provinciaId != null && !provinciaId.isBlank() && !provinciaId.equalsIgnoreCase(prid)) continue;
            if (distritoId != null && !distritoId.isBlank() && !distritoId.equalsIgnoreCase(did)) continue;
            if (corregimientoId != null && !corregimientoId.isBlank() && !corregimientoId.equalsIgnoreCase(cid)) continue;
            if (!needle.isEmpty()) {
                String nom = String.valueOf(c.getOrDefault("nombre", "")).toLowerCase(Locale.ROOT);
                String cod = String.valueOf(c.getOrDefault("codigo", "")).toLowerCase(Locale.ROOT);
                if (!nom.contains(needle) && !cod.contains(needle)) continue;
            }
            out.add(c);
        }
        return out;
    }

    private static Map<String, Object> buildClientePayload(Map<String, List<String>> form) {
        Cliente cliente = new Cliente(
                first(form, "clienteId", ""),
                first(form, "empresaId", ""),
                first(form, "sucursalId", ""),
                first(form, "tipoCliente", "NATURAL"),
                first(form, "identificacion", ""),
                first(form, "digitoVerificador", "0"),
                first(form, "nombreORazonSocial", ""),
                first(form, "apellido", ""),
                first(form, "direccionCompleta", ""),
                first(form, "telefono", ""),
                first(form, "correoElectronico", ""),
                first(form, "observacion", "")
        );
        return cliente.toPayload();
    }

    private static Map<String, Object> buildAcuerdoPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("acuerdo", first(form, "acuerdo", ""));
        payload.put("clienteId", first(form, "clienteId", ""));
        payload.put("descripcion", first(form, "descripcion", ""));
        payload.put("monto", parseDoubleOr(first(form, "monto", "0"), 0.0));
        payload.put("fechainicio", first(form, "fechainicio", ""));
        payload.put("fechafin", first(form, "fechafin", ""));
        return payload;
    }

    @SuppressWarnings("unchecked")
    private static List<List<String>> toAcuerdoExportRows(List<Map<String, Object>> acuerdos) {
        List<List<String>> rows = new ArrayList<>();
        if (acuerdos == null) return rows;
        for (Map<String, Object> a : acuerdos) {
            String cliLabel = String.valueOf(a.getOrDefault("clienteId", "—"));
            if (a.get("cliente") instanceof Map<?, ?> m) {
                Map<String, Object> cm = (Map<String, Object>) m;
                String nom = String.valueOf(cm.getOrDefault("nombreORazonSocial", "")).trim();
                String ap = String.valueOf(cm.getOrDefault("apellido", "")).trim();
                String idn = String.valueOf(cm.getOrDefault("identificacion", "")).trim();
                String tipo = String.valueOf(cm.getOrDefault("tipoCliente", "")).trim();
                String full = (!"JURIDICO".equalsIgnoreCase(tipo) && !ap.isBlank()) ? (nom + " " + ap).trim() : nom;
                if (!full.isBlank()) {
                    cliLabel = idn.isBlank() ? full : (full + " (" + idn + ")");
                }
            }
            rows.add(List.of(
                    String.valueOf(a.getOrDefault("acuerdo", "")),
                    cliLabel,
                    String.valueOf(a.getOrDefault("descripcion", "")),
                    String.valueOf(a.getOrDefault("monto", "0.00")),
                    String.valueOf(a.getOrDefault("fechainicio", "")),
                    String.valueOf(a.getOrDefault("fechafin", ""))
            ));
        }
        return rows;
    }

    private static Map<String, Object> buildProyectoPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("clienteId", first(form, "clienteId", ""));
        payload.put("nombreProyecto", first(form, "nombreProyecto", ""));
        payload.put("direccionUbicacion", first(form, "direccionUbicacion", ""));
        payload.put("telefono", first(form, "telefono", ""));
        payload.put("email", first(form, "email", ""));
        payload.put("representante", Map.of(
                "identificacion", first(form, "representanteIdentificacion", "N/A"),
                "digitoVerificador", first(form, "representanteDv", "0"),
                "nombreCompleto", first(form, "representanteNombre", ""),
                "telefono", first(form, "representanteTelefono", "")
        ));
        return payload;
    }

    private static Map<String, Object> buildTecnicoPayload(Map<String, List<String>> form, String id) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", id);
        payload.put("sucursalId", "UTP-AZUERO");
        payload.put("cedula", first(form, "cedula", ""));
        payload.put("nombreCompleto", first(form, "nombreCompleto", ""));
        payload.put("cargo", first(form, "cargo", ""));
        payload.put("esConductor", "true".equalsIgnoreCase(first(form, "esConductor", "false")));
        payload.put("esAyudante", "true".equalsIgnoreCase(first(form, "esAyudante", "false")));
        payload.put("activo", true);
        return payload;
    }

    private static Map<String, Object> buildCategoriaEnsayoPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("codigo", first(form, "codigo", ""));
        payload.put("descripcion", first(form, "descripcion", ""));
        payload.put("activo", !"false".equalsIgnoreCase(first(form, "activo", "true")));
        return payload;
    }

    private static List<List<String>> toCategoriaEnsayoExportRows(List<Map<String, Object>> categorias) {
        List<List<String>> rows = new ArrayList<>();
        if (categorias == null) return rows;
        for (Map<String, Object> c : categorias) {
            boolean activo = !Boolean.FALSE.equals(c.get("activo"))
                    && !"false".equalsIgnoreCase(String.valueOf(c.getOrDefault("activo", "true")));
            rows.add(List.of(
                    String.valueOf(c.getOrDefault("codigo", "")),
                    String.valueOf(c.getOrDefault("descripcion", "")),
                    activo ? "Activo" : "Inactivo"
            ));
        }
        return rows;
    }

    private static Map<String, Object> buildNormaPayload(Map<String, List<String>> form) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("categoria", first(form, "categoria", "OTROS"));
        payload.put("codigoNorma", first(form, "codigoNorma", ""));
        payload.put("descripcion", first(form, "descripcion", ""));
        payload.put("precioUnitario", parseDoubleOr(first(form, "precioUnitario", "0"), 0.0));
        payload.put("activo", true);
        return payload;
    }

    private static void redirectError(HttpResponse res, String path, String errMsg) {
        String sep = path.contains("?") ? "&" : "?";
        redirect(res, path + sep + "err=" + enc(errMsg));
    }

    private static String normalizeUniqueValue(String value, boolean stripSeparators) {
        if (value == null) return "";
        String norm = value.trim().toUpperCase(Locale.ROOT);
        return stripSeparators ? norm.replaceAll("[\\s\\-]+", "") : norm;
    }

    private static boolean hasDuplicateField(List<Map<String, Object>> list,
                                             String field,
                                             String candidate,
                                             String excludeId,
                                             boolean stripSeparators) {
        String target = normalizeUniqueValue(candidate, stripSeparators);
        if (target.isBlank() || list == null) return false;
        for (Map<String, Object> item : list) {
            if (item == null) continue;
            String itemId = String.valueOf(item.getOrDefault("id", "")).trim();
            if (excludeId != null && !excludeId.isBlank() && excludeId.trim().equalsIgnoreCase(itemId)) {
                continue;
            }
            String existing = normalizeUniqueValue(String.valueOf(item.getOrDefault(field, "")), stripSeparators);
            if (!existing.isBlank() && target.equals(existing)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasDuplicateFieldInScope(List<Map<String, Object>> list,
                                                    String scopeField,
                                                    String scopeValue,
                                                    String field,
                                                    String candidate,
                                                    String excludeId) {
        String target = normalizeUniqueValue(candidate, false);
        if (target.isBlank() || list == null) return false;
        String scopeNorm = scopeValue != null ? scopeValue.trim() : "";
        for (Map<String, Object> item : list) {
            if (item == null) continue;
            String itemId = String.valueOf(item.getOrDefault("id", "")).trim();
            if (excludeId != null && !excludeId.isBlank() && excludeId.trim().equalsIgnoreCase(itemId)) {
                continue;
            }
            String itemScope = String.valueOf(item.getOrDefault(scopeField, "")).trim();
            if (!scopeNorm.isBlank() && !scopeNorm.equalsIgnoreCase(itemScope)) {
                continue;
            }
            String existing = normalizeUniqueValue(String.valueOf(item.getOrDefault(field, "")), false);
            if (!existing.isBlank() && target.equals(existing)) {
                return true;
            }
        }
        return false;
    }

    private static Map<String, Object> findById(List<Map<String, Object>> list, String id) {
        if (list == null || id == null || id.isBlank()) return null;
        for (Map<String, Object> item : list) {
            if (id.equals(String.valueOf(item.get("id")))) {
                return item;
            }
        }
        return null;
    }

    private static List<Map<String, Object>> filterTecnicos(List<Map<String, Object>> all, String q) {
        if (all == null) return List.of();
        if (q == null || q.isBlank()) return all;
        String needle = q.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> res = new ArrayList<>();
        for (Map<String, Object> t : all) {
            String hay = (String.valueOf(t.getOrDefault("cedula", "")) + " "
                    + String.valueOf(t.getOrDefault("nombreCompleto", "")) + " "
                    + String.valueOf(t.getOrDefault("cargo", ""))).toLowerCase(Locale.ROOT);
            if (hay.contains(needle)) {
                res.add(t);
            }
        }
        return res;
    }

    private static List<Map<String, Object>> filterNormas(List<Map<String, Object>> all, String q) {
        if (all == null) return List.of();
        if (q == null || q.isBlank()) return all;
        String needle = q.trim().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> res = new ArrayList<>();
        for (Map<String, Object> n : all) {
            String hay = (String.valueOf(n.getOrDefault("codigoNorma", "")) + " "
                    + String.valueOf(n.getOrDefault("descripcion", "")) + " "
                    + String.valueOf(n.getOrDefault("categoria", "")) + " "
                    + String.valueOf(n.getOrDefault("categoriaDescripcion", ""))).toLowerCase(Locale.ROOT);
            if (hay.contains(needle)) {
                res.add(n);
            }
        }
        return res;
    }

    private static List<List<String>> toClienteExportRows(List<Map<String, Object>> clientes) {
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> c : clientes) {
            String apellido = String.valueOf(c.getOrDefault("apellido", ""));
            String nombre = String.valueOf(c.getOrDefault("nombreORazonSocial", ""))
                    + (apellido.isBlank() ? "" : " " + apellido);
            rows.add(List.of(
                    String.valueOf(c.getOrDefault("identificacion", "")),
                    String.valueOf(c.getOrDefault("digitoVerificador", "0")),
                    String.valueOf(c.getOrDefault("tipoCliente", "")),
                    nombre,
                    String.valueOf(c.getOrDefault("correoElectronico", "")),
                    String.valueOf(c.getOrDefault("telefono", "")),
                    String.valueOf(c.getOrDefault("direccionCompleta", ""))
            ));
        }
        return rows;
    }

    private String formatProyectoClienteSummary(String jwtToken, String clienteId) {
        if (clienteId == null || clienteId.isBlank()) {
            return "Todos los clientes (listado completo)";
        }
        Map<String, Object> cli = null;
        try {
            Map<String, Object> fetched = apiClient.getCliente(jwtToken, clienteId);
            if (fetched != null && !fetched.isEmpty() && !fetched.containsKey("error")) {
                cli = fetched;
            }
        } catch (Exception ignored) {
        }
        if (cli == null) {
            cli = findById(apiClient.listClientes(jwtToken, null), clienteId);
        }
        if (cli == null) {
            return clienteId;
        }
        String tipo = String.valueOf(cli.getOrDefault("tipoCliente", "")).trim();
        String nombre = String.valueOf(cli.getOrDefault("nombreORazonSocial", "")).trim();
        String apellido = String.valueOf(cli.getOrDefault("apellido", "")).trim();
        String ident = String.valueOf(cli.getOrDefault("identificacion", "")).trim();
        String dv = String.valueOf(cli.getOrDefault("digitoVerificador", "")).trim();

        String fullName = nombre;
        if (!"JURIDICO".equalsIgnoreCase(tipo) && !apellido.isBlank()) {
            fullName = (nombre + " " + apellido).trim();
        }
        if (fullName.isBlank()) {
            fullName = clienteId;
        }
        if (ident.isBlank()) {
            return fullName;
        }
        String idLabel = "JURIDICO".equalsIgnoreCase(tipo)
                ? "RUC"
                : ("NATURAL".equalsIgnoreCase(tipo) ? "Cédula" : "RUC/Cédula");
        String dvPart = (!dv.isBlank() && !"0".equals(dv)) ? " DV " + dv : "";
        return fullName + " — " + idLabel + ": " + ident + dvPart;
    }

    @SuppressWarnings("unchecked")
    private static List<List<Widget>> toProyectoPrintRows(List<Map<String, Object>> proyectos) {
        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> p : proyectos) {
            Map<String, Object> rep = p.get("representante") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            String repNombre = String.valueOf(rep.getOrDefault("nombreCompleto", "—"));
            if (repNombre.isBlank()) repNombre = "—";
            String repIdent = String.valueOf(rep.getOrDefault("identificacion", "—"));
            if (repIdent.isBlank()) repIdent = "—";
            String repDv = String.valueOf(rep.getOrDefault("digitoVerificador", "0"));
            if (repDv.isBlank()) repDv = "0";
            String repTel = String.valueOf(rep.getOrDefault("telefono", "—"));
            if (repTel.isBlank()) repTel = "—";

            Widget residenteCell = Column.of(
                    Div.of(Text.of(repNombre)).modifier(new Modifier().cssClass("print-cell-primary")),
                    Div.of(Text.of("ID: " + repIdent)).modifier(new Modifier().cssClass("print-cell-sub")),
                    Div.of(Text.of("DV: " + repDv)).modifier(new Modifier().cssClass("print-cell-sub")),
                    Div.of(Text.of("Tel: " + repTel)).modifier(new Modifier().cssClass("print-cell-sub"))
            ).modifier(new Modifier().cssClass("print-cell-stack"));

            rows.add(List.of(
                    Text.of(String.valueOf(p.getOrDefault("codigoProyecto", ""))),
                    Text.of(String.valueOf(p.getOrDefault("numeroSecuencial", ""))),
                    Text.of(String.valueOf(p.getOrDefault("nombreProyecto", ""))),
                    Text.of(String.valueOf(p.getOrDefault("direccionUbicacion", ""))),
                    Text.of(String.valueOf(p.getOrDefault("telefono", ""))),
                    Text.of(String.valueOf(p.getOrDefault("email", ""))),
                    residenteCell
            ));
        }
        return rows;
    }

    @SuppressWarnings("unchecked")
    private static List<List<String>> toProyectoExportRows(List<Map<String, Object>> proyectos) {
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> p : proyectos) {
            Map<String, Object> rep = p.get("representante") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            String repDv = String.valueOf(rep.getOrDefault("digitoVerificador", "0"));
            if (repDv.isBlank()) repDv = "0";
            String repTel = String.valueOf(rep.getOrDefault("telefono", "—"));
            if (repTel.isBlank()) repTel = "—";
            rows.add(List.of(
                    String.valueOf(p.getOrDefault("codigoProyecto", "")),
                    String.valueOf(p.getOrDefault("numeroSecuencial", "")),
                    String.valueOf(p.getOrDefault("nombreProyecto", "")),
                    String.valueOf(p.getOrDefault("direccionUbicacion", "")),
                    String.valueOf(p.getOrDefault("telefono", "")),
                    String.valueOf(p.getOrDefault("email", "")),
                    String.valueOf(rep.getOrDefault("nombreCompleto", "—")),
                    String.valueOf(rep.getOrDefault("identificacion", "—")),
                    repDv,
                    repTel
            ));
        }
        return rows;
    }

    private static List<List<String>> toTecnicoExportRows(List<Map<String, Object>> tecnicos) {
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> t : tecnicos) {
            boolean cond = Boolean.TRUE.equals(t.get("esConductor"));
            boolean ayu = Boolean.TRUE.equals(t.get("esAyudante"));
            List<String> roles = new ArrayList<>();
            if (cond) roles.add("Conductor");
            if (ayu) roles.add("Ayudante");
            if (roles.isEmpty()) roles.add("Especialista Lab.");
            rows.add(List.of(
                    String.valueOf(t.getOrDefault("cedula", "")),
                    String.valueOf(t.getOrDefault("nombreCompleto", "")),
                    String.valueOf(t.getOrDefault("cargo", "")),
                    String.join(", ", roles)
            ));
        }
        return rows;
    }

    private static List<List<String>> toNormaExportRows(List<Map<String, Object>> normas) {
        List<List<String>> rows = new ArrayList<>();
        for (Map<String, Object> n : normas) {
            rows.add(List.of(
                    String.valueOf(n.getOrDefault("codigoNorma", "")),
                    String.valueOf(n.getOrDefault("categoriaDescripcion", n.getOrDefault("categoria", ""))),
                    String.valueOf(n.getOrDefault("descripcion", "")),
                    SaseipLayoutView.money(n.get("precioUnitario"))
            ));
        }
        return rows;
    }

    private static String buildNormasFilterSummary(String categoria, String q) {
        List<String> parts = new ArrayList<>();
        if (categoria != null && !categoria.isBlank()) parts.add("Categoría: " + categoria);
        if (q != null && !q.isBlank()) parts.add("Búsqueda: " + q);
        return parts.isEmpty() ? "Catálogo completo de normas" : String.join(" | ", parts);
    }

    private static String findDefaultPanamaPaisId(List<Map<String, Object>> paises) {
        if (paises == null || paises.isEmpty()) return "";
        for (Map<String, Object> p : paises) {
            String iso = String.valueOf(p.getOrDefault("codigoIso", "")).trim();
            if ("PA".equalsIgnoreCase(iso)) {
                return String.valueOf(p.getOrDefault("id", ""));
            }
        }
        for (Map<String, Object> p : paises) {
            String nom = String.valueOf(p.getOrDefault("nombre", "")).toLowerCase(Locale.ROOT);
            if (nom.contains("panam")) {
                return String.valueOf(p.getOrDefault("id", ""));
            }
        }
        return String.valueOf(paises.get(0).getOrDefault("id", ""));
    }

    private static String findParentId(List<Map<String, Object>> items, String id, String parentKey) {
        if (items == null || id == null || id.isBlank()) return "";
        for (Map<String, Object> item : items) {
            if (id.equalsIgnoreCase(String.valueOf(item.getOrDefault("id", "")))) {
                return String.valueOf(item.getOrDefault(parentKey, ""));
            }
        }
        return "";
    }

    private static String findFirstChildId(List<Map<String, Object>> items, String parentKey, String parentId) {
        if (items == null || parentId == null || parentId.isBlank()) return "";
        for (Map<String, Object> item : items) {
            if (parentId.equalsIgnoreCase(String.valueOf(item.getOrDefault(parentKey, "")))) {
                return String.valueOf(item.getOrDefault("id", ""));
            }
        }
        return "";
    }

    private static void redirectResult(HttpResponse res, String base, Map<String, Object> result, String okMsg) {
        String sep = base.contains("?") ? "&" : "?";
        if (result != null && result.containsKey("error")) {
            redirect(res, base + sep + "err=" + enc(String.valueOf(result.get("error"))));
        } else {
            redirect(res, base + sep + "ok=" + enc(okMsg));
        }
    }

    private static void redirect(HttpResponse res, String location) {
        res.status(302).header("Location", location).body("");
    }

    private static Map<String, List<String>> parseForm(HttpRequest req) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        String body = req.getBodyAsString();
        if (body == null || body.isBlank()) return map;
        for (String pair : body.split("&")) {
            if (pair.isEmpty()) continue;
            int idx = pair.indexOf('=');
            String k = URLDecoder.decode(idx >= 0 ? pair.substring(0, idx) : pair, StandardCharsets.UTF_8);
            String v = URLDecoder.decode(idx >= 0 ? pair.substring(idx + 1) : "", StandardCharsets.UTF_8);
            map.computeIfAbsent(k, x -> new ArrayList<>()).add(v);
        }
        return map;
    }

    private static String first(Map<String, List<String>> form, String key, String def) {
        List<String> list = form.get(key);
        return (list == null || list.isEmpty() || list.get(0) == null) ? def : list.get(0).trim();
    }

    private static int parseIntOr(String s, int def) {
        if (s == null || s.isBlank()) return def;
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    private static double parseDoubleOr(String s, double def) {
        if (s == null || s.isBlank()) return def;
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return def; }
    }

    private static String enc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }

    private List<Map<String, Object>> resolveLoginAssignments(SaseipApiClient.LoginResult login, List<String> selectableRoles) {
        List<Map<String, Object>> raw = login.roleAssignments();
        List<Map<String, Object>> out = new ArrayList<>();

        List<Map<String, Object>> allInsts = List.of();
        List<Map<String, Object>> allCamps = List.of();
        List<Map<String, Object>> allDepts = List.of();
        boolean needsLookup = raw.stream().anyMatch(m -> String.valueOf(m.getOrDefault("label", "")).isBlank())
                || raw.isEmpty();
        if (needsLookup) {
            allInsts = apiClient.listInstitutions(login.jwtToken(), null);
            allCamps = apiClient.listCampuses(login.jwtToken(), null, null);
            allDepts = apiClient.listDepartaments(login.jwtToken(), null, null, null);
        }
        Map<String, Map<String, Object>> instMap = new LinkedHashMap<>();
        for (Map<String, Object> i : allInsts) instMap.put(String.valueOf(i.getOrDefault("id", "")).toUpperCase(Locale.ROOT), i);
        Map<String, Map<String, Object>> campMap = new LinkedHashMap<>();
        for (Map<String, Object> c : allCamps) campMap.put(String.valueOf(c.getOrDefault("id", "")).toUpperCase(Locale.ROOT), c);
        Map<String, Map<String, Object>> deptMap = new LinkedHashMap<>();
        for (Map<String, Object> d : allDepts) deptMap.put(String.valueOf(d.getOrDefault("id", "")).toUpperCase(Locale.ROOT), d);

        if (!raw.isEmpty()) {
            for (Map<String, Object> item : raw) {
                String did = String.valueOf(item.getOrDefault("departamentId", UserSession.DEFAULT_DEPARTAMENT_ID)).trim();
                String role = String.valueOf(item.getOrDefault("role", "")).trim().toUpperCase(Locale.ROOT);
                if (did.isBlank() || role.isBlank()) continue;
                Map<String, Object> dep = deptMap.get(did.toUpperCase(Locale.ROOT));
                String iid = String.valueOf(item.getOrDefault("institutionId", "")).trim();
                if (iid.isBlank()) iid = dep != null ? String.valueOf(dep.getOrDefault("institutionId", UserSession.DEFAULT_INSTITUTION_ID)) : UserSession.DEFAULT_INSTITUTION_ID;
                String cid = String.valueOf(item.getOrDefault("campusId", "")).trim();
                if (cid.isBlank()) cid = dep != null ? String.valueOf(dep.getOrDefault("campusId", UserSession.DEFAULT_CAMPUS_ID)) : UserSession.DEFAULT_CAMPUS_ID;

                String label = String.valueOf(item.getOrDefault("label", "")).trim();
                if (label.isBlank()) {
                    label = buildAssignmentLabel(iid, cid, did, role, instMap, campMap, deptMap);
                }
                Map<String, Object> enriched = new LinkedHashMap<>(item);
                enriched.put("institutionId", iid);
                enriched.put("campusId", cid);
                enriched.put("departamentId", did);
                enriched.put("role", role);
                enriched.put("label", label);
                enriched.put("value", iid + "|" + cid + "|" + did + "|" + role);
                out.add(enriched);
            }
            return out;
        }

        // RF-30: Fallback para usuarios sin roleAssignments explícitos en perfil -> construir lista completa
        // garantizando al menos 1 combinación Institución + Sede + Departamento + Rol para selección en login
        List<String> effectiveRoles = selectableRoles.isEmpty() ? List.of("OPERADOR") : selectableRoles;
        List<String> targetDepts = !login.departamentIds().isEmpty()
                ? login.departamentIds()
                : List.of(UserSession.DEFAULT_DEPARTAMENT_ID);
        for (String role : effectiveRoles) {
            for (String did : targetDepts) {
                Map<String, Object> dep = deptMap.get(did.toUpperCase(Locale.ROOT));
                String iid = dep != null ? String.valueOf(dep.getOrDefault("institutionId", UserSession.DEFAULT_INSTITUTION_ID))
                        : (!login.institutionIds().isEmpty() ? login.institutionIds().get(0) : UserSession.DEFAULT_INSTITUTION_ID);
                String cid = dep != null ? String.valueOf(dep.getOrDefault("campusId", UserSession.DEFAULT_CAMPUS_ID))
                        : (!login.campusIds().isEmpty() ? login.campusIds().get(0) : UserSession.DEFAULT_CAMPUS_ID);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("institutionId", iid);
                item.put("campusId", cid);
                item.put("departamentId", did);
                item.put("role", role);
                item.put("label", buildAssignmentLabel(iid, cid, did, role, instMap, campMap, deptMap));
                item.put("value", iid + "|" + cid + "|" + did + "|" + role);
                out.add(item);
            }
        }
        return out;
    }

    private static String buildAssignmentLabel(String iid, String cid, String did, String role,
                                               Map<String, Map<String, Object>> instMap,
                                               Map<String, Map<String, Object>> campMap,
                                               Map<String, Map<String, Object>> deptMap) {
        Map<String, Object> inst = instMap.get(iid.toUpperCase(Locale.ROOT));
        Map<String, Object> camp = campMap.get(cid.toUpperCase(Locale.ROOT));
        Map<String, Object> dep = deptMap.get(did.toUpperCase(Locale.ROOT));
        String iLbl = inst != null ? String.valueOf(inst.getOrDefault("code", inst.getOrDefault("name", iid))) : iid;
        String cLbl = camp != null ? String.valueOf(camp.getOrDefault("name", cid)) : cid;
        String dLbl = dep != null ? String.valueOf(dep.getOrDefault("name", did)) : did;
        return iLbl + " — " + cLbl + " — " + dLbl + " — " + role;
    }

    private static Map<String, Object> matchAssignment(List<Map<String, Object>> assignments,
                                                       String selectedAssignment,
                                                       String fallbackDeptId,
                                                       String fallbackRole) {
        if (assignments == null || assignments.isEmpty()) return null;
        if (selectedAssignment != null && !selectedAssignment.isBlank()) {
            String[] parts = selectedAssignment.split("\\|", -1);
            if (parts.length == 4) {
                String pInst = parts[0].trim();
                String pCamp = parts[1].trim();
                String pDept = parts[2].trim();
                String pRole = parts[3].trim();
                for (Map<String, Object> a : assignments) {
                    if (pDept.equalsIgnoreCase(String.valueOf(a.getOrDefault("departamentId", "")).trim())
                            && pRole.equalsIgnoreCase(String.valueOf(a.getOrDefault("role", "")).trim())
                            && (pInst.isBlank() || pInst.equalsIgnoreCase(String.valueOf(a.getOrDefault("institutionId", "")).trim()))
                            && (pCamp.isBlank() || pCamp.equalsIgnoreCase(String.valueOf(a.getOrDefault("campusId", "")).trim()))) {
                        return a;
                    }
                }
            }
        }
        if ((fallbackDeptId != null && !fallbackDeptId.isBlank()) || (fallbackRole != null && !fallbackRole.isBlank())) {
            for (Map<String, Object> a : assignments) {
                boolean deptOk = fallbackDeptId == null || fallbackDeptId.isBlank()
                        || fallbackDeptId.equalsIgnoreCase(String.valueOf(a.getOrDefault("departamentId", "")).trim());
                boolean roleOk = fallbackRole == null || fallbackRole.isBlank()
                        || fallbackRole.equalsIgnoreCase(String.valueOf(a.getOrDefault("role", "")).trim());
                if (deptOk && roleOk) return a;
            }
        }
        return null;
    }

    private void completeLoginSession(HttpResponse res,
                                      String username,
                                      String fullName,
                                      String jwtToken,
                                      String institutionId,
                                      String campusId,
                                      String departamentId,
                                      List<String> allowedDepartamentIds,
                                      List<String> roles) {
        String resolvedInstId = (institutionId != null && !institutionId.isBlank()) ? institutionId : UserSession.DEFAULT_INSTITUTION_ID;
        String resolvedCampId = (campusId != null && !campusId.isBlank()) ? campusId : UserSession.DEFAULT_CAMPUS_ID;
        String resolvedDeptId = (departamentId != null && !departamentId.isBlank()) ? departamentId : UserSession.DEFAULT_DEPARTAMENT_ID;

        String instName = UserSession.DEFAULT_INSTITUTION_NAME;
        String campName = UserSession.DEFAULT_CAMPUS_NAME;
        String deptCode = UserSession.DEFAULT_DEPARTAMENT_CODE;
        String deptName = UserSession.DEFAULT_DEPARTAMENT_NAME;

        Map<String, Object> deptObj = apiClient.getDepartament(jwtToken, resolvedDeptId);
        if (deptObj != null && !deptObj.containsKey("error") && deptObj.get("name") != null) {
            deptCode = String.valueOf(deptObj.getOrDefault("code", deptCode)).trim();
            deptName = String.valueOf(deptObj.getOrDefault("name", deptName)).trim();
            if (deptObj.get("institutionId") != null && !String.valueOf(deptObj.get("institutionId")).isBlank()) {
                resolvedInstId = String.valueOf(deptObj.get("institutionId")).trim();
            }
            if (deptObj.get("campusId") != null && !String.valueOf(deptObj.get("campusId")).isBlank()) {
                resolvedCampId = String.valueOf(deptObj.get("campusId")).trim();
            }
        }
        Map<String, Object> instObj = apiClient.getInstitution(jwtToken, resolvedInstId);
        if (instObj != null && !instObj.containsKey("error") && instObj.get("name") != null) {
            String code = String.valueOf(instObj.getOrDefault("code", "")).trim();
            String name = String.valueOf(instObj.getOrDefault("name", "")).trim();
            instName = !code.isBlank() ? code : name;
        }
        Map<String, Object> campObj = apiClient.getCampus(jwtToken, resolvedCampId);
        if (campObj != null && !campObj.containsKey("error") && campObj.get("name") != null) {
            campName = String.valueOf(campObj.get("name")).trim();
        }

        UserSession session = sessionManager.createSession(
                username, fullName,
                resolvedInstId, instName,
                resolvedCampId, campName,
                resolvedDeptId, deptCode, deptName,
                allowedDepartamentIds,
                roles, jwtToken);
        sessionManager.attachCookie(res, session);
        redirect(res, "/dashboard");
    }

    private static List<Map<String, Object>> filterByIdsOrAll(List<Map<String, Object>> items, List<String> allowedIds) {
        if (items == null) return List.of();
        if (allowedIds == null || allowedIds.isEmpty()) return items;
        Set<String> allowed = new HashSet<>();
        for (String id : allowedIds) {
            if (id != null && !id.isBlank()) allowed.add(id.trim().toLowerCase(Locale.ROOT));
        }
        if (allowed.isEmpty()) return items;
        List<Map<String, Object>> filtered = items.stream()
                .filter(m -> allowed.contains(String.valueOf(m.getOrDefault("id", "")).trim().toLowerCase(Locale.ROOT)))
                .toList();
        return filtered.isEmpty() ? items : filtered;
    }

    private void printBanner(int port) {
        System.out.println("==================================================================================");
        System.out.println(" [SASEIP] Frontend Web JettraFlux (UTP Azuero - LSEMA) | Java 25+");
        System.out.println("==================================================================================");
        System.out.println(" -> Login SASEIP                : http://localhost:" + port + "/login");
        System.out.println(" -> Dashboard                   : http://localhost:" + port + "/dashboard");
        System.out.println(" -> Estructura Institucional    : http://localhost:" + port + "/institutions | /campus | /departaments | /usuarios");
        System.out.println(" -> Empresas & Sucursales       : http://localhost:" + port + "/empresas | /sucursales");
        System.out.println(" -> Clientes (DG-LSEMA-013)     : http://localhost:" + port + "/clientes");
        System.out.println(" -> Proyectos & Acuerdos        : http://localhost:" + port + "/proyectos | /acuerdos");
        System.out.println(" -> Técnicos, Categorías & Normas: http://localhost:" + port + "/tecnicos | /categoriaensayo | /normas");
        System.out.println(" -> Cotizaciones (RC-LSEMA-001) : http://localhost:" + port + "/centro-ei/cotizaciones");
        System.out.println(" -> Órdenes (RA-LSEMA-018)      : http://localhost:" + port + "/centro-ei/ordenes");
        System.out.println(" -> Facturas & Reimpresión      : http://localhost:" + port + "/centro-ei/facturas");
        System.out.println(" -> Informes & Excel (.xlsx)    : http://localhost:" + port + "/informes");
        System.out.println(" -> Backup & Restore BD (RF-27) : http://localhost:" + port + "/backup");
        System.out.println(" -> Estado Token JWT            : http://localhost:" + port + "/jwt-status");
        System.out.println(" -> Backend SASEIPBACK          : " + apiClient.getBaseUrl());
        System.out.println("==================================================================================");
    }

    public synchronized void stop() {
        if (server != null) server.stop();
        if (apiClient != null) apiClient.close();
    }

    public JettraServer getServer() { return server; }
    public SessionManager getSessionManager() { return sessionManager; }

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
