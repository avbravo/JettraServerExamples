package io.jettra.saseip.domain;

import java.math.BigDecimal;
import java.util.Objects;

public record NormaEnsayo(
        String id,
        String sucursalId,
        CategoriaEnsayo categoria,
        String codigoNorma,
        String descripcion,
        BigDecimal precioUnitario,
        boolean activo
) {
    public NormaEnsayo {
        Objects.requireNonNull(id, "El ID de norma es obligatorio");
        Objects.requireNonNull(categoria, "La categoría de ensayo es obligatoria");
        Objects.requireNonNull(codigoNorma, "El código de norma ASTM/AASHTO es requerido");
        Objects.requireNonNull(precioUnitario, "El precio unitario no puede ser nulo");
    }
}
