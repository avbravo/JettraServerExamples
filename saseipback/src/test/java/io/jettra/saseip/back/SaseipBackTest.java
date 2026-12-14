package io.jettra.saseip.back;

import io.jettra.json.JettraJson;
import io.jettra.rest.annotations.GET;
import io.jettra.rest.annotations.POST;
import io.jettra.rest.annotations.Path;
import io.jettra.rest.annotations.PermitAll;
import io.jettra.rest.annotations.Secured;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.repository.TecnicoRestRepository;
import io.jettra.saseip.domain.CategoriaEnsayo;
import io.jettra.saseip.domain.ModalidadPago;
import io.jettra.saseip.domain.Tecnico;
import io.jettra.saseip.domain.TipoMuestra;
import io.jettra.saseip.domain.TipoServicioOrden;
import io.jettra.test.annotation.AfterAll;
import io.jettra.test.annotation.BeforeAll;
import io.jettra.test.annotation.DisplayName;
import io.jettra.test.annotation.NotRequiresRunningServer;
import io.jettra.test.annotation.Test;

import java.lang.reflect.Method;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.util.*;

import static io.jettra.test.core.JettraAssert.*;

@NotRequiresRunningServer
public class SaseipBackTest {

    private static final JettraJson JSON = new JettraJson();
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private static java.nio.file.Path tempDir;
    private static App app;
    private static int port;
    private static String adminToken;
    private static String recepcionToken;
    private static String operador2Token;

    @BeforeAll
    public static void setup() throws Exception {
        tempDir = Files.createTempDirectory("saseip_back_test_");
        int httpPort = findFreePort();

        java.nio.file.Path storageDir = tempDir.resolve("storage");
        java.nio.file.Path dataDir = tempDir.resolve("server-data");
        Files.createDirectories(storageDir);
        Files.createDirectories(dataDir);
        java.nio.file.Path clusterConfig = tempDir.resolve("cluster.config");
        Files.writeString(clusterConfig, """
                cluster.name=saseip-test-cluster
                cluster.multinode.active=on
                cluster.consensus.protocol=RAFT
                cluster.healthcheck.timeout.ms=60
                jettra.database=saseip_lsema_db
                jettra.user=admin
                jettra.password=admin-jettra
                jettra.role=admin
                cluster.node.1.id=node-01
                cluster.node.1.role=PRIMARY
                cluster.node.1.ip=127.0.0.1
                cluster.node.1.grpc.port=59501
                cluster.node.1.rest.port=61501
                cluster.node.2.id=node-02
                cluster.node.2.role=SECONDARY
                cluster.node.2.ip=127.0.0.1
                cluster.node.2.grpc.port=59502
                cluster.node.2.rest.port=61502
                """);

        System.setProperty("cluster.config.path", clusterConfig.toAbsolutePath().toString());
        System.setProperty("jettra.storage.path", storageDir.toAbsolutePath().toString());
        System.setProperty("jettra.database", "saseip_lsema_db");
        System.setProperty("server.port", String.valueOf(httpPort));
        System.setProperty("data.dir", dataDir.toAbsolutePath().toString());
        System.setProperty("security.db.path", dataDir.resolve("securitydb").toAbsolutePath().toString());

        app = new App();
        app.startApplication(new String[0]);
        port = app.getServer().getPort();

        adminToken = login("saseip.admin", "pass123");
        recepcionToken = login("lsema.recepcion", "lsema2025");
        operador2Token = login("operador2", "op2025");
    }

    @AfterAll
    public static void teardown() {
        if (app != null) app.stop();
        System.clearProperty("cluster.config.path");
        System.clearProperty("jettra.storage.path");
        System.clearProperty("jettra.database");
        System.clearProperty("server.port");
        System.clearProperty("data.dir");
        System.clearProperty("security.db.path");
    }

    private static String login(String user, String pass) throws Exception {
        HttpResponse<String> res = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/auth/login"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"" + user + "\",\"password\":\"" + pass + "\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), "Login debe retornar 200 para " + user);
        Map<?, ?> body = JSON.fromJson(res.body(), Map.class);
        return String.valueOf(body.get("rawToken"));
    }

    @Test
    @DisplayName("SASEIP-1: @RestRepository genera TecnicoRestRepository con seguridad y endpoints públicos/restringidos")
    public void testTecnicoRestRepositoryCompileTimeAndHttp() throws Exception {
        Class<?> clazz = TecnicoRestRepository.class;
        assertTrue(clazz.isAnnotationPresent(Path.class));
        assertEquals("/api/v1/tecnicos", clazz.getAnnotation(Path.class).value());
        assertTrue(clazz.isAnnotationPresent(Secured.class));

        Method findAll = clazz.getMethod("findAll");
        assertTrue(findAll.isAnnotationPresent(GET.class));
        assertTrue(findAll.isAnnotationPresent(PermitAll.class));

        Method save = clazz.getMethod("save", Tecnico.class);
        assertTrue(save.isAnnotationPresent(POST.class));
        assertTrue(save.isAnnotationPresent(RolesAllowed.class));

        // GET /api/v1/tecnicos es @PermitAll (público sin JWT)
        HttpResponse<String> pub = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/tecnicos")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, pub.statusCode());
        assertTrue(pub.body().contains("Roger Rodríguez"));

        // POST /api/v1/tecnicos sin token -> 401
        HttpResponse<String> unauth = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/tecnicos"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"id\":\"TEC-99\",\"sucursalId\":\"UTP-AZUERO\",\"cedula\":\"77019988\",\"nombreCompleto\":\"Luis Mora\",\"cargo\":\"Operador de Campo\",\"esConductor\":true,\"esAyudante\":false,\"activo\":true}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(401, unauth.statusCode());

        // POST con JWT -> 201 y formatea cédula #-#-####
        HttpResponse<String> created = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/tecnicos"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"id\":\"TEC-99\",\"sucursalId\":\"UTP-AZUERO\",\"cedula\":\"77019988\",\"nombreCompleto\":\"Luis Mora\",\"cargo\":\"Operador de Campo\",\"esConductor\":true,\"esAyudante\":false,\"activo\":true}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, created.statusCode());
        assertTrue(created.body().contains("7-701-9988"));
    }

