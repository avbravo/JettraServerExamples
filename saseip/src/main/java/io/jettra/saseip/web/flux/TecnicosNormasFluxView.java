package io.jettra.saseip.web.flux;

import io.jettra.saseip.web.security.UserSession;

import java.util.List;
import java.util.Map;

/**
 * Vistas JettraFlux puras y responsivas para Técnicos (simplificado) y Normas ASTM / Tarifas.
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
            if (cond) badges.append("<span class=\"pill pill-primary\" style=\"margin-right:4px;\">🚗 Conductor</span>");
            if (ayu) badges.append("<span class=\"pill pill-success\">🧰 Ayudante</span>");
            if (!cond && !ayu) badges.append("<span class=\"muted-xs\">Especialista Lab.</span>");

            rows.append("""
                <tr>
                  <td class="mono"><strong>%s</strong></td>
                  <td><strong>%s</strong></td>
                  <td>%s</td>
                  <td>%s</td>
                </tr>
                """.formatted(
                    SaseipLayoutView.esc(t.get("cedula")),
                    SaseipLayoutView.esc(t.get("nombreCompleto")),
                    SaseipLayoutView.esc(t.get("cargo")),
                    badges.toString()));
        }

        return """
            <div class="saseip-split">
              <div class="ui-card">
                <h3 class="section-title">Registro Simplificado de Técnicos</h3>
                <p class="section-sub">Depurado según requerimiento LSEMA (eliminados Salario, Rata x Hora, Supervisar y Resumen).</p>
                <form method="POST" action="/tecnicos">
                  <div class="form-group">
                    <label class="form-label">Cédula *</label>
                    <div class="input-row">
                      <input id="tec-ced" name="cedula" required placeholder="77012345" class="app-input" />
                      <button type="button" onclick="formatCedulaInput('tec-ced')" class="app-btn-secondary app-btn-sm">Formatear</button>
                    </div>
                  </div>
                  <div class="form-group">
                    <label class="form-label">Nombre Completo *</label>
                    <input name="nombreCompleto" required placeholder="Nombre y Apellido consolidado" class="app-input" />
                  </div>
                  <div class="form-group">
                    <label class="form-label">Cargo Operativo *</label>
                    <input name="cargo" required placeholder="Ej. Analista de Suelos / Técnico Senior" class="app-input" />
                  </div>
                  <div class="form-group">
                    <div class="radio-bar">
                      <label><input type="checkbox" name="esConductor" value="true" /> Rol Conductor</label>
                      <label><input type="checkbox" name="esAyudante" value="true" /> Rol Ayudante</label>
                    </div>
                  </div>
                  <button type="submit" class="app-btn-primary btn-full">💾 Guardar Técnico</button>
                </form>
              </div>
              <div class="ui-card">
                <h3 class="section-title" style="margin-bottom:0.85rem;">Personal Técnico y Logística Activo (@RestRepository)</h3>
                <div class="table-responsive">
                  <table class="app-table">
                    <thead>
                      <tr>
                        <th>Cédula</th>
                        <th>Nombre Completo</th>
                        <th>Cargo Operativo</th>
                        <th>Rol Logístico</th>
                      </tr>
                    </thead>
                    <tbody>%s</tbody>
                  </table>
                </div>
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
                <tr>
                  <td class="mono"><strong>%s</strong></td>
                  <td><span class="pill pill-primary">%s</span></td>
                  <td>%s</td>
                  <td class="mono text-right" style="color:var(--success); font-weight:800;">%s</td>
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
            clRows.append("<li style=\"font-size:0.78rem; padding:0.4rem 0; border-bottom:1px solid var(--border-subtle);\">")
                    .append("<strong style=\"color:var(--primary);\">#").append(SaseipLayoutView.esc(cl.get("orden"))).append("</strong> ")
                    .append(gen ? "<span class=\"pill pill-success\" style=\"margin-right:4px;\">General</span>"
                            : "<span class=\"pill pill-warning\" style=\"margin-right:4px;\">Específica: " + SaseipLayoutView.esc(cl.get("categoriaAsociada")) + "</span>")
                    .append(SaseipLayoutView.esc(cl.get("texto"))).append("</li>");
        }

        String formHtml = session.isAdminOrLabChef()
                ? """
                  <form method="POST" action="/normas">
                    <div class="form-group">
                      <label class="form-label">Categoría de Ensayo (8 Normadas)</label>
                      <select name="categoria" class="app-select">%s</select>
                    </div>
                    <div class="saseip-grid-2">
                      <div class="form-group">
                        <label class="form-label">Código Norma ASTM/AASHTO *</label>
                        <input name="codigoNorma" required placeholder="ASTM D1586" class="app-input" />
                      </div>
                      <div class="form-group">
                        <label class="form-label">Precio Unitario (B/.) *</label>
                        <input type="number" step="0.01" min="0" name="precioUnitario" required value="50.00" class="app-input" />
                      </div>
                    </div>
                    <div class="form-group">
                      <label class="form-label">Descripción del Ensayo *</label>
                      <input name="descripcion" required class="app-input" />
                    </div>
                    <button type="submit" class="app-btn-primary btn-full">💾 Guardar Norma / Tarifa</button>
                  </form>
                  """.formatted(catOpts.toString())
                : "<div class=\"alert-info\">🔒 El mantenimiento de Normas y Tarifas está restringido a <strong>ADMINISTRADOR</strong> o <strong>JEFE_LABORATORIO</strong>.</div>";

        return """
            <div class="saseip-split">
              <div style="display:flex; flex-direction:column; gap:1rem;">
                <div class="ui-card">
                  <h3 class="section-title" style="margin-bottom:0.75rem;">Mantenimiento de Normas y Tarifas</h3>
                  %s
                </div>
                <div class="ui-card">
                  <h3 class="section-title" style="font-size:0.92rem; margin-bottom:0.5rem;">Cláusulas DG-LSEMA-003 Precargadas</h3>
                  <ul style="list-style:none; margin:0; padding:0; max-height:290px; overflow-y:auto;">%s</ul>
                </div>
              </div>
              <div class="ui-card">
                <h3 class="section-title" style="margin-bottom:0.85rem;">Catálogo Vigente de Normas ASTM / AASHTO</h3>
                <div class="table-responsive">
                  <table class="app-table">
                    <thead>
                      <tr>
                        <th>Norma</th>
                        <th>Categoría</th>
                        <th>Descripción del Ensayo</th>
                        <th class="text-right">Tarifa (B/.)</th>
                      </tr>
                    </thead>
                    <tbody>%s</tbody>
                  </table>
                </div>
              </div>
            </div>
            """.formatted(formHtml, clRows.toString(), rows.toString());
    }
}
