package io.jettra.saseip.web.flux;

import java.util.List;
import java.util.Map;

/**
 * Vistas imprimibles en formato PDF (via {@code window.print()}) para los pliegos oficiales de LSEMA:
 * DG-LSEMA-003 (Cotización con cláusulas obligatorias 1-6, 9-10 y específicas 7/8),
 * RA-LSEMA-018 (Orden de Trabajo con custodia de muestras de 60 días) y Factura Externa.
 */
public final class PrintableDocumentViews {

    private PrintableDocumentViews() {
    }

    @SuppressWarnings("unchecked")
    public static String renderCotizacionDg003(Map<String, Object> cot, String operadorActual) {
        Map<String, Object> cli = cot.get("cliente") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        Map<String, Object> pry = cot.get("proyecto") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        Map<String, Object> rep = pry.get("representante") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        List<Map<String, Object>> items = cot.get("items") instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
        List<Map<String, Object>> clausulas = cot.get("clausulas") instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();

        StringBuilder itemRows = new StringBuilder();
        for (Map<String, Object> it : items) {
            itemRows.append("""
                <tr class="border-b">
                  <td class="py-1.5 px-2 font-mono text-xs">%s</td>
                  <td class="py-1.5 px-2 text-center text-xs">%s</td>
                  <td class="py-1.5 px-2 text-xs">%s</td>
                  <td class="py-1.5 px-2 text-right font-mono text-xs">%s</td>
                  <td class="py-1.5 px-2 text-right font-mono font-bold text-xs">%s</td>
                </tr>
                """.formatted(
                    SaseipLayoutView.esc(it.get("codigoNorma")),
                    SaseipLayoutView.esc(it.get("cantidad")),
                    SaseipLayoutView.esc(it.get("descripcion")),
                    SaseipLayoutView.money(it.get("precioUnitario")),
                    SaseipLayoutView.money(it.get("totalRenglon"))));
        }

        StringBuilder clHtml = new StringBuilder();
        for (Map<String, Object> cl : clausulas) {
            clHtml.append("<li class=\"mb-1\"><strong>").append(SaseipLayoutView.esc(cl.get("orden")))
                    .append(".</strong> ").append(SaseipLayoutView.esc(cl.get("texto"))).append("</li>");
        }

        String emisor = SaseipLayoutView.esc(cot.getOrDefault("usuarioEmisorId", operadorActual));
        return wrapPrintable("Cotización DG-LSEMA-003 #" + SaseipLayoutView.esc(cot.get("codigoCotizacion")), """
            <div class="text-center border-b-2 border-slate-800 pb-3 mb-4">
              <div class="font-extrabold text-base">Universidad Tecnológica de Panamá</div>
              <div class="text-xs font-semibold">RUC: 8-NT-1-12515 DV: 59 — Centro Regional de Azuero</div>
              <div class="text-xs">Laboratorio de Suelos y Ensayo de Materiales de Azuero (LSEMA)</div>
              <div class="text-sm font-extrabold mt-1">DG-LSEMA-003 (Revisión: 01) — COTIZACIÓN</div>
            </div>
            <div class="grid grid-cols-3 gap-4 text-xs mb-4 bg-slate-50 p-3 rounded border">
              <div>
                <div><strong>Cotización No.:</strong> %s</div>
                <div><strong>Cliente:</strong> %s</div>
                <div><strong>ID/RUC:</strong> %s DV: %s</div>
                <div><strong>Correo:</strong> %s</div>
              </div>
              <div>
                <div><strong>Laboratorio:</strong> %s</div>
                <div><strong>Proyecto:</strong> %s</div>
                <div><strong>Ubicación:</strong> %s</div>
              </div>
              <div>
                <div><strong>Fecha:</strong> %s</div>
                <div><strong>Responsable Obra:</strong> %s</div>
                <div><strong>ID Residente:</strong> %s</div>
                <div><strong>Entrega Informe:</strong> %s días hábiles</div>
              </div>
            </div>
            <table class="w-full border-collapse border mb-4">
              <thead class="bg-slate-200 text-xs">
                <tr>
                  <th class="py-1.5 px-2 text-left">Norma ASTM</th>
                  <th class="py-1.5 px-2 text-center">Cant.</th>
                  <th class="py-1.5 px-2 text-left">Descripción del Ensayo</th>
                  <th class="py-1.5 px-2 text-right">Precio Uni.</th>
                  <th class="py-1.5 px-2 text-right">Total B/.</th>
                </tr>
              </thead>
              <tbody>%s</tbody>
              <tfoot>
                <tr class="bg-slate-100 font-extrabold text-sm">
                  <td colspan="4" class="py-2 px-2 text-right">Costo Total B/.</td>
                  <td class="py-2 px-2 text-right font-mono">%s</td>
                </tr>
              </tfoot>
            </table>
            <div class="grid grid-cols-3 gap-6 text-center text-xs my-8">
              <div><div class="border-t border-slate-700 pt-1 font-bold">%s</div><div class="text-slate-500">Cotizador (Operador Autenticado)</div></div>
              <div><div class="border-t border-slate-700 pt-1 font-bold">%s</div><div class="text-slate-500">Solicitante / Representante</div></div>
              <div><div class="border-t border-slate-700 pt-1 font-bold">&nbsp;</div><div class="text-slate-500">Firma Aprobación del Cliente</div></div>
            </div>
            <div class="text-xs border-t pt-3">
              <div class="font-bold mb-1">Observaciones y Cláusulas DG-LSEMA-003:</div>
              <ul class="list-none pl-0 text-[11px] text-slate-700">%s</ul>
            </div>
            """.formatted(
                SaseipLayoutView.esc(cot.get("codigoCotizacion")),
                SaseipLayoutView.esc(cli.getOrDefault("nombreORazonSocial", "")),
                SaseipLayoutView.esc(cli.getOrDefault("identificacion", "")),
                SaseipLayoutView.esc(cli.getOrDefault("digitoVerificador", "0")),
                SaseipLayoutView.esc(cli.getOrDefault("correoElectronico", "")),
                SaseipLayoutView.esc(cot.get("laboratorio")),
                SaseipLayoutView.esc(pry.getOrDefault("nombreProyecto", "")),
                SaseipLayoutView.esc(cot.get("lugarEnsayo")),
                SaseipLayoutView.esc(cot.get("fechaEmision")),
                SaseipLayoutView.esc(rep.getOrDefault("nombreCompleto", "—")),
                SaseipLayoutView.esc(rep.getOrDefault("identificacion", "—")),
                SaseipLayoutView.esc(cot.get("diasHabilesEntrega")),
                itemRows.toString(),
                SaseipLayoutView.money(cot.get("costoTotal")),
                emisor,
                SaseipLayoutView.esc(rep.getOrDefault("nombreCompleto", "Solicitante")),
                clHtml.toString()));
    }

