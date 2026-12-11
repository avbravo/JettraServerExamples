package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Departamento operativo perteneciente a un {@link Campus} e {@link Institution}
 * (ej. LSEMA, TALLER DE PRODUCCION, FATLAB). Cada departamento mantiene secuencias
 * numéricas independientes para Proyectos, Cotizaciones, Órdenes de Trabajo y Facturas.
 */
public record Departament(
        String id,
        String institutionId,
        String campusId,
        String code,
        String name,
        String description,
        boolean active
) {
    public Departament {
        Objects.requireNonNull(id, "El ID del departamento es obligatorio");
        Objects.requireNonNull(institutionId, "La institución asociada al departamento es obligatoria");
        Objects.requireNonNull(campusId, "El campus asociado al departamento es obligatorio");
        Objects.requireNonNull(name, "El nombre del departamento es obligatorio");
        id = id.trim();
        institutionId = institutionId.trim();
        campusId = campusId.trim();
        code = code != null ? code.trim().toUpperCase() : "";
        name = name.trim();
        description = description != null ? description.trim() : "";
    }
}
