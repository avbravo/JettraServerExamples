package io.jettra.saseip.domain;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Record para administrar los usuarios y roles del sistema asignados mediante
 * tuplas {@link UserRoleAssignment} ({@code Institución + Sede + Departamento + Rol}) — RF-29.
 * <p>
 * Un usuario solo puede tener un rol por departamento, pero puede tener múltiples
 * asignaciones en distintos departamentos, sedes o instituciones.
 */
public record UserAccount(
        String id,
        String username,
        String fullName,
        String email,
        String phone,
        List<String> roles,
        List<String> institutionIds,
        List<String> campusIds,
        List<String> departamentIds,
        boolean active,
        List<UserRoleAssignment> roleAssignments
) {
    public UserAccount(String id,
                       String username,
                       String fullName,
                       String email,
                       String phone,
                       List<String> roles,
                       List<String> institutionIds,
                       List<String> campusIds,
                       List<String> departamentIds,
                       boolean active) {
        this(id, username, fullName, email, phone, roles, institutionIds, campusIds, departamentIds, active, List.of());
    }

    public UserAccount {
        Objects.requireNonNull(id, "El ID de cuenta de usuario es obligatorio");
        Objects.requireNonNull(username, "El username es obligatorio");
        id = id.trim();
        username = username.trim();
        fullName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : username;
        email = email != null ? email.trim() : "";
        phone = phone != null ? phone.trim() : "";
        roleAssignments = roleAssignments != null ? List.copyOf(roleAssignments) : List.of();

        // RF-29: Validar unicidad estricta de 1 rol por departamento para el mismo usuario
        Set<String> seenDepts = new LinkedHashSet<>();
        for (UserRoleAssignment a : roleAssignments) {
            if (a == null) continue;
            String depKey = a.departamentId().toUpperCase(Locale.ROOT);
            if (!seenDepts.add(depKey)) {
                throw new IllegalArgumentException(
                        "Solo se permite asignar un rol por departamento. Departamento duplicado: " + a.departamentId());
            }
        }

        if (!roleAssignments.isEmpty()) {
            Set<String> derivedRoles = new LinkedHashSet<>();
            Set<String> derivedInsts = new LinkedHashSet<>();
            Set<String> derivedCamps = new LinkedHashSet<>();
            Set<String> derivedDepts = new LinkedHashSet<>();
            for (UserRoleAssignment a : roleAssignments) {
                derivedRoles.add(a.role());
                if (!a.institutionId().isBlank()) derivedInsts.add(a.institutionId());
                if (!a.campusId().isBlank()) derivedCamps.add(a.campusId());
                if (!a.departamentId().isBlank()) derivedDepts.add(a.departamentId());
            }
            if (roles != null) {
                for (String r : roles) {
                    if (r != null && !r.isBlank()) {
                        String norm = r.trim().toUpperCase(Locale.ROOT);
                        if ("ADMIN".equals(norm) && derivedRoles.contains("ADMINISTRADOR")) {
                            derivedRoles.add("ADMIN");
                        }
                    }
                }
            }
            roles = List.copyOf(derivedRoles);
            institutionIds = List.copyOf(derivedInsts);
            campusIds = List.copyOf(derivedCamps);
            departamentIds = List.copyOf(derivedDepts);
        } else {
            roles = roles != null ? List.copyOf(roles) : List.of();
            institutionIds = institutionIds != null ? List.copyOf(institutionIds) : List.of();
            campusIds = campusIds != null ? List.copyOf(campusIds) : List.of();
            departamentIds = departamentIds != null ? List.copyOf(departamentIds) : List.of();
        }
    }

    public boolean hasDepartamentAccess(String departamentId) {
        if (departamentId == null || departamentId.isBlank()) return false;
        if (!roleAssignments.isEmpty()) {
            return roleAssignments.stream().anyMatch(a -> departamentId.trim().equalsIgnoreCase(a.departamentId()));
        }
        if (departamentIds.isEmpty()) return true;
        return departamentIds.stream().anyMatch(d -> departamentId.trim().equalsIgnoreCase(d));
    }

    public Optional<String> roleForDepartament(String departamentId) {
        if (departamentId == null || departamentId.isBlank()) return Optional.empty();
        for (UserRoleAssignment a : roleAssignments) {
            if (departamentId.trim().equalsIgnoreCase(a.departamentId())) {
                return Optional.of(a.role());
            }
        }
        return Optional.empty();
    }
}
