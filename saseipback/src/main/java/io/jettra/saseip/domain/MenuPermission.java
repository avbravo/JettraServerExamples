package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Permiso de acceso a un menú principal para un rol.
 */
public record MenuPermission(
        String menuCode,
        boolean menuAccess
) {
    public MenuPermission {
        Objects.requireNonNull(menuCode, "El código de menú es obligatorio");
        menuCode = menuCode.trim();
    }
}
