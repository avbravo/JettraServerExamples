package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Recurso de menú, submenú y formulario gestionable en la matriz de permisos (RF-25).
 */
public record MenuPermisoRecord(
        String id,
        String menuCode,
        String menuLabel,
        String submenuCode,
        String label,
        String route,
        int orden,
        boolean supportsCrud
) {
    public MenuPermisoRecord {
        Objects.requireNonNull(id, "El ID del recurso es obligatorio");
        Objects.requireNonNull(menuCode, "El código de menú es obligatorio");
        Objects.requireNonNull(submenuCode, "El código de submenú es obligatorio");
        label = label != null ? label.trim() : id;
        route = route != null ? route.trim() : "/";
    }
}
