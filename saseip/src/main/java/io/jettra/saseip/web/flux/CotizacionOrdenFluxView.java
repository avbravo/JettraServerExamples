package io.jettra.saseip.web.flux;

import io.jettra.json.JettraJson;
import io.jettra.saseip.web.security.UserSession;

import java.util.List;
import java.util.Map;

/**
 * Vistas JettraFlux para el núcleo del Centro Experimental de Ingeniería (LSEMA):
 * Cotizaciones Dinámicas (RC-LSEMA-001 / DG-LSEMA-003 sin límite de 10 renglones)
 * y Órdenes de Trabajo (RC-LSEMA-002 / RA-LSEMA-018) con ajustes auditables y anulaciones.
 */
public final class CotizacionOrdenFluxView {

    private static final JettraJson JSON = new JettraJson();

    private CotizacionOrdenFluxView() {
    }

    public static String renderCotizaciones(List<Map<String, Object>> clientes,
                                            List<Map<String, Object>> proyectos,
                                            List<Map<String, Object>> normas,
                                            List<Map<String, Object>> cotizaciones) {
        StringBuilder cliOpts = new StringBuilder("<option value=\"\">Seleccione Cliente...</option>");
        for (Map<String, Object> c : clientes) {
            cliOpts.append("<option value=\"").append(SaseipLayoutView.esc(c.get("id"))).append("\">")
                    .append(SaseipLayoutView.esc(c.get("identificacion"))).append(" — ")
                    .append(SaseipLayoutView.esc(c.get("nombreORazonSocial"))).append("</option>");
        }

        StringBuilder cotRows = new StringBuilder();
        for (Map<String, Object> cot : cotizaciones) {
            String cid = SaseipLayoutView.esc(cot.get("id"));
            @SuppressWarnings("unchecked")
            Map<String, Object> cli = cot.get("cliente") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            @SuppressWarnings("unchecked")
            Map<String, Object> pry = cot.get("proyecto") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            int itemCount = cot.get("items") instanceof List<?> l ? l.size() : 0;

            cotRows.append("""
                <tr class="border-b hover:bg-slate-50 text-xs">
                  <td class="px-3 py-2 font-mono font-bold text-indigo-700">%s</td>
                  <td class="px-3 py-2">%s</td>
                  <td class="px-3 py-2 font-semibold">%s<div class="text-[11px] text-slate-400">%s</div></td>
                  <td class="px-3 py-2 text-center">%d ítems</td>
                  <td class="px-3 py-2 font-mono font-bold text-emerald-700 text-right">%s</td>
                  <td class="px-3 py-2"><span class="px-2 py-0.5 rounded bg-indigo-100 text-indigo-800 text-[11px] font-bold">%s</span></td>
                  <td class="px-3 py-2 text-[11px] text-slate-500">%s</td>
                  <td class="px-3 py-2 flex gap-1">
                    <a href="/centro-ei/cotizaciones/%s/preview" target="_blank" class="bg-slate-800 hover:bg-slate-900 text-white px-2 py-1 rounded text-[11px] font-semibold">🖨️ PDF DG-003</a>
                    <a href="/centro-ei/ordenes?fromCotizacion=%s" class="bg-emerald-600 hover:bg-emerald-700 text-white px-2 py-1 rounded text-[11px] font-semibold">➡️ Orden</a>
                  </td>
                </tr>
                """.formatted(
                    SaseipLayoutView.esc(cot.get("codigoCotizacion")),
                    SaseipLayoutView.esc(cot.get("fechaEmision")),
                    SaseipLayoutView.esc(cli.getOrDefault("nombreORazonSocial", cot.get("clienteId"))),
                    SaseipLayoutView.esc(pry.getOrDefault("nombreProyecto", cot.get("proyectoId"))),
                    itemCount,
                    SaseipLayoutView.money(cot.get("costoTotal")),
                    SaseipLayoutView.esc(cot.get("estado")),
                    SaseipLayoutView.esc(cot.get("usuarioEmisorId")),
                    cid, cid));
        }

        String normasJson = JSON.toJson(normas);
        String proyectosJson = JSON.toJson(proyectos);

        return """
            <div class="bg-white rounded-xl border border-slate-200 p-5 shadow-sm mb-6">
              <div class="flex flex-wrap justify-between items-center mb-3">
                <div>
                  <h3 class="font-bold text-slate-800 text-base">Nueva Cotización — RC-LSEMA-001 / DG-LSEMA-003</h3>
                  <p class="text-xs text-slate-500">Grilla dinámica sin límite de 10 renglones, recálculo reactivo en Balboas (B/.) y anexado automático de cláusulas obligatorias (1-6, 9-10) y específicas (7/8).</p>
                </div>
                <span class="px-3 py-1 bg-indigo-50 text-indigo-800 rounded-full text-xs font-bold">Lab. de Suelo y Ensayo de Materiales</span>
              </div>

              <form id="cot-form" method="POST" action="/centro-ei/cotizaciones" class="space-y-4 text-sm">
                <div class="grid md:grid-cols-3 gap-3">
                  <div>
                    <label class="block text-xs font-semibold mb-1">Categoría Principal de Ensayo *</label>
                    <select id="cot-cat" name="categoriaEnsayo" onchange="filterNormasSelects()" class="w-full border rounded-lg px-2.5 py-1.5 text-sm">
                      <option value="CAPACIDAD_SOPORTE_SUELO">Capacidad de Soporte de Suelo (SPT)</option>
                      <option value="COMPRESION_BLOQUES_CILINDROS_VIGUETAS">Compresión a bloques, cilindros y viguetas</option>
                      <option value="SUELO_SUBRASANTES_SUB_BASE_BASE">Suelo, subrasantes, sub_base y base</option>
                      <option value="PERCOLACION">Percolación</option>
                      <option value="CONCRETO" selected>Concreto</option>
                      <option value="MATERIALES">Materiales</option>
                      <option value="AGRIMENSURA">Agrimensura</option>
                      <option value="OTROS">Otros</option>
                    </select>
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Cliente *</label>
                    <select id="cot-cliente" name="clienteId" required onchange="filterProyectosByCliente()" class="w-full border rounded-lg px-2.5 py-1.5 text-sm">%s</select>
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Proyecto (filtrado por cliente) *</label>
                    <select id="cot-proyecto" name="proyectoId" required class="w-full border rounded-lg px-2.5 py-1.5 text-sm">
                      <option value="">Seleccione un cliente primero...</option>
                    </select>
                  </div>
                </div>

                <div class="grid md:grid-cols-3 gap-3">
                  <div>
                    <label class="block text-xs font-semibold mb-1">Lugar de la Obra / Ensayo</label>
                    <input name="lugarEnsayo" value="Prov. Los Santos, Las Tablas" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Entrega del Informe (días hábiles)</label>
                    <input type="number" name="diasHabilesEntrega" value="15" min="1" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Observaciones Técnicas</label>
                    <input name="observacion" placeholder="Condiciones particulares del ensayo..." class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                </div>

                <!-- Grilla Dinámica N Renglones -->
                <div class="border border-slate-200 rounded-lg overflow-hidden">
                  <div class="bg-slate-100 px-3 py-2 flex justify-between items-center">
                    <span class="text-xs font-bold text-slate-700">Detalle Dinámico de Ensayos (N renglones ilimitados)</span>
                    <button type="button" onclick="addCotizacionRow()" class="bg-emerald-600 hover:bg-emerald-700 text-white px-3 py-1 rounded text-xs font-bold">+ Añadir nueva línea de ensayo</button>
                  </div>
                  <table class="w-full text-left border-collapse">
                    <thead class="bg-slate-50 text-[11px] uppercase text-slate-600 border-b">
                      <tr>
                        <th class="px-2 py-2 w-56">Norma ASTM / Tarifa</th>
                        <th class="px-2 py-2 w-24">Cantidad</th>
                        <th class="px-2 py-2">Descripción del Ensayo</th>
                        <th class="px-2 py-2 w-28">Precio Unit. (B/.)</th>
                        <th class="px-2 py-2 w-28 text-right">Subtotal (B/.)</th>
                        <th class="px-2 py-2 w-12"></th>
                      </tr>
                    </thead>
                    <tbody id="cot-items-body"></tbody>
                  </table>
                  <div class="bg-slate-50 px-4 py-2.5 flex justify-end items-center gap-4 border-t">
                    <span class="text-xs font-bold text-slate-600">COSTO TOTAL CONSOLIDADO:</span>
                    <span id="cot-total-display" class="text-xl font-extrabold text-emerald-700 font-mono">B/. 0.00</span>
                  </div>
                </div>

                <input type="hidden" id="cot-items-json" name="itemsJson" value="[]" />
                <div class="flex justify-end gap-3">
                  <button type="button" onclick="recalcCotizacion()" class="bg-slate-700 hover:bg-slate-800 text-white font-semibold px-4 py-2 rounded-lg text-sm">🧮 Calcular Totales</button>
                  <button type="submit" onclick="prepareCotizacionSubmit()" class="bg-indigo-700 hover:bg-indigo-800 text-white font-bold px-5 py-2 rounded-lg text-sm">💾 Emitir Cotización RC-LSEMA-001</button>
                </div>
              </form>
            </div>

            <div class="bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
              <h3 class="font-bold text-slate-800 text-base mb-3">Cotizaciones Emitidas</h3>
              <div class="overflow-x-auto">
                <table class="w-full text-left border-collapse">
                  <thead class="bg-slate-100 text-[11px] uppercase text-slate-600">
                    <tr>
                      <th class="px-3 py-2">No. Cotización</th>
                      <th class="px-3 py-2">Fecha</th>
                      <th class="px-3 py-2">Cliente / Proyecto</th>
                      <th class="px-3 py-2 text-center">Ítems</th>
                      <th class="px-3 py-2 text-right">Total B/.</th>
                      <th class="px-3 py-2">Estado</th>
                      <th class="px-3 py-2">Emisor</th>
                      <th class="px-3 py-2">Acciones</th>
                    </tr>
                  </thead>
                  <tbody>%s</tbody>
                </table>
              </div>
            </div>

            <script>
              const ALL_NORMAS = %s;
              const ALL_PROYECTOS = %s;

              function filterProyectosByCliente() {
                const cid = document.getElementById('cot-cliente').value;
                const sel = document.getElementById('cot-proyecto');
                sel.innerHTML = '';
                const list = ALL_PROYECTOS.filter(p => p.clienteId === cid);
                if (list.length === 0) {
                  sel.innerHTML = '<option value="">Sin proyectos registrados para este cliente</option>';
                  return;
                }
                list.forEach(p => {
                  const o = document.createElement('option');
                  o.value = p.id;
                  o.textContent = p.codigoProyecto + ' — ' + p.nombreProyecto;
                  sel.appendChild(o);
                });
              }

              function buildNormaOptions() {
                let html = '<option value="">Personalizado...</option>';
                ALL_NORMAS.forEach(n => {
                  html += `<option value="${n.id}" data-code="${n.codigoNorma}" data-desc="${n.descripcion}" data-price="${n.precioUnitario}">${n.codigoNorma} (B/. ${Number(n.precioUnitario).toFixed(2)})</option>`;
                });
                return html;
              }

              function addCotizacionRow() {
                const tbody = document.getElementById('cot-items-body');
                const tr = document.createElement('tr');
                tr.className = 'border-b text-xs';
                tr.innerHTML = `
                  <td class="p-2"><select onchange="onNormaSelect(this)" class="row-norma w-full border rounded px-2 py-1 text-xs">${buildNormaOptions()}</select></td>
                  <td class="p-2"><input type="number" min="1" step="1" value="1" oninput="recalcCotizacion()" class="row-qty w-full border rounded px-2 py-1 text-xs" /></td>
                  <td class="p-2"><input type="text" placeholder="Especificación del ensayo" class="row-desc w-full border rounded px-2 py-1 text-xs" /></td>
                  <td class="p-2"><input type="number" min="0" step="0.01" value="0.00" oninput="recalcCotizacion()" class="row-price w-full border rounded px-2 py-1 text-xs font-mono" /></td>
                  <td class="p-2 text-right font-mono font-bold text-slate-700 row-sub">0.00</td>
                  <td class="p-2 text-center"><button type="button" onclick="this.closest('tr').remove(); recalcCotizacion();" class="text-red-600 font-bold">✕</button></td>
                `;
                tbody.appendChild(tr);
                recalcCotizacion();
              }

              function onNormaSelect(sel) {
                const opt = sel.options[sel.selectedIndex];
                const tr = sel.closest('tr');
                if (opt && opt.value) {
                  tr.querySelector('.row-desc').value = opt.dataset.desc || '';
                  tr.querySelector('.row-price').value = Number(opt.dataset.price || 0).toFixed(2);
                }
                recalcCotizacion();
              }

              function recalcCotizacion() {
                let total = 0;
                document.querySelectorAll('#cot-items-body tr').forEach(tr => {
                  const q = parseFloat(tr.querySelector('.row-qty').value) || 0;
                  const p = parseFloat(tr.querySelector('.row-price').value) || 0;
                  const sub = q * p;
                  tr.querySelector('.row-sub').textContent = sub.toFixed(2);
                  total += sub;
                });
                document.getElementById('cot-total-display').textContent = 'B/. ' + total.toFixed(2);
              }

              function prepareCotizacionSubmit() {
                const items = [];
                document.querySelectorAll('#cot-items-body tr').forEach((tr, i) => {
                  const sel = tr.querySelector('.row-norma');
                  const opt = sel.options[sel.selectedIndex];
                  const desc = tr.querySelector('.row-desc').value.trim();
                  if (!desc) return;
                  items.push({
                    id: 'ITEM-' + (i + 1),
                    normaEnsayoId: sel.value || '',
                    codigoNorma: (opt && opt.dataset.code) ? opt.dataset.code : 'LAB-CEI',
                    descripcion: desc,
                    cantidad: parseFloat(tr.querySelector('.row-qty').value) || 1,
                    precioUnitario: parseFloat(tr.querySelector('.row-price').value) || 0
                  });
                });
                document.getElementById('cot-items-json').value = JSON.stringify(items);
              }

              function filterNormasSelects() {}
              addCotizacionRow();
            </script>
            """.formatted(cliOpts.toString(), cotRows.toString(), normasJson, proyectosJson);
    }

