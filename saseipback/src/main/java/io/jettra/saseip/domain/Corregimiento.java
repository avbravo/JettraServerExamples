package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Entidad de dominio inmutable para el catálogo de Corregimientos (asociados a un {@link Distrito}).
 */
public record Corregimiento(
        String id,
        String distritoId,
        String codigo,
        String nombre,
        boolean activo
) {
    public Corregimiento {
        Objects.requireNonNull(id, "El identificador del corregimiento es obligatorio");
        Objects.requireNonNull(distritoId, "El distrito asociado es obligatorio");
        Objects.requireNonNull(nombre, "El nombre del corregimiento es obligatorio");
    }
}
