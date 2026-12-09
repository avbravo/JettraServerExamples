package io.jettra.saseip.domain;

import java.util.Objects;

public record Tecnico(
        String id,
        String sucursalId,
        String cedula,
        String nombreCompleto,
        String cargo,
        boolean esConductor,
        boolean esAyudante,
        boolean activo
) {
    public Tecnico {
        Objects.requireNonNull(id, "El ID del técnico es obligatorio");
        Objects.requireNonNull(cedula, "La cédula es obligatoria");
        Objects.requireNonNull(nombreCompleto, "El nombre completo es obligatorio");
        Objects.requireNonNull(cargo, "El cargo operativo es obligatorio");
    }
}
