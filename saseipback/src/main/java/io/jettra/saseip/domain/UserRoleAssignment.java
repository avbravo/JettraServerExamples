package io.jettra.saseip.domain;

import java.util.Locale;
import java.util.Objects;

/**
 * Asignación de un rol institucional específico a un usuario dentro de una
 * combinación única de {@code Institución + Sede (Campus) + Departamento + Rol} (RF-29).
 * <p>
 * Regla de negocio: un usuario solo puede tener un rol por departamento, pero puede
 * poseer múltiples asignaciones en distintos departamentos, sedes o instituciones.
 */
public record UserRoleAssignment(
        String institutionId,
        String campusId,
        String departamentId,
        String role
) {
    public UserRoleAssignment {
        Objects.requireNonNull(departamentId, "El departamento es obligatorio en la asignación de rol");
        Objects.requireNonNull(role, "El rol es obligatorio en la asignación de rol");
        institutionId = institutionId != null ? institutionId.trim() : "";
        campusId = campusId != null ? campusId.trim() : "";
        departamentId = departamentId.trim();
        role = role.trim().toUpperCase(Locale.ROOT);
        if (departamentId.isBlank()) {
            throw new IllegalArgumentException("El departamento es obligatorio en la asignación de rol.");
        }
        if (role.isBlank()) {
            throw new IllegalArgumentException("El rol es obligatorio en la asignación de rol.");
        }
    }
}
