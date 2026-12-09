package io.jettra.saseip.domain;

import java.util.Objects;

public record RepresentanteProyecto(
        String identificacion,
        String digitoVerificador,
        String nombreCompleto,
        String telefono
) {
    public RepresentanteProyecto {
        Objects.requireNonNull(identificacion, "La identificación del residente es obligatoria");
        Objects.requireNonNull(nombreCompleto, "El nombre del representante es obligatorio");
        if (digitoVerificador == null || digitoVerificador.isBlank()) {
            digitoVerificador = "0";
        }
    }
}
