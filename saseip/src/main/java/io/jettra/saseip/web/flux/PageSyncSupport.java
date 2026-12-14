package io.jettra.saseip.web.flux;

import io.jettra.flux.sync.JettraPageSincronized;
import io.jettra.flux.sync.JettraSyncManager;
import io.jettra.flux.sync.SyncType;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Puente de sincronización en tiempo real entre las vistas anotadas con
 * {@link JettraPageSincronized} y {@link JettraSyncManager} de JettraFlux (RF-28).
 */
public final class PageSyncSupport {

    private static final Map<String, Class<?>> PAGE_VIEW_REGISTRY = Map.ofEntries(
            Map.entry("clientes", ClientesProyectosFluxView.class),
            Map.entry("proyectos", ClientesProyectosFluxView.class),
            Map.entry("empresas", EmpresasSucursalesFluxView.class),
            Map.entry("sucursales", EmpresasSucursalesFluxView.class),
            Map.entry("tecnicos", TecnicosNormasFluxView.class),
            Map.entry("normas", TecnicosNormasFluxView.class),
            Map.entry("cotizaciones", CotizacionOrdenFluxView.class),
            Map.entry("ordenes", CotizacionOrdenFluxView.class),
            Map.entry("facturas", FacturasInformesFluxView.class),
            Map.entry("institutions", OrganizacionFluxView.class),
            Map.entry("campus", OrganizacionFluxView.class),
            Map.entry("departaments", OrganizacionFluxView.class),
            Map.entry("usuarios", OrganizacionFluxView.class),
            Map.entry("paises", GeografiaFluxView.class),
            Map.entry("provincias", GeografiaFluxView.class),
            Map.entry("distritos", GeografiaFluxView.class),
            Map.entry("corregimientos", GeografiaFluxView.class),
            Map.entry("acuerdos", AcuerdosFluxView.class),
            Map.entry("categoriaensayo", CategoriaEnsayoFluxView.class),
            Map.entry("permisos", PermisosFluxView.class),
            Map.entry("backup", BackupRestoreFluxView.class),
            Map.entry("restore", BackupRestoreFluxView.class)
    );

    private static final Map<String, String> LAST_ACTOR_USERNAME = new ConcurrentHashMap<>();

    private PageSyncSupport() {
    }

    /**
     * Devuelve la anotación {@link JettraPageSincronized} de la vista asociada a la página activa,
     * o {@code null} si la página no tiene sincronización habilitada.
     */
    public static JettraPageSincronized getSyncAnnotation(String pageKey) {
        if (pageKey == null || pageKey.isBlank()) return null;
        Class<?> viewClass = PAGE_VIEW_REGISTRY.get(pageKey.trim().toLowerCase());
        if (viewClass == null) return null;
        return viewClass.getAnnotation(JettraPageSincronized.class);
    }

    public static boolean isSynchronized(String pageKey) {
        return getSyncAnnotation(pageKey) != null;
    }

    public static String resolveEntity(String pageKey) {
        if (pageKey == null || pageKey.isBlank()) return "";
        String norm = pageKey.trim().toLowerCase();
        JettraPageSincronized ann = getSyncAnnotation(norm);
        if (ann != null && ann.entity() != null && !ann.entity().isBlank()) {
            return ann.entity().trim();
        }
        return norm;
    }

    /**
     * Registra un cambio en {@link JettraSyncManager} para notificar a otros usuarios
     * que se encuentren simultáneamente en la misma página.
     */
    public static void notifyChange(String pageKey, SyncType type, String actorUsername, String actorDisplayName) {
        if (!isSynchronized(pageKey) || type == null) return;
        String entity = resolveEntity(pageKey);
        String label = (actorDisplayName != null && !actorDisplayName.isBlank())
                ? actorDisplayName.trim()
                : (actorUsername != null ? actorUsername.trim() : "Otro usuario");
        LAST_ACTOR_USERNAME.put(entity, actorUsername != null ? actorUsername.trim() : "");
        JettraSyncManager.notifyChange(entity, type, label);
    }

    /**
     * Genera la carga JSON para el endpoint de verificación periódica de sincronización.
     */
    public static Map<String, Object> buildSyncStatus(String pageKey) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("serverStartTime", JettraSyncManager.SERVER_START_TIME);
        JettraPageSincronized ann = getSyncAnnotation(pageKey);
        if (ann == null) {
            res.put("synchronized", false);
            return res;
        }
        String entity = resolveEntity(pageKey);
        res.put("synchronized", true);
        res.put("entity", entity);
        res.put("syncType", ann.value().name());

        JettraSyncManager.SyncInfo info = JettraSyncManager.getLastChange(entity);
        if (info != null) {
            res.put("type", info.type.name());
            res.put("user", info.user);
            res.put("actorUsername", LAST_ACTOR_USERNAME.getOrDefault(entity, ""));
            res.put("ts", info.timestamp);
        }
        return res;
    }
}
