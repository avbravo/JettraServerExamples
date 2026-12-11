package io.jettra.saseip.web.flux;

import io.jettra.saseip.web.flux.dashboard.SaseipLayoutView;
import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Datatable;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.RawHtml;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Vistas imprimibles en formato PDF construidas 100% con componentes **JettraFlux**
 * para los pliegos oficiales de LSEMA: DG-LSEMA-003 (Cotización), RA-LSEMA-018 (Orden de Trabajo)
 * y Factura Externa.
 */
public final class PrintableDocumentViews {

    private PrintableDocumentViews() {
    }

    @SuppressWarnings("unchecked")
    public static Widget buildCotizacionDg003(Map<String, Object> cot, String operadorActual) {
        Map<String, Object> cli = cot.get("cliente") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        Map<String, Object> pry = cot.get("proyecto") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        Map<String, Object> rep = pry.get("representante") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        List<Map<String, Object>> items = cot.get("items") instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
        List<Map<String, Object>> clausulas = cot.get("clausulas") instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();

        Widget header = docHeader(
                "Universidad Tecnológica de Panamá",
                "RUC: 8-NT-1-12515 DV: 59 — Centro Regional de Azuero",
                "Laboratorio de Suelos y Ensayo de Materiales de Azuero (LSEMA)",
                "COTIZACIÓN");

        Div metaGrid = Div.of(
                Column.of(
                        kv("Cotización No.: ", str(cot.get("codigoCotizacion"))),
                        kv("Cliente: ", str(cli.getOrDefault("nombreORazonSocial", ""))),
                        kv("ID/RUC: ", str(cli.getOrDefault("identificacion", "")) + " DV: " + str(cli.getOrDefault("digitoVerificador", "0"))),
                        kv("Correo: ", str(cli.getOrDefault("correoElectronico", "")))
                ),
                Column.of(
                        kv("Laboratorio: ", str(cot.get("laboratorio"))),
                        kv("Proyecto: ", str(pry.getOrDefault("nombreProyecto", ""))),
                        kv("Ubicación: ", str(cot.get("lugarEnsayo")))
                ),
                Column.of(
                        kv("Fecha: ", str(cot.get("fechaEmision"))),
                        kv("Responsable Obra: ", str(rep.getOrDefault("nombreCompleto", "—"))),
                        kv("ID Residente: ", str(rep.getOrDefault("identificacion", "—"))),
                        kv("Entrega Informe: ", str(cot.get("diasHabilesEntrega")) + " días hábiles")
                )
        );
        metaGrid.modifier(new Modifier().cssClass("meta-grid-3"));

        List<List<Widget>> itemRows = new ArrayList<>();
        for (Map<String, Object> it : items) {
            itemRows.add(List.of(
                    Span.of(str(it.get("codigoNorma"))).modifier(new Modifier().cssClass("mono")),
                    Div.of(Text.of(str(it.get("cantidad")))).modifier(new Modifier().cssClass("center")),
                    Text.of(str(it.get("descripcion"))),
                    Div.of(Text.of(SaseipLayoutView.money(it.get("precioUnitario")))).modifier(new Modifier().cssClass("right mono")),
                    Div.of(SaseipFluxUi.monoBold(SaseipLayoutView.money(it.get("totalRenglon")))).modifier(new Modifier().cssClass("right"))
            ));
        }

        Datatable itemsTable = Datatable.ofWidgets(
                List.of(Text.of("Norma ASTM"), Text.of("Cant."), Text.of("Descripción del Ensayo"),
                        Text.of("Precio Uni."), Text.of("Total B/.")),
                itemRows);
        itemsTable.modifier(new Modifier().cssClass("doc-table"));

        Div totalBar = Div.of(
                Span.of("Costo Total B/. ").modifier(new Modifier().style("font-weight: 800;")),
                Span.of(SaseipLayoutView.money(cot.get("costoTotal"))).modifier(new Modifier().cssClass("mono").style("font-weight: 800;"))
        );
        totalBar.modifier(new Modifier().cssClass("total-bar"));

        String emisorRaw = str(cot.get("usuarioEmisorId"));
        String emisor = !str(cot.get("usuarioEmisorNombre")).isBlank()
                ? str(cot.get("usuarioEmisorNombre"))
                : (operadorActual != null && !operadorActual.isBlank()
                        ? operadorActual
                        : io.jettra.saseip.web.security.UserSession.resolveDisplayName(emisorRaw, null));
        Div sigGrid = Div.of(
                signatureBlock(emisor, "Cotizador (Operador Autenticado)"),
                signatureBlock(str(rep.getOrDefault("nombreCompleto", "Solicitante")), "Solicitante / Representante"),
                signatureBlock(" ", "Firma Aprobación del Cliente")
        );
        sigGrid.modifier(new Modifier().cssClass("sig-grid-3"));

        List<Widget> clauseWidgets = new ArrayList<>();
        clauseWidgets.add(Div.of(Text.of("Observaciones y Cláusulas:"))
                .modifier(new Modifier().style("font-weight: 700; margin-bottom: 6px;")));
        for (Map<String, Object> cl : clausulas) {
            clauseWidgets.add(Div.of(
                    Span.of(str(cl.get("orden")) + ". ").modifier(new Modifier().style("font-weight: 700;")),
                    Span.of(str(cl.get("texto")))
            ).modifier(new Modifier().style("margin-bottom: 3px;")));
        }
        Div clausesBox = Div.of(clauseWidgets.toArray(new Widget[0]));
        clausesBox.modifier(new Modifier().cssClass("clauses"));

        return wrapPrintable(header, metaGrid, itemsTable, totalBar, sigGrid, clausesBox);
    }

