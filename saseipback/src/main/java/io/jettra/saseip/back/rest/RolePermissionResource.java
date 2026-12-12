package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.RolePermissionService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.EffectivePermissionsResponse;
import io.jettra.saseip.domain.RolePermissionMatrix;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.core.security.entity.JRole;
import io.jettra.server.core.security.entity.JUser;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Recurso REST para la gestión granular de permisos por rol (RF-26):
 * catálogo de menús/submenús/formularios, consulta/actualización en lote por rol
 * y resolución de permisos efectivos para el operador autenticado.
 */
@Path("/api/v1/permisos")
@Tag(name = "Permisos por Rol", description = "Gestión granular de acceso a menús, submenús, formularios y acciones CRUD por rol")
public class RolePermissionResource {

    private final RolePermissionService permissionService;

    public RolePermissionResource(RolePermissionService permissionService) {
        this.permissionService = permissionService;
    }

    @GET
    @Path("/catalogo")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA", "VISITANTE"})
    @Operation(summary = "Obtener roles configurados y árbol de menús, submenús y formularios disponibles")
    public void catalog(HttpRequest req, HttpResponse res) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("hierarchyPolicy", RolePermissionService.HIERARCHY_POLICY);
        body.put("roles", permissionService.listRoles().stream().map(DomainMapper::toMap).toList());
        body.put("menus", permissionService.getMenuCatalog().stream().map(DomainMapper::toMap).toList());
        body.put("forms", permissionService.getFormCatalog().stream().map(DomainMapper::toMap).toList());
        res.json(body);
    }

    @GET
    @Path("/roles")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA", "VISITANTE"})
    @Operation(summary = "Listar los roles disponibles en el módulo de permisos")
    public void listRoles(HttpRequest req, HttpResponse res) {
        res.json(permissionService.listRoles().stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/roles/{roleId}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Consultar la matriz de permisos asignada a un rol")
    public void getByRole(HttpRequest req, HttpResponse res) {
        try {
            String roleId = req.getPathParam("roleId");
            RolePermissionMatrix matrix = permissionService.getRoleMatrix(roleId);
            res.json(DomainMapper.toMap(matrix));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/roles/{roleId}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Guardar o actualizar en lote la matriz de permisos de menús, submenús y formularios para un rol")
    public void saveByRole(HttpRequest req, HttpResponse res) {
        try {
            String roleId = req.getPathParam("roleId");
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            JUser user = (JUser) req.getAttribute("currentUser");
            String updatedBy = (user != null && user.username() != null) ? user.username() : "system";
            RolePermissionMatrix saved = permissionService.saveRoleMatrix(roleId, payload, updatedBy);
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @GET
    @Path("/efectivos")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA", "VISITANTE", "USER"})
    @Operation(summary = "Consultar los permisos efectivos del usuario autenticado (jerarquía Menú -> Submenú -> Formulario)")
    public void effective(HttpRequest req, HttpResponse res) {
        JUser user = (JUser) req.getAttribute("currentUser");
        String username = (user != null && user.username() != null) ? user.username() : "";
        List<String> roles = new ArrayList<>();
        if (user != null && user.jRoles() != null) {
            for (JRole r : user.jRoles()) {
                if (r != null && r.name() != null && !r.name().isBlank()) {
                    roles.add(r.name().trim());
                }
            }
        }
        EffectivePermissionsResponse effective = permissionService.resolveEffectivePermissions(username, roles);
        res.json(DomainMapper.toMap(effective));
    }
}
