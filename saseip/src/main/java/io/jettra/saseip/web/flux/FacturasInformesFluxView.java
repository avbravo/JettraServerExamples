package io.jettra.saseip.web.flux;

import io.jettra.saseip.web.security.UserSession;

import java.util.List;
import java.util.Map;

/**
 * Vistas JettraFlux puras y responsivas para Facturación Externa, Reimpresión Universal,
 * Matriz Anual RA-LSEMA-0002 y Exportación Excel (.xlsx).
 */
public final class FacturasInformesFluxView {

    private FacturasInformesFluxView() {
    }

    public static String renderFacturasYReimpresion(List<Map<String, Object>> ordenes,
                                                    List<Map<String, Object>> facturas,
                                                    String preselectOrdenId) {
        StringBuilder ordOpts = new StringBuilder("<option value=\"\">Seleccione Orden de Trabajo...</option>");
        for (Map<String, Object> o : ordenes) {
            if ("ANULADO".equals(String.valueOf(o.get("estado")))) continue;
            String oid = SaseipLayoutView.esc(o.get("id"));
            String sel = oid.equals(preselectOrdenId) ? " selected" : "";
            ordOpts.append("<option value=\"").append(oid).append("\"").append(sel).append(">")
                    .append(SaseipLayoutView.esc(o.get("codigoOrden"))).append(" — ")
                    .append(SaseipLayoutView.money(o.get("granTotal"))).append(" (")
                    .append(SaseipLayoutView.esc(o.get("tipoServicio"))).append(")</option>");
        }

        StringBuilder facRows = new StringBuilder();
        for (Map<String, Object> f : facturas) {
            String fid = SaseipLayoutView.esc(f.get("id"));
            facRows.append("""
                <tr>
                  <td class="mono"><strong>#%s</strong></td>
                  <td>%s</td>
                  <td class="mono">%s</td>
                  <td class="mono">%s</td>
                  <td class="mono">%s</td>
                  <td class="mono" style="color:var(--danger);">-%s</td>
                  <td class="mono" style="color:var(--success); font-weight:800;">%s</td>
                  <td class="muted-xs">%s</td>
                  <td><a href="/centro-ei/facturas/%s/preview" target="_blank" class="app-btn-secondary app-btn-sm">🖨️ Imprimir</a></td>
                </tr>
                """.formatted(
                    SaseipLayoutView.esc(f.get("numeroFacturaFiscal")),
                    SaseipLayoutView.esc(f.get("fechaFactura")),
                    SaseipLayoutView.money(f.get("subtotalServicios")),
                    SaseipLayoutView.money(f.get("cargoTransporte")),
                    SaseipLayoutView.money(f.get("cargoHonorariosTecnicos")),
                    SaseipLayoutView.money(f.get("descuento")),
                    SaseipLayoutView.money(f.get("totalAPagar")),
                    SaseipLayoutView.esc(f.get("usuarioFacturadorId")),
                    fid));
        }

        return """
            <div class="saseip-split" style="margin-bottom:1.25rem;">
              <div class="ui-card">
                <h3 class="section-title">Liquidación y Facturación Externa</h3>
                <p class="section-sub">Desglosa Servicios, Transporte, Honorarios Técnicos, Descuento y Gran Total. Las órdenes de Apoyo/Exoneración omiten facturación.</p>
                <form method="POST" action="/centro-ei/facturas">
                  <div class="form-group">
                    <label class="form-label">Orden de Trabajo a Facturar *</label>
                    <select name="ordenTrabajoId" required class="app-select">%s</select>
                  </div>
                  <div class="saseip-grid-3">
                    <div class="form-group">
                      <label class="form-label">Transporte (B/.)</label>
                      <input type="number" step="0.01" min="0" name="cargoTransporte" value="0.00" class="app-input mono" />
                    </div>
                    <div class="form-group">
                      <label class="form-label">Honorarios Técnicos (B/.)</label>
                      <input type="number" step="0.01" min="0" name="cargoHonorariosTecnicos" value="0.00" class="app-input mono" />
                    </div>
                    <div class="form-group">
                      <label class="form-label">Descuento (B/.)</label>
                      <input type="number" step="0.01" min="0" name="descuento" value="0.00" class="app-input mono" />
                    </div>
                  </div>
                  <button type="submit" class="app-btn-primary btn-full">🧾 Emitir Comprobante de Factura</button>
                </form>
              </div>

              <div class="ui-card">
                <h3 class="section-title">Reimpresión Universal de Documentos</h3>
                <p class="section-sub">Busque por número secuencial para reimprimir cualquier Cotización, Orden de Trabajo o Factura.</p>
                <form method="GET" action="/centro-ei/reimprimir" target="_blank">
                  <div class="form-group">
                    <label class="form-label">Tipo de Documento</label>
                    <select name="tipo" class="app-select">
                      <option value="COTIZACION">Cotización (DG-LSEMA-003)</option>
                      <option value="ORDEN">Orden de Trabajo (RA-LSEMA-018)</option>
                      <option value="FACTURA">Factura Externa</option>
                    </select>
                  </div>
                  <div class="form-group">
                    <label class="form-label">Número Secuencial *</label>
                    <input type="number" name="numero" required placeholder="Ej. 1971, 9981 o 11051" class="app-input mono" />
                  </div>
                  <button type="submit" class="app-btn-secondary btn-full">🖨️ Abrir Vista Previa para Reimprimir</button>
                </form>
              </div>
            </div>

            <div class="ui-card">
              <h3 class="section-title" style="margin-bottom:0.85rem;">Facturas Emitidas</h3>
              <div class="table-responsive">
                <table class="app-table">
                  <thead>
                    <tr>
                      <th>No. Factura</th>
                      <th>Fecha</th>
                      <th>Servicios</th>
                      <th>Transporte</th>
                      <th>Técnico</th>
                      <th>Descuento</th>
                      <th>Gran Total</th>
                      <th>Emitida por</th>
                      <th>Acción</th>
                    </tr>
                  </thead>
                  <tbody>%s</tbody>
                </table>
              </div>
            </div>
            """.formatted(ordOpts.toString(), facRows.toString());
    }