    @SuppressWarnings("unchecked")
    public static Widget buildOrdenRa018(Map<String, Object> ord, String operadorActual) {
        Map<String, Object> cli = ord.get("cliente") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        Map<String, Object> pry = ord.get("proyecto") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        List<Map<String, Object>> items = ord.get("items") instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
        List<?> tecnicos = ord.get("tecnicosNombres") instanceof List<?> l ? l : List.of();

        Widget header = docHeader(
                "Universidad Tecnológica de Panamá — Centro Regional de Azuero",
                "Subdirección de Investigación, Postgrado y Extensión | LSEMA",
                null,
                "ORDEN DE TRABAJO");

        Div metaGrid = Div.of(
                Column.of(
                        kv("No. Orden: ", str(ord.get("codigoOrden"))),
                        kv("Informe LSEMA No.: ", str(ord.get("codigoInformeCEI"))),
                        kv("Tipo Servicio: ", str(ord.get("tipoServicio")))
                ),
                Column.of(
                        kv("Cliente: ", str(cli.getOrDefault("nombreORazonSocial", ""))),
                        kv("Proyecto: ", str(pry.getOrDefault("nombreProyecto", ""))),
                        kv("Pago: ", str(ord.get("modalidadPago")))
                ),
                Column.of(
                        kv("Fecha: ", str(ord.get("fechaRegistro"))),
                        kv("Estado: ", str(ord.get("estado"))),
                        kv("Muestra: ", str(ord.get("tipoMuestra")))
                )
        );
        metaGrid.modifier(new Modifier().cssClass("meta-grid-3"));

        List<List<Widget>> itemRows = new ArrayList<>();
        for (Map<String, Object> it : items) {
            itemRows.add(List.of(
                    Span.of(str(it.get("codigoNorma"))).modifier(new Modifier().cssClass("mono")),
                    Div.of(Text.of(str(it.get("cantidad")))).modifier(new Modifier().cssClass("center")),
                    Text.of(str(it.get("descripcion"))),
                    Div.of(Text.of(SaseipLayoutView.money(it.get("precioUnitario")))).modifier(new Modifier().cssClass("right mono")),
                    Div.of(SaseipFluxUi.monoBold(SaseipLayoutView.money(it.get("totalRenglon")))).modifier(new Modifier().cssClass("right"))
            ));
        }

        Datatable itemsTable = Datatable.ofWidgets(
                List.of(Text.of("Norma"), Text.of("Cant."), Text.of("Descripción"),
                        Text.of("Precio Uni."), Text.of("Total B/.")),
                itemRows);
        itemsTable.modifier(new Modifier().cssClass("doc-table"));

        Div totalBar = Div.of(
                Span.of("Gran Total B/. ").modifier(new Modifier().style("font-weight: 800;")),
                Span.of(SaseipLayoutView.money(ord.get("granTotal"))).modifier(new Modifier().cssClass("mono").style("font-weight: 800;"))
        );
        totalBar.modifier(new Modifier().cssClass("total-bar"));

        String tecStr = tecnicos.isEmpty() ? "Por asignar" : String.join(", ", tecnicos.stream().map(String::valueOf).toList());
        String cond = str(ord.getOrDefault("conductorNombre", "N/A"));
        String operadorRaw = str(ord.get("usuarioRegistroId"));
        String operador = !str(ord.get("usuarioRegistroNombre")).isBlank()
                ? str(ord.get("usuarioRegistroNombre"))
                : (operadorActual != null && !operadorActual.isBlank()
                        ? operadorActual
                        : io.jettra.saseip.web.security.UserSession.resolveDisplayName(operadorRaw, null));

        Div infoBox = Div.of(
                kv("Abono Registrado: ", SaseipLayoutView.money(ord.get("abonoRegistrado"))
                        + " | Saldo Pendiente: " + SaseipLayoutView.money(ord.get("saldoPendiente"))
                        + " (Abono sugerido 50%: " + SaseipLayoutView.money(ord.get("abonoSugerido")) + ")"),
                kv("Custodia de Muestras: ", str(ord.get("diasConservacionMuestra"))
                        + " días naturales (alcantarillas/prefabricados: retiro inmediato tras ensayo)."),
                kv("Observaciones / Pauta: ", str(ord.get("especificacionesMuestra"))),
                kv("Técnico(s) Asignado(s): ", tecStr + " | Conductor/Ayudante: " + cond)
        );
        infoBox.modifier(new Modifier().cssClass("info-box"));

        Div sigGrid = Div.of(
                signatureBlock(operador, "Atendido por (Operador Autenticado)"),
                signatureBlock("Firma del Cliente / Residente", "Recibido Conforme")
        );
        sigGrid.modifier(new Modifier().cssClass("sig-grid-2"));

        return wrapPrintable(header, metaGrid, itemsTable, totalBar, infoBox, sigGrid);
    }

