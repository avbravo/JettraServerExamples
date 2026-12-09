package io.jettra.saseip.web;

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
        mockBackend.get("/api/v1/system/ping", (req, res) -> res.json(Map.of(
                "status", "UP", "database", "saseip_lsema_db", "serverTimeUtc5", "2026-12-09 14:45:00 UTC-5")));
        mockBackend.get("/api/v1/system/info", (req, res) -> res.json(Map.of(
                "clientesCount", 2, "proyectosCount", 2, "tecnicosCount", 4,
                "normasCount", 10, "cotizacionesCount", 1, "ordenesCount", 1, "facturasCount", 1)));
        java.util.concurrent.ConcurrentHashMap<String, Map<String, Object>> mockClientes = new java.util.concurrent.ConcurrentHashMap<>();
        mockClientes.put("CLI-01", new java.util.LinkedHashMap<>(Map.of(
                "id", "CLI-01", "tipoCliente", "JURIDICO", "identificacion", "155650059-2-2017",
                "digitoVerificador", "25", "nombreORazonSocial", "Instel Ing S.A.",
                "correoElectronico", "proyectos@insteling.pa", "telefono", "994-1001", "direccionCompleta", "Las Tablas")));
        for (int i = 2; i <= 12; i++) {
            String cid = String.format("CLI-%02d", i);
            mockClientes.put(cid, new java.util.LinkedHashMap<>(Map.of(
                    "id", cid, "tipoCliente", "NATURAL",
                    "identificacion", "7-700-" + String.format("%04d", i),
                    "digitoVerificador", "0", "nombreORazonSocial", "Cliente Paginado " + i,
                    "correoElectronico", "cliente" + i + "@lsema.utp.pa",
                    "telefono", "6600-00" + String.format("%02d", i), "direccionCompleta", "Chitré")));
        }
        mockBackend.get("/api/v1/clientes", (req, res) -> {
            List<Map<String, Object>> ordered = mockClientes.values().stream()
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
        mockBackend.get("/api/v1/proyectos", (req, res) -> res.json(List.of(Map.of(
                "id", "PRY-01", "clienteId", "CLI-01", "numeroSecuencial", 1,
                "codigoProyecto", "PRY-0001", "nombreProyecto", "Sub Estación Las Tablas"))));
        mockBackend.get("/api/v1/tecnicos", (req, res) -> res.json(List.of(Map.of(
                "id", "TEC-01", "cedula", "7-701-1122", "nombreCompleto", "Roger Rodríguez",
                "cargo", "Técnico Senior", "esConductor", false, "esAyudante", false))));
        mockBackend.get("/api/v1/normas", (req, res) -> res.json(List.of(Map.of(
                "id", "NRM-C39", "categoria", "CONCRETO", "codigoNorma", "ASTM C39",
                "descripcion", "Compresión Cilindros", "precioUnitario", 12.00))));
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

        // Clientes DG-LSEMA-013 con JettraFlux Datatable paginado (12 clientes, tamaño 5 -> 3 páginas) y botones EDITAR / ELIMINAR
        HttpResponse<String> cliPage1 = getWithCookie("/clientes?size=5&page=1", cookieOp1);
        assertEquals(200, cliPage1.statusCode());
        assertTrue(cliPage1.body().contains("DG-LSEMA-013"));
        assertTrue(cliPage1.body().contains("espresso-datatable"), "Directorio de clientes debe usar JettraFlux Datatable");
        assertTrue(cliPage1.body().contains("clientes-datatable-pagination"), "Debe incluir controles de paginación JettraFlux");
        assertTrue(cliPage1.body().contains("✏️ Editar"), "Debe mostrar botón Editar en cada fila de clientes");
        assertTrue(cliPage1.body().contains("🗑️ Eliminar"), "Debe mostrar botón Eliminar en cada fila de clientes");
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

        HttpResponse<String> editPost = postFormWithCookie("/clientes/editar", cookieOp1,
                "clienteId=CLI-01&tipoCliente=JURIDICO&identificacion=155650059-2-2017&digitoVerificador=25"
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
        }

        HttpResponse<String> cotPage = getWithCookie("/centro-ei/cotizaciones", cookieOp1);
        assertEquals(200, cotPage.statusCode());
        assertTrue(cotPage.body().contains("Añadir nueva línea de ensayo"));
        assertTrue(cotPage.body().contains("1971-2026"));

        HttpResponse<String> infOp2 = getWithCookie("/informes", cookieOp2);
        assertEquals(200, infOp2.statusCode());
        assertTrue(infOp2.body().contains("RA-LSEMA-0002"));
        assertTrue(infOp2.body().contains("operador2"), "La firma del informe debe pertenecer al operador2 autenticado");
    }

    private static String loginAndGetCookie(String user, String pass) throws Exception {
        HttpResponse<String> res = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + "/login"))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString("username=" + user + "&password=" + pass))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(302, res.statusCode());
        return res.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
    }

    private static HttpResponse<String> getWithCookie(String path, String cookie) throws Exception {
        return HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + path))
                        .header("Cookie", cookie)
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> postFormWithCookie(String path, String cookie, String formBody) throws Exception {
        return HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + webPort + path))
                        .header("Cookie", cookie)
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(formBody))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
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
