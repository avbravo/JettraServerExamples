package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Recurso de formulario o vista operativa gestionable en la matriz de permisos.
 */
public record FormResource(
        String formCode,
        String menuCode,
        String submenuCode,
        String label,
        String route,
        boolean supportsCrud
) {
    public FormResource {
        Objects.requireNonNull(formCode, "El código de formulario es obligatorio");
        Objects.requireNonNull(menuCode, "El código de menú es obligatorio");
        Objects.requireNonNull(submenuCode, "El código de submenú es obligatorio");
        formCode = formCode.trim();
        menuCode = menuCode.trim();
        submenuCode = submenuCode.trim();
        label = label != null ? label.trim() : formCode;
        route = route != null ? route.trim() : "/";
    }
}
