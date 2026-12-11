package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.Acuerdo;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.util.Map;

/**
 * Recurso REST para la administración de {@link Acuerdo} asociados a clientes.
 */
@Path("/api/v1/acuerdos")
@Tag(name = "Acuerdos", description = "Administración de Acuerdos con Clientes")
public class AcuerdoResource {

    private final SaseipService service;

    public AcuerdoResource(SaseipService service) {
        this.service = service;
    }

    @GET
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Listar o buscar acuerdos por cliente, código o descripción")
    public void list(HttpRequest req, HttpResponse res) {
        String clienteId = req.getQueryParam("clienteId");
        String q = req.getQueryParam("q");
        res.json(service.buscarAcuerdos(clienteId, q).stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Obtener acuerdo por ID")
    public void getById(HttpRequest req, HttpResponse res) {
        Acuerdo a = service.getRepository().findAcuerdoById(req.getPathParam("id"));
        if (a != null) res.json(DomainMapper.toMap(a));
        else res.status(404).json(Map.of("error", "Acuerdo no encontrado"));
    }

    @POST
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Registrar nuevo acuerdo")
    public void create(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Acuerdo saved = service.crearOActualizarAcuerdo(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Actualizar acuerdo existente")
    public void update(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Acuerdo saved = service.crearOActualizarAcuerdo(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Eliminar acuerdo por ID")
    public void delete(HttpRequest req, HttpResponse res) {
        String id = req.getPathParam("id");
        boolean deleted = service.eliminarAcuerdo(id);
        if (deleted) res.json(Map.of("deleted", true, "id", id));
        else res.status(404).json(Map.of("error", "Acuerdo no encontrado: " + id));
    }
}
