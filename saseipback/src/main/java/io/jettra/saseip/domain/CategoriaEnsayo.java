package io.jettra.saseip.domain;

public enum CategoriaEnsayo {
    CAPACIDAD_SOPORTE_SUELO("Capacidad de Soporte de Suelo"),
    COMPRESION_BLOQUES_CILINDROS_VIGUETAS("Compresión a bloques, cilindros y viguetas"),
    SUELO_SUBRASANTES_SUB_BASE_BASE("Suelo, subrasantes, sub_base y base"),
    OTROS("Otros"),
    PERCOLACION("Percolación"),
    CONCRETO("Concreto"),
    MATERIALES("Materiales"),
    AGRIMENSURA("Agrimensura");

    private final String descripcion;

    CategoriaEnsayo(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
