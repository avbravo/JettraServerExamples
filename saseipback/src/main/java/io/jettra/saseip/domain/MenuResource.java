package io.jettra.saseip.domain;

import java.util.List;
import java.util.Objects;

/**
 * Recurso de menú principal de navegación con sus submenús asociados.
 */
public record MenuResource(
        String menuCode,
        String groupKey,
        String label,
        List<SubmenuResource> submenus
) {
    public MenuResource {
        Objects.requireNonNull(menuCode, "El código de menú es obligatorio");
        menuCode = menuCode.trim();
        groupKey = groupKey != null ? groupKey.trim() : menuCode.toLowerCase();
        label = label != null ? label.trim() : menuCode;
        submenus = submenus != null ? List.copyOf(submenus) : List.of();
    }
}