    @SuppressWarnings("unchecked")
    public static Widget buildFactura(Map<String, Object> fac, String operadorActual) {
        Map<String, Object> ord = fac.get("orden") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        Map<String, Object> cli = ord.get("cliente") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();

        Widget header = docHeader(
                "UNIVERSIDAD TECNOLÓGICA DE PANAMÁ — CENTRO REGIONAL DE AZUERO",
                "RUC 8-NT-1-12515 D.V. 59 | CENTRO DE PRODUCCIÓN / CENTRO EXPERIMENTAL DE INGENIERÍA",
                null,
                "COMPROBANTE DE FACTURA #" + str(fac.get("numeroFacturaFiscal")));

        Div metaGrid = Div.of(
                Column.of(
                        kv("Cliente: ", str(cli.getOrDefault("nombreORazonSocial", ""))),
                        kv("RUC/Cédula: ", str(cli.getOrDefault("identificacion", "")) + " DV: " + str(cli.getOrDefault("digitoVerificador", "0"))),
                        kv("Dirección: ", str(cli.getOrDefault("direccionCompleta", "")))
                ),
                Column.of(
                        kv("Fecha: ", str(fac.get("fechaFactura"))),
                        kv("Orden de Trabajo: ", str(ord.getOrDefault("codigoOrden", fac.get("ordenTrabajoId")))),
                        kv("Modalidad: ", str(ord.getOrDefault("modalidadPago", "CONTADO")))
                )
        );
        metaGrid.modifier(new Modifier().cssClass("meta-grid-2"));

        List<List<Widget>> breakdownRows = List.of(
                List.of(SaseipFluxUi.bold("Subtotal Servicios de Laboratorio"),
                        Div.of(Text.of(SaseipLayoutView.money(fac.get("subtotalServicios")))).modifier(new Modifier().cssClass("right mono"))),
                List.of(SaseipFluxUi.bold("Logística / Transporte"),
                        Div.of(Text.of(SaseipLayoutView.money(fac.get("cargoTransporte")))).modifier(new Modifier().cssClass("right mono"))),
                List.of(SaseipFluxUi.bold("Honorarios Técnicos"),
                        Div.of(Text.of(SaseipLayoutView.money(fac.get("cargoHonorariosTecnicos")))).modifier(new Modifier().cssClass("right mono"))),
                List.of(Span.of("Descuento").modifier(new Modifier().style("color: #b91c1c; font-weight: 700;")),
                        Div.of(Span.of("-" + SaseipLayoutView.money(fac.get("descuento"))).modifier(new Modifier().cssClass("mono").style("color: #b91c1c;")))
                                .modifier(new Modifier().cssClass("right")))
        );

        Datatable table = Datatable.ofWidgets(List.of(Text.of("Concepto"), Text.of("Importe (B/.)")), breakdownRows);
        table.modifier(new Modifier().cssClass("doc-table"));

        Div grandTotalBar = Div.of(
                Span.of("GRAN TOTAL A PAGAR (B/.)"),
                Span.of(SaseipLayoutView.money(fac.get("totalAPagar"))).modifier(new Modifier().cssClass("mono"))
        );
        grandTotalBar.modifier(new Modifier().cssClass("grand-total-bar"));

        String facturadorRaw = str(fac.get("usuarioFacturadorId"));
        String facturador = !str(fac.get("usuarioFacturadorNombre")).isBlank()
                ? str(fac.get("usuarioFacturadorNombre"))
                : (operadorActual != null && !operadorActual.isBlank()
                        ? operadorActual
                        : io.jettra.saseip.web.security.UserSession.resolveDisplayName(facturadorRaw, null));
        Row footerSig = Row.of(
                kv("Emitida por: ", facturador),
                Div.of(Text.of("Recibido por: ____________________________"))
        );
        footerSig.modifier(new Modifier().style("display: flex; justify-content: space-between; margin-top: 32px; font-size: 12px;"));

        return wrapPrintable(header, metaGrid, table, grandTotalBar, footerSig);
    }

