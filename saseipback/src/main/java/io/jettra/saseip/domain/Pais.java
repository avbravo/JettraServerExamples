package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Entidad de dominio inmutable para el catálogo de Países.
 */
public record Pais(
        String id,
        String codigoIso,
        String nombre,
        String codigoTelefonico,
        boolean activo
) {
    public Pais {
        Objects.requireNonNull(id, "El identificador del país es obligatorio");
        Objects.requireNonNull(nombre, "El nombre del país es obligatorio");
    }
}