    @Test
    @DisplayName("SASEIP-2: Flujo completo Cliente DG-013 (corrección ID) -> Proyecto -> Cotización dinámica (>10 ítems) -> Orden -> Ajuste -> Factura")
    public void testEndToEndLaboratoryWorkflow() throws Exception {
        // 1. Crear cliente con cédula sin formatear y DV vacío (debe quedar "0")
        HttpResponse<String> cliRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "tipoCliente":"NATURAL",
                                  "identificacion":"77024455",
                                  "nombreORazonSocial":"María",
                                  "apellido":"Castillo",
                                  "direccionCompleta":"Chitré, Herrera",
                                  "telefono":"6611-2233",
                                  "correoElectronico":"maria.castillo@utp.ac.pa"
                                }
                                """))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, cliRes.statusCode());
        Map<?, ?> cli = JSON.fromJson(cliRes.body(), Map.class);
        String cliId = String.valueOf(cli.get("id"));
        assertEquals("7-702-4455", cli.get("identificacion"));
        assertEquals("0", cli.get("digitoVerificador"));

        // 2. Corregir identificación histórica
        HttpResponse<String> fixRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes/" + cliId + "/corregir-identificacion"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString("{\"identificacionCorrecta\":\"7-702-9999\",\"digitoVerificador\":\"4\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, fixRes.statusCode());
        assertTrue(fixRes.body().contains("7-702-9999"));

        // 3. Crear Proyecto con representante de obra
        HttpResponse<String> pryRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/proyectos"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "clienteId":"%s",
                                  "nombreProyecto":"Residencial Azuero Norte",
                                  "direccionUbicacion":"La Villa de Los Santos",
                                  "telefono":"6600-1122",
                                  "email":"residencial@azuero.pa",
                                  "representante":{
                                    "identificacion":"7-700-1234",
                                    "digitoVerificador":"0",
                                    "nombreCompleto":"Ing. Pedro Díaz",
                                    "telefono":"6600-9988"
                                  }
                                }
                                """.formatted(cliId)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, pryRes.statusCode());
        Map<?, ?> pry = JSON.fromJson(pryRes.body(), Map.class);
        String pryId = String.valueOf(pry.get("id"));
        assertEquals("residencial@azuero.pa", pry.get("email"), "RF-16: Proyecto debe almacenar el campo email");
        assertFalse(pry.containsKey("fax"), "RF-16: Proyecto ya no debe incluir el campo fax");

        // 4. Crear Cotización dinámica con 12 renglones (> límite legado de 10) en categoría SPT
        List<Map<String, Object>> twelveItems = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            twelveItems.add(Map.of(
                    "normaEnsayoId", "NRM-D1586",
                    "codigoNorma", "ASTM D1586",
                    "descripcion", "Sondeo SPT #" + i,
                    "cantidad", 1,
                    "precioUnitario", 100.0
            ));
        }
        Map<String, Object> cotPayload = Map.of(
                "clienteId", cliId,
                "proyectoId", pryId,
                "categoriaEnsayo", CategoriaEnsayo.CAPACIDAD_SOPORTE_SUELO,
                "lugarEnsayo", "La Villa de Los Santos",
                "diasHabilesEntrega", 15,
                "items", twelveItems
        );
        HttpResponse<String> cotRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/cotizaciones"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(cotPayload)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, cotRes.statusCode());
        Map<?, ?> cot = JSON.fromJson(cotRes.body(), Map.class);
        String cotId = String.valueOf(cot.get("id"));
        assertEquals(1200.0, ((Number) cot.get("costoTotal")).doubleValue());
        assertEquals("lsema.recepcion", cot.get("usuarioEmisorId"));
        assertTrue(cotRes.body().contains("ASTM D1586"), "Debe anexar cláusula específica SPT (cláusula 8)");

        // 5. Convertir a Orden de Trabajo (con abono 50% y conservación 60 días)
        Map<String, Object> ordPayload = Map.of(
                "cotizacionId", cotId,
                "tecnicosAsignadosIds", List.of("TEC-01", "TEC-02"),
                "conductorAyudanteId", "TEC-03",
                "tipoServicio", TipoServicioOrden.EXTERNA.name(),
                "modalidadPago", ModalidadPago.CREDITO.name(),
                "tipoMuestra", TipoMuestra.SUELO.name(),
                "descripcionMuestra", "Muestras SPT",
                "especificacionesMuestra", "Informe a los 14 días"
        );
        HttpResponse<String> ordRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/ordenes"))
                        .header("Authorization", "Bearer " + operador2Token)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(ordPayload)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, ordRes.statusCode());
        Map<?, ?> ord = JSON.fromJson(ordRes.body(), Map.class);
        String ordId = String.valueOf(ord.get("id"));
        assertEquals(600.0, ((Number) ord.get("abonoSugerido")).doubleValue());
        assertEquals(60, ((Number) ord.get("diasConservacionMuestra")).intValue());
        assertEquals("operador2", ord.get("usuarioRegistroId"));
        assertTrue(String.valueOf(ord.get("codigoInformeCEI")).startsWith("LSEMA-"));

        // 6. Ajuste de orden: SECRETARIA_RECEPCION -> 403 Forbidden; ADMIN -> 200 OK con historial inmutable
        HttpResponse<String> forbAdj = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/ordenes/" + ordId + "/ajuste"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"costoNuevo\":1100.0,\"motivo\":\"Descuento institucional\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(403, forbAdj.statusCode());

        HttpResponse<String> okAdj = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/ordenes/" + ordId + "/ajuste"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"costoNuevo\":1100.0,\"motivo\":\"Ajuste por profundidad real\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, okAdj.statusCode());
        assertTrue(okAdj.body().contains("Ajuste por profundidad real"));
        assertTrue(okAdj.body().contains("AJUSTADO"));

        // 7. Emitir factura externa con transporte y honorarios
        HttpResponse<String> facRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/facturas"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"ordenTrabajoId\":\"" + ordId + "\",\"cargoTransporte\":50.0,\"cargoHonorariosTecnicos\":25.0,\"descuento\":0.0}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, facRes.statusCode());
        Map<?, ?> fac = JSON.fromJson(facRes.body(), Map.class);
        assertEquals(1175.0, ((Number) fac.get("totalAPagar")).doubleValue());
    }

    @Test
    @DisplayName("SASEIP-3: Matriz anual RA-LSEMA-0002 (firma dinámica), Excel (.xlsx) y Swagger-UI")
    public void testReportsExcelAndSwagger() throws Exception {
        // Matriz anual firmada dinámicamente por operador2 (NO hardcoded)
        HttpResponse<String> matRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/informes/matriz-anual?metrica=INGRESOS&segmentacion=GLOBAL"))
                        .header("Authorization", "Bearer " + operador2Token)
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, matRes.statusCode());
        assertTrue(matRes.body().contains("\"emitidoPor\":\"operador2\"") || matRes.body().contains("\"emitidoPor\": \"operador2\""));
        assertTrue(matRes.body().contains("RA-LSEMA-0002"));

        // Descarga Excel .xlsx (magic header PK\x03\x04 de ZIP OOXML)
        HttpResponse<byte[]> xlsxRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/informes/exportar-xlsx?tipo=ORDEN"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, xlsxRes.statusCode());
        byte[] bytes = xlsxRes.body();
        assertTrue(bytes.length > 200, "El archivo .xlsx debe tener contenido válido");
        assertEquals((byte) 'P', bytes[0]);
        assertEquals((byte) 'K', bytes[1]);

        // Swagger-UI y OpenAPI JSON
        HttpResponse<String> swg = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/swagger-ui")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, swg.statusCode());
        assertTrue(swg.body().contains("TecnicoRestRepository"));
        assertTrue(swg.body().contains("/api/v1/tecnicos"));
    }

    @Test
    @DisplayName("SASEIP-4: CRUD completo de Empresas y Sucursales asociadas (/api/v1/empresas y /api/v1/sucursales)")
    public void testEmpresasYSucursalesCrud() throws Exception {
        // 1. Crear empresa nueva
        HttpResponse<String> createEmp = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/empresas"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "nombre":"Ingeniería Azuero S.A.",
                                  "siglas":"IASA",
                                  "ruc":"155789123-2-2026",
                                  "dv":"42",
                                  "direccionSedeCentral":"Chitré, Herrera"
                                }
                                """))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, createEmp.statusCode());
        Map<?, ?> emp = JSON.fromJson(createEmp.body(), Map.class);
        String empId = String.valueOf(emp.get("id"));
        assertEquals("Ingeniería Azuero S.A.", emp.get("nombre"));

        // 2. Listar y actualizar empresa
        HttpResponse<String> listEmp = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/empresas?q=IASA"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, listEmp.statusCode());
        assertTrue(listEmp.body().contains("Ingeniería Azuero S.A."));

        HttpResponse<String> updEmp = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/empresas/" + empId))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "nombre":"Ingeniería Azuero Renovada S.A.",
                                  "siglas":"IASA",
                                  "ruc":"155789123-2-2026",
                                  "dv":"42",
                                  "direccionSedeCentral":"Las Tablas, Los Santos"
                                }
                                """))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, updEmp.statusCode());
        assertTrue(updEmp.body().contains("Ingeniería Azuero Renovada S.A."));

        // 3. Crear sucursal asociada a la empresa
        HttpResponse<String> createSuc = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/sucursales"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "empresaId":"%s",
                                  "nombreSede":"Sucursal Las Tablas",
                                  "codigoCentro":"SLT-01",
                                  "provincia":"Los Santos",
                                  "direccion":"Ave. Belisario Porras",
                                  "telefono":"994-2200"
                                }
                                """.formatted(empId)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, createSuc.statusCode());
        Map<?, ?> suc = JSON.fromJson(createSuc.body(), Map.class);
        String sucId = String.valueOf(suc.get("id"));
        assertEquals(empId, suc.get("empresaId"));

        // 4. No permitir eliminar empresa mientras tenga sucursales asociadas
        HttpResponse<String> blockedDel = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/empresas/" + empId))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .DELETE().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, blockedDel.statusCode());

        // 5. Eliminar sucursal y luego eliminar empresa limpiamente
        HttpResponse<String> delSuc = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/sucursales/" + sucId))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .DELETE().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, delSuc.statusCode());

        HttpResponse<String> delEmp = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/empresas/" + empId))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .DELETE().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, delEmp.statusCode());
    }

    @Test
    @DisplayName("RF-05: Edición de Cliente incrementa atómicamente _version en JettraStore y registra historial")
    public void testClienteEditIncrementsVersionInJettraStore() throws Exception {
        // 1. Crear cliente de prueba -> versión inicial debe ser v1
        HttpResponse<String> createRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "tipoCliente":"NATURAL",
                                  "identificacion":"77099988",
                                  "digitoVerificador":"0",
                                  "nombreORazonSocial":"Carlos",
                                  "apellido":"Mendoza",
                                  "correoElectronico":"cmendoza@utp.ac.pa",
                                  "telefono":"6600-1122",
                                  "direccionCompleta":"Las Tablas, Los Santos"
                                }
                                """))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, createRes.statusCode(),
                "Respuesta inesperada: " + createRes.body() + " | empresas=" + app.getRepository().findAllEmpresas());
        Map<?, ?> created = JSON.fromJson(createRes.body(), Map.class);
        String cliId = String.valueOf(created.get("id"));
        assertEquals(1L, ((Number) created.get("_version")).longValue(), "Al crear cliente debe iniciar en versión 1");
        assertEquals(1L, app.getRepository().findClienteVersion(cliId), "JettraStore debe persistir _version=1");

        // 2. Editar cliente vía PUT /api/v1/clientes/{id} -> campos actualizados y versión incrementada a v2
        HttpResponse<String> editRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes/" + cliId))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "tipoCliente":"NATURAL",
                                  "identificacion":"7-709-9988",
                                  "digitoVerificador":"0",
                                  "nombreORazonSocial":"Carlos Alberto",
                                  "apellido":"Mendoza Vega",
                                  "correoElectronico":"cmendoza.v2@utp.ac.pa",
                                  "telefono":"6600-3344",
                                  "direccionCompleta":"Chitré, Herrera"
                                }
                                """))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, editRes.statusCode());
        Map<?, ?> edited = JSON.fromJson(editRes.body(), Map.class);
        assertEquals("Carlos Alberto", edited.get("nombreORazonSocial"));
        assertEquals("cmendoza.v2@utp.ac.pa", edited.get("correoElectronico"));
        assertEquals(2L, ((Number) edited.get("_version")).longValue(), "Primera edición debe incrementar _version a 2");
        assertEquals(2L, app.getRepository().findClienteVersion(cliId), "JettraStore debe reflejar _version=2");

        // 3. Segunda edición vía corrección de identificación -> versión incrementada a v3
        HttpResponse<String> fixRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes/" + cliId + "/corregir-identificacion"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString("{\"identificacionCorrecta\":\"7-709-9989\",\"digitoVerificador\":\"1\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, fixRes.statusCode());
        Map<?, ?> fixed = JSON.fromJson(fixRes.body(), Map.class);
        assertEquals("7-709-9989", fixed.get("identificacion"));
        assertEquals(3L, ((Number) fixed.get("_version")).longValue(), "Segunda edición debe incrementar _version a 3");
        assertEquals(3L, app.getRepository().findClienteVersion(cliId), "JettraStore debe reflejar _version=3");

        // 4. Verificar historial persistente en JettraVersionManager (v1, v2, v3)
        var history = app.getRepository().findClienteVersionHistory(cliId);
        assertEquals(3, history.size(), "El historial debe contener las 3 versiones inmutables");
        assertEquals(1L, history.get(0).versionNumber());
        assertEquals(2L, history.get(1).versionNumber());
        assertEquals(3L, history.get(2).versionNumber());
    }

    @Test
    @DisplayName("SASEIP-6: CRUD e integridad referencial de País, Provincia, Distrito y Corregimiento")
    public void testGeografiaCrudEIntegridadReferencial() throws Exception {
        // 1. Verificar datos semilla de Panamá y Swagger-UI
        HttpResponse<String> seededPaises = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises"))
                        .header("Authorization", "Bearer " + recepcionToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, seededPaises.statusCode());
        assertTrue(seededPaises.body().contains("Panamá"));

        // 2. Crear País -> Provincia -> Distrito -> Corregimiento
        HttpResponse<String> cPais = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"codigoIso\":\"CR\",\"nombre\":\"Costa Rica\",\"codigoTelefonico\":\"+506\",\"activo\":true}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, cPais.statusCode());
        String paisId = String.valueOf(JSON.fromJson(cPais.body(), Map.class).get("id"));

        HttpResponse<String> cProv = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/provincias"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"paisId\":\"" + paisId + "\",\"codigo\":\"SJ\",\"nombre\":\"San José\",\"activo\":true}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, cProv.statusCode());
        String provId = String.valueOf(JSON.fromJson(cProv.body(), Map.class).get("id"));

        HttpResponse<String> cDist = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/distritos"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"provinciaId\":\"" + provId + "\",\"codigo\":\"SJ01\",\"nombre\":\"Cantón Central\",\"activo\":true}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, cDist.statusCode());
        String distId = String.valueOf(JSON.fromJson(cDist.body(), Map.class).get("id"));

        HttpResponse<String> cCorr = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/corregimientos"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"distritoId\":\"" + distId + "\",\"codigo\":\"SJ0101\",\"nombre\":\"Carmen\",\"activo\":true}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, cCorr.statusCode());
        String corrId = String.valueOf(JSON.fromJson(cCorr.body(), Map.class).get("id"));

        // 3. Actualizar Corregimiento y verificar filtro por distritoId
        HttpResponse<String> uCorr = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/corregimientos/" + corrId))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString("{\"distritoId\":\"" + distId + "\",\"codigo\":\"SJ0101\",\"nombre\":\"El Carmen\",\"activo\":true}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, uCorr.statusCode());
        assertTrue(uCorr.body().contains("El Carmen"));

        HttpResponse<String> listCorr = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/corregimientos?distritoId=" + distId))
                        .header("Authorization", "Bearer " + recepcionToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, listCorr.statusCode());
        assertTrue(listCorr.body().contains("El Carmen"));

        // 4. Integridad referencial: impedir eliminar padres con hijos asociados
        assertEquals(400, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises/" + paisId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(400, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/provincias/" + provId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(400, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/distritos/" + distId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());

        // 5. Eliminar en orden inverso (Corregimiento -> Distrito -> Provincia -> País)
        assertEquals(200, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/corregimientos/" + corrId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(200, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/distritos/" + distId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(200, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/provincias/" + provId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(200, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises/" + paisId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());

        // 6. Swagger-UI debe exponer los 4 recursos REST territoriales
        HttpResponse<String> swg = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/swagger-ui")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, swg.statusCode());
        assertTrue(swg.body().contains("/api/v1/paises"));
        assertTrue(swg.body().contains("/api/v1/provincias"));
        assertTrue(swg.body().contains("/api/v1/distritos"));
        assertTrue(swg.body().contains("/api/v1/corregimientos"));
    }

    @Test
    @DisplayName("SASEIP-7 (RF-10): Record Cliente almacena y actualiza Empresa y Sucursal en Entidad Jurídica")
    public void testClienteEmpresaYSucursalRf10() throws Exception {
        // 1. Crear Empresa y Sucursal dedicadas para la prueba
        HttpResponse<String> empRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/empresas"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"nombre\":\"Consorcio RF10 S.A.\",\"siglas\":\"CRF10\",\"ruc\":\"155900111\",\"dv\":\"33\",\"direccionSedeCentral\":\"Las Tablas\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, empRes.statusCode());
        String empId = String.valueOf(JSON.fromJson(empRes.body(), Map.class).get("id"));

        HttpResponse<String> sucRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/sucursales"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"empresaId\":\"" + empId + "\",\"nombreSede\":\"Sede Chitré RF10\",\"codigoCentro\":\"RF10-01\",\"provincia\":\"Herrera\",\"direccion\":\"Chitré\",\"telefono\":\"996-0000\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, sucRes.statusCode());
        String sucId = String.valueOf(JSON.fromJson(sucRes.body(), Map.class).get("id"));

        // 2. Crear Cliente JURIDICO vinculado a la Empresa y Sucursal
        HttpResponse<String> createRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "tipoCliente":"JURIDICO",
                                  "empresaId":"%s",
                                  "sucursalId":"%s",
                                  "identificacion":"155900111-2-2026",
                                  "digitoVerificador":"33",
                                  "nombreORazonSocial":"Consorcio Vial Azuero S.A.",
                                  "correoElectronico":"obras@consorcioazuero.pa"
                                }
                                """.formatted(empId, sucId)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, createRes.statusCode(), "Respuesta inesperada: " + createRes.body());
        Map<?, ?> created = JSON.fromJson(createRes.body(), Map.class);
        String cliId = String.valueOf(created.get("id"));
        assertEquals(empId, created.get("empresaId"));
        assertEquals(sucId, created.get("sucursalId"));

        // 3. Verificar persistencia al consultar por ID
        HttpResponse<String> getRes = HTTP.send(
                HttpRequest.newBuilder()
                        .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes/" + cliId))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getRes.statusCode());
        Map<?, ?> fetched = JSON.fromJson(getRes.body(), Map.class);
        assertEquals(empId, fetched.get("empresaId"));
        assertEquals(sucId, fetched.get("sucursalId"));
        // RF-11: Verificar que el record Cliente ya no incluye sedeInstitucional ni fax
        assertFalse(fetched.containsKey("sedeInstitucional"), "RF-11: Cliente no debe incluir sedeInstitucional");
        assertFalse(fetched.containsKey("fax"), "RF-11: Cliente no debe incluir fax");

        // 4. Limpiar datos creados por la prueba
        assertEquals(200, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes/" + cliId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(200, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/sucursales/" + sucId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(200, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/empresas/" + empId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    @Test
    @DisplayName("SASEIP-9 (RF-15): Repositorios y endpoints CRUD de CategoriaEnsayo y NormaEnsayo con integridad referencial")
    public void testCategoriaEnsayoYNormaEnsayoCrudRf15() throws Exception {
        // 1. Listar categorías semilla precargadas
        HttpResponse<String> listCats = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/categorias-ensayo")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, listCats.statusCode());
        assertTrue(listCats.body().contains("CONCRETO") && listCats.body().contains("PERCOLACION"),
                "Debe incluir las categorías semilla LSEMA");

        // 2. Permisos administrativos: recepción recibe 403 al crear categoría; admin recibe 201
        HttpResponse<String> forbCat = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/categorias-ensayo"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"codigo\":\"ASFALTO\",\"descripcion\":\"Ensayos de Asfalto\",\"activo\":true}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(403, forbCat.statusCode());

        HttpResponse<String> createCat = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/categorias-ensayo"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"codigo\":\"asfalto\",\"descripcion\":\"Ensayos de Asfalto\",\"activo\":true}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, createCat.statusCode(), "Respuesta inesperada: " + createCat.body());
        Map<?, ?> cat = JSON.fromJson(createCat.body(), Map.class);
        String catId = String.valueOf(cat.get("id"));
        assertEquals("ASFALTO", cat.get("codigo"));

        // 3. Consultar y actualizar categoría
        HttpResponse<String> getCat = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/categorias-ensayo/" + catId)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getCat.statusCode());

        HttpResponse<String> updCat = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/categorias-ensayo/" + catId))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString("{\"codigo\":\"ASFALTO\",\"descripcion\":\"Asfalto y Pavimentos\",\"activo\":true}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, updCat.statusCode());
        assertTrue(updCat.body().contains("Asfalto y Pavimentos"));

        // 4. Crear norma vinculada a la nueva categoría y verificar enriquecimiento de categoriaDescripcion
        HttpResponse<String> createNorma = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/normas"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "categoria":"ASFALTO",
                                  "codigoNorma":"ASTM D6927",
                                  "descripcion":"Estabilidad y Flujo Marshall",
                                  "precioUnitario":125.50,
                                  "activo":true
                                }
                                """))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, createNorma.statusCode(), "Respuesta inesperada: " + createNorma.body());
        Map<?, ?> norma = JSON.fromJson(createNorma.body(), Map.class);
        String normaId = String.valueOf(norma.get("id"));
        assertEquals("ASFALTO", norma.get("categoria"));
        assertEquals("Asfalto y Pavimentos", norma.get("categoriaDescripcion"));

        // 5. GET /api/v1/normas/{id}
        HttpResponse<String> getNorma = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/normas/" + normaId)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getNorma.statusCode());
        assertTrue(getNorma.body().contains("ASTM D6927"));

        // 6. Integridad referencial: no se debe eliminar categoría mientras existan normas asociadas
        HttpResponse<String> blockedDelCat = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/categorias-ensayo/" + catId))
                        .header("Authorization", "Bearer " + adminToken).DELETE().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, blockedDelCat.statusCode());

        // 7. Actualizar y eliminar la norma; luego eliminar la categoría limpia
        HttpResponse<String> updNorma = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/normas/" + normaId))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "categoria":"ASFALTO",
                                  "codigoNorma":"ASTM D6927",
                                  "descripcion":"Ensayo Marshall Actualizado",
                                  "precioUnitario":135.00,
                                  "activo":true
                                }
                                """))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, updNorma.statusCode());
        assertTrue(updNorma.body().contains("Ensayo Marshall Actualizado"));

        assertEquals(200, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/normas/" + normaId))
                .header("Authorization", "Bearer " + adminToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(200, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/categorias-ensayo/" + catId))
                .header("Authorization", "Bearer " + adminToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());

        // 8. Swagger-UI debe exponer /api/v1/categorias-ensayo y /api/v1/normas
        HttpResponse<String> swg = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/swagger-ui")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, swg.statusCode());
        assertTrue(swg.body().contains("/api/v1/categorias-ensayo"));
        assertTrue(swg.body().contains("/api/v1/normas"));

        // 9. RF-19: Perfil de usuario autenticado (/api/v1/usuario/actual) devuelve nombreCompleto
        HttpResponse<String> meAdmin = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/usuario/actual"))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, meAdmin.statusCode());
        assertTrue(meAdmin.body().contains("Administrador SASEIP"),
                "RF-19: /api/v1/usuario/actual debe retornar el nombre completo del administrador");

        HttpResponse<String> meRec = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/usuario/actual"))
                        .header("Authorization", "Bearer " + recepcionToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, meRec.statusCode());
        assertTrue(meRec.body().contains("Cindy Santamaría"),
                "RF-19: /api/v1/usuario/actual debe retornar el nombre completo del operador autenticado");
    }

    @Test
    @DisplayName("SASEIP-10 (RF-14): Validación de unicidad en Sucursal, Cliente, Empresa, Técnico y División Territorial")
    public void testUniquenessConstraintsRf14() throws Exception {
        String tag = String.valueOf(System.currentTimeMillis() % 100000);

        // Accion-2: Empresa no permite RUC duplicado
        String rucTest = "15588" + tag + "-2-2026";
        HttpResponse<String> empOk = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/empresas"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"nombre\":\"Empresa RF14\",\"siglas\":\"ERF14\",\"ruc\":\"" + rucTest + "\",\"dv\":\"11\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, empOk.statusCode());
        String empId = String.valueOf(JSON.fromJson(empOk.body(), Map.class).get("id"));

        HttpResponse<String> dupEmp = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/empresas"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"nombre\":\"Empresa Duplicada\",\"siglas\":\"EDUP\",\"ruc\":\"" + rucTest + "\",\"dv\":\"11\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, dupEmp.statusCode(), "RF-14 Accion-2: Debe rechazar empresa con RUC repetido");
        assertTrue(dupEmp.body().contains("RUC"));

        // Accion-0: Sucursal no permite código repetido
        String codSuc = "RF14-SUC-" + tag;
        HttpResponse<String> sucOk = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/sucursales"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"empresaId\":\"" + empId + "\",\"nombreSede\":\"Sede RF14\",\"codigoCentro\":\"" + codSuc + "\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, sucOk.statusCode());
        String sucId = String.valueOf(JSON.fromJson(sucOk.body(), Map.class).get("id"));

        HttpResponse<String> dupSuc = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/sucursales"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"empresaId\":\"" + empId + "\",\"nombreSede\":\"Otra Sede\",\"codigoCentro\":\"" + codSuc + "\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, dupSuc.statusCode(), "RF-14 Accion-0: Debe rechazar sucursal con código repetido");
        assertTrue(dupSuc.body().contains("código"));

        // Accion-1: Cliente no permite cédula/RUC duplicado
        String identCli = "7-799-" + String.format("%04d", Integer.parseInt(tag) % 10000);
        HttpResponse<String> cliOk = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"tipoCliente":"NATURAL","identificacion":"%s","digitoVerificador":"0",
                                 "nombreORazonSocial":"Carlos","apellido":"RF14","correoElectronico":"rf14@utp.pa"}
                                """.formatted(identCli)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, cliOk.statusCode());
        String cliId = String.valueOf(JSON.fromJson(cliOk.body(), Map.class).get("id"));

        HttpResponse<String> dupCli = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"tipoCliente":"NATURAL","identificacion":"%s","digitoVerificador":"0",
                                 "nombreORazonSocial":"Otro","apellido":"Dup","correoElectronico":"dup@utp.pa"}
                                """.formatted(identCli)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, dupCli.statusCode(), "RF-14 Accion-1: Debe rechazar cliente con Cédula/RUC repetido");
        assertTrue(dupCli.body().contains("Cédula/RUC"));

        // Accion-3: Técnico no permite cédula duplicada
        String cedTec = "6-788-" + String.format("%04d", Integer.parseInt(tag) % 10000);
        String tecId = "TEC-RF14-" + tag;
        HttpResponse<String> tecOk = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/tecnicos"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"id":"%s","sucursalId":"UTP-AZUERO","cedula":"%s",
                                 "nombreCompleto":"Técnico RF14","cargo":"Analista","esConductor":false,"esAyudante":false,"activo":true}
                                """.formatted(tecId, cedTec)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertTrue(tecOk.statusCode() == 200 || tecOk.statusCode() == 201);

        HttpResponse<String> dupTec = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/tecnicos"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"id":"TEC-DUP-%s","sucursalId":"UTP-AZUERO","cedula":"%s",
                                 "nombreCompleto":"Duplicado","cargo":"Analista","esConductor":false,"esAyudante":false,"activo":true}
                                """.formatted(tag, cedTec)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertTrue(dupTec.statusCode() >= 400, "RF-14 Accion-3: Debe rechazar técnico con cédula repetida");

        // Acciones 4..7: País, Provincia, Distrito y Corregimiento no permiten ID duplicado
        String paisId = "PAIS-RF14-" + tag;
        String provId = "PROV-RF14-" + tag;
        String distId = "DIST-RF14-" + tag;
        String corrId = "CORR-RF14-" + tag;

        assertEquals(201, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises"))
                .header("Authorization", "Bearer " + recepcionToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"id\":\"" + paisId + "\",\"codigoIso\":\"R" + (Integer.parseInt(tag) % 90 + 10) + "\",\"nombre\":\"País RF14\",\"codigoTelefonico\":\"+599\",\"activo\":true}"))
                .build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        HttpResponse<String> dupPais = HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises"))
                .header("Authorization", "Bearer " + recepcionToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"id\":\"" + paisId + "\",\"codigoIso\":\"XX\",\"nombre\":\"Dup\",\"codigoTelefonico\":\"+999\",\"activo\":true}"))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(400, dupPais.statusCode(), "RF-14 Accion-4: Debe rechazar país con ID repetido");
        assertTrue(dupPais.body().contains("ID"));

        assertEquals(201, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/provincias"))
                .header("Authorization", "Bearer " + recepcionToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"id\":\"" + provId + "\",\"paisId\":\"" + paisId + "\",\"codigo\":\"91\",\"nombre\":\"Prov RF14\",\"activo\":true}"))
                .build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        HttpResponse<String> dupProv = HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/provincias"))
                .header("Authorization", "Bearer " + recepcionToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"id\":\"" + provId + "\",\"paisId\":\"" + paisId + "\",\"codigo\":\"92\",\"nombre\":\"Dup Prov\",\"activo\":true}"))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(400, dupProv.statusCode(), "RF-14 Accion-5: Debe rechazar provincia con ID repetido");
        assertTrue(dupProv.body().contains("ID"));

        assertEquals(201, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/distritos"))
                .header("Authorization", "Bearer " + recepcionToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"id\":\"" + distId + "\",\"provinciaId\":\"" + provId + "\",\"codigo\":\"9101\",\"nombre\":\"Dist RF14\",\"activo\":true}"))
                .build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        HttpResponse<String> dupDist = HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/distritos"))
                .header("Authorization", "Bearer " + recepcionToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"id\":\"" + distId + "\",\"provinciaId\":\"" + provId + "\",\"codigo\":\"9102\",\"nombre\":\"Dup Dist\",\"activo\":true}"))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(400, dupDist.statusCode(), "RF-14 Accion-6: Debe rechazar distrito con ID repetido");
        assertTrue(dupDist.body().contains("ID"));

        assertEquals(201, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/corregimientos"))
                .header("Authorization", "Bearer " + recepcionToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"id\":\"" + corrId + "\",\"distritoId\":\"" + distId + "\",\"codigo\":\"910101\",\"nombre\":\"Corr RF14\",\"activo\":true}"))
                .build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        HttpResponse<String> dupCorr = HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/corregimientos"))
                .header("Authorization", "Bearer " + recepcionToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"id\":\"" + corrId + "\",\"distritoId\":\"" + distId + "\",\"codigo\":\"910102\",\"nombre\":\"Dup Corr\",\"activo\":true}"))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(400, dupCorr.statusCode(), "RF-14 Accion-7: Debe rechazar corregimiento con ID repetido");
        assertTrue(dupCorr.body().contains("ID"));

        // Limpiar datos temporales creados por la prueba
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/corregimientos/" + corrId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/distritos/" + distId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/provincias/" + provId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises/" + paisId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/tecnicos/" + tecId))
                .header("Authorization", "Bearer " + adminToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes/" + cliId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/sucursales/" + sucId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/empresas/" + empId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    @DisplayName("SASEIP-11 (RF-20): CRUD completo, unicidad y Swagger-UI para record Acuerdo con Cliente embebido")
    public void testAcuerdoCrudRf20() throws Exception {
        String tag = String.valueOf(System.currentTimeMillis() % 100000);
        // 1. Crear Cliente dedicado para el acuerdo
        HttpResponse<String> cliRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"tipoCliente":"JURIDICO","identificacion":"15577%s-2-2026","digitoVerificador":"44",
                                 "nombreORazonSocial":"Constructora Acuerdo RF20 S.A.","correoElectronico":"acuerdos@rf20.pa"}
                                """.formatted(tag)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, cliRes.statusCode());
        String cliId = String.valueOf(JSON.fromJson(cliRes.body(), Map.class).get("id"));

        // 2. Crear Acuerdo con Cliente, monto, fechainicio y fechafin
        String codAcuerdo = "ACU-RF20-" + tag;
        HttpResponse<String> createRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/acuerdos"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "acuerdo":"%s",
                                  "clienteId":"%s",
                                  "descripcion":"Convenio anual de ensayos de suelos y concreto",
                                  "monto":12500.50,
                                  "fechainicio":"2026-01-01",
                                  "fechafin":"2026-12-31"
                                }
                                """.formatted(codAcuerdo, cliId)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, createRes.statusCode(), "Respuesta inesperada: " + createRes.body());
        Map<?, ?> created = JSON.fromJson(createRes.body(), Map.class);
        String acuerdoId = String.valueOf(created.get("id"));
        assertEquals(codAcuerdo, created.get("acuerdo"));
        assertEquals(12500.5, ((Number) created.get("monto")).doubleValue());
        assertEquals("2026-01-01", created.get("fechainicio"));
        assertEquals("2026-12-31", created.get("fechafin"));
        assertTrue(createRes.body().contains("Constructora Acuerdo RF20 S.A."),
                "El acuerdo debe embeber el objeto Cliente");

        // 3. Rechazar duplicado de código de acuerdo y fechas inválidas (fechafin < fechainicio)
        HttpResponse<String> dupRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/acuerdos"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"acuerdo":"%s","clienteId":"%s","descripcion":"Dup","monto":100,"fechainicio":"2026-01-01","fechafin":"2026-12-31"}
                                """.formatted(codAcuerdo, cliId)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, dupRes.statusCode());

        HttpResponse<String> badDates = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/acuerdos"))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"acuerdo":"ACU-BAD-%s","clienteId":"%s","descripcion":"Fechas invertidas","monto":100,"fechainicio":"2026-12-31","fechafin":"2026-01-01"}
                                """.formatted(tag, cliId)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, badDates.statusCode());

        // 4. Listar por cliente, obtener por ID y actualizar
        HttpResponse<String> listRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/acuerdos?clienteId=" + cliId))
                        .header("Authorization", "Bearer " + recepcionToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, listRes.statusCode());
        assertTrue(listRes.body().contains(codAcuerdo));

        HttpResponse<String> updRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/acuerdos/" + acuerdoId))
                        .header("Authorization", "Bearer " + recepcionToken)
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString("""
                                {"acuerdo":"%s","clienteId":"%s","descripcion":"Convenio ampliado 2027","monto":18000.00,"fechainicio":"2026-01-01","fechafin":"2027-12-31"}
                                """.formatted(codAcuerdo, cliId)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, updRes.statusCode());
        assertTrue(updRes.body().contains("Convenio ampliado 2027"));

        // 5. Swagger-UI debe exponer /api/v1/acuerdos
        HttpResponse<String> swg = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/swagger-ui")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, swg.statusCode());
        assertTrue(swg.body().contains("/api/v1/acuerdos"));

        // 6. Eliminar acuerdo y cliente de prueba
        assertEquals(200, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/acuerdos/" + acuerdoId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(200, HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes/" + cliId))
                .header("Authorization", "Bearer " + recepcionToken).DELETE().build(), HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    @Test
    @DisplayName("SASEIP-12 (RF-22): Institution/Campus/Departament, Usuarios multi-departamento y secuencias independientes por Departament")
    public void testInstitutionCampusDepartamentAndPerDeptSequencesRf22() throws Exception {
        String tag = String.valueOf(System.currentTimeMillis() % 100000);

        // 1. Verificar endpoints públicos GET para cascada de Login (/institutions, /campuses, /departaments)
        HttpResponse<String> pubInst = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/institutions")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, pubInst.statusCode());
        assertTrue(pubInst.body().contains("UTP"));

        HttpResponse<String> pubCamp = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/campuses?institutionId=INST-UTP")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, pubCamp.statusCode());
        assertTrue(pubCamp.body().contains("Azuero") && pubCamp.body().contains("Veraguas"));

        HttpResponse<String> pubDept = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/departaments")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, pubDept.statusCode());
        assertTrue(pubDept.body().contains("LSEMA")
                && pubDept.body().contains("TALLER DE PRODUCCION")
                && pubDept.body().contains("FATLAB"));

        // 2. Crear Institución, 2 Campus y 2 Departamentos nuevos para probar secuencias 100% independientes
        HttpResponse<String> instRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/institutions"))
                        .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"code":"UTP%s","name":"UTP Test %s","ruc":"8-NT-%s","dv":"11","address":"Panama","active":true}
                                """.formatted(tag, tag, tag)))
                        .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(201, instRes.statusCode(), instRes.body());
        String instId = String.valueOf(JSON.fromJson(instRes.body(), Map.class).get("id"));

        HttpResponse<String> campARes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/campuses"))
                        .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"institutionId":"%s","code":"AZ%s","name":"Azuero %s","province":"Los Santos","active":true}
                                """.formatted(instId, tag, tag)))
                        .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(201, campARes.statusCode());
        String campAId = String.valueOf(JSON.fromJson(campARes.body(), Map.class).get("id"));

        HttpResponse<String> campBRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/campuses"))
                        .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"institutionId":"%s","code":"VG%s","name":"Veraguas %s","province":"Veraguas","active":true}
                                """.formatted(instId, tag, tag)))
                        .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(201, campBRes.statusCode());
        String campBId = String.valueOf(JSON.fromJson(campBRes.body(), Map.class).get("id"));

        HttpResponse<String> deptARes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/departaments"))
                        .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"institutionId":"%s","campusId":"%s","code":"FAT_AZ_%s","name":"FATLAB Azuero","description":"Fablab Azuero","active":true}
                                """.formatted(instId, campAId, tag)))
                        .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(201, deptARes.statusCode());
        String deptAId = String.valueOf(JSON.fromJson(deptARes.body(), Map.class).get("id"));

        HttpResponse<String> deptBRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/departaments"))
                        .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"institutionId":"%s","campusId":"%s","code":"FAT_VG_%s","name":"FATLAB Veraguas","description":"Fablab Veraguas","active":true}
                                """.formatted(instId, campBId, tag)))
                        .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(201, deptBRes.statusCode());
        String deptBId = String.valueOf(JSON.fromJson(deptBRes.body(), Map.class).get("id"));

        // 3. Crear usuario multi-campus / multi-departamento en /api/v1/usuarios
        HttpResponse<String> usrRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/usuarios"))
                        .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "username":"multi.rf22.%s",
                                  "fullName":"María MultiCampus",
                                  "password":"rf22pass",
                                  "email":"maria.%s@utp.ac.pa",
                                  "roles":["SECRETARIA_RECEPCION","TECNICO_ANALISTA"],
                                  "departamentIds":["%s","%s"],
                                  "active":true
                                }
                                """.formatted(tag, tag, deptAId, deptBId)))
                        .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(201, usrRes.statusCode(), usrRes.body());
        Map<?, ?> usrMap = JSON.fromJson(usrRes.body(), Map.class);
        String usrId = String.valueOf(usrMap.get("id"));
        assertTrue(usrRes.body().contains(campAId) && usrRes.body().contains(campBId),
                "Debe derivar y guardar ambos campus asignados al usuario multi-departamento");
        assertTrue(usrRes.body().contains(deptAId) && usrRes.body().contains(deptBId));

        // 4. Crear Cliente y verificar secuencias independientes en Proyecto, Cotización, Orden y Factura por Departament
        HttpResponse<String> cliRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/clientes"))
                        .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"tipoCliente":"JURIDICO","identificacion":"15599%s-2-2026","digitoVerificador":"99",
                                 "nombreORazonSocial":"Cliente RF22 S.A.","correoElectronico":"rf22@cliente.pa"}
                                """.formatted(tag)))
                        .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(201, cliRes.statusCode());
        String cliId = String.valueOf(JSON.fromJson(cliRes.body(), Map.class).get("id"));

        // Dos proyectos en Dept A -> secuencias 1 y 2; Primer proyecto en Dept B -> secuencia 1 (independiente!)
        Map<?, ?> pryA1 = JSON.fromJson(HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/proyectos"))
                .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"clienteId":"%s","departamentId":"%s","nombreProyecto":"Proyecto A1","direccionUbicacion":"Azuero","email":"a1@utp.pa"}
                        """.formatted(cliId, deptAId))).build(), HttpResponse.BodyHandlers.ofString()).body(), Map.class);
        Map<?, ?> pryA2 = JSON.fromJson(HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/proyectos"))
                .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"clienteId":"%s","departamentId":"%s","nombreProyecto":"Proyecto A2","direccionUbicacion":"Azuero","email":"a2@utp.pa"}
                        """.formatted(cliId, deptAId))).build(), HttpResponse.BodyHandlers.ofString()).body(), Map.class);
        Map<?, ?> pryB1 = JSON.fromJson(HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/proyectos"))
                .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"clienteId":"%s","departamentId":"%s","nombreProyecto":"Proyecto B1","direccionUbicacion":"Veraguas","email":"b1@utp.pa"}
                        """.formatted(cliId, deptBId))).build(), HttpResponse.BodyHandlers.ofString()).body(), Map.class);

        assertEquals(1L, ((Number) pryA1.get("numeroSecuencial")).longValue());
        assertEquals(2L, ((Number) pryA2.get("numeroSecuencial")).longValue());
        assertEquals(1L, ((Number) pryB1.get("numeroSecuencial")).longValue(), "Dept B debe iniciar su propia secuencia de Proyecto en 1");
        assertEquals(deptAId, pryA1.get("departamentId"));
        assertEquals(deptBId, pryB1.get("departamentId"));

        // Cotizaciones independientes por departamento: Dept A -> #1, Dept B -> #1
        String itemJson = "[{\"normaEnsayoId\":\"NRM-C39\",\"codigoNorma\":\"ASTM C39\",\"descripcion\":\"Ensayo RF22\",\"cantidad\":2,\"precioUnitario\":50.0}]";
        Map<?, ?> cotA1 = JSON.fromJson(HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/cotizaciones"))
                .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"clienteId":"%s","proyectoId":"%s","departamentId":"%s","categoriaEnsayo":"CONCRETO","items":%s}
                        """.formatted(cliId, pryA1.get("id"), deptAId, itemJson))).build(), HttpResponse.BodyHandlers.ofString()).body(), Map.class);
        Map<?, ?> cotB1 = JSON.fromJson(HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/cotizaciones"))
                .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"clienteId":"%s","proyectoId":"%s","departamentId":"%s","categoriaEnsayo":"CONCRETO","items":%s}
                        """.formatted(cliId, pryB1.get("id"), deptBId, itemJson))).build(), HttpResponse.BodyHandlers.ofString()).body(), Map.class);
        assertEquals(1L, ((Number) cotA1.get("numeroCotizacion")).longValue());
        assertEquals(1L, ((Number) cotB1.get("numeroCotizacion")).longValue(), "Dept B debe iniciar su propia secuencia de Cotización en 1");

        // Órdenes de Trabajo independientes por departamento: Dept A -> #1, Dept B -> #1
        Map<?, ?> ordA1 = JSON.fromJson(HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/ordenes"))
                .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"cotizacionId":"%s","departamentId":"%s","tipoServicio":"EXTERNA","modalidadPago":"CREDITO"}
                        """.formatted(cotA1.get("id"), deptAId))).build(), HttpResponse.BodyHandlers.ofString()).body(), Map.class);
        Map<?, ?> ordB1 = JSON.fromJson(HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/ordenes"))
                .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"cotizacionId":"%s","departamentId":"%s","tipoServicio":"EXTERNA","modalidadPago":"CREDITO"}
                        """.formatted(cotB1.get("id"), deptBId))).build(), HttpResponse.BodyHandlers.ofString()).body(), Map.class);
        assertEquals(1L, ((Number) ordA1.get("numeroOrden")).longValue());
        assertEquals(1L, ((Number) ordB1.get("numeroOrden")).longValue(), "Dept B debe iniciar su propia secuencia de Orden en 1");

        // Facturas independientes por departamento: Dept A -> #1, Dept B -> #1
        Map<?, ?> facA1 = JSON.fromJson(HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/facturas"))
                .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"ordenTrabajoId":"%s","departamentId":"%s","cargoTransporte":10.0}
                        """.formatted(ordA1.get("id"), deptAId))).build(), HttpResponse.BodyHandlers.ofString()).body(), Map.class);
        Map<?, ?> facB1 = JSON.fromJson(HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/facturas"))
                .header("Authorization", "Bearer " + adminToken).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"ordenTrabajoId":"%s","departamentId":"%s","cargoTransporte":15.0}
                        """.formatted(ordB1.get("id"), deptBId))).build(), HttpResponse.BodyHandlers.ofString()).body(), Map.class);
        assertEquals(1L, ((Number) facA1.get("numeroFacturaFiscal")).longValue());
        assertEquals(1L, ((Number) facB1.get("numeroFacturaFiscal")).longValue(), "Dept B debe iniciar su propia secuencia de Factura en 1");

        // Filtrado por departamentId aísla correctamente los registros de Dept A vs Dept B
        HttpResponse<String> listPryB = HTTP.send(HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + "/api/v1/proyectos?departamentId=" + deptBId))
                .header("Authorization", "Bearer " + adminToken).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertTrue(listPryB.body().contains("Proyecto B1") && !listPryB.body().contains("Proyecto A1"));

        // 5. Swagger-UI debe documentar /institutions, /campuses, /departaments y /usuarios
        HttpResponse<String> swg = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/swagger-ui")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, swg.statusCode());
        assertTrue(swg.body().contains("/api/v1/institutions")
                && swg.body().contains("/api/v1/campuses")
                && swg.body().contains("/api/v1/departaments")
                && swg.body().contains("/api/v1/usuarios"));

        // Limpieza
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/usuarios/" + usrId))
                .header("Authorization", "Bearer " + adminToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/departaments/" + deptAId))
                .header("Authorization", "Bearer " + adminToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/departaments/" + deptBId))
                .header("Authorization", "Bearer " + adminToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/campuses/" + campAId))
                .header("Authorization", "Bearer " + adminToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/campuses/" + campBId))
                .header("Authorization", "Bearer " + adminToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/institutions/" + instId))
                .header("Authorization", "Bearer " + adminToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    @DisplayName("RF-26: Gestión granular de permisos por rol (Menús, Submenús, Formularios CRUD y jerarquía estricta)")
    public void testGestionGranularPermisosPorRol() throws Exception {
        // 1. Autenticar usuario VISITANTE semilla
        String visitanteToken = login("visitante", "visita2025");
        assertNotNull(visitanteToken);

        // 2. Consultar catálogo de roles, menús, submenús y formularios
        HttpResponse<String> catRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/catalogo"))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, catRes.statusCode());
        assertTrue(catRes.body().contains("MENU_OPERACION_LSEMA"));
        assertTrue(catRes.body().contains("ADMINISTRADOR"));
        assertTrue(catRes.body().contains("VISITANTE"));
        assertTrue(catRes.body().contains("STRICT_CASCADE"));

        // 3. Permisos efectivos por defecto de VISITANTE: MENU_OPERACION_LSEMA denegado, MENU_GEOGRAFIA solo lectura
        HttpResponse<String> effVisit1 = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/efectivos"))
                        .header("Authorization", "Bearer " + visitanteToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, effVisit1.statusCode());
        Map<?, ?> effMap1 = JSON.fromJson(effVisit1.body(), Map.class);
        Map<?, ?> menuAcc1 = io.jettra.saseip.back.util.DomainMapper.asMap(effMap1.get("menuAccess"));
        Map<?, ?> formPerms1 = io.jettra.saseip.back.util.DomainMapper.asMap(effMap1.get("formPermissions"));
        assertEquals(false, menuAcc1.get("MENU_OPERACION_LSEMA"), "VISITANTE debe tener MENU_OPERACION_LSEMA denegado por defecto");
        assertEquals(true, menuAcc1.get("MENU_GEOGRAFIA"), "VISITANTE debe tener MENU_GEOGRAFIA permitido por defecto");
        Map<?, ?> cliPerm1 = io.jettra.saseip.back.util.DomainMapper.asMap(formPerms1.get("clientes"));
        assertEquals(false, cliPerm1.get("canRead"), "Al estar MENU_OPERACION_LSEMA denegado, clientes debe quedar denegado en cascada");
        Map<?, ?> paisPerm1 = io.jettra.saseip.back.util.DomainMapper.asMap(formPerms1.get("paises"));
        assertEquals(true, paisPerm1.get("canRead"), "paises debe ser legible para VISITANTE");
        assertEquals(false, paisPerm1.get("canCreate"), "paises debe ser solo lectura (sin crear)");
        assertEquals(false, paisPerm1.get("canEdit"), "paises debe ser solo lectura (sin editar)");
        assertEquals(false, paisPerm1.get("canDelete"), "paises debe ser solo lectura (sin eliminar)");

        // 4. Un usuario no-ADMIN (VISITANTE o SECRETARIA) recibe 403 al intentar modificar la matriz
        HttpResponse<String> forbiddenPut = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/roles/VISITANTE"))
                        .header("Authorization", "Bearer " + visitanteToken)
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString("{\"menus\":[],\"submenus\":[],\"forms\":[]}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(403, forbiddenPut.statusCode(), "Solo ADMINISTRADOR puede guardar la matriz de permisos");

        // 5. ADMIN actualiza en lote los permisos de VISITANTE:
        //    - Intenta activar canCreate/canEdit/canDelete con canRead=false en 'provincias' -> backend debe forzar todos a false
        //    - Habilita MENU_OPERACION_LSEMA=true, SUBMENU_CLIENTES=true y 'clientes' con canRead=true, canCreate=true
        //    - Deja MENU_ORGANIZACION=false aunque 'institutions' venga con canRead=true -> cascada estricta debe denegarlo
        String batchPayload = """
                {
                  "menus": [
                    {"menuCode":"MENU_ORGANIZACION","menuAccess":false},
                    {"menuCode":"MENU_OPERACION_LSEMA","menuAccess":true},
                    {"menuCode":"MENU_GEOGRAFIA","menuAccess":true},
                    {"menuCode":"MENU_CENTRO_EI","menuAccess":true},
                    {"menuCode":"MENU_INFORMES","menuAccess":true},
                    {"menuCode":"MENU_BACKEND","menuAccess":false}
                  ],
                  "submenus": [
                    {"submenuCode":"SUBMENU_INSTITUTIONS","menuCode":"MENU_ORGANIZACION","submenuAccess":true},
                    {"submenuCode":"SUBMENU_CLIENTES","menuCode":"MENU_OPERACION_LSEMA","submenuAccess":true},
                    {"submenuCode":"SUBMENU_PROYECTOS","menuCode":"MENU_OPERACION_LSEMA","submenuAccess":false},
                    {"submenuCode":"SUBMENU_PAISES","menuCode":"MENU_GEOGRAFIA","submenuAccess":true},
                    {"submenuCode":"SUBMENU_PROVINCIAS","menuCode":"MENU_GEOGRAFIA","submenuAccess":true}
                  ],
                  "forms": [
                    {"formCode":"institutions","canRead":true,"canCreate":true,"canEdit":true,"canDelete":true},
                    {"formCode":"clientes","canRead":true,"canCreate":true,"canEdit":false,"canDelete":false},
                    {"formCode":"proyectos","canRead":true,"canCreate":true,"canEdit":true,"canDelete":true},
                    {"formCode":"paises","canRead":true,"canCreate":false,"canEdit":false,"canDelete":false},
                    {"formCode":"provincias","canRead":false,"canCreate":true,"canEdit":true,"canDelete":true}
                  ]
                }
                """;
        HttpResponse<String> saveRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/roles/VISITANTE"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(batchPayload))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, saveRes.statusCode(), "Error guardando permisos: " + saveRes.body());

        // 6. Verificar reflejo inmediato en GET /api/v1/permisos/efectivos para VISITANTE
        HttpResponse<String> effVisit2 = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/efectivos"))
                        .header("Authorization", "Bearer " + visitanteToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, effVisit2.statusCode());
        Map<?, ?> effMap2 = JSON.fromJson(effVisit2.body(), Map.class);
        Map<?, ?> formPerms2 = io.jettra.saseip.back.util.DomainMapper.asMap(effMap2.get("formPermissions"));
        Map<?, ?> cliPerm2 = io.jettra.saseip.back.util.DomainMapper.asMap(formPerms2.get("clientes"));
        assertEquals(true, cliPerm2.get("canRead"));
        assertEquals(true, cliPerm2.get("canCreate"));
        assertEquals(false, cliPerm2.get("canEdit"));
        assertEquals(false, cliPerm2.get("canDelete"));

        // Regla: sin Lectura no permite Crear/Editar/Eliminar
        Map<?, ?> provPerm2 = io.jettra.saseip.back.util.DomainMapper.asMap(formPerms2.get("provincias"));
        assertEquals(false, provPerm2.get("canRead"));
        assertEquals(false, provPerm2.get("canCreate"), "Sin lectura no debe permitir crear");
        assertEquals(false, provPerm2.get("canEdit"), "Sin lectura no debe permitir editar");
        assertEquals(false, provPerm2.get("canDelete"), "Sin lectura no debe permitir eliminar");

        // Regla: menú padre denegado bloquea formularios hijos en cascada
        Map<?, ?> instPerm2 = io.jettra.saseip.back.util.DomainMapper.asMap(formPerms2.get("institutions"));
        assertEquals(false, instPerm2.get("canRead"), "Menú padre MENU_ORGANIZACION denegado debe bloquear institutions");
        assertEquals(false, instPerm2.get("canCreate"));

        // Regla: submenú denegado bloquea formulario hijo
        Map<?, ?> pryPerm2 = io.jettra.saseip.back.util.DomainMapper.asMap(formPerms2.get("proyectos"));
        assertEquals(false, pryPerm2.get("canRead"), "Submenú SUBMENU_PROYECTOS denegado debe bloquear proyectos");

        // 7. Verificar documentación en Swagger-UI
        HttpResponse<String> swg = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/swagger-ui")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, swg.statusCode());
        assertTrue(swg.body().contains("/api/v1/permisos/catalogo"));
        assertTrue(swg.body().contains("/api/v1/permisos/efectivos"));
    }

    @Test
    @DisplayName("RF-25: Records (RolRecord, MenuPermisoRecord, PermisoRolRecord, MatrizPermisosResponse), validación 404/400 y endpoints /api/v1/permisos/rol/{rolId}")
    public void testPermisosRf25RecordsAndEndpoints() throws Exception {
        // 1. Catálogo incluye rolesRecord y catalogo plano ordenado
        HttpResponse<String> catRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/catalogo"))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, catRes.statusCode());
        assertTrue(catRes.body().contains("rolesRecord") && catRes.body().contains("catalogo"));

        // 2. Validar existencia del rolId -> 404 Not Found si no existe, 400 si falta rolId
        HttpResponse<String> notFoundGet = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/rol/ROL_NO_EXISTE"))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(404, notFoundGet.statusCode(), "Consultar un rol inexistente debe retornar 404");

        HttpResponse<String> notFoundPut = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/rol/ROL_NO_EXISTE"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString("{\"permisos\":[]}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(404, notFoundPut.statusCode(), "Guardar permisos para rol inexistente debe retornar 404");

        HttpResponse<String> badPost = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"permisos\":[]}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, badPost.statusCode(), "POST /api/v1/permisos sin rolId debe retornar 400");

        // 3. Crear rol personalizado, guardar con GuardarPermisosRequest (POST /api/v1/permisos) y leer con GET /rol/{rolId}
        String customRol = "AUDITOR_RF25";
        HttpResponse<String> createRole = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/roles"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"codigo":"%s","descripcion":"Auditor externo RF-25","activo":true}
                                """.formatted(customRol)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, createRole.statusCode(), createRole.body());

        HttpResponse<String> postSave = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "rolId":"%s",
                                  "permisos":[
                                    {"recursoId":"clientes","leer":true,"crear":false,"editar":false,"eliminar":false},
                                    {"recursoId":"proyectos","leer":true,"crear":true,"editar":false,"eliminar":false}
                                  ]
                                }
                                """.formatted(customRol)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, postSave.statusCode(), postSave.body());
        assertTrue(postSave.body().contains("\"rolId\":\"" + customRol + "\"") || postSave.body().contains("\"rolId\": \"" + customRol + "\""));

        HttpResponse<String> getRol = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/rol/" + customRol))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, getRol.statusCode());
        assertTrue(getRol.body().contains("permisos") && getRol.body().contains("clientes"));

        // 4. Proteger ADMINISTRADOR frente a borrado y permitir eliminar rol personalizado
        HttpResponse<String> delAdmin = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/rol/ADMINISTRADOR"))
                        .header("Authorization", "Bearer " + adminToken).DELETE().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, delAdmin.statusCode(), "No se deben poder eliminar los permisos de ADMINISTRADOR");

        HttpResponse<String> delCustom = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/rol/" + customRol))
                        .header("Authorization", "Bearer " + adminToken).DELETE().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, delCustom.statusCode(), delCustom.body());
    }

    @Test
    @DisplayName("RF-27: Backup y Restore de Base de Datos JettraStore y selección de rol activo (?activeRole=)")
    public void testBackupRestoreAndActiveRoleRf27() throws Exception {
        String visitanteToken = login("visitante", "visita2025");

        // 1. Seguridad: /api/v1/system/backup sin JWT -> 401; con VISITANTE -> 403; con ADMIN -> 200
        HttpResponse<String> unauthBk = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/system/backup")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(401, unauthBk.statusCode(), "RF-27: Backup sin JWT debe retornar 401");

        HttpResponse<String> visitBk = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/system/backup"))
                        .header("Authorization", "Bearer " + visitanteToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(403, visitBk.statusCode(), "RF-27: Backup con rol VISITANTE debe retornar 403");

        // 2. Crear registro temporal PAIS-BK27, tomar backup completo, eliminarlo y restaurarlo vía POST /api/v1/system/restore
        String bkPaisId = "PAIS-BK27";
        HttpResponse<String> createPais = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"id\":\"" + bkPaisId + "\",\"codigoIso\":\"B7\",\"nombre\":\"Pais Backup RF27\",\"codigoTelefonico\":\"+597\",\"activo\":true}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, createPais.statusCode(), createPais.body());

        HttpResponse<String> exportRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/system/backup?download=true"))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, exportRes.statusCode(), exportRes.body());
        assertTrue(exportRes.headers().firstValue("Content-Disposition").orElse("").contains("attachment"),
                "RF-27: ?download=true debe incluir Content-Disposition attachment");
        assertTrue(exportRes.body().contains("SASEIP_JETTRASTORE_BACKUP"));
        assertTrue(exportRes.body().contains(bkPaisId), "RF-27: El backup exportado debe contener PAIS-BK27");
        Map<?, ?> bkMap = JSON.fromJson(exportRes.body(), Map.class);
        assertTrue(((Number) bkMap.get("totalRecords")).intValue() > 0);

        // Eliminar PAIS-BK27 y verificar 404
        HttpResponse<String> delPais = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises/" + bkPaisId))
                        .header("Authorization", "Bearer " + adminToken).DELETE().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, delPais.statusCode());
        HttpResponse<String> missingPais = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises/" + bkPaisId))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(404, missingPais.statusCode());

        // Restaurar en modo MERGE y verificar que PAIS-BK27 vuelve a existir
        Map<String, Object> restoreReq = new java.util.LinkedHashMap<>();
        restoreReq.put("mode", "MERGE");
        restoreReq.put("buckets", bkMap.get("buckets"));
        HttpResponse<String> restoreRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/system/restore"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(restoreReq)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, restoreRes.statusCode(), restoreRes.body());
        assertTrue(restoreRes.body().contains("\"restored\":true") || restoreRes.body().contains("\"restored\": true"));

        HttpResponse<String> restoredPais = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises/" + bkPaisId))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, restoredPais.statusCode(), "RF-27: PAIS-BK27 debe quedar restaurado tras POST /api/v1/system/restore");
        assertTrue(restoredPais.body().contains("Pais Backup RF27"));

        // Limpiar PAIS-BK27
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises/" + bkPaisId))
                .header("Authorization", "Bearer " + adminToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());

        // 3. RF-27 Accion-1: ?activeRole= en /api/v1/permisos/efectivos para usuario multi-rol (admin tiene ADMINISTRADOR + JEFE_LABORATORIO)
        String multiAdminToken = login("admin", "admin");
        HttpResponse<String> effJefe = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/efectivos?activeRole=JEFE_LABORATORIO"))
                        .header("Authorization", "Bearer " + multiAdminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, effJefe.statusCode(), effJefe.body());
        Map<?, ?> effJefeMap = JSON.fromJson(effJefe.body(), Map.class);
        assertEquals(false, effJefeMap.get("superAdmin"),
                "RF-27: Cuando usuario multi-rol elige activeRole=JEFE_LABORATORIO, superAdmin debe ser false");
        assertEquals("JEFE_LABORATORIO", effJefeMap.get("activeRole"));

        HttpResponse<String> effAdmin = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/efectivos?activeRole=ADMINISTRADOR"))
                        .header("Authorization", "Bearer " + multiAdminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, effAdmin.statusCode(), effAdmin.body());
        Map<?, ?> effAdminMap = JSON.fromJson(effAdmin.body(), Map.class);
        assertEquals(true, effAdminMap.get("superAdmin"),
                "RF-27: Cuando usuario multi-rol elige activeRole=ADMINISTRADOR, superAdmin debe ser true");

        // 4. Swagger-UI expone /api/v1/system/backup y /api/v1/system/restore
        HttpResponse<String> swg = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/swagger-ui")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, swg.statusCode());
        assertTrue(swg.body().contains("/api/v1/system/backup"));
        assertTrue(swg.body().contains("/api/v1/system/restore"));
    }

    @Test
    @DisplayName("RF-29: Asignación de roles por departamento (Institución + Sede + Departamento + Rol), unicidad por departamento y perfil enriquecido")
    public void testUserRoleAssignmentsPerDepartamentRf29() throws Exception {
        String tag = String.valueOf(System.currentTimeMillis() % 100000);
        String uname = "rf29.multi." + tag;

        // 1. Crear usuario con 2 asignaciones válidas en distintos departamentos
        HttpResponse<String> createOk = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/usuarios"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "username": "%s",
                                  "fullName": "Usuario Multi Dept RF29",
                                  "password": "rf29pass",
                                  "email": "%s@utp.ac.pa",
                                  "active": true,
                                  "roleAssignments": [
                                    {"institutionId":"INST-UTP","campusId":"CAMP-AZUERO","departamentId":"DEPT-AZUERO-LSEMA","role":"ADMINISTRADOR"},
                                    {"institutionId":"INST-UTP","campusId":"CAMP-VERAGUAS","departamentId":"DEPT-VERAGUAS-FATLAB","role":"VISITANTE"}
                                  ]
                                }
                                """.formatted(uname, uname)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, createOk.statusCode(), createOk.body());
        Map<?, ?> createdMap = JSON.fromJson(createOk.body(), Map.class);
        String userId = String.valueOf(createdMap.get("id"));
        List<?> persistedAssignments = io.jettra.saseip.back.util.DomainMapper.asList(createdMap.get("roleAssignments"));
        assertEquals(2, persistedAssignments.size(), "RF-29: Debe persistir las 2 asignaciones Institución+Sede+Departamento+Rol");
        assertTrue(createOk.body().contains("DEPT-AZUERO-LSEMA") && createOk.body().contains("DEPT-VERAGUAS-FATLAB"));

        // 2. Regla RF-29: Rechazar 2 roles para el MISMO departamento (400 Bad Request)
        HttpResponse<String> dupDeptRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/usuarios"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {
                                  "username": "rf29.dup.%s",
                                  "fullName": "Usuario Duplicado Dept",
                                  "active": true,
                                  "roleAssignments": [
                                    {"institutionId":"INST-UTP","campusId":"CAMP-AZUERO","departamentId":"DEPT-AZUERO-LSEMA","role":"ADMINISTRADOR"},
                                    {"institutionId":"INST-UTP","campusId":"CAMP-AZUERO","departamentId":"DEPT-AZUERO-LSEMA","role":"JEFE_LABORATORIO"}
                                  ]
                                }
                                """.formatted(tag)))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, dupDeptRes.statusCode(), "RF-29: Debe rechazar más de un rol en el mismo departamento");
        assertTrue(dupDeptRes.body().toLowerCase().contains("un rol por departamento"),
                "RF-29: El mensaje de error debe explicar la unicidad de rol por departamento, recibido: " + dupDeptRes.body());

        // 3. Autenticar el usuario recién creado y verificar GET /api/v1/usuario/actual con etiquetas enriquecidas
        String multiToken = login(uname, "rf29pass");
        HttpResponse<String> meRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/usuario/actual"))
                        .header("Authorization", "Bearer " + multiToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, meRes.statusCode(), meRes.body());
        assertTrue(meRes.body().contains("UTP — Azuero — LSEMA — ADMINISTRADOR"),
                "RF-29: /api/v1/usuario/actual debe devolver etiqueta enriquecida Institución — Sede — Departamento — Rol");
        assertTrue(meRes.body().contains("UTP — Veraguas — FATLAB — VISITANTE"),
                "RF-29: /api/v1/usuario/actual debe devolver la segunda asignación enriquecida");

        // 4. Verificar usuarios semilla: saseip.admin tiene 1 asignación; admin tiene 2 asignaciones
        HttpResponse<String> meSingle = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/usuario/actual"))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, meSingle.statusCode());
        Map<?, ?> singleMap = JSON.fromJson(meSingle.body(), Map.class);
        assertEquals(1, io.jettra.saseip.back.util.DomainMapper.asList(singleMap.get("roleAssignments")).size(),
                "RF-29: saseip.admin debe tener 1 sola asignación de rol por departamento, recibido: " + meSingle.body());

        // Limpiar usuario de prueba
        assertEquals(200, HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/usuarios/" + userId))
                        .header("Authorization", "Bearer " + adminToken).DELETE().build(),
                HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    @Test
    @DisplayName("RF-31: Formulario JettraFlux /backup con progress bar, formato compacto .jettraback (<bd><yyyyMMddHHmmss>.jettraback) y botón MIGRAR")
    public void testBackupDirectoryFormAndMigrateRf31() throws Exception {
        // 1. Verificar formulario web JettraFlux en GET /backup con barras de progreso y extensión .jettraback
        HttpResponse<String> formRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/backup")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, formRes.statusCode());
        assertTrue(formRes.body().contains("id=\"bk-directory\"")
                && formRes.body().contains("id=\"btn-pick-directory\"")
                && formRes.body().contains("id=\"btn-create-backup\"")
                && formRes.body().contains("id=\"bk-filename-preview\"")
                && formRes.body().contains("id=\"bk-create-progress-bar\"")
                && formRes.body().contains("id=\"bk-migrate-progress-bar\"")
                && formRes.body().contains("role=\"progressbar\"")
                && formRes.body().contains("accept=\".jettraback\"")
                && formRes.body().contains("id=\"bk-upload-file\"")
                && formRes.body().contains("id=\"btn-migrar-db\"")
                && formRes.body().contains("MIGRAR")
                && formRes.body().contains("id=\"confirm-migrate-modal\"")
                && formRes.body().contains("/api/v1/system/backup/save")
                && formRes.body().contains("/api/v1/system/backup/migrate"),
                "RF-31: GET /backup debe renderizar progress bars, formato .jettraback y botón MIGRAR");
        assertFalse(formRes.body().contains("if(event.target===this){JettraFluxModal.close("),
                "RF-31: El diálogo de confirmación de MIGRAR debe ser estrictamente modal");

        // 2. Seguridad: sin JWT -> 401; con VISITANTE -> 403
        String visitanteToken = login("visitante", "visita2025");
        assertEquals(401, HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/system/backup/save"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"directory\":\"~/saseip-backups\"}")).build(),
                HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(403, HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/system/backup/save"))
                        .header("Authorization", "Bearer " + visitanteToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"directory\":\"~/saseip-backups\"}")).build(),
                HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(403, HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/system/backup/migrate"))
                        .header("Authorization", "Bearer " + visitanteToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"mode\":\"MERGE\",\"fileName\":\"a.jettraback\",\"backupBase64\":\"\"}")).build(),
                HttpResponse.BodyHandlers.ofString()).statusCode());

        // 3. Crear registro PAIS-RF31, generar backup compacto .jettraback en directorio y verificar ahorro de espacio + cabecera JTBK0001
        String rf31PaisId = "PAIS-RF31";
        HttpResponse<String> createPais = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"id\":\"" + rf31PaisId + "\",\"codigoIso\":\"R3\",\"nombre\":\"Pais Backup RF31\",\"codigoTelefonico\":\"+593\",\"activo\":true}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, createPais.statusCode(), createPais.body());

        java.nio.file.Path backupDir = tempDir.resolve("rf31-backups");
        HttpResponse<String> saveRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/system/backup/save"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(Map.of("directory", backupDir.toString()))))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(201, saveRes.statusCode(), saveRes.body());
        Map<?, ?> saveMap = JSON.fromJson(saveRes.body(), Map.class);
        String fileName = String.valueOf(saveMap.get("fileName"));
        String fullPath = String.valueOf(saveMap.get("fullPath"));
        assertTrue(fileName.matches("^saseip_lsema_db\\d{14}\\.jettraback$"),
                "El archivo de backup debe seguir la sintaxis <base-de-dato><fecha-hora-minutos-segundos>.jettraback, recibido: " + fileName);
        java.nio.file.Path backupFile = java.nio.file.Path.of(fullPath);
        byte[] savedBytes = Files.readAllBytes(backupFile);
        assertTrue(io.jettra.saseip.back.service.JettrabackCodec.hasValidMagic(savedBytes),
                "El archivo .jettraback debe comenzar con la cabecera binaria JTBK0001");
        int sizeBytes = ((Number) saveMap.get("sizeBytes")).intValue();
        int rawJsonBytes = ((Number) saveMap.get("rawJsonBytes")).intValue();
        assertTrue(sizeBytes < rawJsonBytes,
                "El formato compacto .jettraback (" + sizeBytes + " B) debe ahorrar espacio frente al JSON (" + rawJsonBytes + " B)");

        // Descarga directa binaria GET /api/v1/system/backup/download
        HttpResponse<byte[]> dlBin = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/system/backup/download"))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, dlBin.statusCode());
        assertTrue(dlBin.headers().firstValue("Content-Disposition").orElse("").contains(".jettraback"));
        assertTrue(io.jettra.saseip.back.service.JettrabackCodec.hasValidMagic(dlBin.body()));

        // Listar respaldos .jettraback del directorio
        String dirEnc = java.net.URLEncoder.encode(backupDir.toString(), java.nio.charset.StandardCharsets.UTF_8);
        HttpResponse<String> listRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/system/backup/files?directory=" + dirEnc))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, listRes.statusCode());
        assertTrue(listRes.body().contains(fileName), "Debe listar el archivo .jettraback generado");

        // 4. Rechazar archivos que no sean .jettraback en MIGRAR (400 Bad Request)
        HttpResponse<String> badExtRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/system/backup/migrate"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(Map.of(
                                "mode", "MERGE",
                                "fileName", "invalido.json",
                                "backupBase64", java.util.Base64.getEncoder().encodeToString("{}".getBytes())))))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(400, badExtRes.statusCode(), "Debe rechazar archivos sin extensión .jettraback");
        assertTrue(badExtRes.body().contains(".jettraback"));

        // 5. Eliminar PAIS-RF31, leer .jettraback del disco y ejecutar MIGRAR
        assertEquals(200, HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises/" + rf31PaisId))
                        .header("Authorization", "Bearer " + adminToken).DELETE().build(),
                HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(404, HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises/" + rf31PaisId))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString()).statusCode());

        String b64Content = java.util.Base64.getEncoder().encodeToString(savedBytes);
        HttpResponse<String> migrateRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/system/backup/migrate"))
                        .header("Authorization", "Bearer " + adminToken)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(Map.of(
                                "mode", "MERGE",
                                "fileName", fileName,
                                "backupBase64", b64Content))))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, migrateRes.statusCode(), migrateRes.body());
        assertTrue(migrateRes.body().contains("\"migrated\":true") || migrateRes.body().contains("\"migrated\": true"));

        HttpResponse<String> migratedPais = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises/" + rf31PaisId))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, migratedPais.statusCode(), "PAIS-RF31 debe quedar restaurado tras ejecutar MIGRAR desde .jettraback");
        assertTrue(migratedPais.body().contains("Pais Backup RF31"));

        // Limpiar PAIS-RF31 y verificar Swagger-UI
        HTTP.send(HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/paises/" + rf31PaisId))
                .header("Authorization", "Bearer " + adminToken).DELETE().build(), HttpResponse.BodyHandlers.ofString());

        HttpResponse<String> swg = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/swagger-ui")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, swg.statusCode());
        assertTrue(swg.body().contains("/api/v1/system/backup/download")
                && swg.body().contains("/api/v1/system/backup/save")
                && swg.body().contains("/api/v1/system/backup/files")
                && swg.body().contains("/api/v1/system/backup/migrate"));
    }

    @Test
    @DisplayName("RF-32: Menús de Backup/Restore en catálogo y activación estricta de menús/formularios según rol seleccionado (?activeRole=)")
    public void testMenuAndFormProfileEnforcementRf32() throws Exception {
        // 1. Catálogo incluye SUBMENU_BACKUP (/backup) y SUBMENU_RESTORE (/restore)
        HttpResponse<String> catRes = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/catalogo"))
                        .header("Authorization", "Bearer " + adminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, catRes.statusCode());
        assertTrue(catRes.body().contains("SUBMENU_BACKUP") && catRes.body().contains("SUBMENU_RESTORE"),
                "RF-32: El catálogo de permisos debe registrar SUBMENU_BACKUP y SUBMENU_RESTORE");

        // 2. Usuario multi-rol (admin = ADMINISTRADOR + JEFE_LABORATORIO):
        //    - Con ?activeRole=ADMINISTRADOR -> backup y restore habilitados
        //    - Con ?activeRole=JEFE_LABORATORIO -> backup y restore deshabilitados
        String multiAdminToken = login("admin", "admin");
        HttpResponse<String> effAdmin = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/efectivos?activeRole=ADMINISTRADOR"))
                        .header("Authorization", "Bearer " + multiAdminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, effAdmin.statusCode());
        Map<?, ?> effAdminMap = JSON.fromJson(effAdmin.body(), Map.class);
        Map<?, ?> adminSubs = io.jettra.saseip.back.util.DomainMapper.asMap(effAdminMap.get("submenuAccess"));
        assertEquals(true, adminSubs.get("SUBMENU_BACKUP"), "RF-32: ADMINISTRADOR debe tener SUBMENU_BACKUP activo");
        assertEquals(true, adminSubs.get("SUBMENU_RESTORE"), "RF-32: ADMINISTRADOR debe tener SUBMENU_RESTORE activo");

        HttpResponse<String> effJefe = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/efectivos?activeRole=JEFE_LABORATORIO"))
                        .header("Authorization", "Bearer " + multiAdminToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, effJefe.statusCode());
        Map<?, ?> effJefeMap = JSON.fromJson(effJefe.body(), Map.class);
        Map<?, ?> jefeSubs = io.jettra.saseip.back.util.DomainMapper.asMap(effJefeMap.get("submenuAccess"));
        Map<?, ?> jefeForms = io.jettra.saseip.back.util.DomainMapper.asMap(effJefeMap.get("formPermissions"));
        assertEquals(false, jefeSubs.get("SUBMENU_BACKUP"), "RF-32: JEFE_LABORATORIO no debe activar SUBMENU_BACKUP");
        assertEquals(false, jefeSubs.get("SUBMENU_RESTORE"), "RF-32: JEFE_LABORATORIO no debe activar SUBMENU_RESTORE");
        assertEquals(false, io.jettra.saseip.back.util.DomainMapper.asMap(jefeForms.get("backup")).get("canRead"));
        assertEquals(false, io.jettra.saseip.back.util.DomainMapper.asMap(jefeForms.get("restore")).get("canRead"));

        // 3. Fail-closed: si VISITANTE intenta forzar ?activeRole=ADMINISTRADOR, no escala privilegios (todos los menús en false)
        String visitanteToken = login("visitante", "visita2025");
        HttpResponse<String> forged = HTTP.send(
                HttpRequest.newBuilder().uri(URI.create("http://127.0.0.1:" + port + "/api/v1/permisos/efectivos?activeRole=ADMINISTRADOR"))
                        .header("Authorization", "Bearer " + visitanteToken).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, forged.statusCode());
        Map<?, ?> forgedMap = JSON.fromJson(forged.body(), Map.class);
        assertEquals(false, forgedMap.get("superAdmin"), "RF-32: Un rol no asignado al usuario nunca debe otorgar superAdmin");
        Map<?, ?> forgedMenus = io.jettra.saseip.back.util.DomainMapper.asMap(forgedMap.get("menuAccess"));
        assertEquals(false, forgedMenus.get("MENU_ORGANIZACION"), "RF-32: Rol forjado debe denegar todos los menús (fail-closed)");
        assertEquals(false, forgedMenus.get("MENU_OPERACION_LSEMA"));
    }

    private static int findFreePort() {
        try (ServerSocket ss = new ServerSocket(0)) {
            ss.setReuseAddress(true);
            return ss.getLocalPort();
        } catch (Exception e) {
            return 9584;
        }
    }
}
