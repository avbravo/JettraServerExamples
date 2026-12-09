package io.jettra.saseip.web.flux;

import io.jettra.flux.core.FluxView;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.RawHtml;
import io.jettra.saseip.web.security.UserSession;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Plantilla maestra institucional de SASEIP / LSEMA (UTP - Centro Regional de Azuero)
 * construida en JettraFlux con Tailwind CSS, Flowbite y HTMX (sin jQuery).
 */
public class SaseipLayoutView extends FluxView {

    private final String pageTitle;
    private final String activeMenu;
    private final UserSession session;
    private final String flashSuccess;
    private final String flashError;
    private final String contentHtml;

    public SaseipLayoutView(String pageTitle, String activeMenu, UserSession session,
                            String flashSuccess, String flashError, String contentHtml) {
        this.pageTitle = pageTitle;
        this.activeMenu = activeMenu;
        this.session = session;
        this.flashSuccess = flashSuccess;
        this.flashError = flashError;
        this.contentHtml = contentHtml;
    }

    @Override
    public Widget build() {
        String serverTime = ZonedDateTime.now(ZoneOffset.ofHours(-5))
                .format(DateTimeFormatter.ofPattern("EEE dd MMM yyyy | hh:mm a 'UTC-5'"));
        String userDisplay = session != null ? esc(session.username()) : "Anónimo";
        String roleDisplay = session != null ? esc(session.primaryRole()) : "";
        String sucursal = session != null ? esc(session.sucursal()) : "Centro Regional de Azuero - UTP";

        StringBuilder flash = new StringBuilder();
        if (flashSuccess != null && !flashSuccess.isBlank()) {
            flash.append("<div class=\"mb-4 p-4 text-sm text-emerald-800 rounded-lg bg-emerald-50 border border-emerald-200\">✅ ")
                    .append(esc(flashSuccess)).append("</div>");
        }
        if (flashError != null && !flashError.isBlank()) {
            flash.append("<div class=\"mb-4 p-4 text-sm text-red-800 rounded-lg bg-red-50 border border-red-200\">⚠️ ")
                    .append(esc(flashError)).append("</div>");
        }

        String html = """
            <script src="https://cdn.tailwindcss.com"></script>
            <link href="https://cdn.jsdelivr.net/npm/flowbite@2.5.2/dist/flowbite.min.css" rel="stylesheet" />
            <script src="https://unpkg.com/htmx.org@2.0.3"></script>
            <div class="min-h-screen bg-slate-50 text-slate-900 flex flex-col font-sans">
              <!-- Barra Superior Institucional -->
              <header class="bg-gradient-to-r from-purple-900 via-indigo-900 to-slate-900 text-white shadow-md">
                <div class="max-w-full mx-auto px-5 py-3 flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <div class="text-xs uppercase tracking-wider text-purple-200 font-semibold">%s</div>
                    <h1 class="text-lg font-extrabold tracking-tight">SASEIP — Sistema Automatizado de Servicios Especializados de Ingeniería y Producción (LSEMA)</h1>
                  </div>
                  <div class="flex items-center gap-4 text-xs">
                    <span id="saseip-clock" class="bg-white/10 px-3 py-1.5 rounded-full font-mono">🕒 %s</span>
                    <div class="bg-white/15 px-3 py-1.5 rounded-lg flex items-center gap-2">
                      <span class="font-bold">👤 %s</span>
                      <span class="bg-emerald-500 text-white px-2 py-0.5 rounded text-[11px] font-bold">%s</span>
                    </div>
                  </div>
                </div>
              </header>

              <div class="flex flex-1">
                <!-- Menú Lateral Institucional -->
                <aside class="w-64 bg-slate-900 text-slate-200 flex-shrink-0 p-4 flex flex-col justify-between">
                  <nav class="space-y-1 text-sm">
                    <div class="text-[11px] uppercase tracking-wider text-slate-400 px-3 pb-1 font-bold">Navegación LSEMA</div>
                    %s
                    %s
                    %s
                    %s
                    %s
                    <div class="pt-2 pb-1 px-3 text-[11px] uppercase tracking-wider text-amber-400 font-bold">Centro E. I. (LSEMA)</div>
                    %s
                    %s
                    %s
                    %s
                    <div class="pt-2 pb-1 px-3 text-[11px] uppercase tracking-wider text-slate-400 font-bold">Reportes & Unidades</div>
                    %s
                    %s
                    <div class="mt-4 pt-3 border-t border-slate-700 px-3 text-[11px] text-slate-500 space-y-1">
                      <div>✕ Acuerdo <span class="text-slate-600">(Descartado)</span></div>
                      <div>✕ Caja / E. Cuentas <span class="text-slate-600">(Delegado SIPAF)</span></div>
                    </div>
                  </nav>
                  <div class="pt-4 border-t border-slate-700 mt-6">
                    <a href="/logout" class="w-full block text-center bg-red-600 hover:bg-red-700 text-white font-semibold py-2 px-3 rounded-lg text-sm transition">
                      🚪 Cerrar Sesión
                    </a>
                  </div>
                </aside>

                <!-- Contenido Principal -->
                <main class="flex-1 p-6 overflow-x-auto">
                  <div class="max-w-7xl mx-auto">
                    <div class="mb-5 flex items-center justify-between border-b border-slate-200 pb-3">
                      <h2 class="text-2xl font-bold text-slate-800">%s</h2>
                      <span class="text-xs text-slate-500">Operador en auditoría: <strong class="text-indigo-700">%s</strong></span>
                    </div>
                    %s
                    %s
                  </div>
                </main>
              </div>

              <footer class="bg-white border-t border-slate-200 text-center text-xs text-slate-500 py-3">
                Universidad Tecnológica de Panamá — Centro Regional de Azuero | Laboratorio de Suelos y Ensayo de Materiales (LSEMA) | Arquitectura Reactiva io.jettra (Java 25 + JettraFlux)
              </footer>
            </div>
            <script>
              function formatCedulaInput(id) {
                const el = document.getElementById(id);
                if (!el) return;
                let v = el.value.trim().toUpperCase().replace(/\\s+/g, '');
                if (!v.includes('-') && /^[0-9]{6,}$/.test(v)) {
                  v = v.substring(0, 1) + '-' + v.substring(1, 4) + '-' + v.substring(4);
                }
                el.value = v;
              }
            </script>
            """.formatted(
                sucursal,
                serverTime,
                userDisplay,
                roleDisplay,
                navLink("/dashboard", "🏠 Inicio / Dashboard", "dashboard"),
                navLink("/produccion", "🏭 Producción (Taller)", "produccion"),
                navLink("/clientes", "👥 Clientes (DG-LSEMA-013)", "clientes"),
                navLink("/proyectos", "🏗️ Proyectos de Obra", "proyectos"),
                navLink("/tecnicos", "👷 Técnicos y Logística", "tecnicos"),
                navLink("/centro-ei/cotizaciones", "📋 Cotización (RC-LSEMA-001)", "cotizaciones"),
                navLink("/centro-ei/ordenes", "🛠️ Orden de Trabajo (RA-018)", "ordenes"),
                navLink("/normas", "📐 Normas ASTM y Tarifas", "normas"),
                navLink("/centro-ei/facturas", "🧾 Facturación & Reimpresión", "facturas"),
                navLink("/informes", "📊 Informes RA-0002 & Excel", "informes"),
                navLink("/agrimensura", "🧭 Agrimensura", "agrimensura"),
                esc(pageTitle),
                userDisplay,
                flash.toString(),
                contentHtml
        );
        return RawHtml.of(html);
    }

    private String navLink(String href, String label, String key) {
        boolean active = key.equalsIgnoreCase(activeMenu);
        String cls = active
                ? "block px-3 py-2 rounded-lg bg-indigo-600 text-white font-semibold shadow-sm"
                : "block px-3 py-2 rounded-lg text-slate-300 hover:bg-slate-800 hover:text-white transition";
        return "<a href=\"" + href + "\" class=\"" + cls + "\">" + label + "</a>";
    }

    public static String esc(Object o) {
        if (o == null) return "";
        return String.valueOf(o)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    public static String money(Object o) {
        if (o instanceof Number n) return String.format("B/. %.2f", n.doubleValue());
        try {
            return String.format("B/. %.2f", Double.parseDouble(String.valueOf(o)));
        } catch (Exception e) {
            return "B/. 0.00";
        }
    }
}
