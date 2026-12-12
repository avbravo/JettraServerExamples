package io.jettra.saseip.domain;

import java.util.Locale;
import java.util.Objects;

/**
 * Definición de un rol configurable en SASEIP (ej. ADMINISTRADOR, VISITANTE, JEFE_LABORATORIO).
 */
public record RoleDefinition(
        String id,
        String name,
        String description,
        boolean systemRole,
        boolean active
) {
    public RoleDefinition {
        Objects.requireNonNull(id, "El ID del rol es obligatorio");
        Objects.requireNonNull(name, "El nombre del rol es obligatorio");
        id = id.trim().toUpperCase(Locale.ROOT);
        name = name.trim().toUpperCase(Locale.ROOT);
        description = description != null ? description.trim() : "";
    }
}
