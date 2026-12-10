package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.Pais;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.util.Map;

/**
 * Recurso REST para la administración del catálogo de {@link Pais}.
 */
@Path("/api/v1/paises")
@Tag(name = "Países", description = "Administración del catálogo maestro de Países")
public class PaisResource {

    private final SaseipService service;

    public PaisResource(SaseipService service) {
        this.service = service;
    }

    @GET
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Listar o buscar países por nombre, código ISO o código telefónico")
    public void list(HttpRequest req, HttpResponse res) {
        String q = req.getQueryParam("q");
        res.json(service.buscarPaises(q).stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Obtener país por ID")
    public void getById(HttpRequest req, HttpResponse res) {
        Pais p = service.getRepository().findPaisById(req.getPathParam("id"));
        if (p != null) res.json(DomainMapper.toMap(p));
        else res.status(404).json(Map.of("error", "País no encontrado"));
    }

    @POST
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Registrar nuevo país")
    public void create(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Pais saved = service.crearOActualizarPais(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Actualizar país existente")
    public void update(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Pais saved = service.crearOActualizarPais(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Eliminar país por ID (si no tiene provincias asociadas)")
    public void delete(HttpRequest req, HttpResponse res) {
        try {
            String id = req.getPathParam("id");
            boolean deleted = service.eliminarPais(id);
            if (deleted) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "País no encontrado: " + id));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }
}
