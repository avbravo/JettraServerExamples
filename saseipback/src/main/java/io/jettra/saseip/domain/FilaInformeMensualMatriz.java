package io.jettra.saseip.domain;

import java.math.BigDecimal;
import java.util.Objects;

public record FilaInformeMensualMatriz(
        String nombreMes,
        int mesNumero,
        BigDecimal capacidadSoporteSuelo,
        BigDecimal compresionBloquesCilindros,
        BigDecimal sueloSubrasantes,
        BigDecimal otros,
        BigDecimal percolacion,
        BigDecimal concreto,
        BigDecimal materiales,
        BigDecimal agrimensura,
        BigDecimal totalMes
) {
    public FilaInformeMensualMatriz {
        Objects.requireNonNull(nombreMes, "El mes es mandatorio");
    }
}
