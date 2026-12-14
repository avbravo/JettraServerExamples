package io.jettra.saseip.domain;

import java.util.List;
import java.util.Objects;

/**
 * DTO inmutable de solicitud para persistir los permisos de un rol (RF-25).
 */
public record GuardarPermisosRequest(
        String rolId,
        List<PermisoRolRecord> permisos
) {
    public GuardarPermisosRequest {
        Objects.requireNonNull(rolId, "rolId es obligatorio");
        rolId = rolId.trim().toUpperCase();
        permisos = permisos != null ? List.copyOf(permisos) : List.of();
    }
}
