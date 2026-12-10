package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Entidad de dominio inmutable para el catálogo de Distritos (asociados a una {@link Provincia}).
 */
public record Distrito(
        String id,
        String provinciaId,
        String codigo,
        String nombre,
        boolean activo
) {
    public Distrito {
        Objects.requireNonNull(id, "El identificador del distrito es obligatorio");
        Objects.requireNonNull(provinciaId, "La provincia asociada es obligatoria");
        Objects.requireNonNull(nombre, "El nombre del distrito es obligatorio");
    }
}