    private static final DateTimeFormatter PRINT_DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    /**
     * Vista imprimible 100% JettraFlux para listados completos o filtrados de catálogos
     * (Proyectos, Técnicos, Normas ASTM/AASHTO).
     */
    public static Widget buildCatalogPrintView(String title,
                                               String subtitle,
                                               String filterSummary,
                                               List<String> headers,
                                               List<List<String>> rows,
                                               String operadorActual) {
        return buildCatalogPrintView(title, subtitle, "Filtro aplicado: ", filterSummary, headers, rows, operadorActual);
    }

    /**
     * Vista imprimible 100% JettraFlux con etiqueta configurable para el criterio de filtro,
     * fecha y hora de emisión y paginación multipágina para reportes con gran volumen de filas.
     */
    public static Widget buildCatalogPrintView(String title,
                                               String subtitle,
                                               String filterLabel,
                                               String filterSummary,
                                               List<String> headers,
                                               List<List<String>> rows,
                                               String operadorActual) {
        List<List<Widget>> widgetRows = new ArrayList<>();
        if (rows != null) {
            for (List<String> r : rows) {
                List<Widget> wr = new ArrayList<>(r.size());
                for (String cell : r) {
                    wr.add(Text.of(cell != null ? cell : ""));
                }
                widgetRows.add(wr);
            }
        }
        return buildCatalogPrintViewWidgets(title, subtitle, filterLabel, filterSummary, headers, widgetRows, operadorActual);
    }

    /**
     * Vista imprimible 100% JettraFlux con celdas enriquecidas ({@link Widget}) que permite
     * agrupar atributos relacionados en filas apiladas dentro de una misma columna.
     */
    public static Widget buildCatalogPrintViewWidgets(String title,
                                                      String subtitle,
                                                      String filterLabel,
                                                      String filterSummary,
                                                      List<String> headers,
                                                      List<List<Widget>> widgetRows,
                                                      String operadorActual) {
        Widget header = docHeader(
                "Universidad Tecnológica de Panamá — Centro Regional de Azuero",
                "Laboratorio de Suelos y Ensayo de Materiales (LSEMA) | SASEIP",
                subtitle,
                title);

        String effectiveLabel = (filterLabel != null && !filterLabel.isBlank()) ? filterLabel : "Filtro aplicado: ";
        String fechaHora = LocalDateTime.now().format(PRINT_DATE_TIME_FMT);

        String emitidoPor = (operadorActual != null && !operadorActual.isBlank())
                ? io.jettra.saseip.web.security.UserSession.resolveDisplayName(operadorActual, operadorActual)
                : "—";
        Div metaBar = Div.of(
                kv(effectiveLabel, filterSummary != null && !filterSummary.isBlank() ? filterSummary : "Listado completo"),
                kv("Fecha y Hora: ", fechaHora),
                kv("Total de registros: ", String.valueOf(widgetRows != null ? widgetRows.size() : 0)),
                kv("Emitido por: ", emitidoPor)
        );
        metaBar.modifier(new Modifier().cssClass("meta-grid-2 catalog-meta-grid"));

        List<Widget> headerWidgets = new ArrayList<>();
        for (String h : headers) {
            headerWidgets.add(Text.of(h));
        }
        Datatable table = Datatable.ofWidgets(headerWidgets, widgetRows != null ? widgetRows : List.of());
        table.modifier(new Modifier().cssClass("doc-table catalog-table"));

        return wrapPrintableCatalog(header, metaBar, table);
    }

