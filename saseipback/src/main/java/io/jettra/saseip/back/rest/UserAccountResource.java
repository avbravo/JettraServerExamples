package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.UserAccount;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.core.security.service.JettraSecurityService;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.util.Map;

/**
 * Recurso REST para la administración de usuarios, roles y asignaciones multi-campus / multi-departamento ({@link UserAccount}).
 */
@Path("/api/v1/usuarios")
@Tag(name = "Usuarios y Roles", description = "Administración de usuarios, roles y asignaciones a Instituciones, Campus y Departamentos")
public class UserAccountResource {

    private final SaseipService service;
    private final JettraSecurityService securityService;

    public UserAccountResource(SaseipService service, JettraSecurityService securityService) {
        this.service = service;
        this.securityService = securityService;
    }

    @GET
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Listar o buscar cuentas de usuario con sus roles, campus y departamentos asignados")
    public void list(HttpRequest req, HttpResponse res) {
        String q = req.getQueryParam("q");
        String departamentId = req.getQueryParam("departamentId");
        res.json(service.buscarUserAccounts(departamentId, q).stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Obtener cuenta de usuario por ID o username")
    public void getById(HttpRequest req, HttpResponse res) {
        String id = req.getPathParam("id");
        UserAccount ua = service.getRepository().findUserAccountById(id);
        if (ua == null) ua = service.getRepository().findUserAccountByUsername(id);
        if (ua != null) res.json(DomainMapper.toMap(ua));
        else res.status(404).json(Map.of("error", "Usuario no encontrado"));
    }

    @POST
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Registrar usuario del sistema con roles y asignación multi-campus / multi-departamento")
    public void create(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            UserAccount saved = service.crearOActualizarUserAccount(payload, null, securityService);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Actualizar usuario, roles y asignaciones de campus/departamentos")
    public void update(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            UserAccount saved = service.crearOActualizarUserAccount(payload, req.getPathParam("id"), securityService);
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Eliminar cuenta de usuario por ID")
    public void delete(HttpRequest req, HttpResponse res) {
        String id = req.getPathParam("id");
        boolean deleted = service.eliminarUserAccount(id);
        if (deleted) res.json(Map.of("deleted", true, "id", id));
        else res.status(404).json(Map.of("error", "Usuario no encontrado: " + id));
    }
}
