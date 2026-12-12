package io.jettra.saseip.web.flux;

import io.jettra.saseip.web.flux.dashboard.SaseipLayoutView;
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
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;
import io.jettra.saseip.web.i18n.SaseipMessages;
import io.jettra.saseip.web.security.PermissionContext;
import io.jettra.saseip.web.security.UserSession;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Vistas 100% JettraFlux para Técnicos (simplificado) y Normas ASTM / Tarifas,
 * con paginación, CRUD completo, confirmación con {@code JettraConfirmDialog},
 * impresión y exportación a XLS.
 */
@JettraPageSincronized(SyncType.ALL)
public final class TecnicosNormasFluxView {

    private static final String[][] CATEGORIAS = {
            {"CAPACIDAD_SOPORTE_SUELO", "Capacidad de Soporte de Suelo"},
            {"COMPRESION_BLOQUES_CILINDROS_VIGUETAS", "Compresión a bloques, cilindros y viguetas"},
            {"SUELO_SUBRASANTES_SUB_BASE_BASE", "Suelo, subrasantes, sub_base y base"},
            {"PERCOLACION", "Percolación"},
            {"CONCRETO", "Concreto"},
            {"MATERIALES", "Materiales"},
            {"AGRIMENSURA", "Agrimensura"},
            {"OTROS", "Otros"}
    };

    private TecnicosNormasFluxView() {
    }

    public static Widget buildTecnicos(List<Map<String, Object>> tecnicos,
                                       Map<String, Object> editingTecnico,
                                       String searchQuery,
                                       int page,
                                       int pageSize) {
        boolean canCreate = PermissionContext.canCreate("tecnicos");
        boolean canEdit = PermissionContext.canEdit("tecnicos");
        boolean canDelete = PermissionContext.canDelete("tecnicos");
        boolean isEditing = canEdit && editingTecnico != null && !str(editingTecnico.get("id")).isBlank();
        String editId = isEditing ? str(editingTecnico.get("id")) : "";
        String editCedula = isEditing ? str(editingTecnico.get("cedula")) : "";
        String editNombre = isEditing ? str(editingTecnico.get("nombreCompleto")) : "";
        String editCargo = isEditing ? str(editingTecnico.get("cargo")) : "";
        boolean editCond = isEditing && Boolean.TRUE.equals(editingTecnico.get("esConductor"));
        boolean editAyu = isEditing && Boolean.TRUE.equals(editingTecnico.get("esAyudante"));

        // ---- Diálogo Modal JettraFlux: Registro Simplificado / Edición de Técnicos (RF-07 Acción-3) ----
        String modalId = "tecnico-form-modal";
        String titleCreate = SaseipMessages.get("tecnicos.title.create");
        String titleEdit = SaseipMessages.get("tecnicos.title.edit");
        String subCreate = SaseipMessages.get("tecnicos.sub.create");
        String subEdit = SaseipMessages.get("tecnicos.sub.edit");
        String badgeCreate = SaseipMessages.get("sucursales.modal.badge.create");
        String badgeEdit = SaseipMessages.get("sucursales.modal.badge.edit");
        String btnSave = SaseipMessages.get("tecnicos.btn.save");
        String btnSaveChanges = SaseipMessages.get("common.btn.save_changes");
        String alertEditPrefix = SaseipMessages.format("tecnicos.editing.alert", "", "").replace("()", "").trim();

        InputHidden hiddenTecnicoId = InputHidden.of("tecnicoId", editId);
        hiddenTecnicoId.id("tecnico-modal-id");

        Alert editingAlert = SaseipFluxUi.modalEditingAlert(
                "tecnico-editing-alert",
                "tecnico-editing-alert-text",
                isEditing,
                isEditing ? SaseipMessages.format("tecnicos.editing.alert", editNombre, editCedula) : "");

        TextInput cedInput = SaseipFluxUi.textInputWithId("tec-ced", "cedula", "77012345", editCedula, true);
        Button btnFormat = SaseipFluxUi.actionButton(SaseipMessages.get("common.btn.format"), "formatCedulaInput('tec-ced')", "app-btn-secondary app-btn-sm");
        Div cedRow = Div.of(cedInput, btnFormat);
        cedRow.modifier(new Modifier().cssClass("input-row"));

        Div rolesBar = Div.of(
                SaseipFluxUi.checkboxOptionWithId("tec-es-conductor", "esConductor", "true", SaseipMessages.get("tecnicos.role.conductor"), editCond),
                SaseipFluxUi.checkboxOptionWithId("tec-es-ayudante", "esAyudante", "true", SaseipMessages.get("tecnicos.role.ayudante"), editAyu)
        );
        rolesBar.modifier(new Modifier().cssClass("radio-bar"));

        Row modalActions = SaseipFluxUi.modalActions(
                modalId, "tecnico-modal-submit", "tecnico-modal-cancel",
                isEditing, btnSave, "app-btn-primary", btnSaveChanges);

        Form form = Form.of(
                hiddenTecnicoId,
                editingAlert,
                SaseipFluxUi.field(SaseipMessages.get("tecnicos.field.cedula"), cedRow),
                SaseipFluxUi.field(SaseipMessages.get("tecnicos.field.nombre"),
                        SaseipFluxUi.textInputWithId("tec-nombre", "nombreCompleto",
                                SaseipMessages.get("tecnicos.field.nombre.placeholder"), editNombre, true)),
                SaseipFluxUi.field(SaseipMessages.get("tecnicos.field.cargo"),
                        SaseipFluxUi.textInputWithId("tec-cargo", "cargo",
                                SaseipMessages.get("tecnicos.field.cargo.placeholder"), editCargo, true)),
                SaseipFluxUi.formGroup(rolesBar),
                modalActions
        ).action(isEditing ? "/tecnicos/editar" : "/tecnicos").method("POST");
        form.id("tecnico-modal-form");

        JettraFluxModal tecnicoModal = JettraFluxModal.of(modalId)
                .header(SaseipFluxUi.modalHeader("👷", modalId,
                        "tecnico-modal-title", "tecnico-modal-badge", "tecnico-modal-subtitle",
                        isEditing ? titleEdit : titleCreate,
                        isEditing ? badgeEdit : badgeCreate,
                        isEditing ? subEdit : subCreate,
                        isEditing))
                .maxWidth("600px")
                .borderColor("rgba(139, 92, 246, 0.45)")
                .glowColor("rgba(139, 92, 246, 0.18)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .open(isEditing)
                .addBody(form);

        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        String qParam = (searchQuery != null && !searchQuery.isBlank())
                ? "?q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8) : "";

        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get("tecnicos.search.placeholder"))
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 0; flex: 1 1 160px;"))
                .build();

        Form searchForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.search"), "app-btn-secondary")
        ).action("/tecnicos").method("GET");
        searchForm.modifier(new Modifier().cssClass("input-row search-form-row"));