    public static String renderOrdenes(List<Map<String, Object>> cotizaciones,
                                       List<Map<String, Object>> tecnicos,
                                       List<Map<String, Object>> ordenes,
                                       String preselectCotId,
                                       UserSession session) {
        StringBuilder cotOpts = new StringBuilder("<option value=\"\">Seleccione Cotización aprobada...</option>");
        for (Map<String, Object> c : cotizaciones) {
            String cid = SaseipLayoutView.esc(c.get("id"));
            String sel = cid.equals(preselectCotId) ? " selected" : "";
            cotOpts.append("<option value=\"").append(cid).append("\"").append(sel).append(">")
                    .append(SaseipLayoutView.esc(c.get("codigoCotizacion"))).append(" — ")
                    .append(SaseipLayoutView.money(c.get("costoTotal"))).append("</option>");
        }

        StringBuilder tecChecks = new StringBuilder();
        StringBuilder condOpts = new StringBuilder("<option value=\"\">Ninguno / No requiere traslado</option>");
        for (Map<String, Object> t : tecnicos) {
            String tid = SaseipLayoutView.esc(t.get("id"));
            String tname = SaseipLayoutView.esc(t.get("nombreCompleto"));
            tecChecks.append("<label class=\"inline-flex items-center gap-1.5 mr-3 mb-1 text-xs\"><input type=\"checkbox\" name=\"tecnicoId\" value=\"")
                    .append(tid).append("\" /> ").append(tname).append("</label>");
            if (Boolean.TRUE.equals(t.get("esConductor")) || Boolean.TRUE.equals(t.get("esAyudante"))) {
                condOpts.append("<option value=\"").append(tid).append("\">").append(tname).append(" (")
                        .append(SaseipLayoutView.esc(t.get("cargo"))).append(")</option>");
            }
        }

        StringBuilder ordRows = new StringBuilder();
        for (Map<String, Object> o : ordenes) {
            String oid = SaseipLayoutView.esc(o.get("id"));
            @SuppressWarnings("unchecked")
            Map<String, Object> cli = o.get("cliente") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            String estado = SaseipLayoutView.esc(o.get("estado"));
            String estadoCls = "ANULADO".equals(estado) ? "bg-red-100 text-red-800"
                    : ("AJUSTADO".equals(estado) ? "bg-amber-100 text-amber-800" : "bg-emerald-100 text-emerald-800");

            String adminActions = session.isAdminOrLabChef() && !"ANULADO".equals(estado)
                    ? """
                      <form method="POST" action="/centro-ei/ordenes/ajuste" class="inline-flex gap-1 items-center mt-1">
                        <input type="hidden" name="ordenId" value="%s" />
                        <input type="number" step="0.01" name="costoNuevo" placeholder="Nuevo B/." required class="w-20 border rounded px-1 py-0.5 text-[11px]" />
                        <input type="text" name="motivo" placeholder="Motivo ajuste" required class="w-28 border rounded px-1 py-0.5 text-[11px]" />
                        <button class="bg-amber-600 text-white px-1.5 py-0.5 rounded text-[10px] font-bold">Ajustar</button>
                      </form>
                      <form method="POST" action="/centro-ei/ordenes/anular" class="inline-flex gap-1 items-center mt-1">
                        <input type="hidden" name="ordenId" value="%s" />
                        <input type="text" name="motivo" placeholder="Motivo anulación" required class="w-28 border rounded px-1 py-0.5 text-[11px]" />
                        <button class="bg-red-600 text-white px-1.5 py-0.5 rounded text-[10px] font-bold">Anular</button>
                      </form>
                      """.formatted(oid, oid)
                    : "";

            ordRows.append("""
                <tr class="border-b hover:bg-slate-50 text-xs">
                  <td class="px-3 py-2 font-mono font-bold text-indigo-700">%s<div class="text-[10px] text-slate-500">%s</div></td>
                  <td class="px-3 py-2">%s</td>
                  <td class="px-3 py-2 font-semibold">%s<div class="text-[11px] text-slate-400">%s | %s</div></td>
                  <td class="px-3 py-2 font-mono">
                    <div class="font-bold text-slate-800">%s</div>
                    <div class="text-[10px] text-emerald-700">Abono: %s | Saldo: %s</div>
                  </td>
                  <td class="px-3 py-2 text-[11px]">%s<div>Custodia: %s días</div></td>
                  <td class="px-3 py-2"><span class="px-2 py-0.5 rounded %s text-[11px] font-bold">%s</span><div class="text-[10px] text-slate-400">Por: %s</div></td>
                  <td class="px-3 py-2">
                    <div class="flex flex-wrap gap-1">
                      <a href="/centro-ei/ordenes/%s/preview" target="_blank" class="bg-slate-800 text-white px-2 py-1 rounded text-[11px] font-semibold">🖨️ RA-018</a>
                      <a href="/centro-ei/facturas?ordenId=%s" class="bg-indigo-600 text-white px-2 py-1 rounded text-[11px] font-semibold">🧾 Facturar</a>
                    </div>
                    %s
                  </td>
                </tr>
                """.formatted(
                    SaseipLayoutView.esc(o.get("codigoOrden")),
                    SaseipLayoutView.esc(o.get("codigoInformeCEI")),
                    SaseipLayoutView.esc(o.get("fechaRegistro")),
                    SaseipLayoutView.esc(cli.getOrDefault("nombreORazonSocial", o.get("clienteId"))),
                    SaseipLayoutView.esc(o.get("tipoServicio")),
                    SaseipLayoutView.esc(o.get("modalidadPago")),
                    SaseipLayoutView.money(o.get("granTotal")),
                    SaseipLayoutView.money(o.get("abonoRegistrado")),
                    SaseipLayoutView.money(o.get("saldoPendiente")),
                    SaseipLayoutView.esc(o.get("tipoMuestra")),
                    SaseipLayoutView.esc(o.get("diasConservacionMuestra")),
                    estadoCls, estado,
                    SaseipLayoutView.esc(o.get("usuarioRegistroId")),
                    oid, oid, adminActions));
        }

        return """
            <div class="bg-white rounded-xl border border-slate-200 p-5 shadow-sm mb-6">
              <h3 class="font-bold text-slate-800 text-base mb-1">Apertura de Orden de Trabajo — RC-LSEMA-002 / RA-LSEMA-018</h3>
              <p class="text-xs text-slate-500 mb-4">Conversión atómica desde Cotización aprobada, cálculo de abono 50%%, custodia de muestras (60 días / 0 días alcantarillas) y código LSEMA-00X-AÑO.</p>
              <form method="POST" action="/centro-ei/ordenes" class="space-y-4 text-sm">
                <div class="grid md:grid-cols-3 gap-3">
                  <div>
                    <label class="block text-xs font-semibold mb-1">Cotización Aprobada *</label>
                    <select name="cotizacionId" required class="w-full border rounded-lg px-2.5 py-1.5 text-sm">%s</select>
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Unidad Ejecutora</label>
                    <select name="departamento" class="w-full border rounded-lg px-2.5 py-1.5 text-sm">
                      <option value="CENTRO_EXPERIMENTAL" selected>Centro Experimental de Ingeniería</option>
                      <option value="PRODUCCION">Taller de Producción</option>
                      <option value="AGRIMENSURA">Agrimensura</option>
                    </select>
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Conductor / Ayudante Logístico</label>
                    <select name="conductorAyudanteId" class="w-full border rounded-lg px-2.5 py-1.5 text-sm">%s</select>
                  </div>
                </div>

                <div class="bg-slate-50 p-3 rounded-lg border">
                  <div class="text-xs font-bold text-slate-700 mb-1.5">Técnicos Especialistas Asignados:</div>
                  <div class="flex flex-wrap">%s</div>
                </div>

                <div class="grid md:grid-cols-4 gap-3">
                  <div>
                    <label class="block text-xs font-semibold mb-1">Tipología de Servicio</label>
                    <select name="tipoServicio" class="w-full border rounded-lg px-2.5 py-1.5 text-sm">
                      <option value="EXTERNA" selected>Externa</option>
                      <option value="INTERNA">Interna</option>
                      <option value="APOYO">Apoyo (Costo B/. 0.00)</option>
                      <option value="CONVENIO_ACUERDO">Convenio / Acuerdo</option>
                    </select>
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Mecanismo de Cobro</label>
                    <select name="modalidadPago" class="w-full border rounded-lg px-2.5 py-1.5 text-sm">
                      <option value="CONTADO">Contado</option>
                      <option value="CREDITO" selected>Crédito (Abono 50%%)</option>
                      <option value="ACUERDO_CONVENIO">Acuerdo / Convenio</option>
                      <option value="APOYO_EXONERACION">Apoyo / Exoneración (B/. 0.00)</option>
                    </select>
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">No. Convenio (si aplica)</label>
                    <input name="numeroConvenio" placeholder="Ej. CONV-2026-01" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Oficio / Nota Solicitud</label>
                    <input name="notaSolicitud" placeholder="Ej. OF-UTP-102" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                </div>

                <div class="grid md:grid-cols-4 gap-3">
                  <div>
                    <label class="block text-xs font-semibold mb-1">Tipo de Muestra</label>
                    <select id="ord-muestra" name="tipoMuestra" onchange="document.getElementById('ord-dias').value = (this.value === 'ALCANTARILLAS_SISTEMAS_ALTERNATIVOS' ? 0 : 60)" class="w-full border rounded-lg px-2.5 py-1.5 text-sm">
                      <option value="CONCRETO">Concreto</option>
                      <option value="SUELO">Suelo</option>
                      <option value="MATERIALES">Materiales</option>
                      <option value="ESTRUCTURA">Estructura</option>
                      <option value="TOPOGRAFIA">Topografía</option>
                      <option value="ALCANTARILLAS_SISTEMAS_ALTERNATIVOS">Alcantarillas / Sist. Alternativos (Retiro inmediato)</option>
                    </select>
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Conservación Muestra (días)</label>
                    <input id="ord-dias" type="number" name="diasConservacionMuestra" value="60" min="0" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Abono Real Registrado (B/.)</label>
                    <input type="number" step="0.01" min="0" name="abonoRegistrado" placeholder="Auto 50%% si vacío" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Cronograma / Pauta de Ensayo</label>
                    <input name="especificacionesMuestra" value="Informe a los 28 días" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                </div>

                <div class="flex justify-end">
                  <button type="submit" class="bg-emerald-700 hover:bg-emerald-800 text-white font-bold px-5 py-2 rounded-lg text-sm">💾 Generar Orden de Trabajo RA-LSEMA-018</button>
                </div>
              </form>
            </div>

            <div class="bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
              <h3 class="font-bold text-slate-800 text-base mb-3">Órdenes de Trabajo Registradas</h3>
              <div class="overflow-x-auto">
                <table class="w-full text-left border-collapse">
                  <thead class="bg-slate-100 text-[11px] uppercase text-slate-600">
                    <tr>
                      <th class="px-3 py-2">Orden / Informe CEI</th>
                      <th class="px-3 py-2">Fecha</th>
                      <th class="px-3 py-2">Cliente / Modalidad</th>
                      <th class="px-3 py-2">Finanzas (B/.)</th>
                      <th class="px-3 py-2">Muestra</th>
                      <th class="px-3 py-2">Estado / Operador</th>
                      <th class="px-3 py-2">Acciones & Privilegios</th>
                    </tr>
                  </thead>
                  <tbody>%s</tbody>
                </table>
              </div>
            </div>
            """.formatted(cotOpts.toString(), condOpts.toString(), tecChecks.toString(), ordRows.toString());
    }
}
