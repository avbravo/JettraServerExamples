package io.jettra.saseip.web.flux;

import io.jettra.json.JettraJson;
import io.jettra.saseip.web.security.UserSession;

import java.util.List;
import java.util.Map;

/**
 * Vistas JettraFlux puras y responsivas para Cotizaciones Dinámicas (RC-LSEMA-001)
 * y Órdenes de Trabajo (RC-LSEMA-002 / RA-LSEMA-018).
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
                <tr>
                  <td class="mono"><strong>%s</strong></td>
                  <td>%s</td>
                  <td><strong>%s</strong><div class="muted-xs">%s</div></td>
                  <td class="text-center">%d ítems</td>
                  <td class="mono text-right" style="color:var(--success); font-weight:800;">%s</td>
                  <td><span class="pill pill-primary">%s</span></td>
                  <td class="muted-xs">%s</td>
                  <td>
                    <div class="input-row">
                      <a href="/centro-ei/cotizaciones/%s/preview" target="_blank" class="app-btn-secondary app-btn-sm">🖨️ PDF DG-003</a>
                      <a href="/centro-ei/ordenes?fromCotizacion=%s" class="app-btn-success app-btn-sm">➡️ Orden</a>
                    </div>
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
            <div class="ui-card" style="margin-bottom:1.25rem;">
              <div style="display:flex; flex-wrap:wrap; justify-content:space-between; align-items:center; gap:0.5rem; margin-bottom:0.85rem;">
                <div>
                  <h3 class="section-title">Nueva Cotización — RC-LSEMA-001 / DG-LSEMA-003</h3>
                  <p class="section-sub" style="margin-bottom:0;">Grilla dinámica sin límite de 10 renglones, recálculo reactivo en Balboas (B/.) y cláusulas obligatorias (1-6, 9-10) + específicas (7/8).</p>
                </div>
                <span class="pill pill-primary">Lab. de Suelo y Ensayo de Materiales</span>
              </div>

              <form id="cot-form" method="POST" action="/centro-ei/cotizaciones">
                <div class="saseip-grid-3">
                  <div class="form-group">
                    <label class="form-label">Categoría Principal de Ensayo *</label>
                    <select id="cot-cat" name="categoriaEnsayo" class="app-select">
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
                  <div class="form-group">
                    <label class="form-label">Cliente *</label>
                    <select id="cot-cliente" name="clienteId" required onchange="filterProyectosByCliente()" class="app-select">%s</select>
                  </div>
                  <div class="form-group">
                    <label class="form-label">Proyecto (filtrado por cliente) *</label>
                    <select id="cot-proyecto" name="proyectoId" required class="app-select">
                      <option value="">Seleccione un cliente primero...</option>
                    </select>
                  </div>
                </div>

                <div class="saseip-grid-3">
                  <div class="form-group">
                    <label class="form-label">Lugar de la Obra / Ensayo</label>
                    <input name="lugarEnsayo" value="Prov. Los Santos, Las Tablas" class="app-input" />
                  </div>
                  <div class="form-group">
                    <label class="form-label">Entrega del Informe (días hábiles)</label>
                    <input type="number" name="diasHabilesEntrega" value="15" min="1" class="app-input" />
                  </div>
                  <div class="form-group">
                    <label class="form-label">Observaciones Técnicas</label>
                    <input name="observacion" placeholder="Condiciones particulares del ensayo..." class="app-input" />
                  </div>
                </div>

                <div style="border:1px solid var(--border-subtle); border-radius:10px; overflow:hidden; margin:0.75rem 0;">
                  <div style="background:var(--bg-body); padding:0.6rem 0.85rem; display:flex; flex-wrap:wrap; justify-content:space-between; align-items:center; gap:0.5rem;">
                    <strong style="font-size:0.8rem;">Detalle Dinámico de Ensayos (N renglones ilimitados)</strong>
                    <button type="button" onclick="addCotizacionRow()" class="app-btn-success app-btn-sm">+ Añadir nueva línea de ensayo</button>
                  </div>
                  <div class="table-responsive" style="border:none; border-radius:0;">
                    <table class="app-table">
                      <thead>
                        <tr>
                          <th style="min-width:200px;">Norma ASTM / Tarifa</th>
                          <th style="width:90px;">Cantidad</th>
                          <th style="min-width:220px;">Descripción del Ensayo</th>
                          <th style="width:120px;">Precio Unit. (B/.)</th>
                          <th class="text-right" style="width:110px;">Subtotal (B/.)</th>
                          <th style="width:45px;"></th>
                        </tr>
                      </thead>
                      <tbody id="cot-items-body"></tbody>
                    </table>
                  </div>
                  <div style="background:var(--bg-body); padding:0.75rem 1rem; display:flex; justify-content:flex-end; align-items:center; gap:1rem; border-top:1px solid var(--border-subtle);">
                    <span class="muted-xs" style="font-weight:800;">COSTO TOTAL CONSOLIDADO:</span>
                    <span id="cot-total-display" class="mono" style="font-size:1.3rem; font-weight:900; color:var(--success);">B/. 0.00</span>
                  </div>
                </div>

                <input type="hidden" id="cot-items-json" name="itemsJson" value="[]" />
                <div style="display:flex; flex-wrap:wrap; justify-content:flex-end; gap:0.65rem;">
                  <button type="button" onclick="recalcCotizacion()" class="app-btn-secondary">🧮 Calcular Totales</button>
                  <button type="submit" onclick="prepareCotizacionSubmit()" class="app-btn-primary">💾 Emitir Cotización RC-LSEMA-001</button>
                </div>
              </form>
            </div>

            <div class="ui-card">
              <h3 class="section-title" style="margin-bottom:0.85rem;">Cotizaciones Emitidas</h3>
              <div class="table-responsive">
                <table class="app-table">
                  <thead>
                    <tr>
                      <th>No. Cotización</th>
                      <th>Fecha</th>
                      <th>Cliente / Proyecto</th>
                      <th class="text-center">Ítems</th>
                      <th class="text-right">Total B/.</th>
                      <th>Estado</th>
                      <th>Emisor</th>
                      <th>Acciones</th>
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
                tr.innerHTML = `
                  <td><select onchange="onNormaSelect(this)" class="row-norma app-select">${buildNormaOptions()}</select></td>
                  <td><input type="number" min="1" step="1" value="1" oninput="recalcCotizacion()" class="row-qty app-input" /></td>
                  <td><input type="text" placeholder="Especificación del ensayo" class="row-desc app-input" /></td>
                  <td><input type="number" min="0" step="0.01" value="0.00" oninput="recalcCotizacion()" class="row-price app-input mono" /></td>
                  <td class="text-right mono row-sub" style="font-weight:800;">0.00</td>
                  <td class="text-center"><button type="button" onclick="this.closest('tr').remove(); recalcCotizacion();" class="app-btn-danger app-btn-sm">✕</button></td>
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
            tecChecks.append("<label style=\"display:inline-flex; align-items:center; gap:0.35rem;\"><input type=\"checkbox\" name=\"tecnicoId\" value=\"")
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
            String estadoCls = "ANULADO".equals(estado) ? "pill-danger"
                    : ("AJUSTADO".equals(estado) ? "pill-warning" : "pill-success");

            String adminActions = session.isAdminOrLabChef() && !"ANULADO".equals(estado)
                    ? """
                      <form method="POST" action="/centro-ei/ordenes/ajuste" class="input-row" style="margin-top:0.35rem;">
                        <input type="hidden" name="ordenId" value="%s" />
                        <input type="number" step="0.01" name="costoNuevo" placeholder="Nuevo B/." required class="app-input" style="width:84px; padding:0.25rem 0.4rem; font-size:0.74rem;" />
                        <input type="text" name="motivo" placeholder="Motivo ajuste" required class="app-input" style="width:120px; padding:0.25rem 0.4rem; font-size:0.74rem;" />
                        <button class="app-btn-warning app-btn-sm">Ajustar</button>
                      </form>
                      <form method="POST" action="/centro-ei/ordenes/anular" class="input-row" style="margin-top:0.3rem;">
                        <input type="hidden" name="ordenId" value="%s" />
                        <input type="text" name="motivo" placeholder="Motivo anulación" required class="app-input" style="width:130px; padding:0.25rem 0.4rem; font-size:0.74rem;" />
                        <button class="app-btn-danger app-btn-sm">Anular</button>
                      </form>
                      """.formatted(oid, oid)
                    : "";

            ordRows.append("""
                <tr>
                  <td class="mono"><strong>%s</strong><div class="muted-xs">%s</div></td>
                  <td>%s</td>
                  <td><strong>%s</strong><div class="muted-xs">%s | %s</div></td>
                  <td class="mono">
                    <div><strong>%s</strong></div>
                    <div class="muted-xs" style="color:var(--success);">Abono: %s | Saldo: %s</div>
                  </td>
                  <td class="muted-xs">%s<div>Custodia: %s días</div></td>
                  <td><span class="pill %s">%s</span><div class="muted-xs">Por: %s</div></td>
                  <td>
                    <div class="input-row">
                      <a href="/centro-ei/ordenes/%s/preview" target="_blank" class="app-btn-secondary app-btn-sm">🖨️ RA-018</a>
                      <a href="/centro-ei/facturas?ordenId=%s" class="app-btn-primary app-btn-sm">🧾 Facturar</a>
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
            <div class="ui-card" style="margin-bottom:1.25rem;">
              <h3 class="section-title">Apertura de Orden de Trabajo — RC-LSEMA-002 / RA-LSEMA-018</h3>
              <p class="section-sub">Conversión atómica desde Cotización aprobada, cálculo de abono 50%%, custodia de muestras (60 días / 0 días alcantarillas) y código LSEMA-00X-AÑO.</p>
              <form method="POST" action="/centro-ei/ordenes">
                <div class="saseip-grid-3">
                  <div class="form-group">
                    <label class="form-label">Cotización Aprobada *</label>
                    <select name="cotizacionId" required class="app-select">%s</select>
                  </div>
                  <div class="form-group">
                    <label class="form-label">Unidad Ejecutora</label>
                    <select name="departamento" class="app-select">
                      <option value="CENTRO_EXPERIMENTAL" selected>Centro Experimental de Ingeniería</option>
                      <option value="PRODUCCION">Taller de Producción</option>
                      <option value="AGRIMENSURA">Agrimensura</option>
                    </select>
                  </div>
                  <div class="form-group">
                    <label class="form-label">Conductor / Ayudante Logístico</label>
                    <select name="conductorAyudanteId" class="app-select">%s</select>
                  </div>
                </div>

                <div class="form-group">
                  <label class="form-label">Técnicos Especialistas Asignados</label>
                  <div class="radio-bar">%s</div>
                </div>

                <div class="saseip-grid-4">
                  <div class="form-group">
                    <label class="form-label">Tipología de Servicio</label>
                    <select name="tipoServicio" class="app-select">
                      <option value="EXTERNA" selected>Externa</option>
                      <option value="INTERNA">Interna</option>
                      <option value="APOYO">Apoyo (Costo B/. 0.00)</option>
                      <option value="CONVENIO_ACUERDO">Convenio / Acuerdo</option>
                    </select>
                  </div>
                  <div class="form-group">
                    <label class="form-label">Mecanismo de Cobro</label>
                    <select name="modalidadPago" class="app-select">
                      <option value="CONTADO">Contado</option>
                      <option value="CREDITO" selected>Crédito (Abono 50%%)</option>
                      <option value="ACUERDO_CONVENIO">Acuerdo / Convenio</option>
                      <option value="APOYO_EXONERACION">Apoyo / Exoneración (B/. 0.00)</option>
                    </select>
                  </div>
                  <div class="form-group">
                    <label class="form-label">No. Convenio (si aplica)</label>
                    <input name="numeroConvenio" placeholder="Ej. CONV-2026-01" class="app-input" />
                  </div>
                  <div class="form-group">
                    <label class="form-label">Oficio / Nota Solicitud</label>
                    <input name="notaSolicitud" placeholder="Ej. OF-UTP-102" class="app-input" />
                  </div>
                </div>

                <div class="saseip-grid-4">
                  <div class="form-group">
                    <label class="form-label">Tipo de Muestra</label>
                    <select id="ord-muestra" name="tipoMuestra" onchange="document.getElementById('ord-dias').value = (this.value === 'ALCANTARILLAS_SISTEMAS_ALTERNATIVOS' ? 0 : 60)" class="app-select">
                      <option value="CONCRETO">Concreto</option>
                      <option value="SUELO">Suelo</option>
                      <option value="MATERIALES">Materiales</option>
                      <option value="ESTRUCTURA">Estructura</option>
                      <option value="TOPOGRAFIA">Topografía</option>
                      <option value="ALCANTARILLAS_SISTEMAS_ALTERNATIVOS">Alcantarillas / Sist. Alternativos (Retiro inmediato)</option>
                    </select>
                  </div>
                  <div class="form-group">
                    <label class="form-label">Conservación Muestra (días)</label>
                    <input id="ord-dias" type="number" name="diasConservacionMuestra" value="60" min="0" class="app-input" />
                  </div>
                  <div class="form-group">
                    <label class="form-label">Abono Real Registrado (B/.)</label>
                    <input type="number" step="0.01" min="0" name="abonoRegistrado" placeholder="Auto 50%% si vacío" class="app-input" />
                  </div>
                  <div class="form-group">
                    <label class="form-label">Cronograma / Pauta de Ensayo</label>
                    <input name="especificacionesMuestra" value="Informe a los 28 días" class="app-input" />
                  </div>
                </div>

                <div style="display:flex; justify-content:flex-end;">
                  <button type="submit" class="app-btn-success">💾 Generar Orden de Trabajo RA-LSEMA-018</button>
                </div>
              </form>
            </div>

            <div class="ui-card">
              <h3 class="section-title" style="margin-bottom:0.85rem;">Órdenes de Trabajo Registradas</h3>
              <div class="table-responsive">
                <table class="app-table">
                  <thead>
                    <tr>
                      <th>Orden / Informe CEI</th>
                      <th>Fecha</th>
                      <th>Cliente / Modalidad</th>
                      <th>Finanzas (B/.)</th>
                      <th>Muestra</th>
                      <th>Estado / Operador</th>
                      <th>Acciones & Privilegios</th>
                    </tr>
                  </thead>
                  <tbody>%s</tbody>
                </table>
              </div>
            </div>
            """.formatted(cotOpts.toString(), condOpts.toString(), tecChecks.toString(), ordRows.toString());
    }
}
