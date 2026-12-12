package io.jettra.saseip.domain;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Matriz completa de permisos asignados a un rol (menús, submenús y acciones CRUD por formulario).
 */
public record RolePermissionMatrix(
        String id,
        String roleId,
        String roleName,
        List<MenuPermission> menus,
        List<SubmenuPermission> submenus,
        List<FormPermission> forms,
        String updatedBy,
        String updatedAt
) {
    public RolePermissionMatrix {
        Objects.requireNonNull(roleId, "El roleId es obligatorio");
        roleId = roleId.trim().toUpperCase(Locale.ROOT);
        id = (id != null && !id.isBlank()) ? id.trim().toUpperCase(Locale.ROOT) : roleId;
        roleName = (roleName != null && !roleName.isBlank()) ? roleName.trim().toUpperCase(Locale.ROOT) : roleId;
        menus = menus != null ? List.copyOf(menus) : List.of();
        submenus = submenus != null ? List.copyOf(submenus) : List.of();
        forms = forms != null ? List.copyOf(forms) : List.of();
        updatedBy = updatedBy != null ? updatedBy.trim() : "system";
        updatedAt = updatedAt != null ? updatedAt.trim() : "";
    }
}
