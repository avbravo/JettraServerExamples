package io.jettra.saseip.web.flux;

import io.jettra.saseip.web.security.UserSession;

import java.util.List;
import java.util.Map;

/**
 * Vistas JettraFlux para Técnicos (simplificado sin campos legados) y Normas ASTM / Tarifas.
 */
public final class TecnicosNormasFluxView {

    private static final String[][] CATEGORIAS = {
            {"CAPACIDAD_SOPORTE_SUELO", "Capacidad de Soporte de Suelo"},
            {"COMPRESION_BLOQUES_CILINDROS_VIGUETAS", "Compresión a bloques, cilindros y viguetas"},
            {"SUELO_SUBRASANTES_SUB_BASE_BASE", "Suelo, subrasantes, sub_base y base"},
            {"PERCOLACION", "Percolación"},
            {"CONCRETO", "Concreto"},
            {"MATERIALES", "Materiales"},
            {"AGRIMENSURA", "Agrimensura"},
            {"OTROS", "Otros"}
    };

    private TecnicosNormasFluxView() {
    }

    public static String renderTecnicos(List<Map<String, Object>> tecnicos) {
        StringBuilder rows = new StringBuilder();
        for (Map<String, Object> t : tecnicos) {
            boolean cond = Boolean.TRUE.equals(t.get("esConductor"));
            boolean ayu = Boolean.TRUE.equals(t.get("esAyudante"));
            StringBuilder badges = new StringBuilder();
            if (cond) badges.append("<span class=\"px-2 py-0.5 rounded bg-blue-100 text-blue-800 text-[11px] font-bold mr-1\">🚗 Conductor</span>");
            if (ayu) badges.append("<span class=\"px-2 py-0.5 rounded bg-emerald-100 text-emerald-800 text-[11px] font-bold\">🧰 Ayudante</span>");
            if (!cond && !ayu) badges.append("<span class=\"text-slate-400 text-[11px]\">Especialista Lab.</span>");

            rows.append("""
                <tr class="border-b hover:bg-slate-50 text-xs">
                  <td class="px-3 py-2 font-mono font-bold text-indigo-700">%s</td>
                  <td class="px-3 py-2 font-semibold text-slate-800">%s</td>
                  <td class="px-3 py-2">%s</td>
                  <td class="px-3 py-2">%s</td>
                </tr>
                """.formatted(
                    SaseipLayoutView.esc(t.get("cedula")),
                    SaseipLayoutView.esc(t.get("nombreCompleto")),
                    SaseipLayoutView.esc(t.get("cargo")),
                    badges.toString()));
        }

        return """
            <div class="grid lg:grid-cols-12 gap-6">
              <div class="lg:col-span-5 bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
                <h3 class="font-bold text-slate-800 text-base mb-1">Registro Simplificado de Técnicos</h3>
                <p class="text-xs text-slate-500 mb-4">Depurado según requerimiento LSEMA (eliminados Salario, Rata x Hora, Supervisar y Resumen).</p>
                <form method="POST" action="/tecnicos" class="space-y-3 text-sm">
                  <div>
                    <label class="block text-xs font-semibold mb-1">Cédula *</label>
                    <div class="flex gap-1">
                      <input id="tec-ced" name="cedula" required placeholder="77012345" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                      <button type="button" onclick="formatCedulaInput('tec-ced')" class="bg-slate-700 text-white px-2.5 py-1.5 rounded-lg text-xs font-semibold">Formatear</button>
                    </div>
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Nombre Completo *</label>
                    <input name="nombreCompleto" required placeholder="Nombre y Apellido consolidado" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Cargo Operativo *</label>
                    <input name="cargo" required placeholder="Ej. Analista de Suelos / Técnico Senior" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                  <div class="flex gap-4 bg-slate-50 p-2.5 rounded-lg border text-xs font-semibold">
                    <label class="flex items-center gap-1.5"><input type="checkbox" name="esConductor" value="true" /> Rol Conductor</label>
                    <label class="flex items-center gap-1.5"><input type="checkbox" name="esAyudante" value="true" /> Rol Ayudante</label>
                  </div>
                  <button type="submit" class="w-full bg-indigo-700 hover:bg-indigo-800 text-white font-bold py-2 rounded-lg text-sm">💾 Guardar Técnico</button>
                </form>
              </div>
              <div class="lg:col-span-7 bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
                <h3 class="font-bold text-slate-800 text-base mb-4">Personal Técnico y Logística Activo (@RestRepository)</h3>
                <table class="w-full text-left border-collapse">
                  <thead class="bg-slate-100 text-[11px] uppercase text-slate-600">
                    <tr>
                      <th class="px-3 py-2">Cédula</th>
                      <th class="px-3 py-2">Nombre Completo</th>
                      <th class="px-3 py-2">Cargo Operativo</th>
                      <th class="px-3 py-2">Rol Logístico</th>
                    </tr>
                  </thead>
                  <tbody>%s</tbody>
                </table>
              </div>
            </div>
            """.formatted(rows.toString());
    }

