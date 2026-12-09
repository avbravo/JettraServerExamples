package io.jettra.saseip.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record FilaReporteCotizacionOrdenExcel(
        long secuencial,
        LocalDate fecha,
        String nombreCliente,
        String detalleCotizacion,
        BigDecimal costoBalboas,
        String responsableTecnico,
        String emitidoPorUsuario
) {
    public FilaReporteCotizacionOrdenExcel {
        Objects.requireNonNull(nombreCliente, "El cliente es mandatorio");
        Objects.requireNonNull(costoBalboas, "El costo total es obligatorio");
    }
}
