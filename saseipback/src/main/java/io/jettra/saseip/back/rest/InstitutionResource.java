package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.Institution;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.util.Map;

/**
 * Recurso REST para la administración del catálogo de {@link Institution}.
 */
@Path("/api/v1/institutions")
@Tag(name = "Institutions", description = "Administración de Instituciones (ej. UTP)")
public class InstitutionResource {

    private final SaseipService service;

    public InstitutionResource(SaseipService service) {
        this.service = service;
    }

    @GET
    @Path("")
    @PermitAll
    @Operation(summary = "Listar o buscar instituciones por código, nombre o RUC")
    public void list(HttpRequest req, HttpResponse res) {
        String q = req.getQueryParam("q");
        res.json(service.buscarInstitutions(q).stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/{id}")
    @PermitAll
    @Operation(summary = "Obtener institución por ID")
    public void getById(HttpRequest req, HttpResponse res) {
        Institution inst = service.getRepository().findInstitutionById(req.getPathParam("id"));
        if (inst != null) res.json(DomainMapper.toMap(inst));
        else res.status(404).json(Map.of("error", "Institución no encontrada"));
    }

    @POST
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Registrar nueva institución")
    public void create(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Institution saved = service.crearOActualizarInstitution(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Actualizar institución existente")
    public void update(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Institution saved = service.crearOActualizarInstitution(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Eliminar institución por ID (si no tiene campus asociados)")
    public void delete(HttpRequest req, HttpResponse res) {
        try {
            String id = req.getPathParam("id");
            boolean deleted = service.eliminarInstitution(id);
            if (deleted) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "Institución no encontrada: " + id));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }
}
