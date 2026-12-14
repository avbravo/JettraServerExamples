package io.jettra.saseip.domain;

import java.util.List;
import java.util.Objects;

/**
 * DTO inmutable de respuesta con la matriz completa de permisos de un rol (RF-25).
 */
public record MatrizPermisosResponse(
        String rolId,
        String rolNombre,
        String hierarchyPolicy,
        List<MenuPermisoRecord> catalogo,
        List<PermisoRolRecord> permisos,
        RolePermissionMatrix matriz
) {
    public MatrizPermisosResponse {
        Objects.requireNonNull(rolId, "rolId es obligatorio");
        rolNombre = rolNombre != null ? rolNombre : rolId;
        hierarchyPolicy = hierarchyPolicy != null ? hierarchyPolicy : "STRICT_CASCADE";
        catalogo = catalogo != null ? List.copyOf(catalogo) : List.of();
        permisos = permisos != null ? List.copyOf(permisos) : List.of();
    }
}
