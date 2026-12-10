package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.Provincia;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.util.Map;

/**
 * Recurso REST para la administración del catálogo de {@link Provincia}.
 */
@Path("/api/v1/provincias")
@Tag(name = "Provincias", description = "Administración del catálogo maestro de Provincias asociadas a un País")
public class ProvinciaResource {

    private final SaseipService service;

    public ProvinciaResource(SaseipService service) {
        this.service = service;
    }

    @GET
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Listar provincias (filtrables por paisId y búsqueda q)")
    public void list(HttpRequest req, HttpResponse res) {
        String paisId = req.getQueryParam("paisId");
        String q = req.getQueryParam("q");
        res.json(service.buscarProvincias(paisId, q).stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Obtener provincia por ID")
    public void getById(HttpRequest req, HttpResponse res) {
        Provincia p = service.getRepository().findProvinciaById(req.getPathParam("id"));
        if (p != null) res.json(DomainMapper.toMap(p));
        else res.status(404).json(Map.of("error", "Provincia no encontrada"));
    }

    @POST
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Registrar nueva provincia asociada a un país")
    public void create(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Provincia saved = service.crearOActualizarProvincia(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Actualizar provincia existente")
    public void update(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Provincia saved = service.crearOActualizarProvincia(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Eliminar provincia por ID (si no tiene distritos asociados)")
    public void delete(HttpRequest req, HttpResponse res) {
        try {
            String id = req.getPathParam("id");
            boolean deleted = service.eliminarProvincia(id);
            if (deleted) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "Provincia no encontrada: " + id));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }
}
