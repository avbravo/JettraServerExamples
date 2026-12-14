package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Permiso granular de un rol sobre un recurso (menú/submenú/formulario) y operaciones CRUD (RF-25).
 */
public record PermisoRolRecord(
        String id,
        String rolId,
        String recursoId,
        String menuCode,
        String submenuCode,
        boolean leer,
        boolean crear,
        boolean editar,
        boolean eliminar
) {
    public PermisoRolRecord {
        Objects.requireNonNull(rolId, "El rolId es obligatorio");
        Objects.requireNonNull(recursoId, "El recursoId es obligatorio");
        id = (id != null && !id.isBlank()) ? id.trim() : rolId.trim().toUpperCase() + ":" + recursoId.trim();
        rolId = rolId.trim().toUpperCase();
        recursoId = recursoId.trim();
        menuCode = menuCode != null ? menuCode.trim() : "";
        submenuCode = submenuCode != null ? submenuCode.trim() : "";
        if (!leer) {
            crear = false;
            editar = false;
            eliminar = false;
        }
    }
}
