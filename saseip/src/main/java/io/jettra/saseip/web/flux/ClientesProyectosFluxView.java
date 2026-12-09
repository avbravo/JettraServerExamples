package io.jettra.saseip.web.flux;

import java.util.List;
import java.util.Map;

/**
 * Vistas JettraFlux para los módulos de Clientes (DG-LSEMA-013) y Proyectos de Obra.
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
                <tr class="border-b hover:bg-slate-50 text-xs">
                  <td class="px-3 py-2 font-mono font-bold text-indigo-700">%s <span class="text-slate-400">DV:%s</span></td>
                  <td class="px-3 py-2"><span class="px-2 py-0.5 rounded bg-slate-100 font-semibold">%s</span></td>
                  <td class="px-3 py-2 font-semibold text-slate-800">%s</td>
                  <td class="px-3 py-2 text-indigo-700">%s</td>
                  <td class="px-3 py-2">%s<div class="text-[11px] text-slate-400">%s</div></td>
                  <td class="px-3 py-2">
                    <form method="POST" action="/clientes/corregir-id" class="flex gap-1 items-center">
                      <input type="hidden" name="clienteId" value="%s" />
                      <input type="text" name="identificacionCorrecta" placeholder="Cédula/RUC correcto" required class="w-32 border rounded px-2 py-1 text-xs" />
                      <input type="text" name="digitoVerificador" value="%s" class="w-10 border rounded px-1 py-1 text-xs" />
                      <button class="bg-amber-600 hover:bg-amber-700 text-white px-2 py-1 rounded text-[11px] font-semibold">Corregir</button>
                    </form>
                  </td>
                </tr>
                """.formatted(ident, dv, tipo, nombre, correo, tel, dir, id, dv));
        }

        return """
            <div class="grid lg:grid-cols-12 gap-6">
              <div class="lg:col-span-5 bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
                <h3 class="font-bold text-slate-800 text-base mb-1">Registro de Cliente — Formulario DG-LSEMA-013 (Rev. 01)</h3>
                <p class="text-xs text-slate-500 mb-4">Soporta Persona Natural y Entidad Jurídica. Correo electrónico obligatorio para cotizaciones.</p>
                <form method="POST" action="/clientes" class="space-y-3 text-sm">
                  <div class="flex gap-4 items-center bg-slate-50 p-2 rounded-lg border">
                    <span class="text-xs font-bold text-slate-600">Tipo:</span>
                    <label class="flex items-center gap-1 text-xs font-semibold"><input type="radio" name="tipoCliente" value="NATURAL" checked /> Persona Natural</label>
                    <label class="flex items-center gap-1 text-xs font-semibold"><input type="radio" name="tipoCliente" value="JURIDICO" /> Entidad Jurídica</label>
                  </div>
                  <div class="grid grid-cols-12 gap-2">
                    <div class="col-span-7">
                      <label class="block text-xs font-semibold mb-1">Cédula o RUC *</label>
                      <div class="flex gap-1">
                        <input id="cli-ident" name="identificacion" required placeholder="77012345 o 155-2-2026" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                        <button type="button" onclick="formatCedulaInput('cli-ident')" class="bg-slate-700 hover:bg-slate-800 text-white px-2.5 py-1.5 rounded-lg text-xs font-semibold whitespace-nowrap">Formatear</button>
                      </div>
                    </div>
                    <div class="col-span-5">
                      <label class="block text-xs font-semibold mb-1">Dígito Verificador (DV)</label>
                      <input name="digitoVerificador" value="0" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                    </div>
                  </div>
                  <div class="grid grid-cols-2 gap-2">
                    <div>
                      <label class="block text-xs font-semibold mb-1">Nombre o Razón Social *</label>
                      <input name="nombreORazonSocial" required class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                    </div>
                    <div>
                      <label class="block text-xs font-semibold mb-1">Apellido (si Natural)</label>
                      <input name="apellido" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                    </div>
                  </div>
                  <div class="grid grid-cols-2 gap-2">
                    <div>
                      <label class="block text-xs font-semibold mb-1">Correo Electrónico * (Cotizaciones)</label>
                      <input type="email" name="correoElectronico" required placeholder="cliente@empresa.pa" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                    </div>
                    <div>
                      <label class="block text-xs font-semibold mb-1">Sede UTP / Regional</label>
                      <input name="sedeInstitucional" value="Centro Regional de Azuero" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                    </div>
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Dirección Completa</label>
                    <input name="direccionCompleta" placeholder="Provincia, Distrito, Corregimiento..." class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                  <div class="grid grid-cols-2 gap-2">
                    <div>
                      <label class="block text-xs font-semibold mb-1">Teléfono Principal</label>
                      <input name="telefono" placeholder="6600-0000" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                    </div>
                    <div>
                      <label class="block text-xs font-semibold mb-1">Fax</label>
                      <input name="fax" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                    </div>
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Observaciones Generales</label>
                    <textarea name="observacion" rows="2" class="w-full border rounded-lg px-2.5 py-1.5 text-sm"></textarea>
                  </div>
                  <button type="submit" class="w-full bg-indigo-700 hover:bg-indigo-800 text-white font-bold py-2 rounded-lg text-sm">💾 Registrar Cliente</button>
                </form>
              </div>

              <div class="lg:col-span-7 bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
                <div class="flex flex-wrap justify-between items-center gap-2 mb-4">
                  <h3 class="font-bold text-slate-800 text-base">Directorio y Corrección de Cédula/RUC</h3>
                  <form method="GET" action="/clientes" class="flex gap-1">
                    <input type="text" name="q" value="%s" placeholder="Buscar Cédula, RUC o Nombre..." class="border rounded-lg px-3 py-1.5 text-xs w-56" />
                    <button class="bg-slate-800 text-white px-3 py-1.5 rounded-lg text-xs font-semibold">🔍 Buscar</button>
                  </form>
                </div>
                <div class="overflow-x-auto">
                  <table class="w-full text-left border-collapse">
                    <thead class="bg-slate-100 text-[11px] uppercase text-slate-600">
                      <tr>
                        <th class="px-3 py-2">Cédula / RUC</th>
                        <th class="px-3 py-2">Tipo</th>
                        <th class="px-3 py-2">Nombre / Razón Social</th>
                        <th class="px-3 py-2">Correo</th>
                        <th class="px-3 py-2">Contacto</th>
                        <th class="px-3 py-2">Corregir ID Histórico</th>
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
                <tr class="border-b hover:bg-slate-50 text-xs">
                  <td class="px-3 py-2 font-mono font-bold text-emerald-700">%s (#%s)</td>
                  <td class="px-3 py-2 font-semibold text-slate-800">%s</td>
                  <td class="px-3 py-2">%s<div class="text-[11px] text-slate-400">Tel: %s</div></td>
                  <td class="px-3 py-2">
                    <div class="font-semibold">%s</div>
                    <div class="text-[11px] text-slate-500">ID: %s | DV: %s | Tel: %s</div>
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
            <div class="grid lg:grid-cols-12 gap-6">
              <div class="lg:col-span-5 bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
                <h3 class="font-bold text-slate-800 text-base mb-1">Registro de Proyecto por Cliente</h3>
                <p class="text-xs text-slate-500 mb-4">Requiere cliente previamente registrado. El número secuencial de proyecto se asigna automáticamente.</p>
                <form method="POST" action="/proyectos" class="space-y-3 text-sm">
                  <div>
                    <label class="block text-xs font-semibold mb-1">Cliente Asociado *</label>
                    <select name="clienteId" required class="w-full border rounded-lg px-2.5 py-1.5 text-sm">%s</select>
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Denominación de la Obra / Proyecto *</label>
                    <input name="nombreProyecto" required placeholder="Ej. Construcción Puente sobre Río La Villa" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                  <div>
                    <label class="block text-xs font-semibold mb-1">Ubicación Física Detallada</label>
                    <input name="direccionUbicacion" placeholder="Prov. Los Santos, Distrito..." class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                  </div>
                  <div class="grid grid-cols-2 gap-2">
                    <div>
                      <label class="block text-xs font-semibold mb-1">Teléfono en Obra</label>
                      <input name="telefono" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                    </div>
                    <div>
                      <label class="block text-xs font-semibold mb-1">Fax</label>
                      <input name="fax" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                    </div>
                  </div>
                  <div class="pt-2 border-t border-slate-200">
                    <div class="text-xs font-bold text-indigo-700 mb-2">Representante Técnico en Obra (Ing. / Arq. Residente)</div>
                    <div class="grid grid-cols-2 gap-2">
                      <div>
                        <label class="block text-xs font-semibold mb-1">Nombre Completo *</label>
                        <input name="representanteNombre" required class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                      </div>
                      <div>
                        <label class="block text-xs font-semibold mb-1">Cédula / RUC *</label>
                        <input id="rep-ident" name="representanteIdentificacion" required class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                      </div>
                    </div>
                    <div class="grid grid-cols-2 gap-2 mt-2">
                      <div>
                        <label class="block text-xs font-semibold mb-1">DV</label>
                        <input name="representanteDv" value="0" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                      </div>
                      <div>
                        <label class="block text-xs font-semibold mb-1">Teléfono Directo</label>
                        <input name="representanteTelefono" class="w-full border rounded-lg px-2.5 py-1.5 text-sm" />
                      </div>
                    </div>
                  </div>
                  <button type="submit" class="w-full bg-emerald-700 hover:bg-emerald-800 text-white font-bold py-2 rounded-lg text-sm">➕ Asignar Número y Registrar Proyecto</button>
                </form>
              </div>

              <div class="lg:col-span-7 bg-white rounded-xl border border-slate-200 p-5 shadow-sm">
                <div class="flex flex-wrap justify-between items-center gap-2 mb-4">
                  <h3 class="font-bold text-slate-800 text-base">Historial de Proyectos por Cliente</h3>
                  <form method="GET" action="/proyectos" class="flex gap-1">
                    <select name="clienteId" class="border rounded-lg px-2 py-1.5 text-xs">
                      <option value="">Todos los clientes</option>
                      %s
                    </select>
                    <button class="bg-slate-800 text-white px-3 py-1.5 rounded-lg text-xs font-semibold">Filtrar</button>
                  </form>
                </div>
                <div class="overflow-x-auto">
                  <table class="w-full text-left border-collapse">
                    <thead class="bg-slate-100 text-[11px] uppercase text-slate-600">
                      <tr>
                        <th class="px-3 py-2">Código / No.</th>
                        <th class="px-3 py-2">Proyecto</th>
                        <th class="px-3 py-2">Ubicación / Contacto</th>
                        <th class="px-3 py-2">Residente de Obra</th>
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
