package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Entidad de dominio inmutable para el catálogo de Provincias (asociadas a un {@link Pais}).
 */
public record Provincia(
        String id,
        String paisId,
        String codigo,
        String nombre,
        boolean activo
) {
    public Provincia {
        Objects.requireNonNull(id, "El identificador de la provincia es obligatorio");
        Objects.requireNonNull(paisId, "El país asociado es obligatorio");
        Objects.requireNonNull(nombre, "El nombre de la provincia es obligatorio");
    }
}
