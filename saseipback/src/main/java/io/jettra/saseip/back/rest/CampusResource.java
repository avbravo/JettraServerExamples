package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.Campus;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.util.Map;

/**
 * Recurso REST para la administración de {@link Campus} por {@code Institution}.
 */
@Path("/api/v1/campuses")
@Tag(name = "Campuses", description = "Administración de Campus / Centros Regionales por Institución")
public class CampusResource {

    private final SaseipService service;

    public CampusResource(SaseipService service) {
        this.service = service;
    }

    @GET
    @Path("")
    @PermitAll
    @Operation(summary = "Listar o buscar campus (filtrables por institutionId y q)")
    public void list(HttpRequest req, HttpResponse res) {
        String institutionId = req.getQueryParam("institutionId");
        String q = req.getQueryParam("q");
        res.json(service.buscarCampuses(institutionId, q).stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/{id}")
    @PermitAll
    @Operation(summary = "Obtener campus por ID")
    public void getById(HttpRequest req, HttpResponse res) {
        Campus c = service.getRepository().findCampusById(req.getPathParam("id"));
        if (c != null) res.json(DomainMapper.toMap(c));
        else res.status(404).json(Map.of("error", "Campus no encontrado"));
    }

    @POST
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Registrar nuevo campus asociado a una institución")
    public void create(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Campus saved = service.crearOActualizarCampus(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Actualizar campus existente")
    public void update(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Campus saved = service.crearOActualizarCampus(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Eliminar campus por ID (si no tiene departamentos asociados)")
    public void delete(HttpRequest req, HttpResponse res) {
        try {
            String id = req.getPathParam("id");
            boolean deleted = service.eliminarCampus(id);
            if (deleted) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "Campus no encontrado: " + id));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }
}
