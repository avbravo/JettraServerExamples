package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Recurso de submenú asociado a un menú principal de navegación.
 */
public record SubmenuResource(
        String submenuCode,
        String menuCode,
        String label,
        String route,
        String formCode
) {
    public SubmenuResource {
        Objects.requireNonNull(submenuCode, "El código de submenú es obligatorio");
        Objects.requireNonNull(menuCode, "El código de menú es obligatorio");
        submenuCode = submenuCode.trim();
        menuCode = menuCode.trim();
        label = label != null ? label.trim() : submenuCode;
        route = route != null ? route.trim() : "/";
        formCode = formCode != null ? formCode.trim() : "";
    }
}
