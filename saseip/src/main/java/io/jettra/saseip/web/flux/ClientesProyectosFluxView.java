package io.jettra.saseip.web.flux;

import java.util.List;
import java.util.Map;

/**
 * Vistas JettraFlux puras y responsivas para Clientes (DG-LSEMA-013) y Proyectos de Obra.
 */
public final class ClientesProyectosFluxView {

    private ClientesProyectosFluxView() {
    }

    public static String renderClientes(List<Map<String, Object>> clientes, String searchQuery) {
        StringBuilder rows = new StringBuilder();
        for (Map<String, Object> c : clientes) {
            String id = SaseipLayoutView.esc(c.get("id"));
            String tipo = SaseipLayoutView.esc(c.get("tipoCliente"));
            String ident = SaseipLayoutView.esc(c.get("identificacion"));
            String dv = SaseipLayoutView.esc(c.get("digitoVerificador"));
            String nombre = SaseipLayoutView.esc(c.get("nombreORazonSocial"))
                    + (c.get("apellido") != null && !String.valueOf(c.get("apellido")).isBlank()
                    ? " " + SaseipLayoutView.esc(c.get("apellido")) : "");
            String correo = SaseipLayoutView.esc(c.get("correoElectronico"));
            String tel = SaseipLayoutView.esc(c.get("telefono"));
            String dir = SaseipLayoutView.esc(c.get("direccionCompleta"));

            rows.append("""
                <tr>
                  <td class="mono"><strong>%s</strong> <span class="muted-xs">DV:%s</span></td>
                  <td><span class="pill pill-primary">%s</span></td>
                  <td><strong>%s</strong></td>
                  <td>%s</td>
                  <td>%s<div class="muted-xs">%s</div></td>
                  <td>
                    <form method="POST" action="/clientes/corregir-id" class="input-row">
                      <input type="hidden" name="clienteId" value="%s" />
                      <input type="text" name="identificacionCorrecta" placeholder="Cédula/RUC correcto" required class="app-input" style="min-width:130px; padding:0.3rem 0.5rem; font-size:0.76rem;" />
                      <input type="text" name="digitoVerificador" value="%s" class="app-input" style="width:46px; padding:0.3rem 0.4rem; font-size:0.76rem;" />
                      <button class="app-btn-warning app-btn-sm">Corregir</button>
                    </form>
                  </td>
                </tr>
                """.formatted(ident, dv, tipo, nombre, correo, tel, dir, id, dv));
        }

        return """
            <div class="saseip-split">
              <div class="ui-card">
                <h3 class="section-title">Registro de Cliente — DG-LSEMA-013 (Rev. 01)</h3>
                <p class="section-sub">Soporta Persona Natural y Entidad Jurídica. Correo electrónico obligatorio para cotizaciones.</p>
                <form method="POST" action="/clientes">
                  <div class="form-group">
                    <div class="radio-bar">
                      <span>Tipo:</span>
                      <label><input type="radio" name="tipoCliente" value="NATURAL" checked /> Persona Natural</label>
                      <label><input type="radio" name="tipoCliente" value="JURIDICO" /> Entidad Jurídica</label>
                    </div>
                  </div>
                  <div class="saseip-grid-2">
                    <div class="form-group">
                      <label class="form-label">Cédula o RUC *</label>
                      <div class="input-row">
                        <input id="cli-ident" name="identificacion" required placeholder="77012345" class="app-input" />
                        <button type="button" onclick="formatCedulaInput('cli-ident')" class="app-btn-secondary app-btn-sm">Formatear</button>
                      </div>
                    </div>
                    <div class="form-group">
                      <label class="form-label">Dígito Verificador (DV)</label>
                      <input name="digitoVerificador" value="0" class="app-input" />
                    </div>
                  </div>
                  <div class="saseip-grid-2">
                    <div class="form-group">
                      <label class="form-label">Nombre o Razón Social *</label>
                      <input name="nombreORazonSocial" required class="app-input" />
                    </div>
                    <div class="form-group">
                      <label class="form-label">Apellido (si Natural)</label>
                      <input name="apellido" class="app-input" />
                    </div>
                  </div>
                  <div class="saseip-grid-2">
                    <div class="form-group">
                      <label class="form-label">Correo Electrónico * (Cotizaciones)</label>
                      <input type="email" name="correoElectronico" required placeholder="cliente@empresa.pa" class="app-input" />
                    </div>
                    <div class="form-group">
                      <label class="form-label">Sede UTP / Regional</label>
                      <input name="sedeInstitucional" value="Centro Regional de Azuero" class="app-input" />
                    </div>
                  </div>
                  <div class="form-group">
                    <label class="form-label">Dirección Completa</label>
                    <input name="direccionCompleta" placeholder="Provincia, Distrito, Corregimiento..." class="app-input" />
                  </div>
                  <div class="saseip-grid-2">
                    <div class="form-group">
                      <label class="form-label">Teléfono Principal</label>
                      <input name="telefono" placeholder="6600-0000" class="app-input" />
                    </div>
                    <div class="form-group">
                      <label class="form-label">Fax</label>
                      <input name="fax" class="app-input" />
                    </div>
                  </div>
                  <div class="form-group">
                    <label class="form-label">Observaciones Generales</label>
                    <textarea name="observacion" rows="2" class="app-textarea"></textarea>
                  </div>
                  <button type="submit" class="app-btn-primary btn-full">💾 Registrar Cliente</button>
                </form>
              </div>

              <div class="ui-card">
                <div style="display:flex; flex-wrap:wrap; justify-content:space-between; align-items:center; gap:0.5rem; margin-bottom:0.85rem;">
                  <h3 class="section-title" style="margin:0;">Directorio y Corrección de Cédula/RUC</h3>
                  <form method="GET" action="/clientes" class="input-row">
                    <input type="text" name="q" value="%s" placeholder="Buscar Cédula, RUC o Nombre..." class="app-input" style="min-width:190px;" />
                    <button class="app-btn-secondary">🔍 Buscar</button>
                  </form>
                </div>
                <div class="table-responsive">
                  <table class="app-table">
                    <thead>
                      <tr>
                        <th>Cédula / RUC</th>
                        <th>Tipo</th>
                        <th>Nombre / Razón Social</th>
                        <th>Correo</th>
                        <th>Contacto</th>
                        <th>Corregir ID Histórico</th>
                      </tr>
                    </thead>
                    <tbody>%s</tbody>
                  </table>
                </div>
              </div>
            </div>
            """.formatted(SaseipLayoutView.esc(searchQuery), rows.toString());
    }

