package io.jettra.saseip.domain;

import java.util.List;
import java.util.Objects;

/**
 * Record para administrar los usuarios y roles del sistema asignados a
 * múltiples {@link Institution}, {@link Campus} y {@link Departament}.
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
        boolean active
) {
    public UserAccount {
        Objects.requireNonNull(id, "El ID de cuenta de usuario es obligatorio");
        Objects.requireNonNull(username, "El username es obligatorio");
        id = id.trim();
        username = username.trim();
        fullName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : username;
        email = email != null ? email.trim() : "";
        phone = phone != null ? phone.trim() : "";
        roles = roles != null ? List.copyOf(roles) : List.of();
        institutionIds = institutionIds != null ? List.copyOf(institutionIds) : List.of();
        campusIds = campusIds != null ? List.copyOf(campusIds) : List.of();
        departamentIds = departamentIds != null ? List.copyOf(departamentIds) : List.of();
    }

    public boolean hasDepartamentAccess(String departamentId) {
        if (departamentId == null || departamentId.isBlank()) return false;
        if (departamentIds.isEmpty()) return true;
        return departamentIds.stream().anyMatch(d -> departamentId.trim().equalsIgnoreCase(d));
    }
}
