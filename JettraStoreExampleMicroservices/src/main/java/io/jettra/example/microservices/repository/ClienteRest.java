package io.jettra.example.microservices.repository;

import io.jettra.core.inject.annotation.Inject;
import io.jettra.example.microservices.model.Cliente;
import io.jettra.json.JettraJson;
import io.jettra.rest.annotations.Consumes;
import io.jettra.rest.annotations.DELETE;
import io.jettra.rest.annotations.GET;
import io.jettra.rest.annotations.POST;
import io.jettra.rest.annotations.PUT;
import io.jettra.rest.annotations.Path;
import io.jettra.rest.annotations.PathParam;
import io.jettra.rest.annotations.PermitAll;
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
 * Implementación Eclipse MicroProfile Rest Client ({@link ClienteRestClient}) y recurso REST
 * para {@link Cliente} ({@code /api/v1/clientes}).
 * <p>
 * Soporta ejecución local respaldada por {@link ClienteRepository} (en el microservicio servidor)
 * o invocación HTTP remota como cliente Eclipse MicroProfile Rest Client configurado mediante
 * {@code cliente-rest-client/mp-rest/url} o {@link #create(URI, String)}.
 */
@RegisterRestClient(configKey = "cliente-rest-client")
@Path("/api/v1/clientes")
@Produces("application/json")
@Consumes("application/json")
@Secured
@DeclareRoles({"ADMIN", "MANAGER", "USER"})
@RolesAllowed({"ADMIN", "MANAGER", "USER"})
public class ClienteRest implements ClienteRestClient {

    public static final String BASE_PATH = "/api/v1/clientes";
    public static final String MP_CONFIG_URL_KEY = "cliente-rest-client/mp-rest/url";

    private static final JettraJson JSON = new JettraJson();

    @Inject
    private ClienteRepository repository;

    private final URI baseUri;
    private final String bearerToken;
    private final HttpClient httpClient;

    public ClienteRest() {
        this(resolveConfiguredBaseUri(), null);
    }

    public ClienteRest(ClienteRepository repository) {
        this.repository = repository;
        this.baseUri = null;
        this.bearerToken = null;
        this.httpClient = null;
    }

    public ClienteRest(URI baseUri, String bearerToken) {
        this.repository = null;
        this.baseUri = normalizeBaseUri(baseUri);
        this.bearerToken = bearerToken;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public static ClienteRest create(URI baseUri) {
        return new ClienteRest(baseUri, null);
    }

    public static ClienteRest create(URI baseUri, String bearerToken) {
        return new ClienteRest(baseUri, bearerToken);
    }

    public ClienteRepository getRepository() {
        return this.repository;
    }

    public void setRepository(ClienteRepository repository) {
        this.repository = repository;
    }

    public URI getBaseUri() {
        return this.baseUri;
    }

    @Override
    @GET
    @Path("/{id}")
    public Cliente findById(@PathParam("id") String id) {
        if (this.repository != null) {
            return this.repository.findById(id);
        }
        HttpResponse<String> res = sendRequest("GET", BASE_PATH + "/" + encodeSegment(id), null);
        if (res.statusCode() == 404) {
            return null;
        }
        ensureSuccess(res, "GET " + BASE_PATH + "/" + id);
        return mapToCliente(JSON.fromJson(res.body(), Map.class));
    }

    @Override
    @GET
    @PermitAll
    public List<Cliente> findAll() {
        if (this.repository != null) {
            return this.repository.findAll();
        }
        HttpResponse<String> res = sendRequest("GET", BASE_PATH, null);
        ensureSuccess(res, "GET " + BASE_PATH);
        return parseClienteList(res.body());
    }

    @Override
    @POST
    @RolesAllowed({"ADMIN", "MANAGER"})
    public Cliente save(Cliente cliente) {
        if (this.repository != null) {
            return this.repository.save(cliente);
        }
        HttpResponse<String> res = sendRequest("POST", BASE_PATH, JSON.toJson(cliente));
        ensureSuccess(res, "POST " + BASE_PATH);
        return mapToCliente(JSON.fromJson(res.body(), Map.class));
    }

    @Override
    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "MANAGER"})
    public Cliente update(@PathParam("id") String id, Cliente cliente) {
        if (this.repository != null) {
            return this.repository.update(id, cliente);
        }
        HttpResponse<String> res = sendRequest("PUT", BASE_PATH + "/" + encodeSegment(id), JSON.toJson(cliente));
        ensureSuccess(res, "PUT " + BASE_PATH + "/" + id);
        return mapToCliente(JSON.fromJson(res.body(), Map.class));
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
    @Path("/find-by-categoria")
    public List<Cliente> findByCategoria(@QueryParam("categoria") String categoria) {
        if (this.repository != null) {
            return this.repository.findByCategoria(categoria);
        }
        String q = categoria != null ? URLEncoder.encode(categoria, StandardCharsets.UTF_8) : "";
        HttpResponse<String> res = sendRequest("GET", BASE_PATH + "/find-by-categoria?categoria=" + q, null);
        ensureSuccess(res, "GET " + BASE_PATH + "/find-by-categoria");
        return parseClienteList(res.body());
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
            throw new IllegalStateException("ClienteRest requiere un ClienteRepository o una baseUri válida.");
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
            throw new RuntimeException("Error HTTP en ClienteRest (" + method + " " + pathAndQuery + "): " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Llamada interrumpida en ClienteRest (" + method + " " + pathAndQuery + ")", e);
        }
    }

    private static void ensureSuccess(HttpResponse<String> res, String op) {
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IllegalStateException("Error REST Client en " + op + " [HTTP " + res.statusCode() + "]: " + res.body());
        }
    }

    private static List<Cliente> parseClienteList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        List<?> raw = JSON.fromJson(json, List.class);
        if (raw == null) {
            return List.of();
        }
        List<Cliente> result = new ArrayList<>(raw.size());
        for (Object item : raw) {
            if (item instanceof io.jettra.json.JsonObject jo) {
                result.add(mapToCliente(jo.getMap()));
            } else if (item instanceof Map<?, ?> map) {
                result.add(mapToCliente(map));
            }
        }
        return result;
    }

    private static Cliente mapToCliente(Map<?, ?> map) {
        if (map == null) {
            return null;
        }
        return new Cliente(
                str(map.get("jettraId")),
                str(map.get("ruc")),
                str(map.get("nombre")),
                str(map.get("email")),
                str(map.get("categoria")),
                bool(map.get("activo"))
        );
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static boolean bool(Object o) {
        return o instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(o));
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
