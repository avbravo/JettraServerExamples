package io.jettra.saseip.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record DetalleItemServicio(
        String id,
        String normaEnsayoId,
        String codigoNorma,
        String descripcion,
        BigDecimal cantidad,
        BigDecimal precioUnitario,
        BigDecimal totalRenglon
) {
    public static DetalleItemServicio calcular(
            String id,
            String normaEnsayoId,
            String codigoNorma,
            String descripcion,
            BigDecimal cantidad,
            BigDecimal precioUnitario
    ) {
        BigDecimal cant = Objects.requireNonNullElse(cantidad, BigDecimal.ZERO);
        BigDecimal precio = Objects.requireNonNullElse(precioUnitario, BigDecimal.ZERO);
        BigDecimal subtotal = cant.multiply(precio).setScale(2, RoundingMode.HALF_UP);
        return new DetalleItemServicio(id, normaEnsayoId, codigoNorma, descripcion, cant, precio, subtotal);
    }
}
