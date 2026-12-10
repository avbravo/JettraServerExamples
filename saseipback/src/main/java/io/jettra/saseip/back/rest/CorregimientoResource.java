package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.Corregimiento;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.util.Map;

/**
 * Recurso REST para la administración del catálogo de {@link Corregimiento}.
 */
@Path("/api/v1/corregimientos")
@Tag(name = "Corregimientos", description = "Administración del catálogo maestro de Corregimientos asociados a un Distrito")
public class CorregimientoResource {

    private final SaseipService service;

    public CorregimientoResource(SaseipService service) {
        this.service = service;
    }

    @GET
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Listar corregimientos (filtrables por distritoId y búsqueda q)")
    public void list(HttpRequest req, HttpResponse res) {
        String distritoId = req.getQueryParam("distritoId");
        String q = req.getQueryParam("q");
        res.json(service.buscarCorregimientos(distritoId, q).stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Obtener corregimiento por ID")
    public void getById(HttpRequest req, HttpResponse res) {
        Corregimiento c = service.getRepository().findCorregimientoById(req.getPathParam("id"));
        if (c != null) res.json(DomainMapper.toMap(c));
        else res.status(404).json(Map.of("error", "Corregimiento no encontrado"));
    }

    @POST
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Registrar nuevo corregimiento asociado a un distrito")
    public void create(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Corregimiento saved = service.crearOActualizarCorregimiento(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Actualizar corregimiento existente")
    public void update(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Corregimiento saved = service.crearOActualizarCorregimiento(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Eliminar corregimiento por ID")
    public void delete(HttpRequest req, HttpResponse res) {
        String id = req.getPathParam("id");
        boolean deleted = service.eliminarCorregimiento(id);
        if (deleted) res.json(Map.of("deleted", true, "id", id));
        else res.status(404).json(Map.of("error", "Corregimiento no encontrado: " + id));
    }
}
