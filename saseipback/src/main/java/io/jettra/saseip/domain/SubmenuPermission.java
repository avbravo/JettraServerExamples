package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Permiso de acceso a un submenú para un rol.
 */
public record SubmenuPermission(
        String submenuCode,
        String menuCode,
        boolean submenuAccess
) {
    public SubmenuPermission {
        Objects.requireNonNull(submenuCode, "El código de submenú es obligatorio");
        Objects.requireNonNull(menuCode, "El código de menú es obligatorio");
        submenuCode = submenuCode.trim();
        menuCode = menuCode.trim();
    }
}
