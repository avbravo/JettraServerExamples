package io.jettra.saseip.web.security;

/**
 * Contexto por hilo (seguro para Virtual Threads) que expone los {@link EffectivePermissions}
 * dinámicos cargados desde la base de datos ({@code saseipback /api/v1/permisos/efectivos})
 * a todas las vistas {@code *FluxView} durante el renderizado en servidor (RF-27).
 * <p>
 * Reemplaza las anotaciones estáticas con roles fijos en código ({@code @PageWidgetAllow})
 * por validación dinámica contra la matriz de permisos configurada en {@code /permisos}.
 */
public final class PermissionContext {

    private static final ThreadLocal<EffectivePermissions> CURRENT = new ThreadLocal<>();

    private PermissionContext() {
    }

    public static void set(EffectivePermissions permissions) {
        CURRENT.set(permissions != null ? permissions : EffectivePermissions.allowAll());
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static EffectivePermissions current() {
        EffectivePermissions p = CURRENT.get();
        return p != null ? p : EffectivePermissions.allowAll();
    }

    public static boolean isEnforced() {
        return current().enforced();
    }

    public static boolean hasMenuAccess(String menuCode) {
        return current().hasMenuAccess(menuCode);
    }

    public static boolean hasSubmenuAccess(String submenuCode) {
        return current().hasSubmenuAccess(submenuCode);
    }

    public static boolean canRead(String formCode) {
        return current().canRead(formCode);
    }

    public static boolean canCreate(String formCode) {
        return current().canCreate(formCode);
    }

    public static boolean canEdit(String formCode) {
        return current().canEdit(formCode);
    }

    public static boolean canDelete(String formCode) {
        return current().canDelete(formCode);
    }
}
