package io.jettra.saseip.domain;

import java.util.Objects;

public record ClausulaCotizacion(
        String id,
        int orden,
        String texto,
        boolean esGeneral,
        CategoriaEnsayo categoriaAsociada
) {
    public ClausulaCotizacion {
        Objects.requireNonNull(id, "El ID de cláusula es requerido");
        Objects.requireNonNull(texto, "El contenido de la cláusula no puede estar vacío");
    }
}
