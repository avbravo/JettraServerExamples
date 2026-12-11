package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Entidad institucional raíz (ej. UTP — Universidad Tecnológica de Panamá).
 */
public record Institution(
        String id,
        String code,
        String name,
        String ruc,
        String dv,
        String address,
        boolean active
) {
    public Institution {
        Objects.requireNonNull(id, "El ID de la institución es obligatorio");
        Objects.requireNonNull(name, "El nombre de la institución es obligatorio");
        id = id.trim();
        code = code != null ? code.trim().toUpperCase() : "";
        name = name.trim();
        ruc = ruc != null ? ruc.trim() : "";
        dv = dv != null ? dv.trim() : "0";
        address = address != null ? address.trim() : "";
    }
}
