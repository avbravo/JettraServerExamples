package io.jettra.saseip.domain;

import java.util.Objects;

/**
 * Permisos granulares CRUD a nivel de formulario.
 * <p>
 * Regla de negocio invariante: sin permiso de lectura ({@code canRead == false}),
 * no se permiten las acciones {@code canCreate}, {@code canEdit} ni {@code canDelete}.
 */
public record FormPermission(
        String formCode,
        String menuCode,
        String submenuCode,
        boolean canRead,
        boolean canCreate,
        boolean canEdit,
        boolean canDelete
) {
    public FormPermission {
        Objects.requireNonNull(formCode, "El código de formulario es obligatorio");
        formCode = formCode.trim();
        menuCode = menuCode != null ? menuCode.trim() : "";
        submenuCode = submenuCode != null ? submenuCode.trim() : "";
        if (!canRead) {
            canCreate = false;
            canEdit = false;
            canDelete = false;
        }
    }

    public boolean isReadOnly() {
        return canRead && !canCreate && !canEdit && !canDelete;
    }

    public static FormPermission denied(String formCode, String menuCode, String submenuCode) {
        return new FormPermission(formCode, menuCode, submenuCode, false, false, false, false);
    }

    public static FormPermission readOnly(String formCode, String menuCode, String submenuCode) {
        return new FormPermission(formCode, menuCode, submenuCode, true, false, false, false);
    }

    public static FormPermission full(String formCode, String menuCode, String submenuCode) {
        return new FormPermission(formCode, menuCode, submenuCode, true, true, true, true);
    }
}
