package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.Departament;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.util.Map;

/**
 * Recurso REST para la administración de {@link Departament} por {@code Institution} y {@code Campus}.
 */
@Path("/api/v1/departaments")
@Tag(name = "Departaments", description = "Administración de Departamentos por Campus e Institución")
public class DepartamentResource {

    private final SaseipService service;

    public DepartamentResource(SaseipService service) {
        this.service = service;
    }

    @GET
    @Path("")
    @PermitAll
    @Operation(summary = "Listar o buscar departamentos (filtrables por institutionId, campusId y q)")
    public void list(HttpRequest req, HttpResponse res) {
        String institutionId = req.getQueryParam("institutionId");
        String campusId = req.getQueryParam("campusId");
        String q = req.getQueryParam("q");
        res.json(service.buscarDepartaments(institutionId, campusId, q).stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/{id}")
    @PermitAll
    @Operation(summary = "Obtener departamento por ID")
    public void getById(HttpRequest req, HttpResponse res) {
        Departament d = service.getRepository().findDepartamentById(req.getPathParam("id"));
        if (d != null) res.json(DomainMapper.toMap(d));
        else res.status(404).json(Map.of("error", "Departamento no encontrado"));
    }

    @POST
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Registrar nuevo departamento asociado a un campus e institución")
    public void create(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Departament saved = service.crearOActualizarDepartament(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Actualizar departamento existente")
    public void update(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Departament saved = service.crearOActualizarDepartament(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Eliminar departamento por ID")
    public void delete(HttpRequest req, HttpResponse res) {
        try {
            String id = req.getPathParam("id");
            boolean deleted = service.eliminarDepartament(id);
            if (deleted) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "Departamento no encontrado: " + id));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }
}