    private static Widget wrapPrintableCatalog(Widget... sheetChildren) {
        Widget styles = RawHtml.of(getPrintStyles());
        Button printBtn = SaseipFluxUi.actionButton("🖨️ Imprimir / Guardar PDF", "window.print()", "btn-print");
        Div toolbar = Div.of(printBtn);
        toolbar.modifier(new Modifier().cssClass("toolbar catalog-toolbar no-print"));

        Div sheet = Div.of(sheetChildren);
        sheet.modifier(new Modifier().cssClass("sheet catalog-sheet"));

        Div root = Div.of(styles, toolbar, sheet);
        root.modifier(new Modifier().cssClass("print-page"));
        return root;
    }

    private static Widget docHeader(String title, String line1, String line2, String subtitle) {
        List<Widget> children = new ArrayList<>();
        children.add(Div.of(Text.of(title)).modifier(new Modifier().cssClass("doc-title")));
        if (line1 != null) children.add(Div.of(Text.of(line1)));
        if (line2 != null) children.add(Div.of(Text.of(line2)));
        children.add(Div.of(Text.of(subtitle)).modifier(new Modifier().cssClass("doc-subtitle")));
        return Div.of(children.toArray(new Widget[0])).modifier(new Modifier().cssClass("doc-header"));
    }

    private static Widget kv(String label, String value) {
        return Div.of(
                Span.of(label).modifier(new Modifier().style("font-weight: 700;")),
                Span.of(value)
        );
    }

    private static Widget signatureBlock(String name, String role) {
        return Div.of(
                Div.of(Text.of(name)).modifier(new Modifier().cssClass("sig-line")),
                Div.of(Text.of(role)).modifier(new Modifier().cssClass("sig-label"))
        );
    }

    private static Widget wrapPrintable(Widget... sheetChildren) {
        Widget styles = RawHtml.of(getPrintStyles());
        Button printBtn = SaseipFluxUi.actionButton("🖨️ Imprimir / Guardar PDF", "window.print()", "btn-print");
        Div toolbar = Div.of(printBtn);
        toolbar.modifier(new Modifier().cssClass("toolbar no-print"));

        Div sheet = Div.of(sheetChildren);
        sheet.modifier(new Modifier().cssClass("sheet"));

        Div root = Div.of(styles, toolbar, sheet);
        root.modifier(new Modifier().cssClass("print-page"));
        return root;
    }

