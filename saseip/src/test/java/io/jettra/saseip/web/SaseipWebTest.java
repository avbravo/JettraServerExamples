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
        mockBackend.get("/api/v1/clientes", (req, res) -> res.json(List.of(Map.of(
                "id", "CLI-01", "tipoCliente", "JURIDICO", "identificacion", "155650059-2-2017",
                "digitoVerificador", "25", "nombreORazonSocial", "Instel Ing S.A.", "correoElectronico", "proyectos@insteling.pa"))));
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

        // Clientes DG-LSEMA-013, Cotizaciones dinámicas y Matriz RA-LSEMA-0002 con operador 2
        HttpResponse<String> cliPage = getWithCookie("/clientes", cookieOp1);
        assertEquals(200, cliPage.statusCode());
        assertTrue(cliPage.body().contains("DG-LSEMA-013"));
        assertTrue(cliPage.body().contains("Instel Ing S.A."));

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

    private static int findFreePort() {
        try (ServerSocket ss = new ServerSocket(0)) {
            ss.setReuseAddress(true);
            return ss.getLocalPort();
        } catch (Exception e) {
            return 9585;
        }
    }
}
