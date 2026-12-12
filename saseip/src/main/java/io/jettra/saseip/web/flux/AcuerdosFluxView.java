package io.jettra.saseip.web.flux;

import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.sync.JettraPageSincronized;
import io.jettra.flux.sync.SyncType;
import io.jettra.flux.widgets.Alert;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Form;
import io.jettra.flux.widgets.InputHidden;
import io.jettra.flux.widgets.JettraFluxModal;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.RawScript;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;
import io.jettra.saseip.web.flux.dashboard.SaseipLayoutView;
import io.jettra.saseip.web.i18n.SaseipMessages;
import io.jettra.saseip.web.security.PermissionContext;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Vista CRUD 100% JettraFlux para el manejo de Acuerdos con Clientes ({@code /acuerdos}),
 * con diálogo estrictamente modal ({@link JettraFluxModal}) para crear y editar,
 * filtro automático por cliente, tabla paginada, confirmación de eliminación
 * ({@code JettraConfirmDialog}), impresión y exportación a Excel (.xls).
 */
@JettraPageSincronized(SyncType.ALL)
public final class AcuerdosFluxView {

    private AcuerdosFluxView() {
    }

    public static Widget buildAcuerdos(List<Map<String, Object>> clientes,
                                       List<Map<String, Object>> acuerdos,
                                       String selectedClienteId,
                                       Map<String, Object> editingAcuerdo,
                                       String searchQuery,
                                       int page,
                                       int pageSize) {
        boolean canCreate = PermissionContext.canCreate("acuerdos");
        boolean canEdit = PermissionContext.canEdit("acuerdos");
        boolean canDelete = PermissionContext.canDelete("acuerdos");
        boolean isEditing = canEdit && editingAcuerdo != null && !str(editingAcuerdo.get("id")).isBlank();
        String editId = isEditing ? str(editingAcuerdo.get("id")) : "";
        String editAcuerdo = isEditing ? str(editingAcuerdo.get("acuerdo")) : "";
        String editClienteId = isEditing
                ? resolveClienteId(editingAcuerdo)
                : (selectedClienteId != null ? selectedClienteId : "");
        String editDescripcion = isEditing ? str(editingAcuerdo.get("descripcion")) : "";
        String editMonto = isEditing && editingAcuerdo.get("monto") != null
                ? String.valueOf(editingAcuerdo.get("monto")) : "0.00";
        String defaultStart = LocalDate.now().toString();
        String defaultEnd = LocalDate.now().plusYears(1).toString();
        String editFechaInicio = isEditing && !str(editingAcuerdo.get("fechainicio")).isBlank()
                ? str(editingAcuerdo.get("fechainicio")) : defaultStart;
        String editFechaFin = isEditing && !str(editingAcuerdo.get("fechafin")).isBlank()
                ? str(editingAcuerdo.get("fechafin")) : defaultEnd;

        Map<String, String> clienteLabelById = new LinkedHashMap<>();
        JettraFluxSelect createClientSelect = SaseipFluxUi.select("acu-cliente", "clienteId").required(true);
        JettraFluxSelect filterClientSelect = SaseipFluxUi.selectCompact("clienteId", "min-width: 190px; width: auto;")
                .onChange("this.form.submit()");
        filterClientSelect.addOption("", SaseipMessages.get("acuerdos.filter.all"),
                selectedClienteId == null || selectedClienteId.isBlank());

        for (Map<String, Object> c : clientes) {
            String cid = str(c.get("id"));
            String label = formatClienteLabel(c);
            clienteLabelById.put(cid, label);
            createClientSelect.addOption(cid, label, cid.equals(editClienteId));
            filterClientSelect.addOption(cid, label, cid.equals(selectedClienteId));
        }

        // ---- Diálogo Modal Estricto JettraFlux: Registro / Edición de Acuerdo ----
        String modalId = "acuerdo-form-modal";
        String titleCreate = SaseipMessages.get("acuerdos.title.create");
        String titleEdit = SaseipMessages.get("acuerdos.title.edit");
        String subCreate = SaseipMessages.get("acuerdos.sub.create");
        String subEdit = SaseipMessages.get("acuerdos.sub.edit");
        String badgeCreate = SaseipMessages.get("sucursales.modal.badge.create");
        String badgeEdit = SaseipMessages.get("sucursales.modal.badge.edit");
        String btnSave = SaseipMessages.get("acuerdos.btn.save");
        String btnSaveChanges = SaseipMessages.get("common.btn.save_changes");
        String alertEditPrefix = SaseipMessages.format("acuerdos.editing.alert", "").trim();

        InputHidden hiddenId = InputHidden.of("acuerdoId", editId);
        hiddenId.id("acuerdo-modal-id");

        Alert editingAlert = SaseipFluxUi.modalEditingAlert(
                "acuerdo-editing-alert",
                "acuerdo-editing-alert-text",
                isEditing,
                isEditing ? SaseipMessages.format("acuerdos.editing.alert", editAcuerdo) : "");

        Div rowAcuerdoMonto = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("acuerdos.field.acuerdo"),
                        SaseipFluxUi.textInputWithId("acu-codigo", "acuerdo",
                                SaseipMessages.get("acuerdos.field.acuerdo.placeholder"), editAcuerdo, true)),
                SaseipFluxUi.field(SaseipMessages.get("acuerdos.field.monto"),
                        SaseipFluxUi.numberInput("acu-monto", "monto", "0.00", editMonto, "0", null, "0.01", true, "mono"))
        );
        rowAcuerdoMonto.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowFechas = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("acuerdos.field.fechainicio"),
                        SaseipFluxUi.dateInputWithId("acu-fechainicio", "fechainicio", editFechaInicio, true)),
                SaseipFluxUi.field(SaseipMessages.get("acuerdos.field.fechafin"),
                        SaseipFluxUi.dateInputWithId("acu-fechafin", "fechafin", editFechaFin, true))
        );
        rowFechas.modifier(new Modifier().cssClass("saseip-grid-2"));

        Row modalActions = SaseipFluxUi.modalActions(
                modalId, "acuerdo-modal-submit", "acuerdo-modal-cancel",
                isEditing, btnSave, "app-btn-primary", btnSaveChanges);

        Form form = Form.of(
                hiddenId,
                editingAlert,
                rowAcuerdoMonto,
                SaseipFluxUi.field(SaseipMessages.get("acuerdos.field.cliente"), createClientSelect),
                SaseipFluxUi.field(SaseipMessages.get("acuerdos.field.descripcion"),
                        SaseipFluxUi.textInputWithId("acu-descripcion", "descripcion",
                                SaseipMessages.get("acuerdos.field.descripcion.placeholder"), editDescripcion, true)),
                rowFechas,
                modalActions
        ).action(isEditing ? "/acuerdos/editar" : "/acuerdos").method("POST");
        form.id("acuerdo-modal-form");

        JettraFluxModal modal = JettraFluxModal.of(modalId)
                .header(SaseipFluxUi.modalHeader("🤝", modalId,
                        "acuerdo-modal-title", "acuerdo-modal-badge", "acuerdo-modal-subtitle",
                        isEditing ? titleEdit : titleCreate,
                        isEditing ? badgeEdit : badgeCreate,
                        isEditing ? subEdit : subCreate,
                        isEditing))
                .maxWidth("640px")
                .borderColor("rgba(139, 92, 246, 0.45)")
                .glowColor("rgba(139, 92, 246, 0.18)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .open(isEditing)
                .addBody(form);

        // ---- Barra de filtros, botón Nuevo, Imprimir y Exportar XLS ----
        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        List<String> exportPairs = new ArrayList<>();
        if (selectedClienteId != null && !selectedClienteId.isBlank()) {
            exportPairs.add("clienteId=" + URLEncoder.encode(selectedClienteId, StandardCharsets.UTF_8));
        }
        if (searchQuery != null && !searchQuery.isBlank()) {
            exportPairs.add("q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8));
        }
        String exportQuery = exportPairs.isEmpty() ? "" : "?" + String.join("&", exportPairs);

        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get("acuerdos.search.placeholder"))
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 140px; flex: 1 1 140px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("page", "1"),
                InputHidden.of("size", String.valueOf(safeSize)),
                filterClientSelect,
                searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.search"), "app-btn-secondary")
        ).action("/acuerdos").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row search-form-row").style("flex-wrap: wrap;"));

        String safeDefaultCliente = escapeJs(selectedClienteId != null ? selectedClienteId : "");
        List<Widget> acuToolbarBtns = new ArrayList<>();
        if (canCreate) {
            Button newBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.new"),
                    "saseipOpenAcuerdoNuevo('" + safeDefaultCliente + "')",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nuevo-acuerdo");
            acuToolbarBtns.add(newBtn);
        }
        acuToolbarBtns.add(SaseipFluxUi.linkButton("/acuerdos/imprimir" + exportQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true));
        acuToolbarBtns.add(SaseipFluxUi.linkButton("/acuerdos/exportar-xls" + exportQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false));

        Row actionsBar = Row.of(acuToolbarBtns.toArray(new Widget[0]));
        actionsBar.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(filterForm, actionsBar);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin(SaseipMessages.get("acuerdos.dir.title")),
                toolbar
        );
        dirHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> a : acuerdos) {
            String aid = str(a.get("id"));
            String codigoAcuerdo = str(a.get("acuerdo"));
            String cid = resolveClienteId(a);
            String cliLabel = resolveClienteDisplay(a, clienteLabelById);
            String desc = str(a.get("descripcion"));
            String monto = a.get("monto") != null ? String.valueOf(a.get("monto")) : "0.00";
            String fi = str(a.get("fechainicio"));
            String ff = str(a.get("fechafin"));

            Widget vigenciaCell = Column.of(
                    SaseipFluxUi.muted("Inicio: " + (fi.isBlank() ? "—" : fi)),
                    SaseipFluxUi.muted("Fin: " + (ff.isBlank() ? "—" : ff))
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            List<Widget> rowBtns = new ArrayList<>();
            if (canEdit) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenAcuerdoEditar(this)")
                        .attribute("data-id", SaseipLayoutView.esc(aid))
                        .attribute("data-acuerdo", SaseipLayoutView.esc(codigoAcuerdo))
                        .attribute("data-cliente-id", SaseipLayoutView.esc(cid))
                        .attribute("data-descripcion", SaseipLayoutView.esc(desc))
                        .attribute("data-monto", SaseipLayoutView.esc(monto))
                        .attribute("data-fechainicio", SaseipLayoutView.esc(fi))
                        .attribute("data-fechafin", SaseipLayoutView.esc(ff))
                        .cssClass("app-btn-primary app-btn-sm"));
                rowBtns.add(editBtn);
            }
            if (canDelete) {
                rowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-acuerdo", aid,
                        codigoAcuerdo + " — " + cliLabel));
            }
            if (rowBtns.isEmpty()) {
                rowBtns.add(SaseipFluxUi.mutedInline("—"));
            }

            Widget actionsCell = Row.of(rowBtns.toArray(new Widget[0]))
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            rows.add(List.of(
                    SaseipFluxUi.monoBold(codigoAcuerdo),
                    SaseipFluxUi.bold(cliLabel),
                    Text.of(desc),
                    Div.of(SaseipFluxUi.monoColored(SaseipLayoutView.money(a.get("monto")), "var(--success)"))
                            .modifier(new Modifier().cssClass("text-right")),
                    vigenciaCell,
                    actionsCell
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (selectedClienteId != null && !selectedClienteId.isBlank()) {
            preserved.put("clienteId", selectedClienteId);
        }
        if (searchQuery != null && !searchQuery.isBlank()) {
            preserved.put("q", searchQuery);
        }

        Widget dirCard = SaseipFluxUi.card(
                dirHeader,
                SaseipFluxUi.paginatedDatatable(
                        "acuerdos-datatable",
                        List.of(
                                SaseipMessages.get("acuerdos.col.acuerdo"),
                                SaseipMessages.get("acuerdos.col.cliente"),
                                SaseipMessages.get("acuerdos.col.descripcion"),
                                SaseipMessages.get("acuerdos.col.monto"),
                                SaseipMessages.get("acuerdos.col.vigencia"),
                                SaseipMessages.get("acuerdos.col.acciones")),
                        rows,
                        page,
                        pageSize,
                        "/acuerdos",
                        preserved,
                        SaseipMessages.get("acuerdos.item.label"))
        );

        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-acuerdo",
                SaseipMessages.get("acuerdos.confirm.delete.title"),
                SaseipMessages.get("acuerdos.confirm.delete.msg"),
                SaseipMessages.get("acuerdos.confirm.delete.target"),
                "/acuerdos/eliminar",
                "acuerdoId");

        RawScript script = RawScript.of(buildAcuerdoModalScript(
                modalId, defaultStart, defaultEnd, titleCreate, titleEdit, subCreate, subEdit,
                badgeCreate, badgeEdit, btnSave, btnSaveChanges, alertEditPrefix));

        return Div.of(dirCard, modal, deleteDialog, script);
    }

    @SuppressWarnings("unchecked")
    private static String resolveClienteId(Map<String, Object> a) {
        if (a == null) return "";
        String direct = str(a.get("clienteId"));
        if (!direct.isBlank()) return direct;
        if (a.get("cliente") instanceof Map<?, ?> m) {
            return str(((Map<String, Object>) m).get("id"));
        }
        return "";
    }

    @SuppressWarnings("unchecked")
    private static String resolveClienteDisplay(Map<String, Object> a, Map<String, String> clienteLabelById) {
        String cid = resolveClienteId(a);
        if (a.get("cliente") instanceof Map<?, ?> m) {
            String formatted = formatClienteLabel((Map<String, Object>) m);
            if (!formatted.isBlank()) return formatted;
        }
        return clienteLabelById.getOrDefault(cid, cid.isBlank() ? "—" : cid);
    }

    private static String formatClienteLabel(Map<String, Object> c) {
        if (c == null || c.isEmpty()) return "";
        String ident = str(c.get("identificacion"));
        String nombre = str(c.get("nombreORazonSocial"));
        String apellido = str(c.get("apellido"));
        String tipo = str(c.get("tipoCliente"));
        String full = (!"JURIDICO".equalsIgnoreCase(tipo) && !apellido.isBlank())
                ? (nombre + " " + apellido).trim()
                : nombre.trim();
        if (ident.isBlank()) return full;
        if (full.isBlank()) return ident;
        return ident + " — " + full;
    }

    private static String buildAcuerdoModalScript(String modalId,
                                                  String defaultStart,
                                                  String defaultEnd,
                                                  String titleCreate,
                                                  String titleEdit,
                                                  String subCreate,
                                                  String subEdit,
                                                  String badgeCreate,
                                                  String badgeEdit,
                                                  String btnSave,
                                                  String btnSaveChanges,
                                                  String alertEditPrefix) {
        return """
            function saseipOpenAcuerdoNuevo(defaultClienteId) {
              var form = document.getElementById('acuerdo-modal-form');
              if (form) form.action = '/acuerdos';
              var idField = document.getElementById('acuerdo-modal-id');
              if (idField) idField.value = '';
              var alertBox = document.getElementById('acuerdo-editing-alert');
              if (alertBox) alertBox.style.display = 'none';
              var titleEl = document.getElementById('acuerdo-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('acuerdo-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('acuerdo-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-primary'; }
              var submitBtn = document.getElementById('acuerdo-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-primary';
              }
              var cliSel = document.getElementById('acu-cliente');
              if (cliSel) {
                if (defaultClienteId) cliSel.value = defaultClienteId;
                else if (cliSel.options.length > 0) cliSel.selectedIndex = 0;
              }
              var cod = document.getElementById('acu-codigo'); if (cod) cod.value = '';
              var desc = document.getElementById('acu-descripcion'); if (desc) desc.value = '';
              var mon = document.getElementById('acu-monto'); if (mon) mon.value = '0.00';
              var fi = document.getElementById('acu-fechainicio'); if (fi) fi.value = '%s';
              var ff = document.getElementById('acu-fechafin'); if (ff) ff.value = '%s';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }

            function saseipOpenAcuerdoEditar(btn) {
              if (!btn) return;
              var d = btn.dataset || {};
              var form = document.getElementById('acuerdo-modal-form');
              if (form) form.action = '/acuerdos/editar';
              var idField = document.getElementById('acuerdo-modal-id');
              if (idField) idField.value = d.id || '';
              var alertBox = document.getElementById('acuerdo-editing-alert');
              var alertTxt = document.getElementById('acuerdo-editing-alert-text');
              if (alertTxt) alertTxt.textContent = '%s ' + (d.acuerdo || '');
              if (alertBox) alertBox.style.display = 'flex';
              var titleEl = document.getElementById('acuerdo-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('acuerdo-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('acuerdo-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-warning'; }
              var submitBtn = document.getElementById('acuerdo-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-warning';
              }
              var cliSel = document.getElementById('acu-cliente');
              if (cliSel && d.clienteId) cliSel.value = d.clienteId;
              var cod = document.getElementById('acu-codigo'); if (cod) cod.value = d.acuerdo || '';
              var desc = document.getElementById('acu-descripcion'); if (desc) desc.value = d.descripcion || '';
              var mon = document.getElementById('acu-monto'); if (mon) mon.value = d.monto || '0.00';
              var fi = document.getElementById('acu-fechainicio'); if (fi) fi.value = d.fechainicio || '';
              var ff = document.getElementById('acu-fechafin'); if (ff) ff.value = d.fechafin || '';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            """.formatted(
                escapeJs(titleCreate), escapeJs(subCreate), escapeJs(badgeCreate), escapeJs(btnSave),
                escapeJs(defaultStart), escapeJs(defaultEnd), escapeJs(modalId),
                escapeJs(alertEditPrefix), escapeJs(titleEdit), escapeJs(subEdit), escapeJs(badgeEdit),
                escapeJs(btnSaveChanges), escapeJs(modalId)
        );
    }

    private static String escapeJs(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\r", " ")
                .replace("\n", " ");
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
