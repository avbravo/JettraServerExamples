package io.jettra.saseip.web.flux;

import io.jettra.saseip.web.security.UserSession;

import java.util.Map;

/**
 * Contenido del Dashboard principal de SASEIP / LSEMA.
 */
public final class DashboardFluxView {

    private DashboardFluxView() {
    }

    public static String renderContent(Map<String, Object> sysInfo, UserSession session, int activeSessions) {
        String clientes = String.valueOf(sysInfo.getOrDefault("clientesCount", 0));
        String proyectos = String.valueOf(sysInfo.getOrDefault("proyectosCount", 0));
        String tecnicos = String.valueOf(sysInfo.getOrDefault("tecnicosCount", 0));
        String normas = String.valueOf(sysInfo.getOrDefault("normasCount", 0));
        String cotizaciones = String.valueOf(sysInfo.getOrDefault("cotizacionesCount", 0));
        String ordenes = String.valueOf(sysInfo.getOrDefault("ordenesCount", 0));
        String facturas = String.valueOf(sysInfo.getOrDefault("facturasCount", 0));

        return """
            <div class="grid grid-cols-2 md:grid-cols-4 gap-4 mb-6">
              <div class="bg-white rounded-xl p-4 border border-slate-200 shadow-sm">
                <div class="text-xs text-slate-500 font-semibold uppercase">Clientes DG-013</div>
                <div class="text-3xl font-extrabold text-indigo-700 mt-1">%s</div>
              </div>
              <div class="bg-white rounded-xl p-4 border border-slate-200 shadow-sm">
                <div class="text-xs text-slate-500 font-semibold uppercase">Proyectos Activos</div>
                <div class="text-3xl font-extrabold text-emerald-700 mt-1">%s</div>
              </div>
              <div class="bg-white rounded-xl p-4 border border-slate-200 shadow-sm">
                <div class="text-xs text-slate-500 font-semibold uppercase">Cotizaciones RC-001</div>
                <div class="text-3xl font-extrabold text-amber-600 mt-1">%s</div>
              </div>
              <div class="bg-white rounded-xl p-4 border border-slate-200 shadow-sm">
                <div class="text-xs text-slate-500 font-semibold uppercase">Órdenes / Facturas</div>
                <div class="text-3xl font-extrabold text-purple-700 mt-1">%s / %s</div>
              </div>
            </div>

            <div class="grid md:grid-cols-3 gap-5 mb-6">
              <a href="/centro-ei/cotizaciones" class="block bg-white hover:border-indigo-400 border border-slate-200 rounded-xl p-5 shadow-sm transition">
                <div class="text-2xl">🧪</div>
                <h3 class="font-bold text-slate-800 mt-2">Centro Experimental de Ingeniería (LSEMA)</h3>
                <p class="text-xs text-slate-500 mt-1">Cotizaciones dinámicas N renglones (RC-LSEMA-001 / DG-LSEMA-003), Órdenes de Trabajo (RA-LSEMA-018) y Facturación Externa.</p>
              </a>
              <a href="/produccion" class="block bg-white hover:border-emerald-400 border border-slate-200 rounded-xl p-5 shadow-sm transition">
                <div class="text-2xl">🏭</div>
                <h3 class="font-bold text-slate-800 mt-2">Taller de Producción & Maestranza</h3>
                <p class="text-xs text-slate-500 mt-1">Seguimiento de órdenes de taller, asignación de técnicos (%s registrados) y normas ASTM (%s tarifas activas).</p>
              </a>
              <a href="/informes" class="block bg-white hover:border-purple-400 border border-slate-200 rounded-xl p-5 shadow-sm transition">
                <div class="text-2xl">📊</div>
                <h3 class="font-bold text-slate-800 mt-2">Informes RA-LSEMA-0002 & Excel (.xlsx)</h3>
                <p class="text-xs text-slate-500 mt-1">Matriz anual de 12 meses x 8 categorías (Ingresos B/. y Cantidad) y planillas Excel firmadas por <strong>%s</strong>.</p>
              </a>
            </div>

            <div class="bg-indigo-50 border border-indigo-200 rounded-xl p-4 text-xs text-indigo-900 flex flex-wrap justify-between gap-2">
              <div>🔒 <strong>Auditoría Activa:</strong> Sesión concurrente inmutable para <strong>%s</strong> (%s) — Sesiones simultáneas activas: <strong>%d</strong></div>
              <div>ℹ️ Módulos <em>Acuerdo</em> y <em>Caja/Estado de Cuentas</em> desacoplados (delegados a SIPAF).</div>
            </div>
            """.formatted(
                clientes, proyectos, cotizaciones, ordenes, facturas,
                tecnicos, normas, SaseipLayoutView.esc(session.username()),
                SaseipLayoutView.esc(session.username()), SaseipLayoutView.esc(session.primaryRole()), activeSessions);
    }
}
