package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.Distrito;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.util.Map;

/**
 * Recurso REST para la administración del catálogo de {@link Distrito}.
 */
@Path("/api/v1/distritos")
@Tag(name = "Distritos", description = "Administración del catálogo maestro de Distritos asociados a una Provincia")
public class DistritoResource {

    private final SaseipService service;

    public DistritoResource(SaseipService service) {
        this.service = service;
    }

    @GET
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Listar distritos (filtrables por provinciaId y búsqueda q)")
    public void list(HttpRequest req, HttpResponse res) {
        String provinciaId = req.getQueryParam("provinciaId");
        String q = req.getQueryParam("q");
        res.json(service.buscarDistritos(provinciaId, q).stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Obtener distrito por ID")
    public void getById(HttpRequest req, HttpResponse res) {
        Distrito d = service.getRepository().findDistritoById(req.getPathParam("id"));
        if (d != null) res.json(DomainMapper.toMap(d));
        else res.status(404).json(Map.of("error", "Distrito no encontrado"));
    }

    @POST
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Registrar nuevo distrito asociado a una provincia")
    public void create(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Distrito saved = service.crearOActualizarDistrito(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Actualizar distrito existente")
    public void update(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Distrito saved = service.crearOActualizarDistrito(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Eliminar distrito por ID (si no tiene corregimientos asociados)")
    public void delete(HttpRequest req, HttpResponse res) {
        try {
            String id = req.getPathParam("id");
            boolean deleted = service.eliminarDistrito(id);
            if (deleted) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "Distrito no encontrado: " + id));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }
}
