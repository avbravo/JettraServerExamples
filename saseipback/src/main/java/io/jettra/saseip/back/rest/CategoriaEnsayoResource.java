package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.CategoriaEnsayo;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.util.Map;

/**
 * Recurso REST para la administración del catálogo de {@link CategoriaEnsayo}.
 */
@Path("/api/v1/categorias-ensayo")
@Tag(name = "Categorías de Ensayo", description = "Administración de categorías de ensayo para normas ASTM/AASHTO")
public class CategoriaEnsayoResource {

    private final SaseipService service;

    public CategoriaEnsayoResource(SaseipService service) {
        this.service = service;
    }

    @GET
    @Path("")
    @PermitAll
    @Operation(summary = "Listar o buscar categorías de ensayo por código o descripción")
    public void list(HttpRequest req, HttpResponse res) {
        String q = req.getQueryParam("q");
        res.json(service.buscarCategoriasEnsayo(q).stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/{id}")
    @PermitAll
    @Operation(summary = "Obtener categoría de ensayo por ID")
    public void getById(HttpRequest req, HttpResponse res) {
        CategoriaEnsayo c = service.getRepository().findCategoriaEnsayoById(req.getPathParam("id"));
        if (c != null) res.json(DomainMapper.toMap(c));
        else res.status(404).json(Map.of("error", "Categoría de ensayo no encontrada"));
    }

    @POST
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Registrar nueva categoría de ensayo (requiere rol administrativo)")
    public void create(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            CategoriaEnsayo saved = service.crearOActualizarCategoriaEnsayo(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Actualizar categoría de ensayo existente")
    public void update(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            CategoriaEnsayo saved = service.crearOActualizarCategoriaEnsayo(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Eliminar categoría de ensayo (si no tiene normas asociadas)")
    public void delete(HttpRequest req, HttpResponse res) {
        try {
            String id = req.getPathParam("id");
            boolean deleted = service.eliminarCategoriaEnsayo(id);
            if (deleted) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "Categoría de ensayo no encontrada: " + id));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }
}
