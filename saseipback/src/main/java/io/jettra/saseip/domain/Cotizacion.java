package io.jettra.saseip.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public record Cotizacion(
        String id,
        String sucursalId,
        long numeroCotizacion,
        String codigoCotizacion,
        LocalDate fechaEmision,
        String laboratorio,
        CategoriaEnsayo categoriaEnsayo,
        String lugarEnsayo,
        String clienteId,
        String proyectoId,
        List<DetalleItemServicio> items,
        BigDecimal costoTotal,
        int diasHabilesEntrega,
        String observacion,
        List<String> clausulasIds,
        EstadoDocumento estado,
        String usuarioEmisorId,
        Instant timestampCreacion
) {
    public Cotizacion {
        Objects.requireNonNull(id, "El ID de la cotización es obligatorio");
        Objects.requireNonNull(clienteId, "El cliente remitente es obligatorio");
        Objects.requireNonNull(proyectoId, "El proyecto es obligatorio");
        items = (items == null) ? List.of() : List.copyOf(items);
        clausulasIds = (clausulasIds == null) ? List.of() : List.copyOf(clausulasIds);
    }
}