    public static String renderNormas(List<Map<String, Object>> normas,
                                      List<Map<String, Object>> clausulas,
                                      UserSession session) {
        StringBuilder catOpts = new StringBuilder();
        for (String[] c : CATEGORIAS) {
            catOpts.append("<option value=\"").append(c[0]).append("\">").append(c[1]).append("</option>");
        }

        StringBuilder rows = new StringBuilder();
        for (Map<String, Object> n : normas) {
            rows.append("""
                <tr class="border-b hover:bg-slate-50 text-xs">
                  <td class="px-3 py-2 font-mono font-bold text-indigo-700">%s</td>
                  <td class="px-3 py-2"><span class="px-2 py-0.5 rounded bg-slate-100 text-[11px] font-semibold">%s</span></td>
                  <td class="px-3 py-2 text-slate-800">%s</td>
                  <td class="px-3 py-2 font-mono font-bold text-emerald-700 text-right">%s</td>
                </tr>
                """.formatted(
                    SaseipLayoutView.esc(n.get("codigoNorma")),
                    SaseipLayoutView.esc(n.getOrDefault("categoriaDescripcion", n.get("categoria"))),
                    SaseipLayoutView.esc(n.get("descripcion")),
                    SaseipLayoutView.money(n.get("precioUnitario"))));
        }

        StringBuilder clRows = new StringBuilder();
        for (Map<String, Object> cl : clausulas) {
            boolean gen = Boolean.TRUE.equals(cl.get("esGeneral"));
            clRows.append("<li class=\"text-xs py-1.5 border-b border-slate-100\"><strong class=\"text-indigo-700\">#")
                    .append(SaseipLayoutView.esc(cl.get("orden"))).append("</strong> ")
                    .append(gen ? "<span class=\"px-1.5 py-0.5 bg-emerald-100 text-emerald-800 rounded text-[10px] font-bold mr-1\">General</span>"
                            : "<span class=\"px-1.5 py-0.5 bg-amber-100 text-amber-800 rounded text-[10px] font-bold mr-1\">Específica: " + SaseipLayoutView.esc(cl.get("categoriaAsociada")) + "</span>")
                    .append(SaseipLayoutView.esc(cl.get("texto"))).append("</li>");
        }

        String formHtml = session.isAdminOrLabChef()
                ? """
                  <form method="POST" action="/normas" class="space-y-3 text-sm">
                    <div>
                      <label class="block text-xs font-semibold mb-1">Categoría de Ensayo (8 Normadas)</label>
                      <select name="categoria" class="w-full border rounded-lg px-2.5 py-1.5 text-sm">%s</select>
                    </div>
                    <div class="grid grid-cols-2 gap-2">
                      <div>
                        <label class="block text-xs font-semibold mb-1">Código Norma ASTM/AASHTO *</label>
                        <input name="codigoNorma" required placeholder="ASTM D1586" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                      </div>
                      <div>
                        <label class="block text-xs font-semibold mb-1">Precio Unitario (B/.) *</label>
                        <input type="number" step="0.01" min="0" name="precioUnitario" required value="50.00" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                      </div>
                    </div>
                    <div>
                      <label class="block text-xs font-semibold mb-1">Descripción del Ensayo *</label>
                      <input name="descripcion" required class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                    </div>
                    <button type="submit" class="w-full bg-indigo-700 hover:bg-indigo-800 text-white font-bold py-2 rounded-lg text-sm">💾 Guardar Norma / Tarifa</button>
                  </form>
                  """.formatted(catOpts.toString())
                : "<div class=\"p-3 bg-amber-50 border border-amber-200 rounded-lg text-xs text-amber-900\">🔒 El mantenimiento de Normas y Tarifas está restringido a <strong>ADMINISTRADOR</strong> o <strong>JEFE_LABORATORIO</strong>.</div>";

        return """
            <div class="grid lg:grid-cols-12 gap-6">
              <div class="lg:col-span-5 space-y-5">
                <div class="bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
                  <h3 class="font-bold text-slate-800 text-base mb-3">Mantenimiento de Normas y Tarifas</h3>
                  %s
                </div>
                <div class="bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
                  <h3 class="font-bold text-slate-800 text-sm mb-2">Cláusulas DG-LSEMA-003 Precargadas</h3>
                  <ul class="max-h-72 overflow-y-auto">%s</ul>
                </div>
              </div>
              <div class="lg:col-span-7 bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
                <h3 class="font-bold text-slate-800 text-base mb-4">Catálogo Vigente de Normas ASTM / AASHTO</h3>
                <table class="w-full text-left border-collapse">
                  <thead class="bg-slate-100 text-[11px] uppercase text-slate-600">
                    <tr>
                      <th class="px-3 py-2">Norma</th>
                      <th class="px-3 py-2">Categoría</th>
                      <th class="px-3 py-2">Descripción del Ensayo</th>
                      <th class="px-3 py-2 text-right">Tarifa (B/.)</th>
                    </tr>
                  </thead>
                  <tbody>%s</tbody>
                </table>
              </div>
            </div>
            """.formatted(formHtml, clRows.toString(), rows.toString());
    }
}
