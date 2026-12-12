package io.jettra.saseip.web.flux;

import io.jettra.saseip.web.flux.dashboard.SaseipLayoutView;
import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.sync.JettraPageSincronized;
import io.jettra.flux.sync.SyncType;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Form;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.saseip.web.i18n.SaseipMessages;
import io.jettra.saseip.web.security.PermissionContext;
import io.jettra.saseip.web.security.UserSession;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Vistas 100% JettraFlux para Facturación Externa, Reimpresión Universal,
 * Matriz Anual RA-LSEMA-0002 y Exportación Excel (.xlsx).
 */
@JettraPageSincronized(SyncType.ALL)
public final class FacturasInformesFluxView {

    private FacturasInformesFluxView() {
    }

    public static Widget buildFacturasYReimpresion(List<Map<String, Object>> ordenes,
                                                   List<Map<String, Object>> facturas,
                                                   String preselectOrdenId) {
        // ---- Tarjeta Izquierda: Liquidación y Facturación Externa ----
        JettraFluxSelect ordSelect = SaseipFluxUi.select("fac-orden", "ordenTrabajoId").required(true);
        ordSelect.addOption("", SaseipMessages.get("facturas.select.orden"), preselectOrdenId == null || preselectOrdenId.isBlank());
        for (Map<String, Object> o : ordenes) {
            if ("ANULADO".equals(String.valueOf(o.get("estado")))) continue;
            String oid = str(o.get("id"));
            String label = str(o.get("codigoOrden")) + " — " + SaseipLayoutView.money(o.get("granTotal"))
                    + " (" + str(o.get("tipoServicio")) + ")";
            ordSelect.addOption(oid, label, oid.equals(preselectOrdenId));
        }

        Div cargosRow = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("facturas.field.transporte"),
                        SaseipFluxUi.numberInput(null, "cargoTransporte", "0.00", "0.00", "0", null, "0.01", false, "mono")),
                SaseipFluxUi.field(SaseipMessages.get("facturas.field.honorarios"),
                        SaseipFluxUi.numberInput(null, "cargoHonorariosTecnicos", "0.00", "0.00", "0", null, "0.01", false, "mono")),
                SaseipFluxUi.field(SaseipMessages.get("facturas.field.descuento"),
                        SaseipFluxUi.numberInput(null, "descuento", "0.00", "0.00", "0", null, "0.01", false, "mono"))
        );
        cargosRow.modifier(new Modifier().cssClass("saseip-grid-3"));

        Form facForm = Form.of(
                SaseipFluxUi.field(SaseipMessages.get("facturas.field.orden"), ordSelect),
                cargosRow,
                SaseipFluxUi.submitButton(SaseipMessages.get("facturas.btn.emitir"), "app-btn-primary btn-full")
        ).action("/centro-ei/facturas").method("POST");

        Widget facCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(SaseipMessages.get("facturas.title")),
                SaseipFluxUi.sectionSub(SaseipMessages.get("facturas.sub")),
                facForm
        );

        // ---- Tarjeta Derecha: Reimpresión Universal ----
        JettraFluxSelect tipoSelect = SaseipFluxUi.select("reimp-tipo", "tipo")
                .addOption("COTIZACION", "Cotización", true)
                .addOption("ORDEN", "Orden de Trabajo")
                .addOption("FACTURA", "Factura Externa");

        Form reimpForm = Form.of(
                SaseipFluxUi.field(SaseipMessages.get("facturas.reimp.field.tipo"), tipoSelect),
                SaseipFluxUi.field(SaseipMessages.get("facturas.reimp.field.numero"),
                        SaseipFluxUi.numberInput(null, "numero", "Ej. 1971, 9981 o 11051", "", "1", null, "1", true, "mono")),
                SaseipFluxUi.submitButton(SaseipMessages.get("facturas.reimp.btn"), "app-btn-secondary btn-full")
        ).action("/centro-ei/reimprimir").method("GET");
        reimpForm.modifier(new Modifier().attribute("target", "_blank"));

        Widget reimpCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(SaseipMessages.get("facturas.reimp.title")),
                SaseipFluxUi.sectionSub(SaseipMessages.get("facturas.reimp.sub")),
                reimpForm
        );

        Widget topSection;
        if (PermissionContext.canCreate("facturas")) {
            Div topSplit = Div.of(facCard, reimpCard);
            topSplit.modifier(new Modifier().cssClass("saseip-split").style("margin-bottom: 1.25rem;"));
            topSection = topSplit;
        } else {
            Div reimpWrap = Div.of(reimpCard);
            reimpWrap.modifier(new Modifier().style("margin-bottom: 1.25rem;"));
            topSection = reimpWrap;
        }

        // ---- Tabla de Facturas Emitidas (JettraFlux Datatable) ----
        List<List<Widget>> facRows = new ArrayList<>();
        for (Map<String, Object> f : facturas) {
            String fid = str(f.get("id"));
            facRows.add(List.of(
                    SaseipFluxUi.monoBold("#" + str(f.get("numeroFacturaFiscal"))),
                    Text.of(str(f.get("fechaFactura"))),
                    Span.of(SaseipLayoutView.money(f.get("subtotalServicios"))).modifier(new Modifier().cssClass("mono")),
                    Span.of(SaseipLayoutView.money(f.get("cargoTransporte"))).modifier(new Modifier().cssClass("mono")),
                    Span.of(SaseipLayoutView.money(f.get("cargoHonorariosTecnicos"))).modifier(new Modifier().cssClass("mono")),
                    SaseipFluxUi.monoColored("-" + SaseipLayoutView.money(f.get("descuento")), "var(--danger)"),
                    SaseipFluxUi.monoColored(SaseipLayoutView.money(f.get("totalAPagar")), "var(--success)"),
                    SaseipFluxUi.mutedInline(str(f.get("usuarioFacturadorId"))),
                    SaseipFluxUi.linkButton("/centro-ei/facturas/" + fid + "/preview", SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true)
            ));
        }

        Widget listCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(SaseipMessages.get("facturas.list.title")),
                SaseipFluxUi.datatable(
                        "facturas-datatable",
                        List.of(
                                SaseipMessages.get("facturas.col.numero"),
                                SaseipMessages.get("facturas.col.fecha"),
                                SaseipMessages.get("facturas.col.servicios"),
                                SaseipMessages.get("facturas.col.transporte"),
                                SaseipMessages.get("facturas.col.tecnico"),
                                SaseipMessages.get("facturas.col.descuento"),
                                SaseipMessages.get("facturas.col.total"),
                                SaseipMessages.get("facturas.col.emitida"),
                                SaseipMessages.get("facturas.col.accion")),
                        facRows,
                        SaseipMessages.get("facturas.empty"))
        );

        return Column.of(topSection, listCard)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column;"));
    }

    @SuppressWarnings("unchecked")
    public static Widget buildInformes(Map<String, Object> matrizResp,
                                       Map<String, Object> mensualResp,
                                       int anio, int mes, String depto, String metrica, String seg, String tipoExcel,
                                       UserSession session) {
        List<Map<String, Object>> filas = matrizResp.get("filas") instanceof List<?> l
                ? (List<Map<String, Object>>) l : List.of();
        boolean esCant = "CANTIDAD".equalsIgnoreCase(metrica);

        // ---- Cabecera Matriz RA-LSEMA-0002 ----
        Div headerTop = Div.of(
                Div.of(
                        SaseipFluxUi.sectionTitle(SaseipMessages.get("informes.title")),
                        SaseipFluxUi.sectionSubNoMargin(SaseipMessages.get("informes.sub"))
                ),
                SaseipFluxUi.actionButton(SaseipMessages.get("informes.btn.print"), "window.print()", "app-btn-secondary app-btn-sm")
        );
        headerTop.modifier(new Modifier().style(
                "display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 0.5rem; margin-bottom: 0.85rem;"));

        // ---- Formulario de Filtros ----
        JettraFluxSelect deptoSel = SaseipFluxUi.select("inf-depto", "departamento")
                .addOption("TODOS", "Todas", "TODOS".equalsIgnoreCase(depto))
                .addOption("CENTRO_EXPERIMENTAL", "Centro Exp.", "CENTRO_EXPERIMENTAL".equalsIgnoreCase(depto))
                .addOption("PRODUCCION", "Producción", "PRODUCCION".equalsIgnoreCase(depto))
                .addOption("AGRIMENSURA", "Agrimensura", "AGRIMENSURA".equalsIgnoreCase(depto));

        JettraFluxSelect metricaSel = SaseipFluxUi.select("inf-metrica", "metrica")
                .addOption("INGRESOS", "Ingresos (B/.)", "INGRESOS".equalsIgnoreCase(metrica))
                .addOption("CANTIDAD", "Cantidad", "CANTIDAD".equalsIgnoreCase(metrica));

        JettraFluxSelect segSel = SaseipFluxUi.select("inf-seg", "segmentacion")
                .addOption("GLOBAL", "Global", "GLOBAL".equalsIgnoreCase(seg))
                .addOption("INTERNA", "Interna", "INTERNA".equalsIgnoreCase(seg))
                .addOption("EXTERNA", "Externa", "EXTERNA".equalsIgnoreCase(seg))
                .addOption("CONVENIO_ACUERDO", "Convenio", "CONVENIO_ACUERDO".equalsIgnoreCase(seg))
                .addOption("APOYO", "Apoyo", "APOYO".equalsIgnoreCase(seg))
                .addOption("ANULADAS", "Anuladas", "ANULADAS".equalsIgnoreCase(seg));

        Div submitBox = Div.of(SaseipFluxUi.submitButton(SaseipMessages.get("informes.btn.generar"), "app-btn-primary btn-full"));
        submitBox.modifier(new Modifier().style("display: flex; align-items: flex-end; padding-bottom: 0.75rem;"));

        Form filterForm = Form.of(
                SaseipFluxUi.field(SaseipMessages.get("informes.field.anio"),
                        SaseipFluxUi.numberInput(null, "anio", String.valueOf(anio), String.valueOf(anio), "2000", "2100", "1", false, "")),
                SaseipFluxUi.field(SaseipMessages.get("informes.field.mes"),
                        SaseipFluxUi.numberInput(null, "mes", "0 = Todo el año", String.valueOf(mes), "0", "12", "1", false, "")),
                SaseipFluxUi.field(SaseipMessages.get("informes.field.unidad"), deptoSel),
                SaseipFluxUi.field(SaseipMessages.get("informes.field.metrica"), metricaSel),
                SaseipFluxUi.field(SaseipMessages.get("informes.field.seg"), segSel),
                submitBox
        ).action("/informes").method("GET");
        filterForm.modifier(new Modifier()
                .cssClass("saseip-grid-6")
                .style("margin-bottom: 1rem; background: var(--bg-body); padding: 0.75rem; border-radius: 8px; border: 1px solid var(--border-subtle);"));

        // ---- Tabla Matriz 12x8 (JettraFlux Datatable) ----
        List<List<Widget>> matrixRows = new ArrayList<>();
        for (Map<String, Object> f : filas) {
            matrixRows.add(List.of(
                    SaseipFluxUi.bold(str(f.get("nombreMes"))),
                    metricCell(f.get("capacidadSoporteSuelo"), esCant),
                    metricCell(f.get("compresionBloquesCilindros"), esCant),
                    metricCell(f.get("sueloSubrasantes"), esCant),
                    metricCell(f.get("percolacion"), esCant),
                    metricCell(f.get("concreto"), esCant),
                    metricCell(f.get("materiales"), esCant),
                    metricCell(f.get("agrimensura"), esCant),
                    metricCell(f.get("otros"), esCant),
                    Div.of(SaseipFluxUi.monoColored(fmtMetric(f.get("totalMes"), esCant), "var(--primary)"))
                            .modifier(new Modifier().cssClass("text-right"))
            ));
        }

        String totalAnual = fmtMetric(matrizResp.getOrDefault("totalAnual", 0), esCant);
        String firmadoPor = str(matrizResp.get("emitidoPorNombre"));
        if (firmadoPor.isBlank()) {
            String rawEmitido = str(matrizResp.get("emitidoPor"));
            firmadoPor = rawEmitido.isBlank() || rawEmitido.equalsIgnoreCase(session.username())
                    ? session.displayName()
                    : UserSession.resolveDisplayName(rawEmitido, null);
        }

        Widget matrixTable = SaseipFluxUi.datatable(
                "matriz-ra0002-datatable",
                List.of("Mes", "Soporte Suelo", "Compresión", "Suelo/Sub-base", "Percolación",
                        "Concreto", "Materiales", "Agrimensura", "Otros", "Total Mes"),
                matrixRows,
                SaseipMessages.get("informes.matrix.empty"));

        Div totalSummaryBar = Div.of(
                SaseipFluxUi.bold(SaseipMessages.format("informes.total.label", String.valueOf(anio))),
                SaseipFluxUi.monoColored(totalAnual, "var(--primary)")
        );
        totalSummaryBar.modifier(new Modifier().style(
                "display: flex; justify-content: flex-end; align-items: center; gap: 1rem; margin-top: 0.65rem; "
                        + "padding: 0.65rem 0.9rem; background: var(--primary-light); border-radius: 8px; font-size: 0.92rem;"));

        Div signatureLine = Div.of(
                SaseipFluxUi.bold(firmadoPor),
                Span.of(SaseipMessages.get("informes.signature.suffix"))
        );
        signatureLine.modifier(new Modifier().style(
                "display: inline-block; border-top: 1px solid var(--text-muted); padding: 0.25rem 2rem 0 2rem;"));

        Div signatureBox = Div.of(signatureLine);
        signatureBox.modifier(new Modifier()
                .cssClass("muted-xs")
                .style("margin-top: 1rem; padding-top: 0.75rem; border-top: 1px solid var(--border-subtle); text-align: center;"));

        Widget matrixCard = SaseipFluxUi.cardWithStyle(
                "margin-bottom: 1.25rem;",
                headerTop,
                filterForm,
                matrixTable,
                totalSummaryBar,
                signatureBox
        );

        // ---- Tarjeta Reporte Operativo Mensual y Exportación Excel (.xlsx) ----
        Div excelHeader = Div.of(
                Div.of(
                        SaseipFluxUi.sectionTitle(SaseipMessages.get("informes.excel.title")),
                        SaseipFluxUi.sectionSubNoMargin(SaseipMessages.get("informes.excel.sub"))
                ),
                Row.of(
                        SaseipFluxUi.linkButton(
                                "/informes/exportar-xlsx?anio=" + anio + "&mes=" + mes + "&tipo=COTIZACION",
                                SaseipMessages.get("informes.excel.btn.cot"), "app-btn-success app-btn-sm", false),
                        SaseipFluxUi.linkButton(
                                "/informes/exportar-xlsx?anio=" + anio + "&mes=" + mes + "&tipo=ORDEN",
                                SaseipMessages.get("informes.excel.btn.ord"), "app-btn-primary app-btn-sm", false)
                ).modifier(new Modifier().cssClass("input-row"))
        );
        excelHeader.modifier(new Modifier().style(
                "display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 0.5rem; margin-bottom: 0.85rem;"));

        List<Map<String, Object>> opFilas = mensualResp.get("filas") instanceof List<?> l
                ? (List<Map<String, Object>>) l : List.of();
        List<List<Widget>> excelRows = new ArrayList<>();
        for (Map<String, Object> r : opFilas) {
            excelRows.add(List.of(
                    SaseipFluxUi.monoBold(str(r.get("secuencial"))),
                    Text.of(str(r.get("fecha"))),
                    SaseipFluxUi.bold(str(r.get("nombreCliente"))),
                    Text.of(str(r.get("detalleCotizacion"))),
                    Div.of(SaseipFluxUi.monoColored(SaseipLayoutView.money(r.get("costoBalboas")), "var(--success)"))
                            .modifier(new Modifier().cssClass("text-right")),
                    Text.of(str(r.get("responsableTecnico"))),
                    Span.of(str(r.get("emitidoPorUsuario"))).modifier(new Modifier().style("color: var(--primary); font-weight: 700;"))
            ));
        }

        Widget excelCard = SaseipFluxUi.card(
                excelHeader,
                SaseipFluxUi.datatable(
                        "reporte-mensual-datatable",
                        List.of("No.", "Fecha", "Cliente", "Detalle", "Importe B/.", "Responsable", "Operador Emisor"),
                        excelRows,
                        SaseipMessages.get("informes.excel.empty"))
        );

        return Column.of(matrixCard, excelCard)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column;"));
    }

    private static Widget metricCell(Object v, boolean esCant) {
        return Div.of(Text.of(fmtMetric(v, esCant)))
                .modifier(new Modifier().cssClass("mono text-right muted-xs"));
    }

    private static String fmtMetric(Object v, boolean esCant) {
        double d = v instanceof Number n ? n.doubleValue() : 0.0;
        return esCant ? String.valueOf((long) Math.round(d)) : String.format("%.2f", d);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
