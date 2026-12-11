package io.jettra.saseip.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Entidad que representa un Acuerdo institucional / comercial celebrado con un {@link Cliente}.
 */
public record Acuerdo(
        String id,
        String acuerdo,
        Cliente cliente,
        String descripcion,
        BigDecimal monto,
        LocalDate fechainicio,
        LocalDate fechafin
) {
    public Acuerdo {
        Objects.requireNonNull(id, "El ID del acuerdo es obligatorio");
        Objects.requireNonNull(acuerdo, "El código o nombre del acuerdo es obligatorio");
        Objects.requireNonNull(cliente, "El cliente asociado al acuerdo es obligatorio");
        id = id.trim();
        acuerdo = acuerdo.trim();
        descripcion = descripcion != null ? descripcion.trim() : "";
        monto = monto != null ? monto : BigDecimal.ZERO;
    }
}
