package io.jettra.saseip.web.client;

import io.jettra.json.JettraJson;
import io.jettra.json.JsonArray;
import io.jettra.json.JsonObject;
import org.eclipse.microprofile.config.ConfigProvider;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * Implementación HTTP del cliente MicroProfile Rest Client {@link SaseipBackendRestClient}.
 * Inyecta el token JWT Bearer del operador en sesión activa en cada solicitud hacia {@code SASEIPBACK}.
 */
@RegisterRestClient(configKey = "saseip-backend")
public class SaseipApiClient implements SaseipBackendRestClient {

    private static final JettraJson JSON = new JettraJson();

    private final String baseUrl;
    private final HttpClient http;

    public SaseipApiClient() {
        this(resolveConfiguredBaseUrl());
    }

    public SaseipApiClient(String baseUrl) {
        this.baseUrl = normalize(baseUrl);
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    public static String resolveConfiguredBaseUrl() {
        String sys = System.getProperty("saseip.backend.url");
        if (sys != null && !sys.isBlank()) return normalize(sys);
        String env = System.getenv("SASEIP_BACKEND_URL");
        if (env != null && !env.isBlank()) return normalize(env);
        try {
            return normalize(ConfigProvider.getConfig()
                    .getOptionalValue("saseip-backend/mp-rest/url", String.class)
                    .orElse("http://localhost:8084"));
        } catch (Exception e) {
            return "http://localhost:8084";
        }
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public record LoginResult(boolean ok, String username, String fullName, String jwtToken,
                              List<String> roles, List<String> institutionIds,
                              List<String> campusIds, List<String> departamentIds,
                              List<Map<String, Object>> roleAssignments, String error) {
        public LoginResult(boolean ok, String username, String fullName, String jwtToken, List<String> roles, String error) {
            this(ok, username, fullName, jwtToken, roles, List.of(), List.of(), List.of(), List.of(), error);
        }

        public LoginResult(boolean ok, String username, String fullName, String jwtToken,
                           List<String> roles, List<String> institutionIds,
                           List<String> campusIds, List<String> departamentIds, String error) {
            this(ok, username, fullName, jwtToken, roles, institutionIds, campusIds, departamentIds, List.of(), error);
        }
    }

    public LoginResult authenticate(String username, String password) {
        try {
            String payload = JSON.toJson(Map.of("username", username, "password", password));
            HttpResponse<String> res = send("POST", "/api/auth/login", null, payload);
            if (res.statusCode() == 200) {
                Map<String, Object> body = toStringKeyMap(JSON.fromJson(res.body(), Map.class));
                String rawToken = body.get("rawToken") != null
                        ? String.valueOf(body.get("rawToken"))
                        : String.valueOf(body.getOrDefault("token", "")).replace("Bearer ", "");
                List<String> roles = new ArrayList<>();
                for (Object r : asList(body.get("roles"))) {
                    if (r != null) roles.add(String.valueOf(r));
                }
                String resolvedUsername = String.valueOf(body.getOrDefault("username", username));
                String fullName = extractFullName(body);
                List<String> institutionIds = List.of();
                List<String> campusIds = List.of();
                List<String> departamentIds = List.of();
                List<Map<String, Object>> roleAssignments = List.of();
                if (rawToken != null && !rawToken.isBlank()) {
                    Map<String, Object> profile = getCurrentUserProfile(rawToken);
                    if (fullName.isBlank()) {
                        fullName = extractFullName(profile);
                    }
                    List<String> profileRoles = toStringList(profile.get("roles"));
                    if (!profileRoles.isEmpty()) {
                        Set<String> merged = new LinkedHashSet<>(roles);
                        merged.addAll(profileRoles);
                        roles = new ArrayList<>(merged);
                    }
                    institutionIds = toStringList(profile.get("institutionIds"));
                    campusIds = toStringList(profile.get("campusIds"));
                    departamentIds = toStringList(profile.get("departamentIds"));
                    roleAssignments = toMapList(profile.get("roleAssignments"));
                }
                if (fullName.isBlank() && rawToken != null && !rawToken.isBlank()) {
                    Map<String, Object> me = verifyJwtToken(rawToken);
                    fullName = extractFullName(me);
                }
                String displayName = io.jettra.saseip.web.security.UserSession.resolveDisplayName(resolvedUsername, fullName);
                return new LoginResult(true, resolvedUsername, displayName, rawToken, roles,
                        institutionIds, campusIds, departamentIds, roleAssignments, null);
            }
            return new LoginResult(false, username, null, null, List.of(), extractError(res.body(), "Credenciales inválidas"));
        } catch (Exception e) {
            return new LoginResult(false, username, null, null, List.of(), "No se pudo conectar con SASEIPBACK (" + baseUrl + "): " + e.getMessage());
        }
    }

    private static List<Map<String, Object>> toMapList(Object raw) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object it : asList(raw)) {
            if (it instanceof JsonObject jo) out.add(toStringKeyMap(jo.getMap()));
            else if (it instanceof Map<?, ?> m) out.add(toStringKeyMap(m));
        }
        return out;
    }

