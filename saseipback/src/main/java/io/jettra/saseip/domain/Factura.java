package io.jettra.saseip.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record Factura(
        String id,
        Departament departament,
        String ordenTrabajoId,
        long numeroFacturaFiscal,
        LocalDate fechaFactura,
        BigDecimal subtotalServicios,
        BigDecimal cargoTransporte,
        BigDecimal cargoHonorariosTecnicos,
        BigDecimal descuento,
        BigDecimal totalAPagar,
        EstadoDocumento estado,
        String usuarioFacturadorId
) {
    public Factura {
        Objects.requireNonNull(id, "El ID de factura es obligatorio");
        Objects.requireNonNull(ordenTrabajoId, "La orden de trabajo asociada es requerida");
    }
}