    @SuppressWarnings("unchecked")
    public static String renderOrdenRa018(Map<String, Object> ord, String operadorActual) {
        Map<String, Object> cli = ord.get("cliente") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        Map<String, Object> pry = ord.get("proyecto") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        List<Map<String, Object>> items = ord.get("items") instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
        List<?> tecnicos = ord.get("tecnicosNombres") instanceof List<?> l ? l : List.of();

        StringBuilder itemRows = new StringBuilder();
        for (Map<String, Object> it : items) {
            itemRows.append("<tr class=\"border-b text-xs\"><td class=\"py-1 px-2 font-mono\">")
                    .append(SaseipLayoutView.esc(it.get("codigoNorma"))).append("</td><td class=\"py-1 px-2 text-center\">")
                    .append(SaseipLayoutView.esc(it.get("cantidad"))).append("</td><td class=\"py-1 px-2\">")
                    .append(SaseipLayoutView.esc(it.get("descripcion"))).append("</td><td class=\"py-1 px-2 text-right font-mono\">")
                    .append(SaseipLayoutView.money(it.get("precioUnitario"))).append("</td><td class=\"py-1 px-2 text-right font-mono font-bold\">")
                    .append(SaseipLayoutView.money(it.get("totalRenglon"))).append("</td></tr>");
        }

        String tecStr = tecnicos.isEmpty() ? "Por asignar" : String.join(", ", tecnicos.stream().map(String::valueOf).toList());
        String cond = SaseipLayoutView.esc(ord.getOrDefault("conductorNombre", "N/A"));
        String operador = SaseipLayoutView.esc(ord.getOrDefault("usuarioRegistroId", operadorActual));

        return wrapPrintable("Orden de Trabajo RA-LSEMA-018 " + SaseipLayoutView.esc(ord.get("codigoOrden")), """
            <div class="text-center border-b-2 border-slate-800 pb-3 mb-4">
              <div class="font-extrabold text-base">Universidad Tecnológica de Panamá — Centro Regional de Azuero</div>
              <div class="text-xs">Subdirección de Investigación, Postgrado y Extensión | LSEMA</div>
              <div class="text-sm font-extrabold mt-1">REGISTRO ADMINISTRATIVO RA-LSEMA-018 — ORDEN DE TRABAJO</div>
            </div>
            <div class="grid grid-cols-3 gap-3 text-xs bg-slate-50 p-3 rounded border mb-4">
              <div>
                <div><strong>No. Orden:</strong> %s</div>
                <div><strong>Informe LSEMA No.:</strong> %s</div>
                <div><strong>Tipo Servicio:</strong> %s</div>
              </div>
              <div>
                <div><strong>Cliente:</strong> %s</div>
                <div><strong>Proyecto:</strong> %s</div>
                <div><strong>Pago:</strong> %s</div>
              </div>
              <div>
                <div><strong>Fecha:</strong> %s</div>
                <div><strong>Estado:</strong> %s</div>
                <div><strong>Muestra:</strong> %s</div>
              </div>
            </div>
            <table class="w-full border-collapse border mb-4">
              <thead class="bg-slate-200 text-xs">
                <tr><th class="p-1.5 text-left">Norma</th><th class="p-1.5">Cant.</th><th class="p-1.5 text-left">Descripción</th><th class="p-1.5 text-right">Precio Uni.</th><th class="p-1.5 text-right">Total B/.</th></tr>
              </thead>
              <tbody>%s</tbody>
              <tfoot>
                <tr class="bg-slate-100 font-extrabold text-sm">
                  <td colspan="4" class="p-2 text-right">Gran Total B/.</td>
                  <td class="p-2 text-right font-mono">%s</td>
                </tr>
              </tfoot>
            </table>
            <div class="text-xs space-y-1 bg-indigo-50 p-3 rounded border border-indigo-200 mb-6">
              <div><strong>Abono Registrado:</strong> %s | <strong>Saldo Pendiente:</strong> %s (Abono sugerido 50%%: %s)</div>
              <div><strong>Custodia de Muestras:</strong> %s días naturales (alcantarillas/prefabricados: retiro inmediato tras ensayo).</div>
              <div><strong>Observaciones / Pauta:</strong> %s</div>
              <div><strong>Técnico(s) Asignado(s):</strong> %s | <strong>Conductor/Ayudante:</strong> %s</div>
            </div>
            <div class="grid grid-cols-2 gap-8 text-center text-xs mt-10">
              <div><div class="border-t border-slate-700 pt-1 font-bold">%s</div><div>Atendido por (Operador Autenticado)</div></div>
              <div><div class="border-t border-slate-700 pt-1 font-bold">Firma del Cliente / Residente</div><div>Recibido Conforme</div></div>
            </div>
            """.formatted(
                SaseipLayoutView.esc(ord.get("codigoOrden")),
                SaseipLayoutView.esc(ord.get("codigoInformeCEI")),
                SaseipLayoutView.esc(ord.get("tipoServicio")),
                SaseipLayoutView.esc(cli.getOrDefault("nombreORazonSocial", "")),
                SaseipLayoutView.esc(pry.getOrDefault("nombreProyecto", "")),
                SaseipLayoutView.esc(ord.get("modalidadPago")),
                SaseipLayoutView.esc(ord.get("fechaRegistro")),
                SaseipLayoutView.esc(ord.get("estado")),
                SaseipLayoutView.esc(ord.get("tipoMuestra")),
                itemRows.toString(),
                SaseipLayoutView.money(ord.get("granTotal")),
                SaseipLayoutView.money(ord.get("abonoRegistrado")),
                SaseipLayoutView.money(ord.get("saldoPendiente")),
                SaseipLayoutView.money(ord.get("abonoSugerido")),
                SaseipLayoutView.esc(ord.get("diasConservacionMuestra")),
                SaseipLayoutView.esc(ord.get("especificacionesMuestra")),
                SaseipLayoutView.esc(tecStr),
                cond,
                operador));
    }

