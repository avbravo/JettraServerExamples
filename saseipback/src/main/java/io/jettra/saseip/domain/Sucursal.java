package io.jettra.saseip.domain;

import java.util.Objects;

public record Sucursal(
        String id,
        String empresaId,
        String nombreSede,
        String codigoCentro,
        String provincia,
        String direccion,
        String telefono
) {
    public Sucursal {
        Objects.requireNonNull(id, "El identificador de la sucursal es obligatorio");
        Objects.requireNonNull(empresaId, "El id de empresa padre es obligatorio");
        Objects.requireNonNull(nombreSede, "El nombre de la sede es obligatorio");
    }
}
