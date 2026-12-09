package io.jettra.saseip.web.flux;

import io.jettra.saseip.web.security.UserSession;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Vistas JettraFlux para Facturación Externa, Reimpresión Universal,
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
                <tr class="border-b hover:bg-slate-50 text-xs">
                  <td class="px-3 py-2 font-mono font-bold text-indigo-700">#%s</td>
                  <td class="px-3 py-2">%s</td>
                  <td class="px-3 py-2 font-mono">%s</td>
                  <td class="px-3 py-2 font-mono">%s</td>
                  <td class="px-3 py-2 font-mono">%s</td>
                  <td class="px-3 py-2 font-mono text-red-600">-%s</td>
                  <td class="px-3 py-2 font-mono font-extrabold text-emerald-700">%s</td>
                  <td class="px-3 py-2 text-[11px] text-slate-500">%s</td>
                  <td class="px-3 py-2">
                    <a href="/centro-ei/facturas/%s/preview" target="_blank" class="bg-slate-800 text-white px-2 py-1 rounded text-[11px] font-semibold">🖨️ Imprimir</a>
                  </td>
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
            <div class="grid lg:grid-cols-12 gap-6 mb-6">
              <div class="lg:col-span-7 bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
                <h3 class="font-bold text-slate-800 text-base mb-1">Liquidación y Facturación Externa</h3>
                <p class="text-xs text-slate-500 mb-4">Desglosa Servicios, Logística/Transporte, Honorarios Técnicos, Descuento y Gran Total. Las órdenes de Apoyo/Exoneración omiten facturación.</p>
                <form method="POST" action="/centro-ei/facturas" class="space-y-3 text-sm">
                  <div>
                    <label class="block text-xs font-semibold mb-1">Orden de Trabajo a Facturar *</label>
                    <select name="ordenTrabajoId" required class="w-full border rounded-lg px-2.5 py-1.5 text-sm">%s</select>
                  </div>
                  <div class="grid grid-cols-3 gap-2">
                    <div>
                      <label class="block text-xs font-semibold mb-1">Transporte (B/.)</label>
                      <input type="number" step="0.01" min="0" name="cargoTransporte" value="0.00" class="w-full border rounded-lg px-2.5 py-1.5 text-sm font-mono" />
                    </div>
                    <div>
                      <label class="block text-xs font-semibold mb-1">Honorarios Técnicos (B/.)</label>
                      <input type="number" step="0.01" min="0" name="cargoHonorariosTecnicos" value="0.00" class="w-full border rounded-lg px-2.5 py-1.5 text-sm font-mono" />
                    </div>
                    <div>
                      <label class="block text-xs font-semibold mb-1">Descuento (B/.)</label>
                      <input type="number" step="0.01" min="0" name="descuento" value="0.00" class="w-full border rounded-lg px-2.5 py-1.5 text-sm font-mono" />
                    </div>
                  </div>
                  <button type="submit" class="w-full bg-indigo-700 hover:bg-indigo-800 text-white font-bold py-2 rounded-lg text-sm">🧾 Emitir Comprobante de Factura</button>
                </form>
              </div>

              <div class="lg:col-span-5 bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
                <h3 class="font-bold text-slate-800 text-base mb-1">Reimpresión Universal de Documentos</h3>
                <p class="text-xs text-slate-500 mb-4">Busque por número secuencial para reimprimir cualquier Cotización, Orden de Trabajo o Factura.</p>
                <form method="GET" action="/centro-ei/reimprimir" target="_blank" class="space-y-3 text-sm">
                  <div>
                    <label class="block text-xs font-semibold mb-1">Tipo de Documento</label>
                    <select name="tipo" class="w-full border rounded-lg px-2.5 py-1.5 text-sm">
                      <option value="COTIZACION">Cotización (DG-LSEMA-003)</option>
                      <option value="ORDEN">Orden de Trabajo (RA-LSEMA-018)</option>
                      <option value="FACTURA">Factura Externa</option>
                    </select>
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Número Secuencial *</label>
                    <input type="number" name="numero" required placeholder="Ej. 1971, 9981 o 11051" class="w-full border rounded-lg px-2.5 py-1.5 text-sm font-mono" />
                  </div>
                  <button type="submit" class="w-full bg-slate-800 hover:bg-slate-900 text-white font-bold py-2 rounded-lg text-sm">🖨️ Abrir Vista Previa para Reimprimir</button>
                </form>
              </div>
            </div>

            <div class="bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
              <h3 class="font-bold text-slate-800 text-base mb-3">Facturas Emitidas</h3>
              <table class="w-full text-left border-collapse">
                <thead class="bg-slate-100 text-[11px] uppercase text-slate-600">
                  <tr>
                    <th class="px-3 py-2">No. Factura</th>
                    <th class="px-3 py-2">Fecha</th>
                    <th class="px-3 py-2">Servicios</th>
                    <th class="px-3 py-2">Transporte</th>
                    <th class="px-3 py-2">Técnico</th>
                    <th class="px-3 py-2">Descuento</th>
                    <th class="px-3 py-2">Gran Total</th>
                    <th class="px-3 py-2">Emitida por</th>
                    <th class="px-3 py-2">Acción</th>
                  </tr>
                </thead>
                <tbody>%s</tbody>
              </table>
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
            matrixRows.append("<tr class=\"border-b text-xs hover:bg-slate-50\">")
                    .append("<td class=\"px-2 py-1.5 font-bold text-slate-700\">").append(SaseipLayoutView.esc(f.get("nombreMes"))).append("</td>")
                    .append(cell(f.get("capacidadSoporteSuelo"), esCant))
                    .append(cell(f.get("compresionBloquesCilindros"), esCant))
                    .append(cell(f.get("sueloSubrasantes"), esCant))
                    .append(cell(f.get("percolacion"), esCant))
                    .append(cell(f.get("concreto"), esCant))
                    .append(cell(f.get("materiales"), esCant))
                    .append(cell(f.get("agrimensura"), esCant))
                    .append(cell(f.get("otros"), esCant))
                    .append("<td class=\"px-2 py-1.5 font-mono font-extrabold text-right bg-indigo-50 text-indigo-800\">")
                    .append(fmtMetric(f.get("totalMes"), esCant)).append("</td></tr>");
        }

        List<Map<String, Object>> opFilas = mensualResp.get("filas") instanceof List<?> l
                ? (List<Map<String, Object>>) l : List.of();
        StringBuilder excelRows = new StringBuilder();
        for (Map<String, Object> r : opFilas) {
            excelRows.append("""
                <tr class="border-b text-xs hover:bg-slate-50">
                  <td class="px-2 py-1.5 font-mono font-bold">%s</td>
                  <td class="px-2 py-1.5">%s</td>
                  <td class="px-2 py-1.5 font-semibold">%s</td>
                  <td class="px-2 py-1.5">%s</td>
                  <td class="px-2 py-1.5 font-mono text-right text-emerald-700 font-bold">%s</td>
                  <td class="px-2 py-1.5">%s</td>
                  <td class="px-2 py-1.5 text-indigo-700 font-semibold">%s</td>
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
            <div class="bg-white rounded-xl border border-slate-200 p-5 shadow-sm mb-6">
              <div class="flex flex-wrap justify-between items-center gap-3 mb-4">
                <div>
                  <h3 class="font-bold text-slate-800 text-base">Reporte Anual de Producción y Servicios — RA-LSEMA-0002</h3>
                  <p class="text-xs text-slate-500">Matriz 12 meses x 8 categorías normadas. Firma de responsabilidad inyectada dinámicamente desde el operador autenticado.</p>
                </div>
                <button type="button" onclick="window.print()" class="bg-slate-800 text-white px-3 py-1.5 rounded-lg text-xs font-bold">🖨️ Imprimir RA-LSEMA-0002</button>
              </div>

              <form method="GET" action="/informes" class="grid md:grid-cols-6 gap-2 mb-4 bg-slate-50 p-3 rounded-lg border text-xs">
                <div>
                  <label class="block font-bold mb-1">Año Fiscal</label>
                  <input type="number" name="anio" value="%d" class="w-full border rounded px-2 py-1" />
                </div>
                <div>
                  <label class="block font-bold mb-1">Mes (Planilla Excel)</label>
                  <input type="number" name="mes" value="%d" min="0" max="12" title="0 = Todo el año" class="w-full border rounded px-2 py-1" />
                </div>
                <div>
                  <label class="block font-bold mb-1">Unidad Ejecutora</label>
                  <select name="departamento" class="w-full border rounded px-2 py-1">
                    <option value="TODOS" %s>Todas las Unidades</option>
                    <option value="CENTRO_EXPERIMENTAL" %s>Centro Experimental</option>
                    <option value="PRODUCCION" %s>Producción</option>
                    <option value="AGRIMENSURA" %s>Agrimensura</option>
                  </select>
                </div>
                <div>
                  <label class="block font-bold mb-1">Métrica</label>
                  <select name="metrica" class="w-full border rounded px-2 py-1">
                    <option value="INGRESOS" %s>Ingresos (B/.)</option>
                    <option value="CANTIDAD" %s>Cantidad de Servicios</option>
                  </select>
                </div>
                <div>
                  <label class="block font-bold mb-1">Segmentación</label>
                  <select name="segmentacion" class="w-full border rounded px-2 py-1">
                    <option value="GLOBAL" %s>Global</option>
                    <option value="INTERNA" %s>Interna</option>
                    <option value="EXTERNA" %s>Externa</option>
                    <option value="CONVENIO_ACUERDO" %s>Convenio / Acuerdo</option>
                    <option value="APOYO" %s>Apoyo</option>
                    <option value="ANULADAS" %s>Anuladas</option>
                  </select>
                </div>
                <div class="flex items-end">
                  <button class="w-full bg-indigo-700 text-white font-bold py-1.5 rounded">🔍 Generar Matriz</button>
                </div>
              </form>

              <div class="overflow-x-auto">
                <table class="w-full text-left border-collapse">
                  <thead class="bg-slate-100 text-[10px] uppercase text-slate-600">
                    <tr>
                      <th class="px-2 py-2">Mes</th>
                      <th class="px-2 py-2 text-right">Soporte Suelo</th>
                      <th class="px-2 py-2 text-right">Compresión</th>
                      <th class="px-2 py-2 text-right">Suelo/Sub-base</th>
                      <th class="px-2 py-2 text-right">Percolación</th>
                      <th class="px-2 py-2 text-right">Concreto</th>
                      <th class="px-2 py-2 text-right">Materiales</th>
                      <th class="px-2 py-2 text-right">Agrimensura</th>
                      <th class="px-2 py-2 text-right">Otros</th>
                      <th class="px-2 py-2 text-right bg-indigo-100 text-indigo-900">Total Mes</th>
                    </tr>
                  </thead>
                  <tbody>%s</tbody>
                  <tfoot>
                    <tr class="bg-slate-800 text-white text-xs font-extrabold">
                      <td colspan="9" class="px-3 py-2 text-right">TOTAL ANUAL CONSOLIDADO (%d):</td>
                      <td class="px-3 py-2 text-right font-mono">%s</td>
                    </tr>
                  </tfoot>
                </table>
              </div>
              <div class="mt-4 pt-3 border-t text-center text-xs text-slate-600">
                <div class="inline-block border-t border-slate-400 px-10 pt-1">
                  <strong>%s</strong> — Operador Autenticado (UTP Azuero - LSEMA)
                </div>
              </div>
            </div>

            <div class="bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
              <div class="flex flex-wrap justify-between items-center gap-3 mb-4">
                <div>
                  <h3 class="font-bold text-slate-800 text-base">Reporte Operativo Mensual y Exportación Microsoft Excel (.xlsx)</h3>
                  <p class="text-xs text-slate-500">Columnas normalizadas: Secuencial, Fecha, Cliente, Detalle del Servicio, Importe B/., Responsable y Operador Emisor.</p>
                </div>
                <div class="flex gap-2">
                  <a href="/informes/exportar-xlsx?anio=%d&mes=%d&tipo=COTIZACION" class="bg-emerald-700 hover:bg-emerald-800 text-white px-3 py-1.5 rounded-lg text-xs font-bold">📥 Excel Cotizaciones (.xlsx)</a>
                  <a href="/informes/exportar-xlsx?anio=%d&mes=%d&tipo=ORDEN" class="bg-indigo-700 hover:bg-indigo-800 text-white px-3 py-1.5 rounded-lg text-xs font-bold">📥 Excel Órdenes (.xlsx)</a>
                </div>
              </div>
              <table class="w-full text-left border-collapse">
                <thead class="bg-slate-100 text-[11px] uppercase text-slate-600">
                  <tr>
                    <th class="px-2 py-2">No.</th>
                    <th class="px-2 py-2">Fecha</th>
                    <th class="px-2 py-2">Cliente</th>
                    <th class="px-2 py-2">Detalle</th>
                    <th class="px-2 py-2 text-right">Importe B/.</th>
                    <th class="px-2 py-2">Responsable</th>
                    <th class="px-2 py-2">Operador Emisor</th>
                  </tr>
                </thead>
                <tbody>%s</tbody>
              </table>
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
        return "<td class=\"px-2 py-1.5 font-mono text-right text-slate-600\">" + fmtMetric(v, esCant) + "</td>";
    }

    private static String fmtMetric(Object v, boolean esCant) {
        double d = v instanceof Number n ? n.doubleValue() : 0.0;
        return esCant ? String.valueOf((long) Math.round(d)) : String.format("%.2f", d);
    }
}