    private static String getPrintStyles() {
        return """
          <style>
            .print-page { font-family: 'Inter', system-ui, -apple-system, 'Segoe UI', Roboto, 'Noto Sans', Arial, sans-serif, 'Apple Color Emoji', 'Segoe UI Emoji', 'Noto Color Emoji'; background: #f1f5f9; color: #0f172a; min-height: 100vh; padding: 24px; box-sizing: border-box; }
            .toolbar { max-width: 860px; margin: 0 auto 12px auto; text-align: right; }
            .catalog-toolbar { max-width: 1120px; }
            .btn-print { background: #4f46e5; color: #fff; border: none; padding: 9px 16px; border-radius: 8px; font-weight: 700; cursor: pointer; }
            .sheet { max-width: 860px; margin: 0 auto; background: #fff; padding: 32px; border-radius: 10px; border: 1px solid #cbd5e1; box-shadow: 0 2px 10px rgba(0,0,0,0.06); }
            .catalog-sheet { max-width: 1120px; }
            .doc-header { text-align: center; border-bottom: 2px solid #0f172a; padding-bottom: 10px; margin-bottom: 16px; font-size: 12px; }
            .doc-title { font-weight: 800; font-size: 16px; }
            .doc-subtitle { font-weight: 800; font-size: 14px; margin-top: 4px; }
            .meta-grid-3 { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; background: #f8fafc; border: 1px solid #cbd5e1; border-radius: 6px; padding: 10px; font-size: 12px; margin-bottom: 16px; }
            .meta-grid-2 { display: grid; grid-template-columns: repeat(2, 1fr); gap: 10px 16px; background: #f8fafc; border: 1px solid #cbd5e1; border-radius: 6px; padding: 10px 12px; font-size: 12px; margin-bottom: 16px; }
            .doc-table { width: 100%; border-collapse: collapse; font-size: 12px; margin-bottom: 10px; }
            .catalog-table { font-size: 11px; }
            .doc-table th, .doc-table td { border: 1px solid #cbd5e1; padding: 6px 8px; vertical-align: top; word-break: break-word; overflow-wrap: anywhere; }
            .doc-table th { background: #e2e8f0; text-align: left; }
            .doc-table thead { display: table-header-group; }
            .doc-table tfoot { display: table-footer-group; }
            .doc-table tr { break-inside: avoid; page-break-inside: avoid; }
            .print-cell-stack { display: flex; flex-direction: column; gap: 2px; line-height: 1.35; }
            .print-cell-primary { font-weight: 700; color: #0f172a; }
            .print-cell-sub { font-size: 10px; color: #334155; }
            .total-bar { display: flex; justify-content: flex-end; gap: 1rem; padding: 8px 10px; background: #f1f5f9; border: 1px solid #cbd5e1; font-size: 13px; margin-bottom: 16px; }
            .grand-total-bar { display: flex; justify-content: space-between; padding: 10px 12px; background: #0f172a; color: #fff; font-weight: 800; font-size: 13px; border-radius: 4px; }
            .info-box { background: #eef2ff; border: 1px solid #c7d2fe; border-radius: 6px; padding: 10px; font-size: 12px; line-height: 1.6; margin-bottom: 20px; }
            .sig-grid-3 { display: grid; grid-template-columns: repeat(3, 1fr); gap: 20px; text-align: center; margin: 28px 0 18px 0; font-size: 12px; }
            .sig-grid-2 { display: grid; grid-template-columns: repeat(2, 1fr); gap: 32px; text-align: center; margin: 36px 0 12px 0; font-size: 12px; }
            .sig-line { border-top: 1px solid #334155; padding-top: 4px; font-weight: 700; min-height: 18px; }
            .sig-label { color: #64748b; font-size: 11px; }
            .clauses { border-top: 1px solid #cbd5e1; padding-top: 10px; font-size: 11px; color: #334155; line-height: 1.5; }
            .mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; }
            .right { text-align: right; }
            .center { text-align: center; }
            @page {
              margin: 12mm 10mm 14mm 10mm;
              @bottom-left { content: "SASEIP / LSEMA — UTP Azuero"; font-size: 8.5pt; color: #475569; }
              @bottom-right { content: "Página " counter(page) " de " counter(pages); font-size: 8.5pt; color: #475569; }
            }
            @media print {
              .no-print { display: none !important; }
              .print-page { background: #fff; padding: 0; min-height: auto; }
              .sheet, .catalog-sheet { max-width: none !important; width: 100% !important; border: none; box-shadow: none; padding: 0; margin: 0; overflow: visible !important; }
              .doc-header { break-after: avoid; page-break-after: avoid; }
              .meta-grid-2, .meta-grid-3 { break-inside: avoid; page-break-inside: avoid; break-after: avoid; page-break-after: avoid; }
              .doc-table { page-break-inside: auto; break-inside: auto; font-size: 9.5pt; }
              .catalog-table { font-size: 8.5pt; }
              .doc-table thead { display: table-header-group; }
              .doc-table tfoot { display: table-footer-group; }
              .doc-table tr { break-inside: avoid; page-break-inside: avoid; }
              .doc-table th, .doc-table td { padding: 4px 6px; }
            }
          </style>
        """;
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
