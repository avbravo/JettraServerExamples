package io.jettra.saseip.domain;

import java.util.Objects;

public record Proyecto(
        String id,
        String clienteId,
        Departament departament,
        long numeroSecuencial,
        String codigoProyecto,
        String nombreProyecto,
        String direccionUbicacion,
        String telefono,
        String email,
        RepresentanteProyecto representante
) {
    public Proyecto {
        Objects.requireNonNull(id, "El ID de proyecto es obligatorio");
        Objects.requireNonNull(clienteId, "El cliente asociado es mandatorio");
        Objects.requireNonNull(codigoProyecto, "El código de proyecto no puede ser nulo");
        Objects.requireNonNull(nombreProyecto, "El nombre del proyecto es obligatorio");
    }
}
