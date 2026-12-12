package io.jettra.saseip.web.flux;

import io.jettra.saseip.web.flux.dashboard.SaseipLayoutView;
import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.sync.JettraPageSincronized;
import io.jettra.flux.sync.SyncType;
import io.jettra.flux.widgets.Alert;
import io.jettra.flux.widgets.Badge;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Form;
import io.jettra.flux.widgets.Header;
import io.jettra.flux.widgets.InputHidden;
import io.jettra.flux.widgets.JettraFluxModal;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.Paragraph;
import io.jettra.flux.widgets.RawScript;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;
import io.jettra.saseip.web.i18n.SaseipMessages;
import io.jettra.saseip.web.security.PermissionContext;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Vistas CRUD 100% JettraFlux para Empresas / Instituciones ({@code /empresas}) y
 * Sucursales asociadas a Empresas ({@code /sucursales}), siguiendo el mismo patrón
 * visual, paginación, impresión, exportación XLS y confirmación {@code JettraConfirmDialog}
 * de {@code /clientes}.
 */
@JettraPageSincronized(SyncType.ALL)
public final class EmpresasSucursalesFluxView {

    private EmpresasSucursalesFluxView() {
    }

    public static Widget buildEmpresas(List<Map<String, Object>> empresas,
                                       Map<String, Object> editingEmpresa,
                                       String searchQuery,
                                       int page,
                                       int pageSize) {
        boolean canCreate = PermissionContext.canCreate("empresas");
        boolean canEdit = PermissionContext.canEdit("empresas");
        boolean canDelete = PermissionContext.canDelete("empresas");
        boolean canReadSucursales = PermissionContext.canRead("sucursales");
        boolean isEditing = canEdit && editingEmpresa != null && !str(editingEmpresa.get("id")).isBlank();
        String editId = isEditing ? str(editingEmpresa.get("id")) : "";
        String editNombre = isEditing ? str(editingEmpresa.get("nombre")) : "";
        String editSiglas = isEditing ? str(editingEmpresa.get("siglas")) : "";
        String editRuc = isEditing ? str(editingEmpresa.get("ruc")) : "";
        String editDv = isEditing && !str(editingEmpresa.get("dv")).isBlank() ? str(editingEmpresa.get("dv")) : "0";
        String editDir = isEditing ? str(editingEmpresa.get("direccionSedeCentral")) : "";

        // ---- Diálogo Modal JettraFlux: Registro / Edición de Empresa / Institución (RF-07 Acción-0) ----
        String modalId = "empresa-form-modal";
        String titleCreate = SaseipMessages.get("empresas.title.create");
        String titleEdit = SaseipMessages.get("empresas.title.edit");
        String subCreate = SaseipMessages.get("empresas.sub.create");
        String subEdit = SaseipMessages.get("empresas.sub.edit");
        String badgeCreate = SaseipMessages.get("sucursales.modal.badge.create");
        String badgeEdit = SaseipMessages.get("sucursales.modal.badge.edit");
        String btnRegister = SaseipMessages.get("empresas.btn.register");
        String btnSaveChanges = SaseipMessages.get("common.btn.save_changes");
        String alertEditPrefix = SaseipMessages.format("empresas.editing.alert", "").trim();

        InputHidden hiddenEmpresaId = InputHidden.of("empresaId", editId);
        hiddenEmpresaId.id("empresa-modal-id");

        Alert editingAlert = SaseipFluxUi.modalEditingAlert(
                "empresa-editing-alert",
                "empresa-editing-alert-text",
                isEditing,
                isEditing ? SaseipMessages.format("empresas.editing.alert",
                        editNombre + (editSiglas.isBlank() ? "" : " (" + editSiglas + ")")) : "");

        Div rowNombreSiglas = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("empresas.field.nombre"),
                        SaseipFluxUi.textInputWithId("emp-nombre", "nombre",
                                SaseipMessages.get("empresas.field.nombre.placeholder"), editNombre, true)),
                SaseipFluxUi.field(SaseipMessages.get("empresas.field.siglas"),
                        SaseipFluxUi.textInputWithId("emp-siglas", "siglas",
                                SaseipMessages.get("empresas.field.siglas.placeholder"), editSiglas, false))
        );
        rowNombreSiglas.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowRucDv = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("empresas.field.ruc"),
                        SaseipFluxUi.textInputWithId("emp-ruc", "ruc",
                                SaseipMessages.get("empresas.field.ruc.placeholder"), editRuc, false)),
                SaseipFluxUi.field(SaseipMessages.get("empresas.field.dv"),
                        SaseipFluxUi.textInputWithId("emp-dv", "dv", "0", editDv, false))
        );
        rowRucDv.modifier(new Modifier().cssClass("saseip-grid-2"));

        Row modalActions = SaseipFluxUi.modalActions(
                modalId, "empresa-modal-submit", "empresa-modal-cancel",
                isEditing, btnRegister, "app-btn-primary", btnSaveChanges);

        Form createOrEditForm = Form.of(
                hiddenEmpresaId,
                editingAlert,
                rowNombreSiglas,
                rowRucDv,
                SaseipFluxUi.field(SaseipMessages.get("empresas.field.direccion"),
                        SaseipFluxUi.textInputWithId("emp-direccion", "direccionSedeCentral",
                                SaseipMessages.get("empresas.field.direccion.placeholder"), editDir, false)),
                modalActions
        ).action(isEditing ? "/empresas/editar" : "/empresas").method("POST");
        createOrEditForm.id("empresa-modal-form");

        JettraFluxModal empresaModal = JettraFluxModal.of(modalId)
                .header(SaseipFluxUi.modalHeader("🏢", modalId,
                        "empresa-modal-title", "empresa-modal-badge", "empresa-modal-subtitle",
                        isEditing ? titleEdit : titleCreate,
                        isEditing ? badgeEdit : badgeCreate,
                        isEditing ? subEdit : subCreate,
                        isEditing))
                .maxWidth("620px")
                .borderColor("rgba(139, 92, 246, 0.45)")
                .glowColor("rgba(139, 92, 246, 0.18)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .open(isEditing)
                .addBody(createOrEditForm);

        // ---- Tarjeta Principal: Directorio de Empresas con Botón Nuevo y Datatable Paginado ----
        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        String qQuery = (searchQuery != null && !searchQuery.isBlank())
                ? "?q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8) : "";

        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get("empresas.search.placeholder"))
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 0; flex: 1 1 160px;"))
                .build();

        Form searchForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.search"), "app-btn-secondary")
        ).action("/empresas").method("GET");
        searchForm.modifier(new Modifier().cssClass("input-row search-form-row"));

        List<Widget> toolbarBtns = new ArrayList<>();
        if (canCreate) {
            Button newBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.new"),
                    "saseipOpenEmpresaNuevo()",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nueva-empresa");
            toolbarBtns.add(newBtn);
        }
        toolbarBtns.add(SaseipFluxUi.linkButton("/empresas/imprimir" + qQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true));
        toolbarBtns.add(SaseipFluxUi.linkButton("/empresas/exportar-xls" + qQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false));

        Row exportActions = Row.of(toolbarBtns.toArray(new Widget[0]));
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(searchForm, exportActions);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin(SaseipMessages.get("empresas.dir.title")),
                toolbar
        );
        dirHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> tableRows = new ArrayList<>();
        for (Map<String, Object> e : empresas) {
            String id = str(e.get("id"));
            String nombre = str(e.get("nombre"));
            String siglas = str(e.get("siglas"));
            String ruc = str(e.get("ruc"));
            String dv = str(e.get("dv"));
            String dir = str(e.get("direccionSedeCentral"));

            Widget rucCell = Row.of(
                    SaseipFluxUi.monoBold(ruc.isBlank() ? "—" : ruc),
                    SaseipFluxUi.mutedInline(" DV:" + (dv.isBlank() ? "0" : dv))
            ).modifier(new Modifier().style("display: flex; align-items: baseline; gap: 0.25rem; flex-wrap: wrap;"));

            String sucursalesUrl = "/sucursales?empresaId=" + URLEncoder.encode(id, StandardCharsets.UTF_8);

            List<Widget> rowBtns = new ArrayList<>();
            if (canEdit) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenEmpresaEditar(this)")
                        .attribute("data-id", SaseipLayoutView.esc(id))
                        .attribute("data-nombre", SaseipLayoutView.esc(nombre))
                        .attribute("data-siglas", SaseipLayoutView.esc(siglas))
                        .attribute("data-ruc", SaseipLayoutView.esc(ruc))
                        .attribute("data-dv", SaseipLayoutView.esc(dv.isBlank() ? "0" : dv))
                        .attribute("data-direccion", SaseipLayoutView.esc(dir))
                        .cssClass("app-btn-primary app-btn-sm"));
                rowBtns.add(editBtn);
            }
            if (canReadSucursales) {
                rowBtns.add(SaseipFluxUi.linkButton(sucursalesUrl, SaseipMessages.get("empresas.btn.sucursales"), "app-btn-secondary app-btn-sm", false));
            }
            if (canDelete) {
                rowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-empresa", id,
                        nombre + (siglas.isBlank() ? "" : " (" + siglas + ")")));
            }
            if (rowBtns.isEmpty()) {
                rowBtns.add(SaseipFluxUi.mutedInline("—"));
            }

            Widget actionsCell = Row.of(rowBtns.toArray(new Widget[0]))
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            tableRows.add(List.of(
                    rucCell,
                    SaseipFluxUi.pill(siglas.isBlank() ? "—" : siglas, "pill-primary"),
                    SaseipFluxUi.bold(nombre),
                    Text.of(dir),
                    actionsCell
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (searchQuery != null && !searchQuery.isBlank()) {
            preserved.put("q", searchQuery);
        }

        Widget paginatedTable = SaseipFluxUi.paginatedDatatable(
                "empresas-datatable",
                List.of(
                        SaseipMessages.get("empresas.col.ruc"),
                        SaseipMessages.get("empresas.col.siglas"),
                        SaseipMessages.get("empresas.col.nombre"),
                        SaseipMessages.get("empresas.col.sede"),
                        SaseipMessages.get("empresas.col.acciones")),
                tableRows,
                page,
                pageSize,
                "/empresas",
                preserved,
                SaseipMessages.get("empresas.item.label"));

        Widget directoryCard = SaseipFluxUi.card(dirHeader, paginatedTable);
        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-empresa",
                SaseipMessages.get("empresas.confirm.delete.title"),
                SaseipMessages.get("empresas.confirm.delete.msg"),
                SaseipMessages.get("empresas.confirm.delete.target"),
                "/empresas/eliminar",
                "empresaId");

        RawScript modalScript = RawScript.of(buildEmpresaModalScript(
                modalId, titleCreate, titleEdit, subCreate, subEdit,
                badgeCreate, badgeEdit, btnRegister, btnSaveChanges, alertEditPrefix));

        List<Widget> out = new ArrayList<>();
        out.add(directoryCard);
        if (canCreate || canEdit) {
            out.add(empresaModal);
            out.add(modalScript);
        }
        if (canDelete) {
            out.add(deleteDialog);
        }
        return Div.of(out.toArray(new Widget[0]));
    }

    private static String buildEmpresaModalScript(String modalId,
                                                  String titleCreate,
                                                  String titleEdit,
                                                  String subCreate,
                                                  String subEdit,
                                                  String badgeCreate,
                                                  String badgeEdit,
                                                  String btnRegister,
                                                  String btnSaveChanges,
                                                  String alertEditPrefix) {
        return """
            function saseipOpenEmpresaNuevo() {
              var form = document.getElementById('empresa-modal-form');
              if (form) form.action = '/empresas';
              var idField = document.getElementById('empresa-modal-id');
              if (idField) idField.value = '';
              var alertBox = document.getElementById('empresa-editing-alert');
              if (alertBox) alertBox.style.display = 'none';
              var titleEl = document.getElementById('empresa-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('empresa-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('empresa-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-primary'; }
              var submitBtn = document.getElementById('empresa-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-primary';
              }
              ['emp-nombre', 'emp-siglas', 'emp-ruc', 'emp-direccion'].forEach(function(fid) {
                var el = document.getElementById(fid);
                if (el) el.value = '';
              });
              var dv = document.getElementById('emp-dv');
              if (dv) dv.value = '0';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }

            function saseipOpenEmpresaEditar(btn) {
              if (!btn) return;
              var d = btn.dataset || {};
              var form = document.getElementById('empresa-modal-form');
              if (form) form.action = '/empresas/editar';
              var idField = document.getElementById('empresa-modal-id');
              if (idField) idField.value = d.id || '';
              var alertBox = document.getElementById('empresa-editing-alert');
              var alertTxt = document.getElementById('empresa-editing-alert-text');
              var label = (d.nombre || '') + (d.siglas ? ' (' + d.siglas + ')' : '');
              if (alertTxt) alertTxt.textContent = '%s ' + label;
              if (alertBox) alertBox.style.display = 'flex';
              var titleEl = document.getElementById('empresa-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('empresa-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('empresa-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-warning'; }
              var submitBtn = document.getElementById('empresa-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-warning';
              }
              var map = {
                'emp-nombre': d.nombre || '',
                'emp-siglas': d.siglas || '',
                'emp-ruc': d.ruc || '',
                'emp-dv': d.dv || '0',
                'emp-direccion': d.direccion || ''
              };
              Object.keys(map).forEach(function(fid) {
                var el = document.getElementById(fid);
                if (el) el.value = map[fid];
              });
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            """.formatted(
                escapeJs(titleCreate),
                escapeJs(subCreate),
                escapeJs(badgeCreate),
                escapeJs(btnRegister),
                escapeJs(modalId),
                escapeJs(alertEditPrefix),
                escapeJs(titleEdit),
                escapeJs(subEdit),
                escapeJs(badgeEdit),
                escapeJs(btnSaveChanges),
                escapeJs(modalId)
        );
    }

    public static Widget buildSucursales(List<Map<String, Object>> empresas,
                                         List<Map<String, Object>> sucursales,
                                         String selectedEmpresaId,
                                         Map<String, Object> editingSucursal,
                                         String searchQuery,
                                         int page,
                                         int pageSize) {
        boolean canCreate = PermissionContext.canCreate("sucursales");
        boolean canEdit = PermissionContext.canEdit("sucursales");
        boolean canDelete = PermissionContext.canDelete("sucursales");
        boolean isEditing = canEdit && editingSucursal != null && !str(editingSucursal.get("id")).isBlank();
        String editId = isEditing ? str(editingSucursal.get("id")) : "";
        String editEmpresaId = isEditing
                ? str(editingSucursal.get("empresaId"))
                : (selectedEmpresaId != null ? selectedEmpresaId : "");
        String editNombreSede = isEditing ? str(editingSucursal.get("nombreSede")) : "";
        String editCodigoCentro = isEditing ? str(editingSucursal.get("codigoCentro")) : "";
        String editProvincia = isEditing ? str(editingSucursal.get("provincia")) : "";
        String editDireccion = isEditing ? str(editingSucursal.get("direccion")) : "";
        String editTelefono = isEditing ? str(editingSucursal.get("telefono")) : "";

        Map<String, String> empresaLabelById = new LinkedHashMap<>();
        JettraFluxSelect createEmpresaSelect = SaseipFluxUi.select("suc-empresa-create", "empresaId").required(true);
        JettraFluxSelect filterEmpresaSelect = SaseipFluxUi.selectCompact("empresaId", "min-width: 185px; width: auto;")
                .onChange("this.form.submit()");
        filterEmpresaSelect.addOption("", SaseipMessages.get("sucursales.filter.all"), selectedEmpresaId == null || selectedEmpresaId.isBlank());

        for (Map<String, Object> e : empresas) {
            String eid = str(e.get("id"));
            String siglas = str(e.get("siglas"));
            String nombre = str(e.get("nombre"));
            String label = siglas.isBlank() ? nombre : (siglas + " — " + nombre);
            empresaLabelById.put(eid, label);
            createEmpresaSelect.addOption(eid, label, eid.equals(editEmpresaId));
            filterEmpresaSelect.addOption(eid, label, eid.equals(selectedEmpresaId));
        }

        // ---- Diálogo Modal JettraFlux: Registro / Edición de Sucursal por Empresa (RF-06) ----
        String modalId = "sucursal-form-modal";
        String titleCreate = SaseipMessages.get("sucursales.title.create");
        String titleEdit = SaseipMessages.get("sucursales.title.edit");
        String subCreate = SaseipMessages.get("sucursales.sub.create");
        String subEdit = SaseipMessages.get("sucursales.sub.edit");
        String badgeCreate = SaseipMessages.get("sucursales.modal.badge.create");
        String badgeEdit = SaseipMessages.get("sucursales.modal.badge.edit");
        String btnRegister = SaseipMessages.get("sucursales.btn.register");
        String btnSaveChanges = SaseipMessages.get("common.btn.save_changes");
        String alertEditPrefix = SaseipMessages.format("sucursales.editing.alert", "").trim();

        InputHidden hiddenSucursalId = InputHidden.of("sucursalId", editId);
        hiddenSucursalId.id("sucursal-modal-id");

        Text editingAlertText = Text.of(isEditing ? SaseipMessages.format("sucursales.editing.alert", editNombreSede) : "");
        editingAlertText.id("sucursal-editing-alert-text");
        Alert editingAlert = Alert.of(editingAlertText).severity("info");
        editingAlert.id("sucursal-editing-alert");
        editingAlert.modifier(new Modifier()
                .cssClass("alert-info")
                .style(isEditing ? "display: flex;" : "display: none;"));

        Div rowCodigoProv = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("sucursales.field.codigo"),
                        SaseipFluxUi.textInputWithId("suc-codigo-centro", "codigoCentro",
                                SaseipMessages.get("sucursales.field.codigo.placeholder"), editCodigoCentro, false)),
                SaseipFluxUi.field(SaseipMessages.get("sucursales.field.provincia"),
                        SaseipFluxUi.textInputWithId("suc-provincia", "provincia",
                                SaseipMessages.get("sucursales.field.provincia.placeholder"), editProvincia, false))
        );
        rowCodigoProv.modifier(new Modifier().cssClass("saseip-grid-2"));

        Button submitBtn = Button.of(isEditing ? btnSaveChanges : btnRegister);
        submitBtn.id("sucursal-modal-submit");
        submitBtn.modifier(new Modifier()
                .attribute("type", "submit")
                .cssClass(isEditing ? "app-btn-warning" : "app-btn-primary"));

        Button cancelBtn = SaseipFluxUi.actionButton(
                SaseipMessages.get("common.btn.cancel"),
                "JettraFluxModal.close('" + modalId + "')",
                "app-btn-secondary");
        cancelBtn.id("sucursal-modal-cancel");

        Row modalActions = Row.of(cancelBtn, submitBtn);
        modalActions.modifier(new Modifier()
                .cssClass("input-row")
                .style("justify-content: flex-end; flex-wrap: wrap; gap: 0.55rem; margin-top: 0.9rem; "
                        + "padding-top: 0.85rem; border-top: 1px solid var(--border-subtle);"));

        Form createOrEditForm = Form.of(
                hiddenSucursalId,
                editingAlert,
                SaseipFluxUi.field(SaseipMessages.get("sucursales.field.empresa"), createEmpresaSelect),
                SaseipFluxUi.field(SaseipMessages.get("sucursales.field.nombre"),
                        SaseipFluxUi.textInputWithId("suc-nombre-sede", "nombreSede",
                                SaseipMessages.get("sucursales.field.nombre.placeholder"), editNombreSede, true)),
                rowCodigoProv,
                SaseipFluxUi.field(SaseipMessages.get("sucursales.field.direccion"),
                        SaseipFluxUi.textInputWithId("suc-direccion", "direccion",
                                SaseipMessages.get("sucursales.field.direccion.placeholder"), editDireccion, false)),
                SaseipFluxUi.field(SaseipMessages.get("sucursales.field.telefono"),
                        SaseipFluxUi.textInputWithId("suc-telefono", "telefono",
                                SaseipMessages.get("sucursales.field.telefono.placeholder"), editTelefono, false)),
                modalActions
        ).action(isEditing ? "/sucursales/editar" : "/sucursales").method("POST");
        createOrEditForm.id("sucursal-modal-form");

        // Encabezado del diálogo construido 100% con widgets JettraFlux
        Header modalTitleHeader = Header.of(3, isEditing ? titleEdit : titleCreate);
        modalTitleHeader.id("sucursal-modal-title");
        modalTitleHeader.modifier(new Modifier().style("margin: 0; font-size: 1rem; font-weight: 800; color: var(--text-main);"));

        Badge modalModeBadge = Badge.of(isEditing ? badgeEdit : badgeCreate);
        modalModeBadge.id("sucursal-modal-badge");
        modalModeBadge.modifier(new Modifier().cssClass(isEditing ? "pill pill-warning" : "pill pill-primary"));

        Row modalTitleRow = Row.of(Span.of("🏬"), modalTitleHeader, modalModeBadge);
        modalTitleRow.modifier(new Modifier().style("display: flex; align-items: center; gap: 0.5rem; flex-wrap: wrap;"));

        Paragraph modalSubtitle = Paragraph.of(isEditing ? subEdit : subCreate);
        modalSubtitle.id("sucursal-modal-subtitle");
        modalSubtitle.modifier(new Modifier().style("margin: 0.25rem 0 0 0; font-size: 0.78rem; color: var(--text-muted);"));

        Div modalHeaderLeft = Div.of(modalTitleRow, modalSubtitle);
        Button modalCloseBtn = Button.of("✕");
        modalCloseBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "JettraFluxModal.close('" + modalId + "')")
                .attribute("aria-label", SaseipMessages.get("common.btn.cancel"))
                .cssClass("app-btn-secondary app-btn-sm")
                .style("padding: 0.25rem 0.55rem; font-weight: 800;"));

        Div modalHeader = Div.of(modalHeaderLeft, modalCloseBtn);
        modalHeader.modifier(new Modifier().style(
                "padding: 1rem 1.25rem; border-bottom: 1px solid var(--border-subtle); "
                        + "background: var(--bg-subtle); display: flex; justify-content: space-between; align-items: flex-start; gap: 0.75rem;"));

        JettraFluxModal sucursalModal = JettraFluxModal.of(modalId)
                .header(modalHeader)
                .maxWidth("620px")
                .borderColor("rgba(139, 92, 246, 0.45)")
                .glowColor("rgba(139, 92, 246, 0.18)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .open(isEditing)
                .addBody(createOrEditForm);

        // ---- Tarjeta Principal: Directorio de Sucursales con Botón Nuevo, Filtro por Empresa y Paginación ----
        int safePage = Math.max(1, page);
        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);

        List<String> filterPairs = new ArrayList<>();
        if (selectedEmpresaId != null && !selectedEmpresaId.isBlank()) {
            filterPairs.add("empresaId=" + URLEncoder.encode(selectedEmpresaId, StandardCharsets.UTF_8));
        }
        if (searchQuery != null && !searchQuery.isBlank()) {
            filterPairs.add("q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8));
        }
        String exportQuery = filterPairs.isEmpty() ? "" : "?" + String.join("&", filterPairs);

        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get("sucursales.search.placeholder"))
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 130px; flex: 1 1 130px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("page", "1"),
                InputHidden.of("size", String.valueOf(safeSize)),
                filterEmpresaSelect,
                searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.filter"), "app-btn-secondary")
        ).action("/sucursales").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));

        String safeDefaultEmpresa = escapeJs(selectedEmpresaId != null ? selectedEmpresaId : "");
        List<Widget> toolbarBtns = new ArrayList<>();
        if (canCreate) {
            Button newBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.new"),
                    "saseipOpenSucursalNuevo('" + safeDefaultEmpresa + "')",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nueva-sucursal");
            toolbarBtns.add(newBtn);
        }
        toolbarBtns.add(SaseipFluxUi.linkButton("/sucursales/imprimir" + exportQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true));
        toolbarBtns.add(SaseipFluxUi.linkButton("/sucursales/exportar-xls" + exportQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false));

        Row exportActions = Row.of(toolbarBtns.toArray(new Widget[0]));
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(filterForm, exportActions);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin(SaseipMessages.get("sucursales.dir.title")),
                toolbar
        );
        dirHeader.modifier(new Modifier().style(
                "display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 0.5rem; margin-bottom: 0.85rem;"));

        List<List<Widget>> tableRows = new ArrayList<>();
        for (Map<String, Object> s : sucursales) {
            String sid = str(s.get("id"));
            String eid = str(s.get("empresaId"));
            String nombreSede = str(s.get("nombreSede"));
            String codigo = str(s.get("codigoCentro"));
            String provincia = str(s.get("provincia"));
            String dir = str(s.get("direccion"));
            String tel = str(s.get("telefono"));
            String empresaNombre = empresaLabelById.getOrDefault(eid, eid);

            Widget locCell = Column.of(
                    Text.of(provincia.isBlank() ? "—" : provincia),
                    SaseipFluxUi.muted(dir + (tel.isBlank() ? "" : " | Tel: " + tel))
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            List<Widget> rowBtns = new ArrayList<>();
            if (canEdit) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenSucursalEditar(this)")
                        .attribute("data-id", SaseipLayoutView.esc(sid))
                        .attribute("data-empresa-id", SaseipLayoutView.esc(eid))
                        .attribute("data-nombre", SaseipLayoutView.esc(nombreSede))
                        .attribute("data-codigo", SaseipLayoutView.esc(codigo))
                        .attribute("data-provincia", SaseipLayoutView.esc(provincia))
                        .attribute("data-direccion", SaseipLayoutView.esc(dir))
                        .attribute("data-telefono", SaseipLayoutView.esc(tel))
                        .cssClass("app-btn-primary app-btn-sm"));
                rowBtns.add(editBtn);
            }
            if (canDelete) {
                rowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-sucursal", sid,
                        nombreSede + (codigo.isBlank() ? "" : " (" + codigo + ")")));
            }
            if (rowBtns.isEmpty()) {
                rowBtns.add(SaseipFluxUi.mutedInline("—"));
            }

            Widget actionsCell = Row.of(rowBtns.toArray(new Widget[0]))
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            tableRows.add(List.of(
                    SaseipFluxUi.monoBold(codigo.isBlank() ? sid : codigo),
                    SaseipFluxUi.pill(empresaNombre, "pill-primary"),
                    SaseipFluxUi.bold(nombreSede),
                    locCell,
                    actionsCell
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (selectedEmpresaId != null && !selectedEmpresaId.isBlank()) {
            preserved.put("empresaId", selectedEmpresaId);
        }
        if (searchQuery != null && !searchQuery.isBlank()) {
            preserved.put("q", searchQuery);
        }

        Widget paginatedTable = SaseipFluxUi.paginatedDatatable(
                "sucursales-datatable",
                List.of(
                        SaseipMessages.get("sucursales.col.codigo"),
                        SaseipMessages.get("sucursales.col.empresa"),
                        SaseipMessages.get("sucursales.col.sede"),
                        SaseipMessages.get("sucursales.col.ubicacion"),
                        SaseipMessages.get("sucursales.col.acciones")),
                tableRows,
                page,
                pageSize,
                "/sucursales",
                preserved,
                SaseipMessages.get("sucursales.item.label"));

        Widget directoryCard = SaseipFluxUi.card(dirHeader, paginatedTable);
        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-sucursal",
                SaseipMessages.get("sucursales.confirm.delete.title"),
                SaseipMessages.get("sucursales.confirm.delete.msg"),
                SaseipMessages.get("sucursales.confirm.delete.target"),
                "/sucursales/eliminar",
                "sucursalId");

        RawScript modalScript = RawScript.of(buildSucursalModalScript(
                modalId, titleCreate, titleEdit, subCreate, subEdit,
                badgeCreate, badgeEdit, btnRegister, btnSaveChanges, alertEditPrefix));

        List<Widget> out = new ArrayList<>();
        out.add(directoryCard);
        if (canCreate || canEdit) {
            out.add(sucursalModal);
            out.add(modalScript);
        }
        if (canDelete) {
            out.add(deleteDialog);
        }
        return Div.of(out.toArray(new Widget[0]));
    }

    private static String buildSucursalModalScript(String modalId,
                                                   String titleCreate,
                                                   String titleEdit,
                                                   String subCreate,
                                                   String subEdit,
                                                   String badgeCreate,
                                                   String badgeEdit,
                                                   String btnRegister,
                                                   String btnSaveChanges,
                                                   String alertEditPrefix) {
        return """
            function saseipOpenSucursalNuevo(defaultEmpresaId) {
              var form = document.getElementById('sucursal-modal-form');
              if (form) form.action = '/sucursales';
              var idField = document.getElementById('sucursal-modal-id');
              if (idField) idField.value = '';
              var alertBox = document.getElementById('sucursal-editing-alert');
              if (alertBox) alertBox.style.display = 'none';
              var titleEl = document.getElementById('sucursal-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('sucursal-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('sucursal-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-primary'; }
              var submitBtn = document.getElementById('sucursal-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-primary';
              }
              var empSel = document.getElementById('suc-empresa-create');
              if (empSel) {
                if (defaultEmpresaId) empSel.value = defaultEmpresaId;
                else if (empSel.options.length > 0) empSel.selectedIndex = 0;
              }
              ['suc-nombre-sede', 'suc-codigo-centro', 'suc-provincia', 'suc-direccion', 'suc-telefono'].forEach(function(fid) {
                var el = document.getElementById(fid);
                if (el) el.value = '';
              });
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }

            function saseipOpenSucursalEditar(btn) {
              if (!btn) return;
              var d = btn.dataset || {};
              var form = document.getElementById('sucursal-modal-form');
              if (form) form.action = '/sucursales/editar';
              var idField = document.getElementById('sucursal-modal-id');
              if (idField) idField.value = d.id || '';
              var alertBox = document.getElementById('sucursal-editing-alert');
              var alertTxt = document.getElementById('sucursal-editing-alert-text');
              if (alertTxt) alertTxt.textContent = '%s ' + (d.nombre || '');
              if (alertBox) alertBox.style.display = 'flex';
              var titleEl = document.getElementById('sucursal-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('sucursal-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('sucursal-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-warning'; }
              var submitBtn = document.getElementById('sucursal-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-warning';
              }
              var empSel = document.getElementById('suc-empresa-create');
              if (empSel && d.empresaId) empSel.value = d.empresaId;
              var map = {
                'suc-nombre-sede': d.nombre || '',
                'suc-codigo-centro': d.codigo || '',
                'suc-provincia': d.provincia || '',
                'suc-direccion': d.direccion || '',
                'suc-telefono': d.telefono || ''
              };
              Object.keys(map).forEach(function(fid) {
                var el = document.getElementById(fid);
                if (el) el.value = map[fid];
              });
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            """.formatted(
                escapeJs(titleCreate),
                escapeJs(subCreate),
                escapeJs(badgeCreate),
                escapeJs(btnRegister),
                escapeJs(modalId),
                escapeJs(alertEditPrefix),
                escapeJs(titleEdit),
                escapeJs(subEdit),
                escapeJs(badgeEdit),
                escapeJs(btnSaveChanges),
                escapeJs(modalId)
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
