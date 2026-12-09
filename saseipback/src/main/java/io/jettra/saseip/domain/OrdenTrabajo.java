package io.jettra.saseip.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public record OrdenTrabajo(
        String id,
        String sucursalId,
        long numeroOrden,
        String codigoOrden,
        String cotizacionId,
        LocalDate fechaRegistro,
        String laboratorio,
        Departamento departamento,
        CategoriaEnsayo categoriaEnsayo,
        String clienteId,
        String proyectoId,
        List<String> tecnicosAsignadosIds,
        String conductorAyudanteId,
        TipoServicioOrden tipoServicio,
        String numeroConvenio,
        String notaSolicitud,
        ModalidadPago modalidadPago,
        List<DetalleItemServicio> items,
        BigDecimal granTotal,
        BigDecimal abonoSugerido,
        BigDecimal abonoRegistrado,
        BigDecimal saldoPendiente,
        TipoMuestra tipoMuestra,
        String descripcionMuestra,
        int diasConservacionMuestra,
        String especificacionesMuestra,
        String codigoInformeCEI,
        List<AjusteOrden> historialAjustes,
        EstadoDocumento estado,
        String motivoAnulacion,
        String usuarioRegistroId,
        Instant timestampCreacion
) {
    public OrdenTrabajo {
        Objects.requireNonNull(id, "El ID de la orden es obligatorio");
        Objects.requireNonNull(codigoOrden, "El código secuencial es obligatorio");
        tecnicosAsignadosIds = (tecnicosAsignadosIds == null) ? List.of() : List.copyOf(tecnicosAsignadosIds);
        items = (items == null) ? List.of() : List.copyOf(items);
        historialAjustes = (historialAjustes == null) ? List.of() : List.copyOf(historialAjustes);
    }
}