    private static List<String> toStringList(Object raw) {
        List<String> out = new ArrayList<>();
        for (Object it : asList(raw)) {
            if (it != null && !String.valueOf(it).isBlank()) out.add(String.valueOf(it).trim());
        }
        return out;
    }

    public Map<String, Object> getCurrentUserProfile(String auth) {
        return getMap("/api/v1/usuario/actual", auth);
    }

    // ================= PERMISOS GRANULARES POR ROL (RF-25 / RF-26) =================

    @Override
    public Map<String, Object> getPermissionsCatalog(String auth) {
        return getMap("/api/v1/permisos/catalogo", auth);
    }

    @Override
    public List<Map<String, Object>> listRoleDefinitions(String auth) {
        return getList("/api/v1/permisos/roles", auth);
    }

    @Override
    public Map<String, Object> createRoleDefinition(String auth, Map<String, Object> body) {
        return postMap("/api/v1/permisos/roles", auth, body);
    }

    @Override
    public Map<String, Object> getRolePermissions(String auth, String roleId) {
        return getMap("/api/v1/permisos/roles/" + enc(roleId), auth);
    }

    @Override
    public Map<String, Object> saveRolePermissions(String auth, String roleId, Map<String, Object> body) {
        return putMap("/api/v1/permisos/roles/" + enc(roleId), auth, body);
    }

    @Override
    public Map<String, Object> savePermissionsPost(String auth, Map<String, Object> body) {
        return postMap("/api/v1/permisos", auth, body);
    }

    @Override
    public Map<String, Object> deleteRolePermissions(String auth, String roleId) {
        return deleteMap("/api/v1/permisos/rol/" + enc(roleId), auth);
    }

    @Override
    public Map<String, Object> getEffectivePermissions(String auth) {
        return getEffectivePermissions(auth, null);
    }

    public Map<String, Object> getEffectivePermissions(String auth, String activeRole) {
        String path = (activeRole != null && !activeRole.isBlank())
                ? "/api/v1/permisos/efectivos?activeRole=" + enc(activeRole)
                : "/api/v1/permisos/efectivos";
        return getMap(path, auth);
    }

    // ================= BACKUP Y RESTORE DE BASE DE DATOS (RF-27) =================

    @Override
    public Map<String, Object> exportBackup(String auth) {
        return getMap("/api/v1/system/backup", auth);
    }

    @Override
    public Map<String, Object> restoreBackup(String auth, Map<String, Object> payload) {
        return postMap("/api/v1/system/restore", auth, payload);
    }