    @SuppressWarnings("unchecked")
    public static String renderInformes(Map<String, Object> matrizResp,
                                        Map<String, Object> mensualResp,
                                        int anio, int mes, String depto, String metrica, String seg, String tipoExcel,
                                        UserSession session) {
        List<Map<String, Object>> filas = matrizResp.get("filas") instanceof List<?> l
                ? (List<Map<String, Object>>) l : List.of();
        boolean esCant = "CANTIDAD".equalsIgnoreCase(metrica);

        StringBuilder matrixRows = new StringBuilder();
        for (Map<String, Object> f : filas) {
            matrixRows.append("<tr>")
                    .append("<td><strong>").append(SaseipLayoutView.esc(f.get("nombreMes"))).append("</strong></td>")
                    .append(cell(f.get("capacidadSoporteSuelo"), esCant))
                    .append(cell(f.get("compresionBloquesCilindros"), esCant))
                    .append(cell(f.get("sueloSubrasantes"), esCant))
                    .append(cell(f.get("percolacion"), esCant))
                    .append(cell(f.get("concreto"), esCant))
                    .append(cell(f.get("materiales"), esCant))
                    .append(cell(f.get("agrimensura"), esCant))
                    .append(cell(f.get("otros"), esCant))
                    .append("<td class=\"mono text-right\" style=\"font-weight:800; color:var(--primary);\">")
                    .append(fmtMetric(f.get("totalMes"), esCant)).append("</td></tr>");
        }

        List<Map<String, Object>> opFilas = mensualResp.get("filas") instanceof List<?> l
                ? (List<Map<String, Object>>) l : List.of();
        StringBuilder excelRows = new StringBuilder();
        for (Map<String, Object> r : opFilas) {
            excelRows.append("""
                <tr>
                  <td class="mono"><strong>%s</strong></td>
                  <td>%s</td>
                  <td><strong>%s</strong></td>
                  <td>%s</td>
                  <td class="mono text-right" style="color:var(--success); font-weight:800;">%s</td>
                  <td>%s</td>
                  <td style="color:var(--primary); font-weight:700;">%s</td>
                </tr>
                """.formatted(
                    SaseipLayoutView.esc(r.get("secuencial")),
                    SaseipLayoutView.esc(r.get("fecha")),
                    SaseipLayoutView.esc(r.get("nombreCliente")),
                    SaseipLayoutView.esc(r.get("detalleCotizacion")),
                    SaseipLayoutView.money(r.get("costoBalboas")),
                    SaseipLayoutView.esc(r.get("responsableTecnico")),
                    SaseipLayoutView.esc(r.get("emitidoPorUsuario"))));
        }

        String firmadoPor = SaseipLayoutView.esc(matrizResp.getOrDefault("emitidoPor", session.username()));
        String totalAnual = fmtMetric(matrizResp.getOrDefault("totalAnual", 0), esCant);

        return """
            <div class="ui-card" style="margin-bottom:1.25rem;">
              <div style="display:flex; flex-wrap:wrap; justify-content:space-between; align-items:center; gap:0.5rem; margin-bottom:0.85rem;">
                <div>
                  <h3 class="section-title">Reporte Anual de Producción y Servicios — RA-LSEMA-0002</h3>
                  <p class="section-sub" style="margin-bottom:0;">Matriz 12 meses x 8 categorías normadas. Firma inyectada dinámicamente desde el JWT del operador autenticado.</p>
                </div>
                <button type="button" onclick="window.print()" class="app-btn-secondary app-btn-sm">🖨️ Imprimir RA-LSEMA-0002</button>
              </div>

              <form method="GET" action="/informes" class="saseip-grid-6" style="margin-bottom:1rem; background:var(--bg-body); padding:0.75rem; border-radius:8px; border:1px solid var(--border-subtle);">
                <div>
                  <label class="form-label">Año Fiscal</label>
                  <input type="number" name="anio" value="%d" class="app-input" />
                </div>
                <div>
                  <label class="form-label">Mes (Excel)</label>
                  <input type="number" name="mes" value="%d" min="0" max="12" title="0 = Todo el año" class="app-input" />
                </div>
                <div>
                  <label class="form-label">Unidad</label>
                  <select name="departamento" class="app-select">
                    <option value="TODOS" %s>Todas</option>
                    <option value="CENTRO_EXPERIMENTAL" %s>Centro Exp.</option>
                    <option value="PRODUCCION" %s>Producción</option>
                    <option value="AGRIMENSURA" %s>Agrimensura</option>
                  </select>
                </div>
                <div>
                  <label class="form-label">Métrica</label>
                  <select name="metrica" class="app-select">
                    <option value="INGRESOS" %s>Ingresos (B/.)</option>
                    <option value="CANTIDAD" %s>Cantidad</option>
                  </select>
                </div>
                <div>
                  <label class="form-label">Segmentación</label>
                  <select name="segmentacion" class="app-select">
                    <option value="GLOBAL" %s>Global</option>
                    <option value="INTERNA" %s>Interna</option>
                    <option value="EXTERNA" %s>Externa</option>
                    <option value="CONVENIO_ACUERDO" %s>Convenio</option>
                    <option value="APOYO" %s>Apoyo</option>
                    <option value="ANULADAS" %s>Anuladas</option>
                  </select>
                </div>
                <div style="display:flex; align-items:flex-end;">
                  <button class="app-btn-primary btn-full">🔍 Generar</button>
                </div>
              </form>

              <div class="table-responsive">
                <table class="app-table">
                  <thead>
                    <tr>
                      <th>Mes</th>
                      <th class="text-right">Soporte Suelo</th>
                      <th class="text-right">Compresión</th>
                      <th class="text-right">Suelo/Sub-base</th>
                      <th class="text-right">Percolación</th>
                      <th class="text-right">Concreto</th>
                      <th class="text-right">Materiales</th>
                      <th class="text-right">Agrimensura</th>
                      <th class="text-right">Otros</th>
                      <th class="text-right">Total Mes</th>
                    </tr>
                  </thead>
                  <tbody>%s</tbody>
                  <tfoot>
                    <tr style="background:var(--primary-light); font-weight:800;">
                      <td colspan="9" class="text-right">TOTAL ANUAL CONSOLIDADO (%d):</td>
                      <td class="text-right mono">%s</td>
                    </tr>
                  </tfoot>
                </table>
              </div>
              <div style="margin-top:1rem; padding-top:0.75rem; border-top:1px solid var(--border-subtle); text-align:center;" class="muted-xs">
                <span style="display:inline-block; border-top:1px solid var(--text-muted); padding:0.25rem 2rem 0 2rem;">
                  <strong style="color:var(--text-main);">%s</strong> — Operador Autenticado (UTP Azuero - LSEMA)
                </span>
              </div>
            </div>

            <div class="ui-card">
              <div style="display:flex; flex-wrap:wrap; justify-content:space-between; align-items:center; gap:0.5rem; margin-bottom:0.85rem;">
                <div>
                  <h3 class="section-title">Reporte Operativo Mensual y Exportación Microsoft Excel (.xlsx)</h3>
                  <p class="section-sub" style="margin-bottom:0;">Columnas normalizadas: Secuencial, Fecha, Cliente, Detalle, Importe B/., Responsable y Operador Emisor.</p>
                </div>
                <div class="input-row">
                  <a href="/informes/exportar-xlsx?anio=%d&mes=%d&tipo=COTIZACION" class="app-btn-success app-btn-sm">📥 Excel Cotizaciones (.xlsx)</a>
                  <a href="/informes/exportar-xlsx?anio=%d&mes=%d&tipo=ORDEN" class="app-btn-primary app-btn-sm">📥 Excel Órdenes (.xlsx)</a>
                </div>
              </div>
              <div class="table-responsive">
                <table class="app-table">
                  <thead>
                    <tr>
                      <th>No.</th>
                      <th>Fecha</th>
                      <th>Cliente</th>
                      <th>Detalle</th>
                      <th class="text-right">Importe B/.</th>
                      <th>Responsable</th>
                      <th>Operador Emisor</th>
                    </tr>
                  </thead>
                  <tbody>%s</tbody>
                </table>
              </div>
            </div>
            """.formatted(
                anio, mes,
                sel("TODOS", depto), sel("CENTRO_EXPERIMENTAL", depto), sel("PRODUCCION", depto), sel("AGRIMENSURA", depto),
                sel("INGRESOS", metrica), sel("CANTIDAD", metrica),
                sel("GLOBAL", seg), sel("INTERNA", seg), sel("EXTERNA", seg), sel("CONVENIO_ACUERDO", seg), sel("APOYO", seg), sel("ANULADAS", seg),
                matrixRows.toString(),
                anio, totalAnual, firmadoPor,
                anio, mes, anio, mes,
                excelRows.toString());
    }

    private static String sel(String expected, String actual) {
        return expected.equalsIgnoreCase(actual) ? "selected" : "";
    }

    private static String cell(Object v, boolean esCant) {
        return "<td class=\"mono text-right muted-xs\">" + fmtMetric(v, esCant) + "</td>";
    }

    private static String fmtMetric(Object v, boolean esCant) {
        double d = v instanceof Number n ? n.doubleValue() : 0.0;
        return esCant ? String.valueOf((long) Math.round(d)) : String.format("%.2f", d);
    }
}
