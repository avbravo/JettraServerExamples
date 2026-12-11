package io.jettra.saseip.domain;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Entidad persistente que representa una Categoría de Ensayo del catálogo LSEMA
 * (ej. Capacidad de Soporte de Suelo, Concreto, Percolación, Agrimensura, etc.).
 */
public record CategoriaEnsayo(
        String id,
        String codigo,
        String descripcion,
        boolean activo
) {
    public static final String CAPACIDAD_SOPORTE_SUELO = "CAPACIDAD_SOPORTE_SUELO";
    public static final String COMPRESION_BLOQUES_CILINDROS_VIGUETAS = "COMPRESION_BLOQUES_CILINDROS_VIGUETAS";
    public static final String SUELO_SUBRASANTES_SUB_BASE_BASE = "SUELO_SUBRASANTES_SUB_BASE_BASE";
    public static final String OTROS = "OTROS";
    public static final String PERCOLACION = "PERCOLACION";
    public static final String CONCRETO = "CONCRETO";
    public static final String MATERIALES = "MATERIALES";
    public static final String AGRIMENSURA = "AGRIMENSURA";

    private static final Map<String, String> DESCRIPCIONES_BASE = Map.of(
            CAPACIDAD_SOPORTE_SUELO, "Capacidad de Soporte de Suelo",
            COMPRESION_BLOQUES_CILINDROS_VIGUETAS, "Compresión a bloques, cilindros y viguetas",
            SUELO_SUBRASANTES_SUB_BASE_BASE, "Suelo, subrasantes, sub_base y base",
            OTROS, "Otros",
            PERCOLACION, "Percolación",
            CONCRETO, "Concreto",
            MATERIALES, "Materiales",
            AGRIMENSURA, "Agrimensura"
    );

    public CategoriaEnsayo {
        Objects.requireNonNull(id, "El ID de categoría de ensayo es obligatorio");
        Objects.requireNonNull(codigo, "El código de categoría de ensayo es obligatorio");
        Objects.requireNonNull(descripcion, "La descripción de categoría de ensayo es obligatoria");
        id = id.trim();
        codigo = normalizeCodigo(codigo);
        descripcion = descripcion.trim();
    }

    public static String normalizeCodigo(String raw) {
        if (raw == null || raw.isBlank()) {
            return OTROS;
        }
        String normalized = raw.trim()
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        return normalized.isBlank() ? OTROS : normalized;
    }

    public static String defaultDescripcion(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return DESCRIPCIONES_BASE.get(OTROS);
        }
        String norm = normalizeCodigo(codigo);
        return DESCRIPCIONES_BASE.getOrDefault(norm, codigo.trim());
    }
}
