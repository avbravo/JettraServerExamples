package io.jettra.saseip.domain;

import java.util.Objects;

public record EmpresaInstitucion(
        String id,
        String nombre,
        String siglas,
        String ruc,
        String dv,
        String direccionSedeCentral
) {
    public EmpresaInstitucion {
        Objects.requireNonNull(id, "El identificador de la institución no puede ser nulo");
        Objects.requireNonNull(nombre, "El nombre de la institución es obligatorio");
    }
}
