package io.jettra.saseip.domain;

import java.util.List;
import java.util.Map;

/**
 * Respuesta DTO con los permisos efectivos resueltos para el usuario autenticado,
 * tras aplicar la jerarquía estricta Menú -> Submenú -> Formulario y la unión de roles.
 */
public record EffectivePermissionsResponse(
        String username,
        List<String> roles,
        boolean superAdmin,
        String hierarchyPolicy,
        Map<String, Boolean> menuAccess,
        Map<String, Boolean> submenuAccess,
        Map<String, FormPermission> formPermissions
) {
    public EffectivePermissionsResponse {
        username = username != null ? username.trim() : "";
        roles = roles != null ? List.copyOf(roles) : List.of();
        hierarchyPolicy = (hierarchyPolicy != null && !hierarchyPolicy.isBlank()) ? hierarchyPolicy : "STRICT_CASCADE";
        menuAccess = menuAccess != null ? Map.copyOf(menuAccess) : Map.of();
        submenuAccess = submenuAccess != null ? Map.copyOf(submenuAccess) : Map.of();
        formPermissions = formPermissions != null ? Map.copyOf(formPermissions) : Map.of();
    }
}
