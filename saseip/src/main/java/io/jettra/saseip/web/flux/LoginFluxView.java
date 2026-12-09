package io.jettra.saseip.web.flux;

import io.jettra.flux.core.FluxView;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.RawHtml;

/**
 * Pantalla de Acceso Institucional SASEIP / LSEMA (Personal Autorizado).
 */
public class LoginFluxView extends FluxView {

    private final String errorMessage;
    private final String backendUrl;

    public LoginFluxView(String errorMessage, String backendUrl) {
        this.errorMessage = errorMessage;
        this.backendUrl = backendUrl;
    }

    @Override
    public Widget build() {
        String errorHtml = (errorMessage != null && !errorMessage.isBlank())
                ? "<div class=\"mb-4 p-3 rounded-lg bg-red-50 border border-red-300 text-red-800 text-sm\">⚠️ "
                + SaseipLayoutView.esc(errorMessage) + "</div>"
                : "";

        String html = """
            <script src="https://cdn.tailwindcss.com"></script>
            <div class="min-h-screen bg-gradient-to-br from-slate-900 via-indigo-950 to-purple-950 flex items-center justify-center p-4 font-sans">
              <div class="max-w-lg w-full bg-white rounded-2xl shadow-2xl overflow-hidden border border-slate-200">
                <div class="bg-gradient-to-r from-purple-900 to-indigo-900 p-6 text-white text-center">
                  <div class="text-xs uppercase tracking-widest text-purple-200 font-semibold">Universidad Tecnológica de Panamá</div>
                  <h1 class="text-lg font-extrabold mt-1">Centro Regional de Azuero – Sistema Automatizado de los Servicios Especializados de Ingeniería y Producción (SASEIP)</h1>
                  <div class="mt-2 inline-block bg-white/15 px-3 py-1 rounded-full text-xs font-semibold">Personal Autorizado — LSEMA</div>
                </div>
                <div class="p-6">
                  %s
                  <form method="POST" action="/login" class="space-y-4">
                    <div>
                      <label class="block text-sm font-semibold text-slate-700 mb-1">Sucursal / Sede Operativa</label>
                      <select name="sucursal" class="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:ring-2 focus:ring-indigo-500">
                        <option value="Centro Regional de Azuero - UTP" selected>Centro Regional de Azuero - UTP (LSEMA)</option>
                      </select>
                    </div>
                    <div>
                      <label class="block text-sm font-semibold text-slate-700 mb-1">Identificador (login)</label>
                      <input type="text" name="username" required placeholder="ej. lsema.recepcion o saseip.admin"
                             class="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:ring-2 focus:ring-indigo-500" />
                    </div>
                    <div>
                      <label class="block text-sm font-semibold text-slate-700 mb-1">Contraseña</label>
                      <input type="password" name="password" required placeholder="••••••••"
                             class="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:ring-2 focus:ring-indigo-500" />
                    </div>
                    <button type="submit" class="w-full bg-indigo-700 hover:bg-indigo-800 text-white font-bold py-2.5 rounded-lg shadow transition">
                      🔐 Entrar al Sistema
                    </button>
                  </form>
                  <div class="mt-5 p-3 bg-slate-50 rounded-lg border border-slate-200 text-xs text-slate-600 space-y-1">
                    <div class="font-bold text-slate-700">Operadores Concurrentes Habilitados (Sin firmas en código duro):</div>
                    <div>• <code>saseip.admin</code> / <code>pass123</code> (ADMINISTRADOR)</div>
                    <div>• <code>ing.lab</code> / <code>lab2025</code> (JEFE_LABORATORIO)</div>
                    <div>• <code>lsema.recepcion</code> / <code>lsema2025</code> (SECRETARIA_RECEPCION)</div>
                    <div>• <code>operador2</code> / <code>op2025</code> (Operador Concurrente #2)</div>
                    <div class="pt-1 text-[11px] text-slate-400">Backend SASEIPBACK: %s</div>
                  </div>
                </div>
              </div>
            </div>
            """.formatted(errorHtml, SaseipLayoutView.esc(backendUrl));
        return RawHtml.of(html);
    }
}