    @SuppressWarnings("unchecked")
    public static String renderFactura(Map<String, Object> fac, String operadorActual) {
        Map<String, Object> ord = fac.get("orden") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        Map<String, Object> cli = ord.get("cliente") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();

        return wrapPrintable("Factura #" + SaseipLayoutView.esc(fac.get("numeroFacturaFiscal")), """
            <div class="text-center border-b-2 border-slate-800 pb-3 mb-4">
              <div class="font-extrabold text-base">UNIVERSIDAD TECNOLÓGICA DE PANAMÁ — CENTRO REGIONAL DE AZUERO</div>
              <div class="text-xs font-semibold">RUC 8-NT-1-12515 D.V. 59 | CENTRO DE PRODUCCIÓN / CENTRO EXPERIMENTAL DE INGENIERÍA</div>
              <div class="text-sm font-extrabold mt-1">COMPROBANTE DE FACTURA #%s</div>
            </div>
            <div class="grid grid-cols-2 gap-4 text-xs bg-slate-50 p-3 rounded border mb-4">
              <div>
                <div><strong>Cliente:</strong> %s</div>
                <div><strong>RUC/Cédula:</strong> %s DV: %s</div>
                <div><strong>Dirección:</strong> %s</div>
              </div>
              <div>
                <div><strong>Fecha:</strong> %s</div>
                <div><strong>Orden de Trabajo:</strong> %s</div>
                <div><strong>Modalidad:</strong> %s</div>
              </div>
            </div>
            <table class="w-full border-collapse border text-xs mb-6">
              <tbody>
                <tr class="border-b"><td class="p-2 font-semibold">Subtotal Servicios de Laboratorio</td><td class="p-2 text-right font-mono">%s</td></tr>
                <tr class="border-b"><td class="p-2 font-semibold">Logística / Transporte</td><td class="p-2 text-right font-mono">%s</td></tr>
                <tr class="border-b"><td class="p-2 font-semibold">Honorarios Técnicos</td><td class="p-2 text-right font-mono">%s</td></tr>
                <tr class="border-b"><td class="p-2 font-semibold text-red-700">Descuento</td><td class="p-2 text-right font-mono text-red-700">-%s</td></tr>
                <tr class="bg-slate-800 text-white text-sm font-extrabold"><td class="p-2">GRAN TOTAL A PAGAR (B/.)</td><td class="p-2 text-right font-mono">%s</td></tr>
              </tbody>
            </table>
            <div class="text-xs text-slate-600 mt-8 flex justify-between">
              <div>Emitida por: <strong>%s</strong></div>
              <div>Recibido por: ____________________________</div>
            </div>
            """.formatted(
                SaseipLayoutView.esc(fac.get("numeroFacturaFiscal")),
                SaseipLayoutView.esc(cli.getOrDefault("nombreORazonSocial", "")),
                SaseipLayoutView.esc(cli.getOrDefault("identificacion", "")),
                SaseipLayoutView.esc(cli.getOrDefault("digitoVerificador", "0")),
                SaseipLayoutView.esc(cli.getOrDefault("direccionCompleta", "")),
                SaseipLayoutView.esc(fac.get("fechaFactura")),
                SaseipLayoutView.esc(ord.getOrDefault("codigoOrden", fac.get("ordenTrabajoId"))),
                SaseipLayoutView.esc(ord.getOrDefault("modalidadPago", "CONTADO")),
                SaseipLayoutView.money(fac.get("subtotalServicios")),
                SaseipLayoutView.money(fac.get("cargoTransporte")),
                SaseipLayoutView.money(fac.get("cargoHonorariosTecnicos")),
                SaseipLayoutView.money(fac.get("descuento")),
                SaseipLayoutView.money(fac.get("totalAPagar")),
                SaseipLayoutView.esc(fac.getOrDefault("usuarioFacturadorId", operadorActual))));
    }

    private static String wrapPrintable(String title, String body) {
        return """
            <!DOCTYPE html>
            <html lang="es">
            <head>
              <meta charset="UTF-8" />
              <title>%s</title>
              <script src="https://cdn.tailwindcss.com"></script>
              <style>@media print { .no-print { display: none !important; } body { background: #fff; } }</style>
            </head>
            <body class="bg-slate-100 p-6 font-sans">
              <div class="max-w-4xl mx-auto mb-3 flex justify-end gap-2 no-print">
                <button onclick="window.print()" class="bg-indigo-700 text-white px-4 py-2 rounded-lg text-sm font-bold shadow">🖨️ Imprimir / Guardar PDF</button>
              </div>
              <div class="max-w-4xl mx-auto bg-white p-8 rounded-xl shadow border border-slate-200">%s</div>
            </body>
            </html>
            """.formatted(title, body);
    }
}
