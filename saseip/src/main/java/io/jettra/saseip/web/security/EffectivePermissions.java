package io.jettra.saseip.web.security;

import io.jettra.json.JsonObject;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Permisos efectivos del usuario autenticado resueltos por {@code saseipback}
 * ({@code GET /api/v1/permisos/efectivos}) bajo la política jerárquica {@code STRICT_CASCADE}.
 */
public record EffectivePermissions(
        boolean enforced,
        boolean superAdmin,
        Map<String, Boolean> menuAccess,
        Map<String, Boolean> submenuAccess,
        Map<String, FormCrud> formPermissions
) {
    public record FormCrud(boolean canRead, boolean canCreate, boolean canEdit, boolean canDelete) {
        public FormCrud {
            if (!canRead) {
                canCreate = false;
                canEdit = false;
                canDelete = false;
            }
        }

        public boolean isReadOnly() {
            return canRead && !canCreate && !canEdit && !canDelete;
        }
    }

    public static EffectivePermissions allowAll() {
        return new EffectivePermissions(false, true, Map.of(), Map.of(), Map.of());
    }

    public static EffectivePermissions denyAll() {
        return new EffectivePermissions(true, false, Map.of(), Map.of(), Map.of());
    }

    public static EffectivePermissions fromMap(Map<String, Object> raw) {
        if (raw == null || raw.isEmpty()) {
            return allowAll();
        }
        // RF-32 ACCION-1 (fail-closed): si el backend respondió un error de autorización, denegar menús y formularios
        if (raw.containsKey("error")) {
            return denyAll();
        }
        if (!raw.containsKey("menuAccess")) {
            return allowAll();
        }
        boolean superAdmin = Boolean.TRUE.equals(raw.get("superAdmin"));
        Map<String, Boolean> menus = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : asMap(raw.get("menuAccess")).entrySet()) {
            menus.put(String.valueOf(e.getKey()), asBool(e.getValue()));
        }
        Map<String, Boolean> subs = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : asMap(raw.get("submenuAccess")).entrySet()) {
            subs.put(String.valueOf(e.getKey()), asBool(e.getValue()));
        }
        Map<String, FormCrud> forms = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : asMap(raw.get("formPermissions")).entrySet()) {
            Map<?, ?> fm = asMap(e.getValue());
            forms.put(String.valueOf(e.getKey()), new FormCrud(
                    asBool(fm.get("canRead")),
                    asBool(fm.get("canCreate")),
                    asBool(fm.get("canEdit")),
                    asBool(fm.get("canDelete"))
            ));
        }
        return new EffectivePermissions(true, superAdmin,
                Collections.unmodifiableMap(menus),
                Collections.unmodifiableMap(subs),
                Collections.unmodifiableMap(forms));
    }

    public boolean hasMenuAccess(String menuCode) {
        if (!enforced || menuCode == null || menuCode.isBlank()) return true;
        return Boolean.TRUE.equals(menuAccess.get(menuCode));
    }

    public boolean hasSubmenuAccess(String submenuCode) {
        if (!enforced || submenuCode == null || submenuCode.isBlank()) return true;
        return Boolean.TRUE.equals(submenuAccess.get(submenuCode));
    }

    public FormCrud form(String formCode) {
        if (!enforced || formCode == null || formCode.isBlank()) {
            return new FormCrud(true, true, true, true);
        }
        return formPermissions.getOrDefault(formCode, new FormCrud(false, false, false, false));
    }

    public boolean canRead(String formCode) { return form(formCode).canRead(); }
    public boolean canCreate(String formCode) { return form(formCode).canCreate(); }
    public boolean canEdit(String formCode) { return form(formCode).canEdit(); }
    public boolean canDelete(String formCode) { return form(formCode).canDelete(); }
    public boolean isReadOnly(String formCode) { return enforced && form(formCode).isReadOnly(); }

    private static Map<?, ?> asMap(Object obj) {
        if (obj instanceof Map<?, ?> m) return m;
        if (obj instanceof JsonObject jo) return jo.getMap();
        return Map.of();
    }

    private static boolean asBool(Object v) {
        if (v instanceof Boolean b) return b;
        return v != null && "true".equalsIgnoreCase(String.valueOf(v).trim());
    }
}