    public Map<String, Object> saveBackupToDirectory(String auth, String directory) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("directory", directory != null ? directory.trim() : "");
        return postMap("/api/v1/system/backup/save", auth, body);
    }

    public Map<String, Object> listBackupFiles(String auth, String directory) {
        String path = (directory != null && !directory.isBlank())
                ? "/api/v1/system/backup/files?directory=" + enc(directory)
                : "/api/v1/system/backup/files";
        return getMap(path, auth);
    }

    public Map<String, Object> migrateBackup(String auth, Map<String, Object> payload) {
        return postMap("/api/v1/system/backup/migrate", auth, payload);
    }

    public record JettrabackDownload(boolean ok, byte[] bytes, String fileName, String savedPercent, String error) {
    }

    public JettrabackDownload downloadJettraback(String auth) {
        try {
            HttpRequest.Builder req = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/v1/system/backup/download"))
                    .timeout(Duration.ofSeconds(20))
                    .GET();
            if (auth != null && !auth.isBlank()) {
                req.header("Authorization", auth.startsWith("Bearer ") ? auth : "Bearer " + auth);
            }
            HttpResponse<byte[]> res = http.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                String fn = res.headers().firstValue("X-Jettraback-Filename").orElse("");
                if (fn.isBlank()) {
                    String cd = res.headers().firstValue("Content-Disposition").orElse("");
                    int idx = cd.indexOf("filename=\"");
                    if (idx >= 0) {
                        int end = cd.indexOf('"', idx + 10);
                        if (end > idx + 10) fn = cd.substring(idx + 10, end);
                    }
                }
                String savedPct = res.headers().firstValue("X-Jettraback-Saved-Percent").orElse("");
                return new JettrabackDownload(true, res.body(), fn, savedPct, null);
            }
            return new JettrabackDownload(false, new byte[0], "", "", "HTTP " + res.statusCode());
        } catch (Exception e) {
            return new JettrabackDownload(false, new byte[0], "", "", e.getMessage());
        }
    }

    private static String extractFullName(Map<String, Object> map) {
        if (map == null || map.isEmpty() || map.containsKey("error")) {
            return "";
        }
        for (String key : List.of("nombreCompleto", "fullName", "displayName")) {
            Object val = map.get(key);
            if (val != null && !String.valueOf(val).isBlank()) {
                return String.valueOf(val).trim();
            }
        }
        String fn = map.get("firstName") != null ? String.valueOf(map.get("firstName")).trim() : "";
        String ln = map.get("lastName") != null ? String.valueOf(map.get("lastName")).trim() : "";
        return (fn + " " + ln).trim();
    }

    @Override
    public Map<String, Object> getSystemInfo() {
        return getSystemInfo(null);
    }

    public Map<String, Object> getSystemInfo(String auth) {
        return getMap("/api/v1/system/info", auth);
    }

    public Map<String, Object> pingBackend() {
        return getMap("/api/v1/system/ping", null);
    }

    /**
     * Valida el token Bearer JWT activo contra {@code GET /api/auth/me} en {@code saseipback}.
     */
    public Map<String, Object> verifyJwtToken(String auth) {
        return getMap("/api/auth/me", auth);
    }

    // ================= INSTITUTION, CAMPUS, DEPARTAMENT & USUARIOS (RF-22) =================

    @Override
    public List<Map<String, Object>> listInstitutions(String auth, String query) {
        String path = (query != null && !query.isBlank()) ? "/api/v1/institutions?q=" + enc(query) : "/api/v1/institutions";
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getInstitution(String auth, String id) {
        return getMap("/api/v1/institutions/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createInstitution(String auth, Map<String, Object> body) {
        return postMap("/api/v1/institutions", auth, body);
    }

    @Override
    public Map<String, Object> updateInstitution(String auth, String id, Map<String, Object> body) {
        return putMap("/api/v1/institutions/" + enc(id), auth, body);
    }

    @Override
    public Map<String, Object> deleteInstitution(String auth, String id) {
        return deleteMap("/api/v1/institutions/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listCampuses(String auth, String institutionId, String query) {
        List<String> params = new ArrayList<>();
        if (institutionId != null && !institutionId.isBlank()) params.add("institutionId=" + enc(institutionId));
        if (query != null && !query.isBlank()) params.add("q=" + enc(query));
        String path = "/api/v1/campuses" + (params.isEmpty() ? "" : "?" + String.join("&", params));
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getCampus(String auth, String id) {
        return getMap("/api/v1/campuses/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createCampus(String auth, Map<String, Object> body) {
        return postMap("/api/v1/campuses", auth, body);
    }

    @Override
    public Map<String, Object> updateCampus(String auth, String id, Map<String, Object> body) {
        return putMap("/api/v1/campuses/" + enc(id), auth, body);
    }

    @Override
    public Map<String, Object> deleteCampus(String auth, String id) {
        return deleteMap("/api/v1/campuses/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listDepartaments(String auth, String institutionId, String campusId, String query) {
        List<String> params = new ArrayList<>();
        if (institutionId != null && !institutionId.isBlank()) params.add("institutionId=" + enc(institutionId));
        if (campusId != null && !campusId.isBlank()) params.add("campusId=" + enc(campusId));
        if (query != null && !query.isBlank()) params.add("q=" + enc(query));
        String path = "/api/v1/departaments" + (params.isEmpty() ? "" : "?" + String.join("&", params));
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getDepartament(String auth, String id) {
        return getMap("/api/v1/departaments/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createDepartament(String auth, Map<String, Object> body) {
        return postMap("/api/v1/departaments", auth, body);
    }

    @Override
    public Map<String, Object> updateDepartament(String auth, String id, Map<String, Object> body) {
        return putMap("/api/v1/departaments/" + enc(id), auth, body);
    }

    @Override
    public Map<String, Object> deleteDepartament(String auth, String id) {
        return deleteMap("/api/v1/departaments/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listUsuarios(String auth, String departamentId, String query) {
        List<String> params = new ArrayList<>();
        if (departamentId != null && !departamentId.isBlank()) params.add("departamentId=" + enc(departamentId));
        if (query != null && !query.isBlank()) params.add("q=" + enc(query));
        String path = "/api/v1/usuarios" + (params.isEmpty() ? "" : "?" + String.join("&", params));
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getUsuario(String auth, String id) {
        return getMap("/api/v1/usuarios/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createUsuario(String auth, Map<String, Object> body) {
        return postMap("/api/v1/usuarios", auth, body);
    }

    @Override
    public Map<String, Object> updateUsuario(String auth, String id, Map<String, Object> body) {
        return putMap("/api/v1/usuarios/" + enc(id), auth, body);
    }

    @Override
    public Map<String, Object> deleteUsuario(String auth, String id) {
        return deleteMap("/api/v1/usuarios/" + enc(id), auth);
    }

    // ================= PAIS, PROVINCIA, DISTRITO, CORREGIMIENTO =================

    @Override
    public List<Map<String, Object>> listPaises(String auth, String query) {
        String path = (query != null && !query.isBlank()) ? "/api/v1/paises?q=" + enc(query) : "/api/v1/paises";
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getPais(String auth, String id) {
        return getMap("/api/v1/paises/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createPais(String auth, Map<String, Object> pais) {
        return postMap("/api/v1/paises", auth, pais);
    }

    @Override
    public Map<String, Object> updatePais(String auth, String id, Map<String, Object> pais) {
        return putMap("/api/v1/paises/" + enc(id), auth, pais);
    }

    @Override
    public Map<String, Object> deletePais(String auth, String id) {
        return deleteMap("/api/v1/paises/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listProvincias(String auth, String paisId, String query) {
        List<String> params = new ArrayList<>();
        if (paisId != null && !paisId.isBlank()) params.add("paisId=" + enc(paisId));
        if (query != null && !query.isBlank()) params.add("q=" + enc(query));
        String path = "/api/v1/provincias" + (params.isEmpty() ? "" : "?" + String.join("&", params));
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getProvincia(String auth, String id) {
        return getMap("/api/v1/provincias/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createProvincia(String auth, Map<String, Object> provincia) {
        return postMap("/api/v1/provincias", auth, provincia);
    }

    @Override
    public Map<String, Object> updateProvincia(String auth, String id, Map<String, Object> provincia) {
        return putMap("/api/v1/provincias/" + enc(id), auth, provincia);
    }

    @Override
    public Map<String, Object> deleteProvincia(String auth, String id) {
        return deleteMap("/api/v1/provincias/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listDistritos(String auth, String provinciaId, String query) {
        List<String> params = new ArrayList<>();
        if (provinciaId != null && !provinciaId.isBlank()) params.add("provinciaId=" + enc(provinciaId));
        if (query != null && !query.isBlank()) params.add("q=" + enc(query));
        String path = "/api/v1/distritos" + (params.isEmpty() ? "" : "?" + String.join("&", params));
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getDistrito(String auth, String id) {
        return getMap("/api/v1/distritos/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createDistrito(String auth, Map<String, Object> distrito) {
        return postMap("/api/v1/distritos", auth, distrito);
    }

    @Override
    public Map<String, Object> updateDistrito(String auth, String id, Map<String, Object> distrito) {
        return putMap("/api/v1/distritos/" + enc(id), auth, distrito);
    }

    @Override
    public Map<String, Object> deleteDistrito(String auth, String id) {
        return deleteMap("/api/v1/distritos/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listCorregimientos(String auth, String distritoId, String query) {
        List<String> params = new ArrayList<>();
        if (distritoId != null && !distritoId.isBlank()) params.add("distritoId=" + enc(distritoId));
        if (query != null && !query.isBlank()) params.add("q=" + enc(query));
        String path = "/api/v1/corregimientos" + (params.isEmpty() ? "" : "?" + String.join("&", params));
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getCorregimiento(String auth, String id) {
        return getMap("/api/v1/corregimientos/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createCorregimiento(String auth, Map<String, Object> corregimiento) {
        return postMap("/api/v1/corregimientos", auth, corregimiento);
    }

    @Override
    public Map<String, Object> updateCorregimiento(String auth, String id, Map<String, Object> corregimiento) {
        return putMap("/api/v1/corregimientos/" + enc(id), auth, corregimiento);
    }

    @Override
    public Map<String, Object> deleteCorregimiento(String auth, String id) {
        return deleteMap("/api/v1/corregimientos/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listEmpresas(String auth, String query) {
        String path = (query != null && !query.isBlank()) ? "/api/v1/empresas?q=" + enc(query) : "/api/v1/empresas";
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getEmpresa(String auth, String id) {
        return getMap("/api/v1/empresas/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createEmpresa(String auth, Map<String, Object> empresa) {
        return postMap("/api/v1/empresas", auth, empresa);
    }

    @Override
    public Map<String, Object> updateEmpresa(String auth, String id, Map<String, Object> empresa) {
        return putMap("/api/v1/empresas/" + enc(id), auth, empresa);
    }

    @Override
    public Map<String, Object> deleteEmpresa(String auth, String id) {
        return deleteMap("/api/v1/empresas/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listSucursales(String auth, String empresaId, String query) {
        List<String> params = new ArrayList<>();
        if (empresaId != null && !empresaId.isBlank()) params.add("empresaId=" + enc(empresaId));
        if (query != null && !query.isBlank()) params.add("q=" + enc(query));
        String path = "/api/v1/sucursales" + (params.isEmpty() ? "" : "?" + String.join("&", params));
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getSucursal(String auth, String id) {
        return getMap("/api/v1/sucursales/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createSucursal(String auth, Map<String, Object> sucursal) {
        return postMap("/api/v1/sucursales", auth, sucursal);
    }

    @Override
    public Map<String, Object> updateSucursal(String auth, String id, Map<String, Object> sucursal) {
        return putMap("/api/v1/sucursales/" + enc(id), auth, sucursal);
    }

    @Override
    public Map<String, Object> deleteSucursal(String auth, String id) {
        return deleteMap("/api/v1/sucursales/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listClientes(String auth, String query) {
        String path = (query != null && !query.isBlank()) ? "/api/v1/clientes?q=" + enc(query) : "/api/v1/clientes";
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getCliente(String auth, String id) {
        return getMap("/api/v1/clientes/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createCliente(String auth, Map<String, Object> cliente) {
        return postMap("/api/v1/clientes", auth, cliente);
    }

    @Override
    public Map<String, Object> updateCliente(String auth, String id, Map<String, Object> cliente) {
        return putMap("/api/v1/clientes/" + enc(id), auth, cliente);
    }

    @Override
    public Map<String, Object> deleteCliente(String auth, String id) {
        return deleteMap("/api/v1/clientes/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> corregirIdentificacion(String auth, String id, Map<String, Object> body) {
        return putMap("/api/v1/clientes/" + enc(id) + "/corregir-identificacion", auth, body);
    }

    @Override
    public List<Map<String, Object>> listAcuerdos(String auth, String clienteId, String query) {
        List<String> params = new ArrayList<>();
        if (clienteId != null && !clienteId.isBlank()) params.add("clienteId=" + enc(clienteId));
        if (query != null && !query.isBlank()) params.add("q=" + enc(query));
        String path = params.isEmpty() ? "/api/v1/acuerdos" : "/api/v1/acuerdos?" + String.join("&", params);
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getAcuerdo(String auth, String id) {
        return getMap("/api/v1/acuerdos/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createAcuerdo(String auth, Map<String, Object> acuerdo) {
        return postMap("/api/v1/acuerdos", auth, acuerdo);
    }

    @Override
    public Map<String, Object> updateAcuerdo(String auth, String id, Map<String, Object> acuerdo) {
        return putMap("/api/v1/acuerdos/" + enc(id), auth, acuerdo);
    }

    @Override
    public Map<String, Object> deleteAcuerdo(String auth, String id) {
        return deleteMap("/api/v1/acuerdos/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listProyectos(String auth, String clienteId) {
        return listProyectos(auth, clienteId, null);
    }

    public List<Map<String, Object>> listProyectos(String auth, String clienteId, String departamentId) {
        List<String> params = new ArrayList<>();
        if (clienteId != null && !clienteId.isBlank()) params.add("clienteId=" + enc(clienteId));
        if (departamentId != null && !departamentId.isBlank()) params.add("departamentId=" + enc(departamentId));
        String path = "/api/v1/proyectos" + (params.isEmpty() ? "" : "?" + String.join("&", params));
        return getList(path, auth);
    }

    public Map<String, Object> nextProyectoNumero(String auth) {
        return nextProyectoNumero(auth, null);
    }

    public Map<String, Object> nextProyectoNumero(String auth, String departamentId) {
        String path = (departamentId != null && !departamentId.isBlank())
                ? "/api/v1/proyectos/siguiente-numero?departamentId=" + enc(departamentId)
                : "/api/v1/proyectos/siguiente-numero";
        return getMap(path, auth);
    }

    @Override
    public Map<String, Object> createProyecto(String auth, Map<String, Object> proyecto) {
        return postMap("/api/v1/proyectos", auth, proyecto);
    }

    @Override
    public Map<String, Object> updateProyecto(String auth, String id, Map<String, Object> proyecto) {
        return putMap("/api/v1/proyectos/" + enc(id), auth, proyecto);
    }

    @Override
    public Map<String, Object> deleteProyecto(String auth, String id) {
        return deleteMap("/api/v1/proyectos/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listTecnicos() {
        return listTecnicos(null);
    }

    public List<Map<String, Object>> listTecnicos(String auth) {
        return getList("/api/v1/tecnicos", auth);
    }

    @Override
    public Map<String, Object> createTecnico(String auth, Map<String, Object> tecnico) {
        return postMap("/api/v1/tecnicos", auth, tecnico);
    }

    @Override
    public Map<String, Object> updateTecnico(String auth, String id, Map<String, Object> tecnico) {
        return putMap("/api/v1/tecnicos/" + enc(id), auth, tecnico);
    }

    @Override
    public Map<String, Object> deleteTecnico(String auth, String id) {
        return deleteMap("/api/v1/tecnicos/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listCategoriasEnsayo(String query) {
        return listCategoriasEnsayo(null, query);
    }

    public List<Map<String, Object>> listCategoriasEnsayo(String auth, String query) {
        String path = (query != null && !query.isBlank())
                ? "/api/v1/categorias-ensayo?q=" + enc(query)
                : "/api/v1/categorias-ensayo";
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getCategoriaEnsayo(String id) {
        return getCategoriaEnsayo(null, id);
    }

    public Map<String, Object> getCategoriaEnsayo(String auth, String id) {
        return getMap("/api/v1/categorias-ensayo/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createCategoriaEnsayo(String auth, Map<String, Object> categoria) {
        return postMap("/api/v1/categorias-ensayo", auth, categoria);
    }

    @Override
    public Map<String, Object> updateCategoriaEnsayo(String auth, String id, Map<String, Object> categoria) {
        return putMap("/api/v1/categorias-ensayo/" + enc(id), auth, categoria);
    }

    @Override
    public Map<String, Object> deleteCategoriaEnsayo(String auth, String id) {
        return deleteMap("/api/v1/categorias-ensayo/" + enc(id), auth);
    }

    @Override
    public List<Map<String, Object>> listNormas(String categoria) {
        return listNormas(null, categoria);
    }

    public List<Map<String, Object>> listNormas(String auth, String categoria) {
        String path = (categoria != null && !categoria.isBlank()) ? "/api/v1/normas?categoria=" + enc(categoria) : "/api/v1/normas";
        return getList(path, auth);
    }

    @Override
    public Map<String, Object> getNorma(String id) {
        return getNorma(null, id);
    }

    public Map<String, Object> getNorma(String auth, String id) {
        return getMap("/api/v1/normas/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createNorma(String auth, Map<String, Object> norma) {
        return postMap("/api/v1/normas", auth, norma);
    }

    @Override
    public Map<String, Object> updateNorma(String auth, String id, Map<String, Object> norma) {
        return putMap("/api/v1/normas/" + enc(id), auth, norma);
    }

    @Override
    public Map<String, Object> deleteNorma(String auth, String id) {
        return deleteMap("/api/v1/normas/" + enc(id), auth);
    }

    public List<Map<String, Object>> listClausulas() {
        return listClausulas(null);
    }

    public List<Map<String, Object>> listClausulas(String auth) {
        return getList("/api/v1/clausulas", auth);
    }

    @Override
    public List<Map<String, Object>> listCotizaciones(String auth) {
        return listCotizaciones(auth, null);
    }

    public List<Map<String, Object>> listCotizaciones(String auth, String departamentId) {
        String path = (departamentId != null && !departamentId.isBlank())
                ? "/api/v1/cotizaciones?departamentId=" + enc(departamentId)
                : "/api/v1/cotizaciones";
        return getList(path, auth);
    }

    public Map<String, Object> getCotizacion(String auth, String id) {
        return getMap("/api/v1/cotizaciones/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createCotizacion(String auth, Map<String, Object> cotizacion) {
        return postMap("/api/v1/cotizaciones", auth, cotizacion);
    }

    @Override
    public List<Map<String, Object>> listOrdenes(String auth, String departamento) {
        return listOrdenes(auth, departamento, null);
    }

    public List<Map<String, Object>> listOrdenes(String auth, String departamento, String departamentId) {
        List<String> params = new ArrayList<>();
        if (departamento != null && !departamento.isBlank()) params.add("departamento=" + enc(departamento));
        if (departamentId != null && !departamentId.isBlank()) params.add("departamentId=" + enc(departamentId));
        String path = "/api/v1/ordenes" + (params.isEmpty() ? "" : "?" + String.join("&", params));
        return getList(path, auth);
    }

    public Map<String, Object> getOrden(String auth, String id) {
        return getMap("/api/v1/ordenes/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createOrden(String auth, Map<String, Object> orden) {
        return postMap("/api/v1/ordenes", auth, orden);
    }

    public Map<String, Object> ajustarOrden(String auth, String id, double costoNuevo, String motivo) {
        return postMap("/api/v1/ordenes/" + enc(id) + "/ajuste", auth,
                Map.of("costoNuevo", costoNuevo, "motivo", motivo));
    }

    public Map<String, Object> anularOrden(String auth, String id, String motivo) {
        return postMap("/api/v1/ordenes/" + enc(id) + "/anular", auth, Map.of("motivo", motivo));
    }

    @Override
    public List<Map<String, Object>> listFacturas(String auth) {
        return listFacturas(auth, null);
    }

    public List<Map<String, Object>> listFacturas(String auth, String departamentId) {
        String path = (departamentId != null && !departamentId.isBlank())
                ? "/api/v1/facturas?departamentId=" + enc(departamentId)
                : "/api/v1/facturas";
        return getList(path, auth);
    }

    public Map<String, Object> getFactura(String auth, String id) {
        return getMap("/api/v1/facturas/" + enc(id), auth);
    }

    @Override
    public Map<String, Object> createFactura(String auth, Map<String, Object> factura) {
        return postMap("/api/v1/facturas", auth, factura);
    }

    public Map<String, Object> reimprimir(String auth, String tipo, String numero) {
        return reimprimir(auth, tipo, numero, null);
    }

    public Map<String, Object> reimprimir(String auth, String tipo, String numero, String departamentId) {
        String path = "/api/v1/reimprimir/" + enc(tipo) + "/" + enc(numero);
        if (departamentId != null && !departamentId.isBlank()) {
            path += "?departamentId=" + enc(departamentId);
        }
        return getMap(path, auth);
    }

    public Map<String, Object> getMatrizAnual(String auth, int anio, String departamento, String metrica, String seg) {
        StringBuilder q = new StringBuilder("/api/v1/informes/matriz-anual?anio=").append(anio);
        if (departamento != null && !departamento.isBlank() && !"TODOS".equalsIgnoreCase(departamento)) {
            q.append("&departamento=").append(enc(departamento));
        }
        if (metrica != null && !metrica.isBlank()) q.append("&metrica=").append(enc(metrica));
        if (seg != null && !seg.isBlank()) q.append("&segmentacion=").append(enc(seg));
        return getMap(q.toString(), auth);
    }

    public Map<String, Object> getReporteMensual(String auth, int anio, int mes, String tipo) {
        return getMap("/api/v1/informes/mensual?anio=" + anio + "&mes=" + mes + "&tipo=" + enc(tipo), auth);
    }

    public byte[] downloadExcelXlsx(String auth, int anio, int mes, String tipo) {
        try {
            HttpRequest.Builder req = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/v1/informes/exportar-xlsx?anio=" + anio + "&mes=" + mes + "&tipo=" + enc(tipo)))
                    .timeout(Duration.ofSeconds(15))
                    .GET();
            if (auth != null && !auth.isBlank()) {
                req.header("Authorization", auth.startsWith("Bearer ") ? auth : "Bearer " + auth);
            }
            HttpResponse<byte[]> res = http.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                return res.body();
            }
            throw new IllegalStateException("Error exportando Excel [HTTP " + res.statusCode() + "]");
        } catch (Exception e) {
            throw new RuntimeException(e.getMessage(), e);
        }
    }

    @Override
    public void close() {
        http.close();
    }

    // ---- Helpers HTTP ----

    private Map<String, Object> getMap(String path, String auth) {
        try {
            HttpResponse<String> res = send("GET", path, auth, null);
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                return toStringKeyMap(JSON.fromJson(res.body(), Map.class));
            }
            return Map.of("error", extractError(res.body(), "HTTP " + res.statusCode()), "status", res.statusCode());
        } catch (Exception e) {
            return Map.of("error", e.getMessage() != null ? e.getMessage() : "Error de conexión", "status", 502);
        }
    }

    private List<Map<String, Object>> getList(String path, String auth) {
        try {
            HttpResponse<String> res = send("GET", path, auth, null);
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                List<?> raw = JSON.fromJson(res.body(), List.class);
                List<Map<String, Object>> out = new ArrayList<>();
                if (raw != null) {
                    for (Object item : raw) {
                        if (item instanceof JsonObject jo) out.add(toStringKeyMap(jo.getMap()));
                        else if (item instanceof Map<?, ?> m) out.add(toStringKeyMap(m));
                    }
                }
                return out;
            }
        } catch (Exception ignored) {
        }
        return List.of();
    }

    private Map<String, Object> postMap(String path, String auth, Map<String, Object> payload) {
        try {
            HttpResponse<String> res = send("POST", path, auth, JSON.toJson(payload));
            Map<String, Object> map = toStringKeyMap(JSON.fromJson(res.body(), Map.class));
            if (res.statusCode() < 200 || res.statusCode() >= 300) {
                map.putIfAbsent("error", extractError(res.body(), "HTTP " + res.statusCode()));
                map.putIfAbsent("status", res.statusCode());
            }
            return map;
        } catch (Exception e) {
            return Map.of("error", e.getMessage() != null ? e.getMessage() : "Error POST", "status", 502);
        }
    }

    private Map<String, Object> putMap(String path, String auth, Map<String, Object> payload) {
        try {
            HttpResponse<String> res = send("PUT", path, auth, JSON.toJson(payload));
            Map<String, Object> map = toStringKeyMap(JSON.fromJson(res.body(), Map.class));
            if (res.statusCode() < 200 || res.statusCode() >= 300) {
                map.putIfAbsent("error", extractError(res.body(), "HTTP " + res.statusCode()));
                map.putIfAbsent("status", res.statusCode());
            }
            return map;
        } catch (Exception e) {
            return Map.of("error", e.getMessage() != null ? e.getMessage() : "Error PUT", "status", 502);
        }
    }

    private Map<String, Object> deleteMap(String path, String auth) {
        try {
            HttpResponse<String> res = send("DELETE", path, auth, null);
            Map<String, Object> map = toStringKeyMap(JSON.fromJson(res.body(), Map.class));
            if (res.statusCode() < 200 || res.statusCode() >= 300) {
                map.putIfAbsent("error", extractError(res.body(), "HTTP " + res.statusCode()));
                map.putIfAbsent("status", res.statusCode());
            }
            return map;
        } catch (Exception e) {
            return Map.of("error", e.getMessage() != null ? e.getMessage() : "Error DELETE", "status", 502);
        }
    }

    private HttpResponse<String> send(String method, String path, String auth, String jsonBody) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json");
        if (auth != null && !auth.isBlank()) {
            req.header("Authorization", auth.startsWith("Bearer ") ? auth : "Bearer " + auth);
        }
        if (jsonBody != null) {
            req.header("Content-Type", "application/json");
            req.method(method, HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        } else {
            req.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return http.send(req.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String extractError(String body, String fallback) {
        try {
            Map<?, ?> m = JSON.fromJson(body, Map.class);
            if (m != null && m.get("error") != null) return String.valueOf(m.get("error"));
            if (m != null && m.get("message") != null) return String.valueOf(m.get("message"));
        } catch (Exception ignored) {}
        return fallback;
    }

    public static Map<String, Object> toStringKeyMap(Map<?, ?> raw) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (raw == null) return out;
        raw.forEach((k, v) -> out.put(String.valueOf(k), unwrap(v)));
        return out;
    }

    private static Object unwrap(Object v) {
        if (v instanceof JsonObject jo) return toStringKeyMap(jo.getMap());
        if (v instanceof JsonArray ja) {
            List<Object> l = new ArrayList<>();
            for (Object it : ja.getList()) l.add(unwrap(it));
            return l;
        }
        return v;
    }

    public static List<?> asList(Object v) {
        if (v instanceof JsonArray ja) return ja.getList();
        if (v instanceof List<?> l) return l;
        return List.of();
    }

    private static String enc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }

    private static String normalize(String u) {
        String s = u.trim();
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
