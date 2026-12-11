package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Campus o Centro Regional perteneciente a una {@link Institution} (ej. Azuero, Veraguas).
 */
public record Campus(
        String id,
        String institutionId,
        String code,
        String name,
        String province,
        String address,
        String phone,
        boolean active
) {
    public Campus {
        Objects.requireNonNull(id, "El ID del campus es obligatorio");
        Objects.requireNonNull(institutionId, "La institución asociada al campus es obligatoria");
        Objects.requireNonNull(name, "El nombre del campus es obligatorio");
        id = id.trim();
        institutionId = institutionId.trim();
        code = code != null ? code.trim().toUpperCase() : "";
        name = name.trim();
        province = province != null ? province.trim() : "";
        address = address != null ? address.trim() : "";
        phone = phone != null ? phone.trim() : "";
    }
}
