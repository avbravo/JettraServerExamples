package io.jettra.example.microservices.repository;

import io.jettra.core.inject.annotation.Inject;
import io.jettra.example.microservices.model.DetalleFactura;
import io.jettra.example.microservices.model.Factura;
import io.jettra.json.JettraJson;
import io.jettra.rest.annotations.Consumes;
import io.jettra.rest.annotations.DELETE;
import io.jettra.rest.annotations.GET;
import io.jettra.rest.annotations.POST;
import io.jettra.rest.annotations.PUT;
import io.jettra.rest.annotations.Path;
import io.jettra.rest.annotations.PathParam;
import io.jettra.rest.annotations.Produces;
import io.jettra.rest.annotations.QueryParam;
import io.jettra.rest.annotations.Secured;
import io.jettra.rest.annotations.accreditation.DeclareRoles;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import org.eclipse.microprofile.config.ConfigProvider;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Implementación Eclipse MicroProfile Rest Client ({@link FacturaRestClient}) y recurso REST
 * para {@link Factura} ({@code /api/v1/facturas-auto}).
 * <p>
 * Soporta ejecución local respaldada por {@link FacturaRepository} (en el microservicio servidor)
 * o invocación HTTP remota como cliente Eclipse MicroProfile Rest Client configurado mediante
 * {@code factura-rest-client/mp-rest/url} o {@link #create(URI, String)}.
 */
@RegisterRestClient(configKey = "factura-rest-client")
@Path("/api/v1/facturas-auto")
@Produces("application/json")
@Consumes("application/json")
@Secured
@DeclareRoles({"ADMIN", "MANAGER", "USER"})
@RolesAllowed({"ADMIN", "MANAGER", "USER"})
public class FacturaRest implements FacturaRestClient {

    public static final String BASE_PATH = "/api/v1/facturas-auto";
    public static final String MP_CONFIG_URL_KEY = "factura-rest-client/mp-rest/url";

    private static final JettraJson JSON = new JettraJson();

    @Inject
    private FacturaRepository repository;

    private final URI baseUri;
    private final String bearerToken;
    private final HttpClient httpClient;

    public FacturaRest() {
        this(resolveConfiguredBaseUri(), null);
    }

    public FacturaRest(FacturaRepository repository) {
        this.repository = repository;
        this.baseUri = null;
        this.bearerToken = null;
        this.httpClient = null;
    }

    public FacturaRest(URI baseUri, String bearerToken) {
        this.repository = null;
        this.baseUri = normalizeBaseUri(baseUri);
        this.bearerToken = bearerToken;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public static FacturaRest create(URI baseUri) {
        return new FacturaRest(baseUri, null);
    }

    public static FacturaRest create(URI baseUri, String bearerToken) {
        return new FacturaRest(baseUri, bearerToken);
    }

    public FacturaRepository getRepository() {
        return this.repository;
    }

    public void setRepository(FacturaRepository repository) {
        this.repository = repository;
    }

    public URI getBaseUri() {
        return this.baseUri;
    }

    @Override
    @GET
    @Path("/{id}")
    public Factura findById(@PathParam("id") String id) {
        if (this.repository != null) {
            return this.repository.findById(id);
        }
        HttpResponse<String> res = sendRequest("GET", BASE_PATH + "/" + encodeSegment(id), null);
        if (res.statusCode() == 404) {
            return null;
        }
        ensureSuccess(res, "GET " + BASE_PATH + "/" + id);
        return mapToFactura(JSON.fromJson(res.body(), Map.class));
    }

    @Override
    @GET
    public List<Factura> findAll() {
        if (this.repository != null) {
            return this.repository.findAll();
        }
        HttpResponse<String> res = sendRequest("GET", BASE_PATH, null);
        ensureSuccess(res, "GET " + BASE_PATH);
        return parseFacturaList(res.body());
    }

    @Override
    @GET
    @Path("/find-by-cliente-id")
    public List<Factura> findByClienteId(@QueryParam("clienteId") String clienteId) {
        if (this.repository != null) {
            return this.repository.findByClienteId(clienteId);
        }
        String q = clienteId != null ? URLEncoder.encode(clienteId, StandardCharsets.UTF_8) : "";
        HttpResponse<String> res = sendRequest("GET", BASE_PATH + "/find-by-cliente-id?clienteId=" + q, null);
        ensureSuccess(res, "GET " + BASE_PATH + "/find-by-cliente-id");
        return parseFacturaList(res.body());
    }

    @Override
    @GET
    @Path("/find-by-estado")
    public List<Factura> findByEstado(@QueryParam("estado") String estado) {
        if (this.repository != null) {
            return this.repository.findByEstado(estado);
        }
        String q = estado != null ? URLEncoder.encode(estado, StandardCharsets.UTF_8) : "";
        HttpResponse<String> res = sendRequest("GET", BASE_PATH + "/find-by-estado?estado=" + q, null);
        ensureSuccess(res, "GET " + BASE_PATH + "/find-by-estado");
        return parseFacturaList(res.body());
    }

    @Override
    @POST
    @RolesAllowed({"ADMIN", "MANAGER"})
    public Factura save(Factura factura) {
        if (this.repository != null) {
            return this.repository.save(factura);
        }
        HttpResponse<String> res = sendRequest("POST", BASE_PATH, JSON.toJson(factura));
        ensureSuccess(res, "POST " + BASE_PATH);
        return mapToFactura(JSON.fromJson(res.body(), Map.class));
    }

    @Override
    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "MANAGER"})
    public Factura update(@PathParam("id") String id, Factura factura) {
        if (this.repository != null) {
            return this.repository.update(id, factura);
        }
        HttpResponse<String> res = sendRequest("PUT", BASE_PATH + "/" + encodeSegment(id), JSON.toJson(factura));
        ensureSuccess(res, "PUT " + BASE_PATH + "/" + id);
        return mapToFactura(JSON.fromJson(res.body(), Map.class));
    }

    @Override
    @DELETE
    @Path("/{id}")
    @RolesAllowed({"ADMIN"})
    public boolean deleteById(@PathParam("id") String id) {
        if (this.repository != null) {
            return this.repository.deleteById(id);
        }
        HttpResponse<String> res = sendRequest("DELETE", BASE_PATH + "/" + encodeSegment(id), null);
        if (res.statusCode() == 404) {
            return false;
        }
        ensureSuccess(res, "DELETE " + BASE_PATH + "/" + id);
        Map<?, ?> body = JSON.fromJson(res.body(), Map.class);
        return body != null && Boolean.parseBoolean(String.valueOf(body.get("deleted")));
    }

    @Override
    @GET
    @Path("/count")
    public long count() {
        if (this.repository != null) {
            return this.repository.count();
        }
        HttpResponse<String> res = sendRequest("GET", BASE_PATH + "/count", null);
        ensureSuccess(res, "GET " + BASE_PATH + "/count");
        Map<?, ?> body = JSON.fromJson(res.body(), Map.class);
        Object c = body != null ? body.get("count") : null;
        return c instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(c != null ? c : "0"));
    }

    @Override
    public void close() {
        if (this.httpClient != null) {
            this.httpClient.close();
        }
    }

    private HttpResponse<String> sendRequest(String method, String pathAndQuery, String jsonBody) {
        if (this.baseUri == null || this.httpClient == null) {
            throw new IllegalStateException("FacturaRest requiere un FacturaRepository o una baseUri válida.");
        }
        HttpRequest.Builder req = HttpRequest.newBuilder()
                .uri(URI.create(this.baseUri.toString() + pathAndQuery))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json");
        if (this.bearerToken != null && !this.bearerToken.isBlank()) {
            String headerVal = this.bearerToken.startsWith("Bearer ") ? this.bearerToken : "Bearer " + this.bearerToken;
            req.header("Authorization", headerVal);
        }
        if (jsonBody != null) {
            req.header("Content-Type", "application/json");
            req.method(method, HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        } else {
            req.method(method, HttpRequest.BodyPublishers.noBody());
        }
        try {
            return this.httpClient.send(req.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new RuntimeException("Error HTTP en FacturaRest (" + method + " " + pathAndQuery + "): " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Llamada interrumpida en FacturaRest (" + method + " " + pathAndQuery + ")", e);
        }
    }

    private static void ensureSuccess(HttpResponse<String> res, String op) {
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IllegalStateException("Error REST Client en " + op + " [HTTP " + res.statusCode() + "]: " + res.body());
        }
    }

    private static List<Factura> parseFacturaList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        List<?> raw = JSON.fromJson(json, List.class);
        if (raw == null) {
            return List.of();
        }
        List<Factura> result = new ArrayList<>(raw.size());
        for (Object item : raw) {
            if (item instanceof io.jettra.json.JsonObject jo) {
                result.add(mapToFactura(jo.getMap()));
            } else if (item instanceof Map<?, ?> map) {
                result.add(mapToFactura(map));
            }
        }
        return result;
    }

    public static Factura fromMap(Map<?, ?> map) {
        return mapToFactura(map);
    }

    private static Factura mapToFactura(Map<?, ?> map) {
        if (map == null) {
            return null;
        }
        List<DetalleFactura> detalles = new ArrayList<>();
        Object rawDetalles = map.get("detalles");
        List<?> detalleItems = rawDetalles instanceof io.jettra.json.JsonArray ja
                ? ja.getList()
                : (rawDetalles instanceof List<?> list ? list : List.of());
        for (Object d : detalleItems) {
            Map<?, ?> dm = d instanceof io.jettra.json.JsonObject jo
                    ? jo.getMap()
                    : (d instanceof Map<?, ?> m ? m : null);
            if (dm != null) {
                detalles.add(new DetalleFactura(
                        str(dm.get("sku")),
                        str(dm.get("descripcion")),
                        intVal(dm.get("cantidad")),
                        dblVal(dm.get("precioUnitario")),
                        dblVal(dm.get("subtotal"))
                ));
            }
        }
        return new Factura(
                str(map.get("jettraId")),
                str(map.get("folio")),
                str(map.get("clienteId")),
                str(map.get("clienteNombre")),
                str(map.get("fechaEmision")),
                str(map.get("estado")),
                detalles,
                dblVal(map.get("subtotal")),
                dblVal(map.get("impuesto")),
                dblVal(map.get("total"))
        );
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static int intVal(Object o) {
        if (o instanceof Number n) return n.intValue();
        try { return o != null ? Integer.parseInt(String.valueOf(o)) : 0; } catch (Exception e) { return 0; }
    }

    private static double dblVal(Object o) {
        if (o instanceof Number n) return n.doubleValue();
        try { return o != null ? Double.parseDouble(String.valueOf(o)) : 0.0; } catch (Exception e) { return 0.0; }
    }

    private static String encodeSegment(String value) {
        return URLEncoder.encode(value != null ? value : "", StandardCharsets.UTF_8);
    }

    private static URI normalizeBaseUri(URI uri) {
        if (uri == null) {
            return null;
        }
        String s = uri.toString().trim();
        while (s.endsWith("/")) {
            s = s.substring(0, s.length() - 1);
        }
        return URI.create(s);
    }

    private static URI resolveConfiguredBaseUri() {
        String sys = System.getProperty(MP_CONFIG_URL_KEY);
        if (sys != null && !sys.isBlank()) {
            return URI.create(sys.trim());
        }
        try {
            return ConfigProvider.getConfig()
                    .getOptionalValue(MP_CONFIG_URL_KEY, String.class)
                    .filter(s -> !s.isBlank())
                    .map(s -> URI.create(s.trim()))
                    .orElse(URI.create("http://localhost:8083"));
        } catch (Throwable ignored) {
            return URI.create("http://localhost:8083");
        }
    }
}
