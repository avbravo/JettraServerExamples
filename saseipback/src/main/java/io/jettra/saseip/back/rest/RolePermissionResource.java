package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.RolePermissionService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.EffectivePermissionsResponse;
import io.jettra.saseip.domain.MatrizPermisosResponse;
import io.jettra.saseip.domain.RolRecord;
import io.jettra.saseip.domain.RoleDefinition;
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
import java.util.NoSuchElementException;

/**
 * Recurso REST para la gestión granular de permisos por rol (RF-25 / RF-26):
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
        body.put("rolesRecord", permissionService.listRolRecords().stream().map(DomainMapper::toMap).toList());
        body.put("menus", permissionService.getMenuCatalog().stream().map(DomainMapper::toMap).toList());
        body.put("forms", permissionService.getFormCatalog().stream().map(DomainMapper::toMap).toList());
        body.put("catalogo", permissionService.getCatalogoMenusSubmenus().stream().map(DomainMapper::toMap).toList());
        res.json(body);
    }

    @GET
    @Path("/roles")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA", "VISITANTE"})
    @Operation(summary = "Listar los roles disponibles en el módulo de permisos")
    public void listRoles(HttpRequest req, HttpResponse res) {
        res.json(permissionService.listRoles().stream().map(DomainMapper::toMap).toList());
    }

    @POST
    @Path("/roles")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Registrar un nuevo rol del sistema para gestión de permisos (RF-25)")
    public void createRole(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            RoleDefinition saved = permissionService.createOrUpdateRole(payload);
            Map<String, Object> out = new LinkedHashMap<>(DomainMapper.toMap(saved));
            out.putAll(DomainMapper.toMap(RolRecord.fromDefinition(saved)));
            res.status(201).json(out);
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @GET
    @Path("/roles/{roleId}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Consultar la matriz de permisos asignada a un rol")
    public void getByRole(HttpRequest req, HttpResponse res) {
        handleGetByRole(req.getPathParam("roleId"), res);
    }

    @GET
    @Path("/rol/{rolId}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Consultar la matriz de permisos asignada a un rol (RF-25)")
    public void getByRolRf25(HttpRequest req, HttpResponse res) {
        handleGetByRole(req.getPathParam("rolId"), res);
    }

    private void handleGetByRole(String roleId, HttpResponse res) {
        try {
            MatrizPermisosResponse resp = permissionService.getMatrizPermisosResponse(roleId);
            res.json(DomainMapper.toMap(resp));
        } catch (NoSuchElementException e) {
            res.status(404).json(Map.of("error", e.getMessage(), "status", 404));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage(), "status", 400));
        }
    }

    @PUT
    @Path("/roles/{roleId}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Guardar o actualizar en lote la matriz de permisos de menús, submenús y formularios para un rol")
    public void saveByRole(HttpRequest req, HttpResponse res) {
        handleSaveByRole(req.getPathParam("roleId"), req, res);
    }

    @PUT
    @Path("/rol/{rolId}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Guardar o actualizar permisos de un rol (RF-25)")
    public void saveByRolRf25(HttpRequest req, HttpResponse res) {
        handleSaveByRole(req.getPathParam("rolId"), req, res);
    }

    @POST
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Guardar permisos de un rol mediante GuardarPermisosRequest (RF-25)")
    public void savePermissionsPost(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            String rolId = DomainMapper.str(payload, "rolId", DomainMapper.str(payload, "roleId", ""));
            if (rolId.isBlank()) {
                res.status(400).json(Map.of("error", "El campo rolId es obligatorio", "status", 400));
                return;
            }
            JUser user = (JUser) req.getAttribute("currentUser");
            String updatedBy = (user != null && user.username() != null) ? user.username() : "system";
            RolePermissionMatrix saved = permissionService.saveRoleMatrix(rolId, payload, updatedBy);
            res.json(DomainMapper.toMap(permissionService.toMatrizPermisosResponse(saved)));
        } catch (NoSuchElementException e) {
            res.status(404).json(Map.of("error", e.getMessage(), "status", 404));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage(), "status", 400));
        }
    }

    private void handleSaveByRole(String roleId, HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            JUser user = (JUser) req.getAttribute("currentUser");
            String updatedBy = (user != null && user.username() != null) ? user.username() : "system";
            RolePermissionMatrix saved = permissionService.saveRoleMatrix(roleId, payload, updatedBy);
            res.json(DomainMapper.toMap(permissionService.toMatrizPermisosResponse(saved)));
        } catch (NoSuchElementException e) {
            res.status(404).json(Map.of("error", e.getMessage(), "status", 404));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage(), "status", 400));
        }
    }

    @DELETE
    @Path("/rol/{rolId}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Eliminar o restablecer permisos de un rol (RF-25)")
    public void deleteByRol(HttpRequest req, HttpResponse res) {
        handleDeleteByRol(req.getPathParam("rolId"), res);
    }

    @DELETE
    @Path("/roles/{roleId}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Eliminar o restablecer permisos de un rol por roleId")
    public void deleteByRole(HttpRequest req, HttpResponse res) {
        handleDeleteByRol(req.getPathParam("roleId"), res);
    }

    private void handleDeleteByRol(String roleId, HttpResponse res) {
        try {
            boolean deleted = permissionService.deletePermissionsByRolId(roleId);
            res.json(Map.of("deleted", deleted, "rolId", RolePermissionService.normalizeRole(roleId)));
        } catch (NoSuchElementException e) {
            res.status(404).json(Map.of("error", e.getMessage(), "status", 404));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage(), "status", 400));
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
        // RF-27: Si el usuario multi-rol seleccionó un activeRole en el login, resolver permisos para ese rol específico
        String activeRole = req.getQueryParam("activeRole");
        String resolvedActiveRole = null;
        if (activeRole != null && !activeRole.isBlank()) {
            String normActive = RolePermissionService.normalizeRole(activeRole);
            boolean belongsToUser = roles.stream().anyMatch(r -> RolePermissionService.normalizeRole(r).equals(normActive))
                    || ("ADMINISTRADOR".equals(normActive) && roles.stream().anyMatch(r -> "ADMIN".equalsIgnoreCase(r)));
            if (belongsToUser) {
                roles = List.of(normActive);
                resolvedActiveRole = normActive;
            }
        }
        EffectivePermissionsResponse effective = permissionService.resolveEffectivePermissions(username, roles);
        Map<String, Object> out = new java.util.LinkedHashMap<>(DomainMapper.toMap(effective));
        if (resolvedActiveRole != null) {
            out.put("activeRole", resolvedActiveRole);
        }
        res.json(out);
    }
}
