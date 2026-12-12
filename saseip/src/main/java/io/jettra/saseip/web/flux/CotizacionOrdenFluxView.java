package io.jettra.saseip.web.flux;

import io.jettra.saseip.web.flux.dashboard.SaseipLayoutView;
import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.sync.JettraPageSincronized;
import io.jettra.flux.sync.SyncType;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Datatable;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Form;
import io.jettra.flux.widgets.InputHidden;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.RawScript;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;
import io.jettra.json.JettraJson;
import io.jettra.saseip.web.i18n.SaseipMessages;
import io.jettra.saseip.web.security.PermissionContext;
import io.jettra.saseip.web.security.UserSession;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Vistas 100% JettraFlux para Cotizaciones Dinámicas (RC-LSEMA-001)
 * y Órdenes de Trabajo (RC-LSEMA-002 / RA-LSEMA-018).
 */
@JettraPageSincronized(SyncType.ALL)
public final class CotizacionOrdenFluxView {

    private static final JettraJson JSON = new JettraJson();

    private CotizacionOrdenFluxView() {
    }

    public static Widget buildCotizaciones(List<Map<String, Object>> clientes,
                                           List<Map<String, Object>> proyectos,
                                           List<Map<String, Object>> normas,
                                           List<Map<String, Object>> cotizaciones) {
        // ---- Cabecera de Tarjeta de Cotización ----
        Div headerLeft = Div.of(
                SaseipFluxUi.sectionTitle(SaseipMessages.get("cotizaciones.title")),
                SaseipFluxUi.sectionSubNoMargin(SaseipMessages.get("cotizaciones.sub"))
        );
        Div cardHeader = Div.of(
                headerLeft,
                SaseipFluxUi.pill(SaseipMessages.get("cotizaciones.pill.lab"), "pill-primary")
        );
        cardHeader.modifier(new Modifier().style(
                "display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 0.5rem; margin-bottom: 0.85rem;"));

        // ---- Campos Principales ----
        JettraFluxSelect catSelect = SaseipFluxUi.select("cot-cat", "categoriaEnsayo")
                .addOption("CAPACIDAD_SOPORTE_SUELO", "Capacidad de Soporte de Suelo (SPT)")
                .addOption("COMPRESION_BLOQUES_CILINDROS_VIGUETAS", "Compresión a bloques, cilindros y viguetas")
                .addOption("SUELO_SUBRASANTES_SUB_BASE_BASE", "Suelo, subrasantes, sub_base y base")
                .addOption("PERCOLACION", "Percolación")
                .addOption("CONCRETO", "Concreto", true)
                .addOption("MATERIALES", "Materiales")
                .addOption("AGRIMENSURA", "Agrimensura")
                .addOption("OTROS", "Otros");

        JettraFluxSelect cliSelect = SaseipFluxUi.select("cot-cliente", "clienteId")
                .required(true)
                .onChange("filterProyectosByCliente()");
        cliSelect.addOption("", SaseipMessages.get("cotizaciones.select.cliente"), true);
        for (Map<String, Object> c : clientes) {
            cliSelect.addOption(str(c.get("id")),
                    str(c.get("identificacion")) + " — " + str(c.get("nombreORazonSocial")));
        }

        JettraFluxSelect prySelect = SaseipFluxUi.select("cot-proyecto", "proyectoId")
                .required(true)
                .addOption("", SaseipMessages.get("cotizaciones.select.proyecto"), true);

        Div row1 = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("cotizaciones.field.categoria"), catSelect),
                SaseipFluxUi.field(SaseipMessages.get("cotizaciones.field.cliente"), cliSelect),
                SaseipFluxUi.field(SaseipMessages.get("cotizaciones.field.proyecto"), prySelect)
        );
        row1.modifier(new Modifier().cssClass("saseip-grid-3"));

        Div row2 = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("cotizaciones.field.lugar"),
                        SaseipFluxUi.textInput("lugarEnsayo", "", "Prov. Los Santos, Las Tablas", false)),
                SaseipFluxUi.field(SaseipMessages.get("cotizaciones.field.dias"),
                        SaseipFluxUi.numberInput(null, "diasHabilesEntrega", "15", "15", "1", null, "1", false, "")),
                SaseipFluxUi.field(SaseipMessages.get("cotizaciones.field.obs"),
                        SaseipFluxUi.textInput("observacion", SaseipMessages.get("cotizaciones.field.obs.placeholder"), "", false))
        );
        row2.modifier(new Modifier().cssClass("saseip-grid-3"));

        // ---- Grilla Dinámica de Ensayos (Datatable JettraFlux + DOM JS) ----
        Div itemsBar = Div.of(
                SaseipFluxUi.bold(SaseipMessages.get("cotizaciones.items.title")),
                SaseipFluxUi.actionButton(SaseipMessages.get("cotizaciones.btn.add_row"), "addCotizacionRow()", "app-btn-success app-btn-sm")
        );
        itemsBar.modifier(new Modifier().style(
                "background: var(--bg-body); padding: 0.6rem 0.85rem; display: flex; flex-wrap: wrap; "
                        + "justify-content: space-between; align-items: center; gap: 0.5rem;"));

        Datatable dynamicTable = Datatable.ofWidgets(
                List.of(
                        Text.of(SaseipMessages.get("cotizaciones.items.col.norma")),
                        Text.of(SaseipMessages.get("cotizaciones.items.col.cant")),
                        Text.of(SaseipMessages.get("cotizaciones.items.col.desc")),
                        Text.of(SaseipMessages.get("cotizaciones.items.col.precio")),
                        Text.of(SaseipMessages.get("cotizaciones.items.col.subtotal")),
                        Text.of("")
                ),
                List.of()
        );
        dynamicTable.id("cot-items-table");
        dynamicTable.modifier(new Modifier().cssClass("app-table").style("width: 100%;"));

        Div dynamicTableWrap = Div.of(dynamicTable);
        dynamicTableWrap.modifier(new Modifier().cssClass("table-responsive").style("border: none; border-radius: 0;"));

        Span totalDisplay = Span.of("B/. 0.00");
        totalDisplay.id("cot-total-display");
        totalDisplay.modifier(new Modifier().cssClass("mono").style("font-size: 1.3rem; font-weight: 900; color: var(--success);"));

        Div totalBar = Div.of(
                Span.of(SaseipMessages.get("cotizaciones.total.label")).modifier(new Modifier().cssClass("muted-xs").style("font-weight: 800;")),
                totalDisplay
        );
        totalBar.modifier(new Modifier().style(
                "background: var(--bg-body); padding: 0.75rem 1rem; display: flex; justify-content: flex-end; "
                        + "align-items: center; gap: 1rem; border-top: 1px solid var(--border-subtle);"));

        Div itemsBox = Div.of(itemsBar, dynamicTableWrap, totalBar);
        itemsBox.modifier(new Modifier().style(
                "border: 1px solid var(--border-subtle); border-radius: 10px; overflow: hidden; margin: 0.75rem 0;"));

        InputHidden itemsJsonHidden = InputHidden.of("itemsJson", "[]");
        itemsJsonHidden.id("cot-items-json");

        Button btnSubmit = Button.of(SaseipMessages.get("cotizaciones.btn.submit"));
        btnSubmit.modifier(new Modifier()
                .attribute("type", "submit")
                .attribute("onclick", "prepareCotizacionSubmit()")
                .cssClass("app-btn-primary"));

        Div actionRow = Div.of(
                SaseipFluxUi.actionButton(SaseipMessages.get("cotizaciones.btn.calc"), "recalcCotizacion()", "app-btn-secondary"),
                btnSubmit
        );
        actionRow.modifier(new Modifier().style("display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 0.65rem;"));

        Form cotForm = Form.of(row1, row2, itemsBox, itemsJsonHidden, actionRow)
                .action("/centro-ei/cotizaciones")
                .method("POST");
        cotForm.id("cot-form");

        Widget formCard = SaseipFluxUi.cardWithStyle("margin-bottom: 1.25rem;", cardHeader, cotForm);

        // ---- Tabla de Cotizaciones Emitidas (JettraFlux Datatable) ----
        List<List<Widget>> cotRows = new ArrayList<>();
        for (Map<String, Object> cot : cotizaciones) {
            String cid = str(cot.get("id"));
            @SuppressWarnings("unchecked")
            Map<String, Object> cli = cot.get("cliente") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            @SuppressWarnings("unchecked")
            Map<String, Object> pry = cot.get("proyecto") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            int itemCount = cot.get("items") instanceof List<?> l ? l.size() : 0;

            Widget cliPryCell = Column.of(
                    SaseipFluxUi.bold(str(cli.getOrDefault("nombreORazonSocial", cot.get("clienteId")))),
                    SaseipFluxUi.muted(str(pry.getOrDefault("nombreProyecto", cot.get("proyectoId"))))
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            List<Widget> cotBtns = new ArrayList<>();
            cotBtns.add(SaseipFluxUi.linkButton("/centro-ei/cotizaciones/" + cid + "/preview", SaseipMessages.get("cotizaciones.btn.pdf"), "app-btn-secondary app-btn-sm", true));
            if (PermissionContext.canCreate("ordenes")) {
                cotBtns.add(SaseipFluxUi.linkButton("/centro-ei/ordenes?fromCotizacion=" + cid, SaseipMessages.get("cotizaciones.btn.orden"), "app-btn-success app-btn-sm", false));
            }
            Widget actionsCell = Row.of(cotBtns.toArray(new Widget[0]))
                    .modifier(new Modifier().cssClass("input-row"));

            cotRows.add(List.of(
                    SaseipFluxUi.monoBold(str(cot.get("codigoCotizacion"))),
                    Text.of(str(cot.get("fechaEmision"))),
                    cliPryCell,
                    Div.of(Text.of(itemCount + " ítems")).modifier(new Modifier().cssClass("text-center")),
                    Div.of(SaseipFluxUi.monoColored(SaseipLayoutView.money(cot.get("costoTotal")), "var(--success)"))
                            .modifier(new Modifier().cssClass("text-right")),
                    SaseipFluxUi.pill(str(cot.get("estado")), "pill-primary"),
                    SaseipFluxUi.mutedInline(str(cot.get("usuarioEmisorId"))),
                    actionsCell
            ));
        }

        Widget listCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(SaseipMessages.get("cotizaciones.list.title")),
                SaseipFluxUi.datatable(
                        "cotizaciones-datatable",
                        List.of(
                                SaseipMessages.get("cotizaciones.col.numero"),
                                SaseipMessages.get("cotizaciones.col.fecha"),
                                SaseipMessages.get("cotizaciones.col.cliente"),
                                SaseipMessages.get("cotizaciones.col.items"),
                                SaseipMessages.get("cotizaciones.col.total"),
                                SaseipMessages.get("cotizaciones.col.estado"),
                                SaseipMessages.get("cotizaciones.col.emisor"),
                                SaseipMessages.get("cotizaciones.col.acciones")),
                        cotRows,
                        SaseipMessages.get("cotizaciones.empty"))
        );

        String normasJson = JSON.toJson(normas);
        String proyectosJson = JSON.toJson(proyectos);

        RawScript script = RawScript.of(buildCotizacionJs(normasJson, proyectosJson));

        boolean canCreateCot = PermissionContext.canCreate("cotizaciones");
        List<Widget> cotWidgets = new ArrayList<>();
        if (canCreateCot) {
            cotWidgets.add(formCard);
        }
        cotWidgets.add(listCard);
        if (canCreateCot) {
            cotWidgets.add(script);
        }
        return Column.of(cotWidgets.toArray(new Widget[0]))
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column;"));
    }

    public static Widget buildOrdenes(List<Map<String, Object>> cotizaciones,
                                      List<Map<String, Object>> tecnicos,
                                      List<Map<String, Object>> ordenes,
                                      String preselectCotId,
                                      UserSession session) {
        JettraFluxSelect cotSelect = SaseipFluxUi.select("ord-cot", "cotizacionId").required(true);
        cotSelect.addOption("", SaseipMessages.get("ordenes.select.cot"), preselectCotId == null || preselectCotId.isBlank());
        for (Map<String, Object> c : cotizaciones) {
            String cid = str(c.get("id"));
            cotSelect.addOption(cid,
                    str(c.get("codigoCotizacion")) + " — " + SaseipLayoutView.money(c.get("costoTotal")),
                    cid.equals(preselectCotId));
        }

        JettraFluxSelect deptoSelect = SaseipFluxUi.select("ord-depto", "departamento")
                .addOption("CENTRO_EXPERIMENTAL", "Centro Experimental de Ingeniería", true)
                .addOption("PRODUCCION", "Taller de Producción")
                .addOption("AGRIMENSURA", "Agrimensura");

        JettraFluxSelect condSelect = SaseipFluxUi.select("ord-cond", "conductorAyudanteId")
                .addOption("", SaseipMessages.get("ordenes.select.cond"), true);

        List<Widget> tecCheckWidgets = new ArrayList<>();
        for (Map<String, Object> t : tecnicos) {
            String tid = str(t.get("id"));
            String tname = str(t.get("nombreCompleto"));
            tecCheckWidgets.add(SaseipFluxUi.checkboxOption("tecnicoId", tid, tname));
            if (Boolean.TRUE.equals(t.get("esConductor")) || Boolean.TRUE.equals(t.get("esAyudante"))) {
                condSelect.addOption(tid, tname + " (" + str(t.get("cargo")) + ")");
            }
        }
        if (tecCheckWidgets.isEmpty()) {
            tecCheckWidgets.add(SaseipFluxUi.mutedInline(SaseipMessages.get("ordenes.field.tecnicos.empty")));
        }

        Div rowTop = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("ordenes.field.cot"), cotSelect),
                SaseipFluxUi.field(SaseipMessages.get("ordenes.field.unidad"), deptoSelect),
                SaseipFluxUi.field(SaseipMessages.get("ordenes.field.conductor"), condSelect)
        );
        rowTop.modifier(new Modifier().cssClass("saseip-grid-3"));

        Div tecBar = Div.of(tecCheckWidgets.toArray(new Widget[0]));
        tecBar.modifier(new Modifier().cssClass("radio-bar"));

        JettraFluxSelect tipoSrvSelect = SaseipFluxUi.select("ord-tipo", "tipoServicio")
                .addOption("EXTERNA", "Externa", true)
                .addOption("INTERNA", "Interna")
                .addOption("APOYO", "Apoyo (Costo B/. 0.00)")
                .addOption("CONVENIO_ACUERDO", "Convenio / Acuerdo");

        JettraFluxSelect modPagoSelect = SaseipFluxUi.select("ord-pago", "modalidadPago")
                .addOption("CONTADO", "Contado")
                .addOption("CREDITO", "Crédito (Abono 50%)", true)
                .addOption("ACUERDO_CONVENIO", "Acuerdo / Convenio")
                .addOption("APOYO_EXONERACION", "Apoyo / Exoneración (B/. 0.00)");

        Div rowService = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("ordenes.field.tipo"), tipoSrvSelect),
                SaseipFluxUi.field(SaseipMessages.get("ordenes.field.pago"), modPagoSelect),
                SaseipFluxUi.field(SaseipMessages.get("ordenes.field.convenio"),
                        SaseipFluxUi.textInput("numeroConvenio", "Ej. CONV-2026-01", "", false)),
                SaseipFluxUi.field(SaseipMessages.get("ordenes.field.oficio"),
                        SaseipFluxUi.textInput("notaSolicitud", "Ej. OF-UTP-102", "", false))
        );
        rowService.modifier(new Modifier().cssClass("saseip-grid-4"));

        JettraFluxSelect muestraSelect = SaseipFluxUi.select("ord-muestra", "tipoMuestra")
                .onChange("document.getElementById('ord-dias').value = (this.value === 'ALCANTARILLAS_SISTEMAS_ALTERNATIVOS' ? 0 : 60)")
                .addOption("CONCRETO", "Concreto", true)
                .addOption("SUELO", "Suelo")
                .addOption("MATERIALES", "Materiales")
                .addOption("ESTRUCTURA", "Estructura")
                .addOption("TOPOGRAFIA", "Topografía")
                .addOption("ALCANTARILLAS_SISTEMAS_ALTERNATIVOS", "Alcantarillas / Sist. Alternativos (Retiro inmediato)");

        Div rowSample = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("ordenes.field.muestra"), muestraSelect),
                SaseipFluxUi.field(SaseipMessages.get("ordenes.field.dias"),
                        SaseipFluxUi.numberInput("ord-dias", "diasConservacionMuestra", "60", "60", "0", null, "1", false, "")),
                SaseipFluxUi.field(SaseipMessages.get("ordenes.field.abono"),
                        SaseipFluxUi.numberInput(null, "abonoRegistrado", SaseipMessages.get("ordenes.field.abono.placeholder"), "", "0", null, "0.01", false, "mono")),
                SaseipFluxUi.field(SaseipMessages.get("ordenes.field.pauta"),
                        SaseipFluxUi.textInput("especificacionesMuestra", "", "Informe a los 28 días", false))
        );
        rowSample.modifier(new Modifier().cssClass("saseip-grid-4"));

        Div submitRow = Div.of(SaseipFluxUi.submitButton(SaseipMessages.get("ordenes.btn.submit"), "app-btn-success"));
        submitRow.modifier(new Modifier().style("display: flex; justify-content: flex-end;"));

        Form ordenForm = Form.of(
                rowTop,
                SaseipFluxUi.field(SaseipMessages.get("ordenes.field.tecnicos"), tecBar),
                rowService,
                rowSample,
                submitRow
        ).action("/centro-ei/ordenes").method("POST");

        Widget formCard = SaseipFluxUi.cardWithStyle(
                "margin-bottom: 1.25rem;",
                SaseipFluxUi.sectionTitle(SaseipMessages.get("ordenes.title")),
                SaseipFluxUi.sectionSub(SaseipMessages.get("ordenes.sub")),
                ordenForm
        );

        // ---- Tabla de Órdenes Registradas (JettraFlux Datatable) ----
        List<List<Widget>> ordRows = new ArrayList<>();
        for (Map<String, Object> o : ordenes) {
            String oid = str(o.get("id"));
            @SuppressWarnings("unchecked")
            Map<String, Object> cli = o.get("cliente") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            String estado = str(o.get("estado"));
            String estadoCls = "ANULADO".equals(estado) ? "pill-danger"
                    : ("AJUSTADO".equals(estado) ? "pill-warning" : "pill-success");

            Widget codeCell = Column.of(
                    SaseipFluxUi.monoBold(str(o.get("codigoOrden"))),
                    SaseipFluxUi.muted(str(o.get("codigoInformeCEI")))
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            Widget cliCell = Column.of(
                    SaseipFluxUi.bold(str(cli.getOrDefault("nombreORazonSocial", o.get("clienteId")))),
                    SaseipFluxUi.muted(str(o.get("tipoServicio")) + " | " + str(o.get("modalidadPago")))
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            Widget finCell = Column.of(
                    SaseipFluxUi.monoBold(SaseipLayoutView.money(o.get("granTotal"))),
                    Div.of(Text.of("Abono: " + SaseipLayoutView.money(o.get("abonoRegistrado"))
                                    + " | Saldo: " + SaseipLayoutView.money(o.get("saldoPendiente"))))
                            .modifier(new Modifier().cssClass("muted-xs").style("color: var(--success);"))
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            Widget sampleCell = Column.of(
                    SaseipFluxUi.muted(str(o.get("tipoMuestra"))),
                    SaseipFluxUi.muted("Custodia: " + str(o.get("diasConservacionMuestra")) + " días")
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            Widget statusCell = Column.of(
                    SaseipFluxUi.pill(estado, estadoCls),
                    SaseipFluxUi.muted("Por: " + str(o.get("usuarioRegistroId")))
            ).modifier(new Modifier().style("display: flex; flex-direction: column; gap: 0.2rem;"));

            List<Widget> ordLinkBtns = new ArrayList<>();
            ordLinkBtns.add(SaseipFluxUi.linkButton("/centro-ei/ordenes/" + oid + "/preview", SaseipMessages.get("ordenes.btn.print"), "app-btn-secondary app-btn-sm", true));
            if (PermissionContext.canCreate("facturas")) {
                ordLinkBtns.add(SaseipFluxUi.linkButton("/centro-ei/facturas?ordenId=" + oid, SaseipMessages.get("ordenes.btn.facturar"), "app-btn-primary app-btn-sm", false));
            }
            List<Widget> actionItems = new ArrayList<>();
            actionItems.add(Row.of(ordLinkBtns.toArray(new Widget[0])).modifier(new Modifier().cssClass("input-row")));

            boolean canAdjustOrden = PermissionContext.isEnforced() ? PermissionContext.canEdit("ordenes") : session.isAdminOrLabChef();
            boolean canAnnulOrden = PermissionContext.isEnforced() ? PermissionContext.canDelete("ordenes") : session.isAdminOrLabChef();
            if (!"ANULADO".equals(estado)) {
                if (canAdjustOrden) {
                    Form adjustForm = Form.of(
                            InputHidden.of("ordenId", oid),
                            TextInput.builder().name("costoNuevo").inputType("number").placeholder("Nuevo B/.")
                                    .required(true).attribute("step", "0.01")
                                    .modifier(new Modifier().cssClass("app-input").style("width: 84px; padding: 0.25rem 0.4rem; font-size: 0.74rem;")).build(),
                            TextInput.builder().name("motivo").placeholder("Motivo ajuste").required(true)
                                    .modifier(new Modifier().cssClass("app-input").style("width: 120px; padding: 0.25rem 0.4rem; font-size: 0.74rem;")).build(),
                            SaseipFluxUi.submitButton(SaseipMessages.get("ordenes.btn.ajustar"), "app-btn-warning app-btn-sm")
                    ).action("/centro-ei/ordenes/ajuste").method("POST");
                    adjustForm.modifier(new Modifier().cssClass("input-row").style("margin-top: 0.35rem;"));
                    actionItems.add(adjustForm);
                }
                if (canAnnulOrden) {
                    Form annulForm = Form.of(
                            InputHidden.of("ordenId", oid),
                            TextInput.builder().name("motivo").placeholder("Motivo anulación").required(true)
                                    .modifier(new Modifier().cssClass("app-input").style("width: 130px; padding: 0.25rem 0.4rem; font-size: 0.74rem;")).build(),
                            SaseipFluxUi.submitButton(SaseipMessages.get("ordenes.btn.anular"), "app-btn-danger app-btn-sm")
                    ).action("/centro-ei/ordenes/anular").method("POST");
                    annulForm.modifier(new Modifier().cssClass("input-row").style("margin-top: 0.3rem;"));
                    actionItems.add(annulForm);
                }
            }

            ordRows.add(List.of(
                    codeCell,
                    Text.of(str(o.get("fechaRegistro"))),
                    cliCell,
                    finCell,
                    sampleCell,
                    statusCell,
                    Column.of(actionItems.toArray(new Widget[0])).modifier(new Modifier().style("display: flex; flex-direction: column;"))
            ));
        }

        Widget listCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(SaseipMessages.get("ordenes.list.title")),
                SaseipFluxUi.datatable(
                        "ordenes-datatable",
                        List.of(
                                SaseipMessages.get("ordenes.col.orden"),
                                SaseipMessages.get("ordenes.col.fecha"),
                                SaseipMessages.get("ordenes.col.cliente"),
                                SaseipMessages.get("ordenes.col.finanzas"),
                                SaseipMessages.get("ordenes.col.muestra"),
                                SaseipMessages.get("ordenes.col.estado"),
                                SaseipMessages.get("ordenes.col.acciones")),
                        ordRows,
                        SaseipMessages.get("ordenes.empty"))
        );

        List<Widget> ordWidgets = new ArrayList<>();
        if (PermissionContext.canCreate("ordenes")) {
            ordWidgets.add(formCard);
        }
        ordWidgets.add(listCard);
        return Column.of(ordWidgets.toArray(new Widget[0]))
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column;"));
    }

    private static String buildCotizacionJs(String normasJson, String proyectosJson) {
        return """
            const ALL_NORMAS = %s;
            const ALL_PROYECTOS = %s;

            function filterProyectosByCliente() {
              const cid = document.getElementById('cot-cliente').value;
              const sel = document.getElementById('cot-proyecto');
              sel.replaceChildren();
              const list = ALL_PROYECTOS.filter(p => p.clienteId === cid);
              if (list.length === 0) {
                const opt = document.createElement('option');
                opt.value = '';
                opt.textContent = 'Sin proyectos registrados para este cliente';
                sel.appendChild(opt);
                return;
              }
              list.forEach(p => {
                const o = document.createElement('option');
                o.value = p.id;
                o.textContent = p.codigoProyecto + ' — ' + p.nombreProyecto;
                sel.appendChild(o);
              });
            }

            function addCotizacionRow() {
              const table = document.getElementById('cot-items-table');
              if (!table) return;
              let tbody = table.querySelector('tbody');
              if (!tbody) {
                tbody = document.createElement('tbody');
                table.appendChild(tbody);
              }
              const tr = document.createElement('tr');

              const tdNorma = document.createElement('td');
              const sel = document.createElement('select');
              sel.className = 'row-norma app-select';
              sel.addEventListener('change', function() { onNormaSelect(sel); });
              const defOpt = document.createElement('option');
              defOpt.value = '';
              defOpt.textContent = 'Personalizado...';
              sel.appendChild(defOpt);
              ALL_NORMAS.forEach(n => {
                const o = document.createElement('option');
                o.value = n.id;
                o.dataset.code = n.codigoNorma || '';
                o.dataset.desc = n.descripcion || '';
                o.dataset.price = n.precioUnitario || 0;
                o.textContent = n.codigoNorma + ' (B/. ' + Number(n.precioUnitario || 0).toFixed(2) + ')';
                sel.appendChild(o);
              });
              tdNorma.appendChild(sel);

              const tdQty = document.createElement('td');
              const inQty = document.createElement('input');
              inQty.type = 'number';
              inQty.min = '1';
              inQty.step = '1';
              inQty.value = '1';
              inQty.className = 'row-qty app-input';
              inQty.addEventListener('input', recalcCotizacion);
              tdQty.appendChild(inQty);

              const tdDesc = document.createElement('td');
              const inDesc = document.createElement('input');
              inDesc.type = 'text';
              inDesc.placeholder = 'Especificación del ensayo';
              inDesc.className = 'row-desc app-input';
              tdDesc.appendChild(inDesc);

              const tdPrice = document.createElement('td');
              const inPrice = document.createElement('input');
              inPrice.type = 'number';
              inPrice.min = '0';
              inPrice.step = '0.01';
              inPrice.value = '0.00';
              inPrice.className = 'row-price app-input mono';
              inPrice.addEventListener('input', recalcCotizacion);
              tdPrice.appendChild(inPrice);

              const tdSub = document.createElement('td');
              tdSub.className = 'text-right mono row-sub';
              tdSub.style.fontWeight = '800';
              tdSub.textContent = '0.00';

              const tdDel = document.createElement('td');
              tdDel.className = 'text-center';
              const btnDel = document.createElement('button');
              btnDel.type = 'button';
              btnDel.className = 'app-btn-danger app-btn-sm';
              btnDel.textContent = '✕';
              btnDel.addEventListener('click', function() { tr.remove(); recalcCotizacion(); });
              tdDel.appendChild(btnDel);

              tr.append(tdNorma, tdQty, tdDesc, tdPrice, tdSub, tdDel);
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
              document.querySelectorAll('#cot-items-table tbody tr').forEach(tr => {
                const q = parseFloat(tr.querySelector('.row-qty').value) || 0;
                const p = parseFloat(tr.querySelector('.row-price').value) || 0;
                const sub = q * p;
                tr.querySelector('.row-sub').textContent = sub.toFixed(2);
                total += sub;
              });
              const disp = document.getElementById('cot-total-display');
              if (disp) disp.textContent = 'B/. ' + total.toFixed(2);
            }

            function prepareCotizacionSubmit() {
              const items = [];
              document.querySelectorAll('#cot-items-table tbody tr').forEach((tr, i) => {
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
              const hidden = document.getElementById('cot-items-json');
              if (hidden) hidden.value = JSON.stringify(items);
            }

            addCotizacionRow();
            """.formatted(normasJson, proyectosJson);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
