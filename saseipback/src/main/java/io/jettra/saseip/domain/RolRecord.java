package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Record inmutable de rol del sistema para el módulo de permisos (RF-25).
 */
public record RolRecord(
        String id,
        String codigo,
        String descripcion,
        boolean activo
) {
    public RolRecord {
        Objects.requireNonNull(id, "El ID del rol es obligatorio");
        Objects.requireNonNull(codigo, "El código del rol es obligatorio");
        id = id.trim().toUpperCase();
        codigo = codigo.trim().toUpperCase();
        descripcion = descripcion != null ? descripcion.trim() : "";
    }

    public static RolRecord fromDefinition(RoleDefinition def) {
        return new RolRecord(def.id(), def.name(), def.description(), def.active());
    }
}
