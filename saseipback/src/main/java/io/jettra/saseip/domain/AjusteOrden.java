package io.jettra.saseip.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record AjusteOrden(
        String id,
        Instant fechaAjuste,
        String motivo,
        BigDecimal costoAnterior,
        BigDecimal costoNuevo,
        String usuarioAjustadorId
) {
    public AjusteOrden {
        Objects.requireNonNull(id, "El ID de ajuste es obligatorio");
        Objects.requireNonNull(motivo, "El motivo de ajuste es mandatorio");
        Objects.requireNonNull(usuarioAjustadorId, "El responsable del ajuste es obligatorio");
    }
}