    public static String renderProyectos(List<Map<String, Object>> clientes,
                                         List<Map<String, Object>> proyectos,
                                         String selectedClienteId) {
        StringBuilder cliOpts = new StringBuilder();
        for (Map<String, Object> c : clientes) {
            String cid = SaseipLayoutView.esc(c.get("id"));
            String sel = cid.equals(selectedClienteId) ? " selected" : "";
            cliOpts.append("<option value=\"").append(cid).append("\"").append(sel).append(">")
                    .append(SaseipLayoutView.esc(c.get("identificacion"))).append(" — ")
                    .append(SaseipLayoutView.esc(c.get("nombreORazonSocial"))).append("</option>");
        }

        StringBuilder rows = new StringBuilder();
        for (Map<String, Object> p : proyectos) {
            @SuppressWarnings("unchecked")
            Map<String, Object> rep = p.get("representante") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            rows.append("""
                <tr>
                  <td class="mono"><strong style="color: var(--success);">%s</strong> <span class="muted-xs">(#%s)</span></td>
                  <td><strong>%s</strong></td>
                  <td>%s<div class="muted-xs">Tel: %s</div></td>
                  <td>
                    <div><strong>%s</strong></div>
                    <div class="muted-xs">ID: %s | DV: %s | Tel: %s</div>
                  </td>
                </tr>
                """.formatted(
                    SaseipLayoutView.esc(p.get("codigoProyecto")),
                    SaseipLayoutView.esc(p.get("numeroSecuencial")),
                    SaseipLayoutView.esc(p.get("nombreProyecto")),
                    SaseipLayoutView.esc(p.get("direccionUbicacion")),
                    SaseipLayoutView.esc(p.get("telefono")),
                    SaseipLayoutView.esc(rep.getOrDefault("nombreCompleto", "—")),
                    SaseipLayoutView.esc(rep.getOrDefault("identificacion", "—")),
                    SaseipLayoutView.esc(rep.getOrDefault("digitoVerificador", "0")),
                    SaseipLayoutView.esc(rep.getOrDefault("telefono", "—"))));
        }

        return """
            <div class="saseip-split">
              <div class="ui-card">
                <h3 class="section-title">Registro de Proyecto por Cliente</h3>
                <p class="section-sub">Requiere cliente registrado. El número secuencial se asigna automáticamente.</p>
                <form method="POST" action="/proyectos">
                  <div class="form-group">
                    <label class="form-label">Cliente Asociado *</label>
                    <select name="clienteId" required class="app-select">%s</select>
                  </div>
                  <div class="form-group">
                    <label class="form-label">Denominación de la Obra / Proyecto *</label>
                    <input name="nombreProyecto" required placeholder="Ej. Construcción Puente sobre Río La Villa" class="app-input" />
                  </div>
                  <div class="form-group">
                    <label class="form-label">Ubicación Física Detallada</label>
                    <input name="direccionUbicacion" placeholder="Prov. Los Santos, Distrito..." class="app-input" />
                  </div>
                  <div class="saseip-grid-2">
                    <div class="form-group">
                      <label class="form-label">Teléfono en Obra</label>
                      <input name="telefono" class="app-input" />
                    </div>
                    <div class="form-group">
                      <label class="form-label">Fax</label>
                      <input name="fax" class="app-input" />
                    </div>
                  </div>
                  <div style="border-top:1px solid var(--border-subtle); padding-top:0.75rem; margin-top:0.5rem;">
                    <div style="font-size:0.78rem; font-weight:800; color:var(--primary); margin-bottom:0.5rem;">Representante Técnico en Obra (Ing. / Arq. Residente)</div>
                    <div class="saseip-grid-2">
                      <div class="form-group">
                        <label class="form-label">Nombre Completo *</label>
                        <input name="representanteNombre" required class="app-input" />
                      </div>
                      <div class="form-group">
                        <label class="form-label">Cédula / RUC *</label>
                        <input id="rep-ident" name="representanteIdentificacion" required class="app-input" />
                      </div>
                    </div>
                    <div class="saseip-grid-2">
                      <div class="form-group">
                        <label class="form-label">DV</label>
                        <input name="representanteDv" value="0" class="app-input" />
                      </div>
                      <div class="form-group">
                        <label class="form-label">Teléfono Directo</label>
                        <input name="representanteTelefono" class="app-input" />
                      </div>
                    </div>
                  </div>
                  <button type="submit" class="app-btn-success btn-full">➕ Asignar Número y Registrar Proyecto</button>
                </form>
              </div>

              <div class="ui-card">
                <div style="display:flex; flex-wrap:wrap; justify-content:space-between; align-items:center; gap:0.5rem; margin-bottom:0.85rem;">
                  <h3 class="section-title" style="margin:0;">Historial de Proyectos por Cliente</h3>
                  <form method="GET" action="/proyectos" class="input-row">
                    <select name="clienteId" class="app-select" style="min-width:190px;">
                      <option value="">Todos los clientes</option>
                      %s
                    </select>
                    <button class="app-btn-secondary">Filtrar</button>
                  </form>
                </div>
                <div class="table-responsive">
                  <table class="app-table">
                    <thead>
                      <tr>
                        <th>Código / No.</th>
                        <th>Proyecto</th>
                        <th>Ubicación / Contacto</th>
                        <th>Residente de Obra</th>
                      </tr>
                    </thead>
                    <tbody>%s</tbody>
                  </table>
                </div>
              </div>
            </div>
            """.formatted(cliOpts.toString(), cliOpts.toString(), rows.toString());
    }
}
