package io.jettra.saseip.web.flux;

import java.util.List;
import java.util.Map;

/**
 * Vistas imprimibles en formato PDF (100% CSS autocontenido, sin CDNs externos) para los pliegos
 * oficiales de LSEMA: DG-LSEMA-003 (Cotización), RA-LSEMA-018 (Orden de Trabajo) y Factura Externa.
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
                <tr>
                  <td class="mono">%s</td>
                  <td class="center">%s</td>
                  <td>%s</td>
                  <td class="right mono">%s</td>
                  <td class="right mono"><strong>%s</strong></td>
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
            clHtml.append("<li><strong>").append(SaseipLayoutView.esc(cl.get("orden")))
                    .append(".</strong> ").append(SaseipLayoutView.esc(cl.get("texto"))).append("</li>");
        }

        String emisor = SaseipLayoutView.esc(cot.getOrDefault("usuarioEmisorId", operadorActual));
        return wrapPrintable("Cotización DG-LSEMA-003 #" + SaseipLayoutView.esc(cot.get("codigoCotizacion")), """
            <div class="doc-header">
              <div class="doc-title">Universidad Tecnológica de Panamá</div>
              <div>RUC: 8-NT-1-12515 DV: 59 — Centro Regional de Azuero</div>
              <div>Laboratorio de Suelos y Ensayo de Materiales de Azuero (LSEMA)</div>
              <div class="doc-subtitle">DG-LSEMA-003 (Revisión: 01) — COTIZACIÓN</div>
            </div>
            <div class="meta-grid-3">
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
            <table class="doc-table">
              <thead>
                <tr>
                  <th>Norma ASTM</th>
                  <th class="center">Cant.</th>
                  <th>Descripción del Ensayo</th>
                  <th class="right">Precio Uni.</th>
                  <th class="right">Total B/.</th>
                </tr>
              </thead>
              <tbody>%s</tbody>
              <tfoot>
                <tr class="total-row">
                  <td colspan="4" class="right">Costo Total B/.</td>
                  <td class="right mono">%s</td>
                </tr>
              </tfoot>
            </table>
            <div class="sig-grid-3">
              <div><div class="sig-line">%s</div><div class="sig-label">Cotizador (Operador Autenticado)</div></div>
              <div><div class="sig-line">%s</div><div class="sig-label">Solicitante / Representante</div></div>
              <div><div class="sig-line">&nbsp;</div><div class="sig-label">Firma Aprobación del Cliente</div></div>
            </div>
            <div class="clauses">
              <div style="font-weight:700; margin-bottom:6px;">Observaciones y Cláusulas DG-LSEMA-003:</div>
              <ul>%s</ul>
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
            itemRows.append("<tr><td class=\"mono\">")
                    .append(SaseipLayoutView.esc(it.get("codigoNorma"))).append("</td><td class=\"center\">")
                    .append(SaseipLayoutView.esc(it.get("cantidad"))).append("</td><td>")
                    .append(SaseipLayoutView.esc(it.get("descripcion"))).append("</td><td class=\"right mono\">")
                    .append(SaseipLayoutView.money(it.get("precioUnitario"))).append("</td><td class=\"right mono\"><strong>")
                    .append(SaseipLayoutView.money(it.get("totalRenglon"))).append("</strong></td></tr>");
        }

        String tecStr = tecnicos.isEmpty() ? "Por asignar" : String.join(", ", tecnicos.stream().map(String::valueOf).toList());
        String cond = SaseipLayoutView.esc(ord.getOrDefault("conductorNombre", "N/A"));
        String operador = SaseipLayoutView.esc(ord.getOrDefault("usuarioRegistroId", operadorActual));

        return wrapPrintable("Orden de Trabajo RA-LSEMA-018 " + SaseipLayoutView.esc(ord.get("codigoOrden")), """
            <div class="doc-header">
              <div class="doc-title">Universidad Tecnológica de Panamá — Centro Regional de Azuero</div>
              <div>Subdirección de Investigación, Postgrado y Extensión | LSEMA</div>
              <div class="doc-subtitle">REGISTRO ADMINISTRATIVO RA-LSEMA-018 — ORDEN DE TRABAJO</div>
            </div>
            <div class="meta-grid-3">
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
            <table class="doc-table">
              <thead>
                <tr><th>Norma</th><th class="center">Cant.</th><th>Descripción</th><th class="right">Precio Uni.</th><th class="right">Total B/.</th></tr>
              </thead>
              <tbody>%s</tbody>
              <tfoot>
                <tr class="total-row">
                  <td colspan="4" class="right">Gran Total B/.</td>
                  <td class="right mono">%s</td>
                </tr>
              </tfoot>
            </table>
            <div class="info-box">
              <div><strong>Abono Registrado:</strong> %s | <strong>Saldo Pendiente:</strong> %s (Abono sugerido 50%%: %s)</div>
              <div><strong>Custodia de Muestras:</strong> %s días naturales (alcantarillas/prefabricados: retiro inmediato tras ensayo).</div>
              <div><strong>Observaciones / Pauta:</strong> %s</div>
              <div><strong>Técnico(s) Asignado(s):</strong> %s | <strong>Conductor/Ayudante:</strong> %s</div>
            </div>
            <div class="sig-grid-2">
              <div><div class="sig-line">%s</div><div class="sig-label">Atendido por (Operador Autenticado)</div></div>
              <div><div class="sig-line">Firma del Cliente / Residente</div><div class="sig-label">Recibido Conforme</div></div>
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
            <div class="doc-header">
              <div class="doc-title">UNIVERSIDAD TECNOLÓGICA DE PANAMÁ — CENTRO REGIONAL DE AZUERO</div>
              <div>RUC 8-NT-1-12515 D.V. 59 | CENTRO DE PRODUCCIÓN / CENTRO EXPERIMENTAL DE INGENIERÍA</div>
              <div class="doc-subtitle">COMPROBANTE DE FACTURA #%s</div>
            </div>
            <div class="meta-grid-2">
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
            <table class="doc-table">
              <tbody>
                <tr><td><strong>Subtotal Servicios de Laboratorio</strong></td><td class="right mono">%s</td></tr>
                <tr><td><strong>Logística / Transporte</strong></td><td class="right mono">%s</td></tr>
                <tr><td><strong>Honorarios Técnicos</strong></td><td class="right mono">%s</td></tr>
                <tr><td style="color:#b91c1c;"><strong>Descuento</strong></td><td class="right mono" style="color:#b91c1c;">-%s</td></tr>
                <tr class="grand-total"><td>GRAN TOTAL A PAGAR (B/.)</td><td class="right mono">%s</td></tr>
              </tbody>
            </table>
            <div style="display:flex; justify-content:space-between; margin-top:32px; font-size:12px;">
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
              <style>
                body { font-family: 'Inter', -apple-system, Segoe UI, Roboto, sans-serif; background: #f1f5f9; color: #0f172a; margin: 0; padding: 24px; }
                .toolbar { max-width: 860px; margin: 0 auto 12px auto; text-align: right; }
                .btn-print { background: #4f46e5; color: #fff; border: none; padding: 9px 16px; border-radius: 8px; font-weight: 700; cursor: pointer; }
                .sheet { max-width: 860px; margin: 0 auto; background: #fff; padding: 32px; border-radius: 10px; border: 1px solid #cbd5e1; box-shadow: 0 2px 10px rgba(0,0,0,0.06); }
                .doc-header { text-align: center; border-bottom: 2px solid #0f172a; padding-bottom: 10px; margin-bottom: 16px; font-size: 12px; }
                .doc-title { font-weight: 800; font-size: 16px; }
                .doc-subtitle { font-weight: 800; font-size: 14px; margin-top: 4px; }
                .meta-grid-3 { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; background: #f8fafc; border: 1px solid #cbd5e1; border-radius: 6px; padding: 10px; font-size: 12px; margin-bottom: 16px; }
                .meta-grid-2 { display: grid; grid-template-columns: repeat(2, 1fr); gap: 12px; background: #f8fafc; border: 1px solid #cbd5e1; border-radius: 6px; padding: 10px; font-size: 12px; margin-bottom: 16px; }
                .doc-table { width: 100%%; border-collapse: collapse; font-size: 12px; margin-bottom: 16px; }
                .doc-table th, .doc-table td { border: 1px solid #cbd5e1; padding: 6px 8px; }
                .doc-table th { background: #e2e8f0; text-align: left; }
                .total-row td { background: #f1f5f9; font-weight: 800; font-size: 13px; }
                .grand-total td { background: #0f172a; color: #fff; font-weight: 800; font-size: 13px; }
                .info-box { background: #eef2ff; border: 1px solid #c7d2fe; border-radius: 6px; padding: 10px; font-size: 12px; line-height: 1.6; margin-bottom: 20px; }
                .sig-grid-3 { display: grid; grid-template-columns: repeat(3, 1fr); gap: 20px; text-align: center; margin: 28px 0 18px 0; font-size: 12px; }
                .sig-grid-2 { display: grid; grid-template-columns: repeat(2, 1fr); gap: 32px; text-align: center; margin: 36px 0 12px 0; font-size: 12px; }
                .sig-line { border-top: 1px solid #334155; padding-top: 4px; font-weight: 700; }
                .sig-label { color: #64748b; font-size: 11px; }
                .clauses { border-top: 1px solid #cbd5e1; padding-top: 10px; font-size: 11px; color: #334155; }
                .clauses ul { list-style: none; padding: 0; margin: 0; line-height: 1.5; }
                .mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; }
                .right { text-align: right; }
                .center { text-align: center; }
                @media print { .no-print { display: none !important; } body { background: #fff; padding: 0; } .sheet { border: none; box-shadow: none; padding: 0; } }
              </style>
            </head>
            <body>
              <div class="toolbar no-print">
                <button onclick="window.print()" class="btn-print">🖨️ Imprimir / Guardar PDF</button>
              </div>
              <div class="sheet">%s</div>
            </body>
            </html>
            """.formatted(title, body);
    }
}