        List<Widget> tecToolbarBtns = new ArrayList<>();
        if (canCreate) {
            Button newBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.new"),
                    "saseipOpenTecnicoNuevo()",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nuevo-tecnico");
            tecToolbarBtns.add(newBtn);
        }
        tecToolbarBtns.add(SaseipFluxUi.linkButton("/tecnicos/imprimir" + qParam, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true));
        tecToolbarBtns.add(SaseipFluxUi.linkButton("/tecnicos/exportar-xls" + qParam, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false));

        Row exportActions = Row.of(tecToolbarBtns.toArray(new Widget[0]));
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(searchForm, exportActions);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div listHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin(SaseipMessages.get("tecnicos.list.title")),
                toolbar
        );
        listHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> t : tecnicos) {
            String tid = str(t.get("id"));
            String ced = str(t.get("cedula"));
            String nombre = str(t.get("nombreCompleto"));
            String cargo = str(t.get("cargo"));
            boolean cond = Boolean.TRUE.equals(t.get("esConductor"));
            boolean ayu = Boolean.TRUE.equals(t.get("esAyudante"));
            List<Widget> roleBadges = new ArrayList<>();
            if (cond) roleBadges.add(SaseipFluxUi.pill(SaseipMessages.get("tecnicos.badge.conductor"), "pill-primary"));
            if (ayu) roleBadges.add(SaseipFluxUi.pill(SaseipMessages.get("tecnicos.badge.ayudante"), "pill-success"));
            if (roleBadges.isEmpty()) roleBadges.add(SaseipFluxUi.mutedInline(SaseipMessages.get("tecnicos.badge.especialista")));

            Widget badgesRow = Row.of(roleBadges.toArray(new Widget[0]))
                    .modifier(new Modifier().style("display: flex; gap: 0.35rem; flex-wrap: wrap; align-items: center;"));

            List<Widget> rowBtns = new ArrayList<>();
            if (canEdit) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenTecnicoEditar(this)")
                        .attribute("data-id", SaseipLayoutView.esc(tid))
                        .attribute("data-cedula", SaseipLayoutView.esc(ced))
                        .attribute("data-nombre", SaseipLayoutView.esc(nombre))
                        .attribute("data-cargo", SaseipLayoutView.esc(cargo))
                        .attribute("data-conductor", String.valueOf(cond))
                        .attribute("data-ayudante", String.valueOf(ayu))
                        .cssClass("app-btn-primary app-btn-sm"));
                rowBtns.add(editBtn);
            }
            if (canDelete) {
                rowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-tecnico", tid, nombre + " (" + ced + ")"));
            }
            if (rowBtns.isEmpty()) {
                rowBtns.add(SaseipFluxUi.mutedInline("—"));
            }

            Widget actionsCell = Row.of(rowBtns.toArray(new Widget[0]))
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            rows.add(List.of(
                    SaseipFluxUi.monoBold(ced),
                    SaseipFluxUi.bold(nombre),
                    Text.of(cargo),
                    badgesRow,
                    actionsCell
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (searchQuery != null && !searchQuery.isBlank()) {
            preserved.put("q", searchQuery);
        }

        Widget tableCard = SaseipFluxUi.card(
                listHeader,
                SaseipFluxUi.paginatedDatatable(
                        "tecnicos-datatable",
                        List.of(
                                SaseipMessages.get("tecnicos.col.cedula"),
                                SaseipMessages.get("tecnicos.col.nombre"),
                                SaseipMessages.get("tecnicos.col.cargo"),
                                SaseipMessages.get("tecnicos.col.rol"),
                                SaseipMessages.get("tecnicos.col.acciones")),
                        rows,
                        page,
                        pageSize,
                        "/tecnicos",
                        preserved,
                        SaseipMessages.get("tecnicos.item.label"))
        );

        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-tecnico",
                SaseipMessages.get("tecnicos.confirm.delete.title"),
                SaseipMessages.get("tecnicos.confirm.delete.msg"),
                SaseipMessages.get("tecnicos.confirm.delete.target"),
                "/tecnicos/eliminar",
                "tecnicoId");

        RawScript modalScript = RawScript.of(buildTecnicoModalScript(
                modalId, titleCreate, titleEdit, subCreate, subEdit,
                badgeCreate, badgeEdit, btnSave, btnSaveChanges, alertEditPrefix));

        List<Widget> out = new ArrayList<>();
        out.add(tableCard);
        if (canCreate || canEdit) {
            out.add(tecnicoModal);
            out.add(modalScript);
        }
        if (canDelete) {
            out.add(deleteDialog);
        }
        return Div.of(out.toArray(new Widget[0]));
    }

    private static String buildTecnicoModalScript(String modalId,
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
            function saseipOpenTecnicoNuevo() {
              var form = document.getElementById('tecnico-modal-form');
              if (form) form.action = '/tecnicos';
              var idField = document.getElementById('tecnico-modal-id');
              if (idField) idField.value = '';
              var alertBox = document.getElementById('tecnico-editing-alert');
              if (alertBox) alertBox.style.display = 'none';
              var titleEl = document.getElementById('tecnico-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('tecnico-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('tecnico-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-primary'; }
              var submitBtn = document.getElementById('tecnico-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-primary';
              }
              ['tec-ced', 'tec-nombre', 'tec-cargo'].forEach(function(fid) {
                var el = document.getElementById(fid);
                if (el) el.value = '';
              });
              var c1 = document.getElementById('tec-es-conductor'); if (c1) c1.checked = false;
              var c2 = document.getElementById('tec-es-ayudante'); if (c2) c2.checked = false;
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }

            function saseipOpenTecnicoEditar(btn) {
              if (!btn) return;
              var d = btn.dataset || {};
              var form = document.getElementById('tecnico-modal-form');
              if (form) form.action = '/tecnicos/editar';
              var idField = document.getElementById('tecnico-modal-id');
              if (idField) idField.value = d.id || '';
              var alertBox = document.getElementById('tecnico-editing-alert');
              var alertTxt = document.getElementById('tecnico-editing-alert-text');
              if (alertTxt) alertTxt.textContent = '%s ' + (d.nombre || '') + (d.cedula ? ' (' + d.cedula + ')' : '');
              if (alertBox) alertBox.style.display = 'flex';
              var titleEl = document.getElementById('tecnico-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('tecnico-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('tecnico-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-warning'; }
              var submitBtn = document.getElementById('tecnico-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-warning';
              }
              var ced = document.getElementById('tec-ced'); if (ced) ced.value = d.cedula || '';
              var nom = document.getElementById('tec-nombre'); if (nom) nom.value = d.nombre || '';
              var car = document.getElementById('tec-cargo'); if (car) car.value = d.cargo || '';
              var c1 = document.getElementById('tec-es-conductor'); if (c1) c1.checked = d.conductor === 'true';
              var c2 = document.getElementById('tec-es-ayudante'); if (c2) c2.checked = d.ayudante === 'true';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            """.formatted(
                escapeJs(titleCreate), escapeJs(subCreate), escapeJs(badgeCreate), escapeJs(btnSave), escapeJs(modalId),
                escapeJs(alertEditPrefix), escapeJs(titleEdit), escapeJs(subEdit), escapeJs(badgeEdit), escapeJs(btnSaveChanges), escapeJs(modalId)
        );
    }

    private static String escapeJs(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\r", " ")
                .replace("\n", " ");
    }

    public static Widget buildNormas(List<Map<String, Object>> normas,
                                     List<Map<String, Object>> categorias,
                                     List<Map<String, Object>> clausulas,
                                     UserSession session,
                                     Map<String, Object> editingNorma,
                                     String selectedCategoria,
                                     String searchQuery,
                                     int page,
                                     int pageSize) {
        List<String[]> categoriaOptions = resolveCategoriaOptions(categorias);
        boolean isEditing = editingNorma != null && !str(editingNorma.get("id")).isBlank();
        String editId = isEditing ? str(editingNorma.get("id")) : "";
        String defaultCat = categoriaOptions.isEmpty() ? CATEGORIAS[0][0] : categoriaOptions.get(0)[0];
        String editCat = isEditing ? str(editingNorma.get("categoria")) : defaultCat;
        String editCod = isEditing ? str(editingNorma.get("codigoNorma")) : "";
        String editDesc = isEditing ? str(editingNorma.get("descripcion")) : "";
        String editPrecio = isEditing && editingNorma.get("precioUnitario") != null
                ? String.valueOf(editingNorma.get("precioUnitario")) : "50.00";

        // ---- Diálogo Modal JettraFlux: Mantenimiento de Normas y Tarifas (RF-15 Acción-1) ----
        String modalId = "norma-form-modal";
        String titleCreate = SaseipMessages.get("normas.title.create");
        String titleEdit = SaseipMessages.get("normas.title.edit");
        String subCreate = SaseipMessages.get("normas.sub.create");
        String subEdit = SaseipMessages.get("normas.sub.edit");
        String badgeCreate = SaseipMessages.get("sucursales.modal.badge.create");
        String badgeEdit = SaseipMessages.get("sucursales.modal.badge.edit");
        String btnSave = SaseipMessages.get("normas.btn.save");
        String btnSaveChanges = SaseipMessages.get("common.btn.save_changes");
        String alertEditPrefix = SaseipMessages.format("normas.editing.alert", "").trim();

        boolean canCreate = PermissionContext.isEnforced() ? PermissionContext.canCreate("normas") : session.isAdminOrLabChef();
        boolean canEdit = PermissionContext.isEnforced() ? PermissionContext.canEdit("normas") : session.isAdminOrLabChef();
        boolean canDelete = PermissionContext.isEnforced() ? PermissionContext.canDelete("normas") : session.isAdminOrLabChef();
        Widget modalBody;
        if (canCreate || canEdit) {
            InputHidden hiddenNormaId = InputHidden.of("normaId", editId);
            hiddenNormaId.id("norma-modal-id");

            Alert editingAlert = SaseipFluxUi.modalEditingAlert(
                    "norma-editing-alert",
                    "norma-editing-alert-text",
                    isEditing,
                    isEditing ? SaseipMessages.format("normas.editing.alert", editCod) : "");

            JettraFluxSelect catSelect = SaseipFluxUi.select("norma-cat", "categoria");
            boolean matchedCat = false;
            for (String[] c : categoriaOptions) {
                boolean selected = c[0].equalsIgnoreCase(editCat);
                if (selected) matchedCat = true;
                catSelect.addOption(c[0], c[1], selected);
            }
            if (isEditing && !editCat.isBlank() && !matchedCat) {
                catSelect.addOption(editCat, editCat, true);
            }

            Div rowCodPrecio = Div.of(
                    SaseipFluxUi.field(SaseipMessages.get("normas.field.codigo"),
                            SaseipFluxUi.textInputWithId("norma-codigo", "codigoNorma", "ASTM D1586", editCod, true)),
                    SaseipFluxUi.field(SaseipMessages.get("normas.field.precio"),
                            SaseipFluxUi.numberInput("norma-precio", "precioUnitario", "50.00", editPrecio, "0", null, "0.01", true, "mono"))
            );
            rowCodPrecio.modifier(new Modifier().cssClass("saseip-grid-2"));

            Row modalActions = SaseipFluxUi.modalActions(
                    modalId, "norma-modal-submit", "norma-modal-cancel",
                    isEditing, btnSave, "app-btn-primary", btnSaveChanges);

            Form form = Form.of(
                    hiddenNormaId,
                    editingAlert,
                    SaseipFluxUi.field(SaseipMessages.get("normas.field.categoria"), catSelect),
                    rowCodPrecio,
                    SaseipFluxUi.field(SaseipMessages.get("normas.field.descripcion"),
                            SaseipFluxUi.textInputWithId("norma-descripcion", "descripcion", "", editDesc, true)),
                    modalActions
            ).action(isEditing ? "/normas/editar" : "/normas").method("POST");
            form.id("norma-modal-form");
            modalBody = form;
        } else {
            Button closeBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.cancel"),
                    "JettraFluxModal.close('" + modalId + "')",
                    "app-btn-secondary");
            Row closeRow = Row.of(closeBtn);
            closeRow.modifier(new Modifier().style("display: flex; justify-content: flex-end; margin-top: 1rem;"));
            modalBody = Column.of(
                    SaseipFluxUi.infoAlert(SaseipMessages.get("normas.restricted.notice")),
                    closeRow
            ).modifier(new Modifier().style("display: flex; flex-direction: column; gap: 0.75rem;"));
        }

        JettraFluxModal normaModal = JettraFluxModal.of(modalId)
                .header(SaseipFluxUi.modalHeader("📐", modalId,
                        "norma-modal-title", "norma-modal-badge", "norma-modal-subtitle",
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
                .addBody(modalBody);

        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);

        List<String> exportQueryPairs = new ArrayList<>();
        if (selectedCategoria != null && !selectedCategoria.isBlank()) {
            exportQueryPairs.add("categoria=" + URLEncoder.encode(selectedCategoria, StandardCharsets.UTF_8));
        }
        if (searchQuery != null && !searchQuery.isBlank()) {
            exportQueryPairs.add("q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8));
        }
        String exportQuery = exportQueryPairs.isEmpty() ? "" : "?" + String.join("&", exportQueryPairs);

        JettraFluxSelect filterCatSelect = SaseipFluxUi.selectCompact("categoria", "min-width: 170px; width: auto;")
                .onChange("this.form.submit()");
        filterCatSelect.addOption("", SaseipMessages.get("normas.filter.all_cats"), selectedCategoria == null || selectedCategoria.isBlank());
        for (String[] c : categoriaOptions) {
            filterCatSelect.addOption(c[0], c[1], c[0].equalsIgnoreCase(selectedCategoria));
        }

        TextInput filterSearchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get("normas.search.placeholder"))
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 130px; flex: 1 1 130px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("page", "1"),
                InputHidden.of("size", String.valueOf(safeSize)),
                filterCatSelect,
                filterSearchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.filter"), "app-btn-secondary")
        ).action("/normas").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row search-form-row").style("flex-wrap: wrap;"));

        List<Widget> nrmToolbarBtns = new ArrayList<>();
        if (canCreate) {
            Button newBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.new"),
                    "saseipOpenNormaNuevo()",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nueva-norma");
            nrmToolbarBtns.add(newBtn);
        }
        nrmToolbarBtns.add(SaseipFluxUi.linkButton("/normas/imprimir" + exportQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true));
        nrmToolbarBtns.add(SaseipFluxUi.linkButton("/normas/exportar-xls" + exportQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false));

        Row exportActions = Row.of(nrmToolbarBtns.toArray(new Widget[0]));
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(filterForm, exportActions);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div catalogHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin(SaseipMessages.get("normas.catalog.title")),
                toolbar
        );
        catalogHeader.modifier(new Modifier().cssClass("section-header-bar"));

        Map<String, String> catDescMap = new LinkedHashMap<>();
        for (String[] c : categoriaOptions) {
            catDescMap.put(c[0], c[1]);
        }

        List<List<Widget>> normaRows = new ArrayList<>();
        for (Map<String, Object> n : normas) {
            String nid = str(n.get("id"));
            String catCode = str(n.get("categoria"));
            String catLabel = str(n.get("categoriaDescripcion"));
            if (catLabel.isBlank()) {
                catLabel = catDescMap.getOrDefault(catCode, catCode);
            }
            String cod = str(n.get("codigoNorma"));
            String desc = str(n.get("descripcion"));
            String precio = n.get("precioUnitario") != null ? String.valueOf(n.get("precioUnitario")) : "0.00";

            List<Widget> rowBtns = new ArrayList<>();
            if (canEdit) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenNormaEditar(this)")
                        .attribute("data-id", SaseipLayoutView.esc(nid))
                        .attribute("data-categoria", SaseipLayoutView.esc(catCode))
                        .attribute("data-codigo", SaseipLayoutView.esc(cod))
                        .attribute("data-descripcion", SaseipLayoutView.esc(desc))
                        .attribute("data-precio", SaseipLayoutView.esc(precio))
                        .cssClass("app-btn-primary app-btn-sm"));
                rowBtns.add(editBtn);
            }
            if (canDelete) {
                rowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-norma", nid, cod + " — " + desc));
            }
            if (rowBtns.isEmpty()) {
                rowBtns.add(SaseipFluxUi.mutedInline("—"));
            }
            Widget actionsCell = Row.of(rowBtns.toArray(new Widget[0]))
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            normaRows.add(List.of(
                    SaseipFluxUi.monoBold(cod),
                    SaseipFluxUi.pill(catLabel, "pill-primary"),
                    Text.of(desc),
                    Div.of(SaseipFluxUi.monoColored(SaseipLayoutView.money(n.get("precioUnitario")), "var(--success)"))
                            .modifier(new Modifier().cssClass("text-right")),
                    actionsCell
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (selectedCategoria != null && !selectedCategoria.isBlank()) {
            preserved.put("categoria", selectedCategoria);
        }
        if (searchQuery != null && !searchQuery.isBlank()) {
            preserved.put("q", searchQuery);
        }

        Widget catalogCard = SaseipFluxUi.card(
                catalogHeader,
                SaseipFluxUi.paginatedDatatable(
                        "normas-datatable",
                        List.of(
                                SaseipMessages.get("normas.col.norma"),
                                SaseipMessages.get("normas.col.categoria"),
                                SaseipMessages.get("normas.col.descripcion"),
                                SaseipMessages.get("normas.col.tarifa"),
                                SaseipMessages.get("normas.col.acciones")),
                        normaRows,
                        page,
                        pageSize,
                        "/normas",
                        preserved,
                        SaseipMessages.get("normas.item.label"))
        );

        List<Widget> clauseItems = new ArrayList<>();
        for (Map<String, Object> cl : clausulas) {
            boolean gen = Boolean.TRUE.equals(cl.get("esGeneral"));
            Widget badge = gen
                    ? SaseipFluxUi.pill(SaseipMessages.get("normas.clausulas.general"), "pill-success")
                    : SaseipFluxUi.pill(SaseipMessages.format("normas.clausulas.especifica", str(cl.get("categoriaAsociada"))), "pill-warning");

            Div item = Div.of(
                    Span.of("#" + str(cl.get("orden")) + " ").modifier(new Modifier().style("color: var(--primary); font-weight: 800;")),
                    badge,
                    Span.of(" " + str(cl.get("texto")))
            );
            item.modifier(new Modifier().style(
                    "font-size: 0.78rem; padding: 0.45rem 0; border-bottom: 1px solid var(--border-subtle); line-height: 1.45;"));
            clauseItems.add(item);
        }

        Div clausesBox = Div.of(clauseItems.toArray(new Widget[0]));
        clausesBox.modifier(new Modifier().style("max-height: 290px; overflow-y: auto; display: flex; flex-direction: column;"));

        Widget clausesCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(SaseipMessages.get("normas.clausulas.title")),
                clausesBox
        );

        Widget mainCol = Column.of(catalogCard, clausesCard)
                .modifier(new Modifier().style("display: flex; flex-direction: column; gap: 1rem;"));

        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-norma",
                SaseipMessages.get("normas.confirm.delete.title"),
                SaseipMessages.get("normas.confirm.delete.msg"),
                SaseipMessages.get("normas.confirm.delete.target"),
                "/normas/eliminar",
                "normaId");

        RawScript modalScript = RawScript.of(buildNormaModalScript(
                modalId, defaultCat, titleCreate, titleEdit, subCreate, subEdit,
                badgeCreate, badgeEdit, btnSave, btnSaveChanges, alertEditPrefix));

        return Div.of(mainCol, normaModal, deleteDialog, modalScript);
    }

    private static List<String[]> resolveCategoriaOptions(List<Map<String, Object>> categorias) {
        List<String[]> out = new ArrayList<>();
        if (categorias != null && !categorias.isEmpty()) {
            for (Map<String, Object> c : categorias) {
                if (c == null) continue;
                String cod = str(c.get("codigo"));
                String desc = str(c.get("descripcion"));
                if (!cod.isBlank()) {
                    out.add(new String[]{cod, desc.isBlank() ? cod : desc});
                }
            }
        }
        if (out.isEmpty()) {
            for (String[] def : CATEGORIAS) {
                out.add(def);
            }
        }
        return out;
    }

    private static String buildNormaModalScript(String modalId,
                                                String defaultCat,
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
            function saseipOpenNormaNuevo() {
              var form = document.getElementById('norma-modal-form');
              if (form) form.action = '/normas';
              var idField = document.getElementById('norma-modal-id');
              if (idField) idField.value = '';
              var alertBox = document.getElementById('norma-editing-alert');
              if (alertBox) alertBox.style.display = 'none';
              var titleEl = document.getElementById('norma-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('norma-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('norma-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-primary'; }
              var submitBtn = document.getElementById('norma-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-primary';
              }
              var cat = document.getElementById('norma-cat');
              if (cat) cat.value = '%s';
              var cod = document.getElementById('norma-codigo');
              if (cod) cod.value = '';
              var pre = document.getElementById('norma-precio');
              if (pre) pre.value = '50.00';
              var des = document.getElementById('norma-descripcion');
              if (des) des.value = '';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }

            function saseipOpenNormaEditar(btn) {
              if (!btn) return;
              var d = btn.dataset || {};
              var form = document.getElementById('norma-modal-form');
              if (form) form.action = '/normas/editar';
              var idField = document.getElementById('norma-modal-id');
              if (idField) idField.value = d.id || '';
              var alertBox = document.getElementById('norma-editing-alert');
              var alertTxt = document.getElementById('norma-editing-alert-text');
              if (alertTxt) alertTxt.textContent = '%s ' + (d.codigo || '');
              if (alertBox) alertBox.style.display = 'flex';
              var titleEl = document.getElementById('norma-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('norma-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('norma-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-warning'; }
              var submitBtn = document.getElementById('norma-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-warning';
              }
              var cat = document.getElementById('norma-cat');
              if (cat && d.categoria) {
                var found = false;
                for (var i = 0; i < cat.options.length; i++) {
                  if (cat.options[i].value === d.categoria) { found = true; break; }
                }
                if (!found) {
                  var opt = document.createElement('option');
                  opt.value = d.categoria;
                  opt.textContent = d.categoria;
                  cat.appendChild(opt);
                }
                cat.value = d.categoria;
              }
              var cod = document.getElementById('norma-codigo'); if (cod) cod.value = d.codigo || '';
              var pre = document.getElementById('norma-precio'); if (pre) pre.value = d.precio || '0.00';
              var des = document.getElementById('norma-descripcion'); if (des) des.value = d.descripcion || '';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            """.formatted(
                escapeJs(titleCreate), escapeJs(subCreate), escapeJs(badgeCreate), escapeJs(btnSave),
                escapeJs(defaultCat), escapeJs(modalId),
                escapeJs(alertEditPrefix), escapeJs(titleEdit), escapeJs(subEdit), escapeJs(badgeEdit),
                escapeJs(btnSaveChanges), escapeJs(modalId)
        );
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
