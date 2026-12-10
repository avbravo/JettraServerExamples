package io.jettra.saseip.domain;

import java.time.Instant;
import java.util.Objects;

public record Cliente(
        String id,
        String empresaId,
        String sucursalId,
        TipoCliente tipoCliente,
        String identificacion,
        String digitoVerificador,
        String nombreORazonSocial,
        String apellido,
        String sedeInstitucional,
        String direccionCompleta,
        String telefono,
        String fax,
        String correoElectronico,
        String observacion,
        Instant fechaRegistro
) {
    public Cliente {
        Objects.requireNonNull(id, "El ID de cliente es obligatorio");
        Objects.requireNonNull(tipoCliente, "El tipo de cliente debe definirse");
        Objects.requireNonNull(identificacion, "La identificación fiscal/cédula es obligatoria");
        Objects.requireNonNull(nombreORazonSocial, "El nombre o razón social es obligatorio");
        Objects.requireNonNull(correoElectronico, "El correo electrónico es mandatorio para cotizaciones");
        if (empresaId == null) {
            empresaId = "";
        }
        if (sucursalId == null) {
            sucursalId = "";
        }
        if (digitoVerificador == null || digitoVerificador.isBlank()) {
            digitoVerificador = "0";
        }
    }
}
