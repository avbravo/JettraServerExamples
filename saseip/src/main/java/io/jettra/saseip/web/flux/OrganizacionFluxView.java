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
import io.jettra.flux.widgets.PasswordField;
import io.jettra.flux.widgets.RawScript;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;
import io.jettra.json.JettraJson;
import io.jettra.saseip.web.flux.dashboard.SaseipLayoutView;
import io.jettra.saseip.web.i18n.SaseipMessages;
import io.jettra.saseip.web.security.PermissionContext;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Vistas CRUD 100% JettraFlux para la Estructura Institucional y Seguridad de SASEIP (RF-22):
 * <ul>
 *   <li>{@code /institutions}: Administración de Instituciones (ej. UTP)</li>
 *   <li>{@code /campus}: Administración de Campus / Sedes por Institución (ej. Azuero, Veraguas)</li>
 *   <li>{@code /departaments}: Administración de Departamentos por Campus (ej. LSEMA, TALLER DE PRODUCCION, FATLAB)</li>
 *   <li>{@code /usuarios}: Administración de Usuarios, Roles y asignación Multi-Campus / Multi-Departamento</li>
 * </ul>
 */
@JettraPageSincronized(SyncType.ALL)
public final class OrganizacionFluxView {

    private static final JettraJson JSON = new JettraJson();
    private static final List<String> SYSTEM_ROLES = List.of(
            "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA", "VISITANTE");

    private OrganizacionFluxView() {
    }

    // =========================================================================
    // 1. INSTITUTIONS (/institutions)
    // =========================================================================

    public static Widget buildInstitutions(List<Map<String, Object>> institutions,
                                           Map<String, Object> editingInst,
                                           String searchQuery,
                                           int page,
                                           int pageSize) {
        boolean isEditing = editingInst != null && !str(editingInst.get("id")).isBlank();
        String editId = isEditing ? str(editingInst.get("id")) : "";
        String editCode = isEditing ? str(editingInst.get("code")) : "";
        String editName = isEditing ? str(editingInst.get("name")) : "";
        String editRuc = isEditing ? str(editingInst.get("ruc")) : "";
        String editDv = isEditing ? str(editingInst.get("dv")) : "0";
        String editAddress = isEditing ? str(editingInst.get("address")) : "";
        boolean editActive = !isEditing || isTruthy(editingInst.get("active"));

        String modalId = "institution-form-modal";
        InputHidden hiddenId = InputHidden.of("institutionId", editId);
        hiddenId.id("inst-modal-id");

        Alert editingAlert = SaseipFluxUi.modalEditingAlert(
                "inst-editing-alert", "inst-editing-alert-text", isEditing,
                isEditing ? "✏️ Editando institución: " + editName : "");

        Div row1 = Div.of(
                SaseipFluxUi.field("Código *", SaseipFluxUi.textInputWithId("inst-code", "code", "Ej. UTP", editCode, true)),
                SaseipFluxUi.field("Nombre de la Institución *", SaseipFluxUi.textInputWithId("inst-name", "name", "Ej. Universidad Tecnológica de Panamá", editName, true))
        );
        row1.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div row2 = Div.of(
                SaseipFluxUi.field("RUC", SaseipFluxUi.textInputWithId("inst-ruc", "ruc", "Ej. 8-NT-1-12515", editRuc, false)),
                SaseipFluxUi.field("DV", SaseipFluxUi.textInputWithId("inst-dv", "dv", "0", editDv, false))
        );
        row2.modifier(new Modifier().cssClass("saseip-grid-2"));

        JettraFluxSelect activeSelect = SaseipFluxUi.select("inst-active", "active")
                .addOption("true", "Activo", editActive)
                .addOption("false", "Inactivo", !editActive);

        Row modalActions = SaseipFluxUi.modalActions(
                modalId, "inst-modal-submit", "inst-modal-cancel",
                isEditing, "💾 Registrar Institución", "app-btn-primary", SaseipMessages.get("common.btn.save_changes"));

        Form form = Form.of(
                hiddenId, editingAlert, row1, row2,
                SaseipFluxUi.field("Dirección Sede Central", SaseipFluxUi.textInputWithId("inst-address", "address", "Dirección física...", editAddress, false)),
                SaseipFluxUi.field("Estado", activeSelect),
                modalActions
        ).action(isEditing ? "/institutions/editar" : "/institutions").method("POST");
        form.id("inst-modal-form");

        JettraFluxModal modal = JettraFluxModal.of(modalId)
                .header(SaseipFluxUi.modalHeader("🏛️", modalId,
                        "inst-modal-title", "inst-modal-badge", "inst-modal-subtitle",
                        isEditing ? "Editar Institución" : "Registro de Institución",
                        isEditing ? "Edición" : "Nuevo",
                        "Administre las instituciones base de la jerarquía Institution → Campus → Departament.",
                        isEditing))
                .maxWidth("640px")
                .borderColor("rgba(139, 92, 246, 0.45)")
                .glowColor("rgba(139, 92, 246, 0.18)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .open(isEditing)
                .addBody(form);

        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        TextInput searchInput = TextInput.builder()
                .name("q").placeholder("Buscar código, nombre o RUC...")
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 160px; flex: 1 1 160px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("page", "1"), InputHidden.of("size", String.valueOf(safeSize)),
                searchInput, SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.search"), "app-btn-secondary")
        ).action("/institutions").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row search-form-row"));

        boolean canCreateInst = PermissionContext.canCreate("institutions");
        boolean canEditInst = PermissionContext.canEdit("institutions");
        boolean canDeleteInst = PermissionContext.canDelete("institutions");
        boolean canReadCampuses = PermissionContext.canRead("campus");

        List<Widget> instHeaderRight = new ArrayList<>();
        instHeaderRight.add(filterForm);
        if (canCreateInst) {
            Button newBtn = SaseipFluxUi.actionButton(SaseipMessages.get("common.btn.new"), "saseipOpenInstNuevo()", "app-btn-primary app-btn-sm");
            newBtn.id("btn-nueva-institution");
            instHeaderRight.add(newBtn);
        }

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin("Catálogo de Instituciones"),
                Row.of(instHeaderRight.toArray(new Widget[0])).modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"))
        );
        dirHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> inst : institutions) {
            String id = str(inst.get("id"));
            String code = str(inst.get("code"));
            String name = str(inst.get("name"));
            String ruc = str(inst.get("ruc"));
            String dv = str(inst.get("dv"));
            String address = str(inst.get("address"));
            boolean active = isTruthy(inst.get("active"));

            List<Widget> instRowBtns = new ArrayList<>();
            if (canReadCampuses) {
                instRowBtns.add(SaseipFluxUi.linkButton("/campus?institutionId=" + enc(id), "🏫 Campus", "app-btn-secondary app-btn-sm", false));
            }
            if (canEditInst) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenInstEditar(this)")
                        .attribute("data-id", SaseipLayoutView.esc(id))
                        .attribute("data-code", SaseipLayoutView.esc(code))
                        .attribute("data-name", SaseipLayoutView.esc(name))
                        .attribute("data-ruc", SaseipLayoutView.esc(ruc))
                        .attribute("data-dv", SaseipLayoutView.esc(dv))
                        .attribute("data-address", SaseipLayoutView.esc(address))
                        .attribute("data-active", String.valueOf(active))
                        .cssClass("app-btn-primary app-btn-sm"));
                instRowBtns.add(editBtn);
            }
            if (canDeleteInst) {
                instRowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-institution", id, code + " — " + name));
            }
            if (instRowBtns.isEmpty()) instRowBtns.add(SaseipFluxUi.mutedInline("—"));

            rows.add(List.of(
                    SaseipFluxUi.monoBold(code),
                    SaseipFluxUi.bold(name),
                    SaseipFluxUi.mutedInline(ruc.isBlank() ? "—" : ruc + " DV " + dv),
                    SaseipFluxUi.mutedInline(address.isBlank() ? "—" : address),
                    SaseipFluxUi.pill(active ? "Activo" : "Inactivo", active ? "pill-success" : "pill-danger"),
                    Row.of(instRowBtns.toArray(new Widget[0])).modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"))
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (searchQuery != null && !searchQuery.isBlank()) preserved.put("q", searchQuery);

        Widget dirCard = SaseipFluxUi.card(
                dirHeader,
                SaseipFluxUi.paginatedDatatable("institutions-datatable",
                        List.of("Código", "Institución", "RUC / DV", "Dirección", "Estado", "Acciones"),
                        rows, page, safeSize, "/institutions", preserved, "instituciones")
        );

        Widget confirmDelete = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-institution", "Confirmar Eliminación de Institución",
                "¿Desea eliminar esta institución? Solo puede eliminarse si no tiene campus asociados.",
                "Institución a eliminar:", "/institutions/eliminar", "institutionId");

        RawScript script = RawScript.of(
                "function saseipOpenInstNuevo() {\n"
                + "  var f = document.getElementById('inst-modal-form');\n"
                + "  if (f) { f.action = '/institutions'; f.reset(); }\n"
                + "  document.getElementById('inst-modal-id').value = '';\n"
                + "  document.getElementById('inst-dv').value = '0';\n"
                + "  document.getElementById('inst-active').value = 'true';\n"
                + "  document.getElementById('inst-modal-title').textContent = 'Registro de Institución';\n"
                + "  var b = document.getElementById('inst-modal-badge'); if (b) { b.textContent = 'Nuevo'; b.className = 'pill pill-primary'; }\n"
                + "  document.getElementById('inst-editing-alert').style.display = 'none';\n"
                + "  document.getElementById('inst-modal-submit').textContent = '💾 Registrar Institución';\n"
                + "  JettraFluxModal.open('" + modalId + "');\n"
                + "}\n"
                + "function saseipOpenInstEditar(btn) {\n"
                + "  var f = document.getElementById('inst-modal-form'); if (f) f.action = '/institutions/editar';\n"
                + "  document.getElementById('inst-modal-id').value = btn.getAttribute('data-id') || '';\n"
                + "  document.getElementById('inst-code').value = btn.getAttribute('data-code') || '';\n"
                + "  document.getElementById('inst-name').value = btn.getAttribute('data-name') || '';\n"
                + "  document.getElementById('inst-ruc').value = btn.getAttribute('data-ruc') || '';\n"
                + "  document.getElementById('inst-dv').value = btn.getAttribute('data-dv') || '0';\n"
                + "  document.getElementById('inst-address').value = btn.getAttribute('data-address') || '';\n"
                + "  document.getElementById('inst-active').value = btn.getAttribute('data-active') || 'true';\n"
                + "  document.getElementById('inst-modal-title').textContent = 'Editar Institución';\n"
                + "  var b = document.getElementById('inst-modal-badge'); if (b) { b.textContent = 'Edición'; b.className = 'pill pill-warning'; }\n"
                + "  document.getElementById('inst-editing-alert').style.display = 'flex';\n"
                + "  document.getElementById('inst-editing-alert-text').textContent = '✏️ Editando institución: ' + (btn.getAttribute('data-name') || '');\n"
                + "  document.getElementById('inst-modal-submit').textContent = '" + escapeJs(SaseipMessages.get("common.btn.save_changes")) + "';\n"
                + "  JettraFluxModal.open('" + modalId + "');\n"
                + "}\n"
        );

        return Column.of(dirCard, modal, confirmDelete, script)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column;"));
    }

    // =========================================================================
    // 2. CAMPUS (/campus)
    // =========================================================================

    public static Widget buildCampuses(List<Map<String, Object>> institutions,
                                       List<Map<String, Object>> campuses,
                                       String selectedInstitutionId,
                                       Map<String, Object> editingCampus,
                                       String searchQuery,
                                       int page,
                                       int pageSize) {
        boolean isEditing = editingCampus != null && !str(editingCampus.get("id")).isBlank();
        String editId = isEditing ? str(editingCampus.get("id")) : "";
        String editInstId = isEditing ? str(editingCampus.get("institutionId"))
                : (selectedInstitutionId != null ? selectedInstitutionId : "");
        String editCode = isEditing ? str(editingCampus.get("code")) : "";
        String editName = isEditing ? str(editingCampus.get("name")) : "";
        String editProvince = isEditing ? str(editingCampus.get("province")) : "";
        String editAddress = isEditing ? str(editingCampus.get("address")) : "";
        String editPhone = isEditing ? str(editingCampus.get("phone")) : "";
        boolean editActive = !isEditing || isTruthy(editingCampus.get("active"));

        Map<String, String> instNames = new LinkedHashMap<>();
        JettraFluxSelect modalInstSelect = SaseipFluxUi.select("camp-inst", "institutionId").required(true);
        JettraFluxSelect filterInstSelect = SaseipFluxUi.selectCompact("institutionId", "min-width: 190px; width: auto;")
                .onChange("this.form.submit()");
        filterInstSelect.addOption("", "Todas las instituciones", selectedInstitutionId == null || selectedInstitutionId.isBlank());

        for (Map<String, Object> inst : institutions) {
            String iid = str(inst.get("id"));
            String label = str(inst.get("code")) + " — " + str(inst.get("name"));
            instNames.put(iid, label);
            modalInstSelect.addOption(iid, label, iid.equalsIgnoreCase(editInstId));
            filterInstSelect.addOption(iid, label, iid.equalsIgnoreCase(selectedInstitutionId));
        }

        String modalId = "campus-form-modal";
        InputHidden hiddenId = InputHidden.of("campusId", editId);
        hiddenId.id("camp-modal-id");

        Alert editingAlert = SaseipFluxUi.modalEditingAlert(
                "camp-editing-alert", "camp-editing-alert-text", isEditing,
                isEditing ? "✏️ Editando campus: " + editName : "");

        Div row1 = Div.of(
                SaseipFluxUi.field("Código *", SaseipFluxUi.textInputWithId("camp-code", "code", "Ej. AZUERO", editCode, true)),
                SaseipFluxUi.field("Nombre del Campus *", SaseipFluxUi.textInputWithId("camp-name", "name", "Ej. Azuero", editName, true))
        );
        row1.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div row2 = Div.of(
                SaseipFluxUi.field("Provincia", SaseipFluxUi.textInputWithId("camp-province", "province", "Ej. Los Santos", editProvince, false)),
                SaseipFluxUi.field("Teléfono", SaseipFluxUi.textInputWithId("camp-phone", "phone", "Ej. 926-0560", editPhone, false))
        );
        row2.modifier(new Modifier().cssClass("saseip-grid-2"));

        JettraFluxSelect activeSelect = SaseipFluxUi.select("camp-active", "active")
                .addOption("true", "Activo", editActive)
                .addOption("false", "Inactivo", !editActive);

        Row modalActions = SaseipFluxUi.modalActions(
                modalId, "camp-modal-submit", "camp-modal-cancel",
                isEditing, "💾 Registrar Campus", "app-btn-primary", SaseipMessages.get("common.btn.save_changes"));

        Form form = Form.of(
                hiddenId, editingAlert,
                SaseipFluxUi.field("Institución Asociada *", modalInstSelect),
                row1, row2,
                SaseipFluxUi.field("Dirección", SaseipFluxUi.textInputWithId("camp-address", "address", "Dirección física del campus...", editAddress, false)),
                SaseipFluxUi.field("Estado", activeSelect),
                modalActions
        ).action(isEditing ? "/campus/editar" : "/campus").method("POST");
        form.id("camp-modal-form");

        JettraFluxModal modal = JettraFluxModal.of(modalId)
                .header(SaseipFluxUi.modalHeader("🏫", modalId,
                        "camp-modal-title", "camp-modal-badge", "camp-modal-subtitle",
                        isEditing ? "Editar Campus" : "Registro de Campus",
                        isEditing ? "Edición" : "Nuevo",
                        "Cada campus pertenece a una institución (ej. UTP → Azuero, Veraguas).",
                        isEditing))
                .maxWidth("640px")
                .borderColor("rgba(139, 92, 246, 0.45)")
                .glowColor("rgba(139, 92, 246, 0.18)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .open(isEditing)
                .addBody(form);

        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        TextInput searchInput = TextInput.builder()
                .name("q").placeholder("Buscar código, campus o provincia...")
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 150px; flex: 1 1 150px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("page", "1"), InputHidden.of("size", String.valueOf(safeSize)),
                filterInstSelect, searchInput, SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.search"), "app-btn-secondary")
        ).action("/campus").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row search-form-row").style("flex-wrap: wrap;"));

        boolean canCreateCamp = PermissionContext.canCreate("campus");
        boolean canEditCamp = PermissionContext.canEdit("campus");
        boolean canDeleteCamp = PermissionContext.canDelete("campus");
        boolean canReadDepts = PermissionContext.canRead("departaments");

        String defInst = escapeJs(selectedInstitutionId != null ? selectedInstitutionId : "");
        List<Widget> campHeaderRight = new ArrayList<>();
        campHeaderRight.add(filterForm);
        if (canCreateCamp) {
            Button newBtn = SaseipFluxUi.actionButton(SaseipMessages.get("common.btn.new"), "saseipOpenCampusNuevo('" + defInst + "')", "app-btn-primary app-btn-sm");
            newBtn.id("btn-nuevo-campus");
            campHeaderRight.add(newBtn);
        }

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin("Catálogo de Campus por Institución"),
                Row.of(campHeaderRight.toArray(new Widget[0])).modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"))
        );
        dirHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> c : campuses) {
            String id = str(c.get("id"));
            String iid = str(c.get("institutionId"));
            String code = str(c.get("code"));
            String name = str(c.get("name"));
            String prov = str(c.get("province"));
            String addr = str(c.get("address"));
            String phone = str(c.get("phone"));
            boolean active = isTruthy(c.get("active"));

            List<Widget> campRowBtns = new ArrayList<>();
            if (canReadDepts) {
                campRowBtns.add(SaseipFluxUi.linkButton("/departaments?institutionId=" + enc(iid) + "&campusId=" + enc(id),
                        "🏢 Deptos.", "app-btn-secondary app-btn-sm", false));
            }
            if (canEditCamp) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenCampusEditar(this)")
                        .attribute("data-id", SaseipLayoutView.esc(id))
                        .attribute("data-institution-id", SaseipLayoutView.esc(iid))
                        .attribute("data-code", SaseipLayoutView.esc(code))
                        .attribute("data-name", SaseipLayoutView.esc(name))
                        .attribute("data-province", SaseipLayoutView.esc(prov))
                        .attribute("data-address", SaseipLayoutView.esc(addr))
                        .attribute("data-phone", SaseipLayoutView.esc(phone))
                        .attribute("data-active", String.valueOf(active))
                        .cssClass("app-btn-primary app-btn-sm"));
                campRowBtns.add(editBtn);
            }
            if (canDeleteCamp) {
                campRowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-campus", id, code + " — " + name));
            }
            if (campRowBtns.isEmpty()) campRowBtns.add(SaseipFluxUi.mutedInline("—"));

            rows.add(List.of(
                    SaseipFluxUi.monoBold(code),
                    SaseipFluxUi.mutedInline(instNames.getOrDefault(iid, iid)),
                    SaseipFluxUi.bold(name),
                    SaseipFluxUi.mutedInline(prov.isBlank() ? "—" : prov + (phone.isBlank() ? "" : " • Tel: " + phone)),
                    SaseipFluxUi.pill(active ? "Activo" : "Inactivo", active ? "pill-success" : "pill-danger"),
                    Row.of(campRowBtns.toArray(new Widget[0])).modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"))
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (selectedInstitutionId != null && !selectedInstitutionId.isBlank()) preserved.put("institutionId", selectedInstitutionId);
        if (searchQuery != null && !searchQuery.isBlank()) preserved.put("q", searchQuery);

        Widget dirCard = SaseipFluxUi.card(
                dirHeader,
                SaseipFluxUi.paginatedDatatable("campuses-datatable",
                        List.of("Código", "Institución", "Campus", "Provincia / Teléfono", "Estado", "Acciones"),
                        rows, page, safeSize, "/campus", preserved, "campus")
        );

        Widget confirmDelete = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-campus", "Confirmar Eliminación de Campus",
                "¿Desea eliminar este campus? Solo puede eliminarse si no tiene departamentos asociados.",
                "Campus a eliminar:", "/campus/eliminar", "campusId");

        RawScript script = RawScript.of(
                "function saseipOpenCampusNuevo(defaultInst) {\n"
                + "  var f = document.getElementById('camp-modal-form'); if (f) { f.action = '/campus'; f.reset(); }\n"
                + "  document.getElementById('camp-modal-id').value = '';\n"
                + "  var sel = document.getElementById('camp-inst'); if (sel && defaultInst) sel.value = defaultInst;\n"
                + "  document.getElementById('camp-active').value = 'true';\n"
                + "  document.getElementById('camp-modal-title').textContent = 'Registro de Campus';\n"
                + "  var b = document.getElementById('camp-modal-badge'); if (b) { b.textContent = 'Nuevo'; b.className = 'pill pill-primary'; }\n"
                + "  document.getElementById('camp-editing-alert').style.display = 'none';\n"
                + "  document.getElementById('camp-modal-submit').textContent = '💾 Registrar Campus';\n"
                + "  JettraFluxModal.open('" + modalId + "');\n"
                + "}\n"
                + "function saseipOpenCampusEditar(btn) {\n"
                + "  var f = document.getElementById('camp-modal-form'); if (f) f.action = '/campus/editar';\n"
                + "  document.getElementById('camp-modal-id').value = btn.getAttribute('data-id') || '';\n"
                + "  document.getElementById('camp-inst').value = btn.getAttribute('data-institution-id') || '';\n"
                + "  document.getElementById('camp-code').value = btn.getAttribute('data-code') || '';\n"
                + "  document.getElementById('camp-name').value = btn.getAttribute('data-name') || '';\n"
                + "  document.getElementById('camp-province').value = btn.getAttribute('data-province') || '';\n"
                + "  document.getElementById('camp-address').value = btn.getAttribute('data-address') || '';\n"
                + "  document.getElementById('camp-phone').value = btn.getAttribute('data-phone') || '';\n"
                + "  document.getElementById('camp-active').value = btn.getAttribute('data-active') || 'true';\n"
                + "  document.getElementById('camp-modal-title').textContent = 'Editar Campus';\n"
                + "  var b = document.getElementById('camp-modal-badge'); if (b) { b.textContent = 'Edición'; b.className = 'pill pill-warning'; }\n"
                + "  document.getElementById('camp-editing-alert').style.display = 'flex';\n"
                + "  document.getElementById('camp-editing-alert-text').textContent = '✏️ Editando campus: ' + (btn.getAttribute('data-name') || '');\n"
                + "  document.getElementById('camp-modal-submit').textContent = '" + escapeJs(SaseipMessages.get("common.btn.save_changes")) + "';\n"
                + "  JettraFluxModal.open('" + modalId + "');\n"
                + "}\n"
        );

        return Column.of(dirCard, modal, confirmDelete, script)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column;"));
    }

    // =========================================================================
    // 3. DEPARTAMENTS (/departaments)
    // =========================================================================

    public static Widget buildDepartaments(List<Map<String, Object>> institutions,
                                           List<Map<String, Object>> allCampuses,
                                           List<Map<String, Object>> departaments,
                                           String selectedInstId,
                                           String selectedCampId,
                                           Map<String, Object> editingDept,
                                           String searchQuery,
                                           int page,
                                           int pageSize) {
        boolean isEditing = editingDept != null && !str(editingDept.get("id")).isBlank();
        String editId = isEditing ? str(editingDept.get("id")) : "";
        String editInstId = isEditing ? str(editingDept.get("institutionId"))
                : (selectedInstId != null && !selectedInstId.isBlank() ? selectedInstId
                : (!institutions.isEmpty() ? str(institutions.get(0).get("id")) : ""));
        String editCampId = isEditing ? str(editingDept.get("campusId"))
                : (selectedCampId != null ? selectedCampId : "");
        String editCode = isEditing ? str(editingDept.get("code")) : "";
        String editName = isEditing ? str(editingDept.get("name")) : "";
        String editDesc = isEditing ? str(editingDept.get("description")) : "";
        boolean editActive = !isEditing || isTruthy(editingDept.get("active"));

        Map<String, String> instNames = new LinkedHashMap<>();
        Map<String, String> campNames = new LinkedHashMap<>();

        JettraFluxSelect filterInstSel = SaseipFluxUi.selectCompact("institutionId", "min-width: 165px; width: auto;")
                .onChange("this.form.submit()");
        filterInstSel.addOption("", "Todas las instituciones", selectedInstId == null || selectedInstId.isBlank());
        JettraFluxSelect modalInstSel = SaseipFluxUi.select("dept-inst", "institutionId")
                .required(true)
                .onChange("saseipCascadeDeptCampuses()");

        for (Map<String, Object> inst : institutions) {
            String iid = str(inst.get("id"));
            String label = str(inst.get("code")) + " — " + str(inst.get("name"));
            instNames.put(iid, str(inst.get("code")));
            filterInstSel.addOption(iid, label, iid.equalsIgnoreCase(selectedInstId));
            modalInstSel.addOption(iid, label, iid.equalsIgnoreCase(editInstId));
        }

        JettraFluxSelect filterCampSel = SaseipFluxUi.selectCompact("campusId", "min-width: 155px; width: auto;")
                .onChange("this.form.submit()");
        filterCampSel.addOption("", "Todos los campus", selectedCampId == null || selectedCampId.isBlank());
        JettraFluxSelect modalCampSel = SaseipFluxUi.select("dept-camp", "campusId").required(true);

        for (Map<String, Object> c : allCampuses) {
            String cid = str(c.get("id"));
            String ciid = str(c.get("institutionId"));
            String cname = str(c.get("name"));
            campNames.put(cid, cname);
            if (selectedInstId == null || selectedInstId.isBlank() || selectedInstId.equalsIgnoreCase(ciid)) {
                filterCampSel.addOption(cid, cname, cid.equalsIgnoreCase(selectedCampId));
            }
            if (editInstId.isBlank() || editInstId.equalsIgnoreCase(ciid)) {
                modalCampSel.addOption(cid, cname, cid.equalsIgnoreCase(editCampId));
            }
        }

        String modalId = "departament-form-modal";
        InputHidden hiddenId = InputHidden.of("departamentId", editId);
        hiddenId.id("dept-modal-id");

        Alert editingAlert = SaseipFluxUi.modalEditingAlert(
                "dept-editing-alert", "dept-editing-alert-text", isEditing,
                isEditing ? "✏️ Editando departamento: " + editName : "");

        Div rowParent = Div.of(
                SaseipFluxUi.field("Institución *", modalInstSel),
                SaseipFluxUi.field("Campus *", modalCampSel)
        );
        rowParent.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowInfo = Div.of(
                SaseipFluxUi.field("Código Secuencia *", SaseipFluxUi.textInputWithId("dept-code", "code", "Ej. LSEMA, FATLAB_AZ", editCode, true)),
                SaseipFluxUi.field("Nombre del Departamento *", SaseipFluxUi.textInputWithId("dept-name", "name", "Ej. LSEMA / FATLAB", editName, true))
        );
        rowInfo.modifier(new Modifier().cssClass("saseip-grid-2"));

        JettraFluxSelect activeSelect = SaseipFluxUi.select("dept-active", "active")
                .addOption("true", "Activo", editActive)
                .addOption("false", "Inactivo", !editActive);

        Row modalActions = SaseipFluxUi.modalActions(
                modalId, "dept-modal-submit", "dept-modal-cancel",
                isEditing, "💾 Registrar Departamento", "app-btn-primary", SaseipMessages.get("common.btn.save_changes"));

        Form form = Form.of(
                hiddenId, editingAlert, rowParent, rowInfo,
                SaseipFluxUi.field("Descripción", SaseipFluxUi.textInputWithId("dept-desc", "description", "Descripción del departamento...", editDesc, false)),
                SaseipFluxUi.field("Estado", activeSelect),
                modalActions
        ).action(isEditing ? "/departaments/editar" : "/departaments").method("POST");
        form.id("dept-modal-form");

        JettraFluxModal modal = JettraFluxModal.of(modalId)
                .header(SaseipFluxUi.modalHeader("🏢", modalId,
                        "dept-modal-title", "dept-modal-badge", "dept-modal-subtitle",
                        isEditing ? "Editar Departamento" : "Registro de Departamento",
                        isEditing ? "Edición" : "Nuevo",
                        "Cada departamento mantiene secuencias numéricas independientes para Proyectos, Cotizaciones, Órdenes y Facturas.",
                        isEditing))
                .maxWidth("680px")
                .borderColor("rgba(139, 92, 246, 0.45)")
                .glowColor("rgba(139, 92, 246, 0.18)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .open(isEditing)
                .addBody(form);

        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        TextInput searchInput = TextInput.builder()
                .name("q").placeholder("Buscar código o nombre...")
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 140px; flex: 1 1 140px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("page", "1"), InputHidden.of("size", String.valueOf(safeSize)),
                filterInstSel, filterCampSel, searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.search"), "app-btn-secondary")
        ).action("/departaments").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row search-form-row").style("flex-wrap: wrap;"));

        boolean canCreateDept = PermissionContext.canCreate("departaments");
        boolean canEditDept = PermissionContext.canEdit("departaments");
        boolean canDeleteDept = PermissionContext.canDelete("departaments");

        List<Widget> deptHeaderRight = new ArrayList<>();
        deptHeaderRight.add(filterForm);
        if (canCreateDept) {
            Button newBtn = SaseipFluxUi.actionButton(SaseipMessages.get("common.btn.new"),
                    "saseipOpenDeptNuevo('" + escapeJs(editInstId) + "','" + escapeJs(editCampId) + "')",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nuevo-departament");
            deptHeaderRight.add(newBtn);
        }

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin("Departamentos por Institución y Campus"),
                Row.of(deptHeaderRight.toArray(new Widget[0])).modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"))
        );
        dirHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> d : departaments) {
            String id = str(d.get("id"));
            String iid = str(d.get("institutionId"));
            String cid = str(d.get("campusId"));
            String code = str(d.get("code"));
            String name = str(d.get("name"));
            String desc = str(d.get("description"));
            boolean active = isTruthy(d.get("active"));

            List<Widget> deptRowBtns = new ArrayList<>();
            if (canEditDept) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenDeptEditar(this)")
                        .attribute("data-id", SaseipLayoutView.esc(id))
                        .attribute("data-institution-id", SaseipLayoutView.esc(iid))
                        .attribute("data-campus-id", SaseipLayoutView.esc(cid))
                        .attribute("data-code", SaseipLayoutView.esc(code))
                        .attribute("data-name", SaseipLayoutView.esc(name))
                        .attribute("data-description", SaseipLayoutView.esc(desc))
                        .attribute("data-active", String.valueOf(active))
                        .cssClass("app-btn-primary app-btn-sm"));
                deptRowBtns.add(editBtn);
            }
            if (canDeleteDept) {
                deptRowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-departament", id, code + " — " + name));
            }
            if (deptRowBtns.isEmpty()) deptRowBtns.add(SaseipFluxUi.mutedInline("—"));

            rows.add(List.of(
                    SaseipFluxUi.monoBold(code),
                    SaseipFluxUi.bold(name),
                    SaseipFluxUi.pill(instNames.getOrDefault(iid, iid) + " • " + campNames.getOrDefault(cid, cid), "pill-primary"),
                    SaseipFluxUi.mutedInline(desc.isBlank() ? "—" : desc),
                    SaseipFluxUi.pill(active ? "Activo" : "Inactivo", active ? "pill-success" : "pill-danger"),
                    Row.of(deptRowBtns.toArray(new Widget[0])).modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"))
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (selectedInstId != null && !selectedInstId.isBlank()) preserved.put("institutionId", selectedInstId);
        if (selectedCampId != null && !selectedCampId.isBlank()) preserved.put("campusId", selectedCampId);
        if (searchQuery != null && !searchQuery.isBlank()) preserved.put("q", searchQuery);

        Widget dirCard = SaseipFluxUi.card(
                dirHeader,
                SaseipFluxUi.paginatedDatatable("departaments-datatable",
                        List.of("Código", "Departamento", "Institución • Campus", "Descripción", "Estado", "Acciones"),
                        rows, page, safeSize, "/departaments", preserved, "departamentos")
        );

        Widget confirmDelete = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-departament", "Confirmar Eliminación de Departamento",
                "¿Está seguro de eliminar este departamento?",
                "Departamento a eliminar:", "/departaments/eliminar", "departamentId");

        RawScript script = RawScript.of(
                "window.__saseipAllCampuses = " + JSON.toJson(allCampuses) + ";\n"
                + "function saseipCascadeDeptCampuses(selectedCampId) {\n"
                + "  var instEl = document.getElementById('dept-inst');\n"
                + "  var campEl = document.getElementById('dept-camp');\n"
                + "  if (!instEl || !campEl) return;\n"
                + "  var iid = instEl.value;\n"
                + "  var list = (window.__saseipAllCampuses || []).filter(function(c){ return !iid || String(c.institutionId).toLowerCase() === String(iid).toLowerCase(); });\n"
                + "  campEl.innerHTML = '';\n"
                + "  list.forEach(function(c, i){\n"
                + "    var o = document.createElement('option');\n"
                + "    o.value = c.id; o.textContent = c.name || c.code || c.id;\n"
                + "    if ((selectedCampId && String(c.id).toLowerCase() === String(selectedCampId).toLowerCase()) || (!selectedCampId && i === 0)) o.selected = true;\n"
                + "    campEl.appendChild(o);\n"
                + "  });\n"
                + "}\n"
                + "function saseipOpenDeptNuevo(defInst, defCamp) {\n"
                + "  var f = document.getElementById('dept-modal-form'); if (f) { f.action = '/departaments'; f.reset(); }\n"
                + "  document.getElementById('dept-modal-id').value = '';\n"
                + "  if (defInst) document.getElementById('dept-inst').value = defInst;\n"
                + "  saseipCascadeDeptCampuses(defCamp);\n"
                + "  document.getElementById('dept-active').value = 'true';\n"
                + "  document.getElementById('dept-modal-title').textContent = 'Registro de Departamento';\n"
                + "  var b = document.getElementById('dept-modal-badge'); if (b) { b.textContent = 'Nuevo'; b.className = 'pill pill-primary'; }\n"
                + "  document.getElementById('dept-editing-alert').style.display = 'none';\n"
                + "  document.getElementById('dept-modal-submit').textContent = '💾 Registrar Departamento';\n"
                + "  JettraFluxModal.open('" + modalId + "');\n"
                + "}\n"
                + "function saseipOpenDeptEditar(btn) {\n"
                + "  var f = document.getElementById('dept-modal-form'); if (f) f.action = '/departaments/editar';\n"
                + "  document.getElementById('dept-modal-id').value = btn.getAttribute('data-id') || '';\n"
                + "  document.getElementById('dept-inst').value = btn.getAttribute('data-institution-id') || '';\n"
                + "  saseipCascadeDeptCampuses(btn.getAttribute('data-campus-id') || '');\n"
                + "  document.getElementById('dept-code').value = btn.getAttribute('data-code') || '';\n"
                + "  document.getElementById('dept-name').value = btn.getAttribute('data-name') || '';\n"
                + "  document.getElementById('dept-desc').value = btn.getAttribute('data-description') || '';\n"
                + "  document.getElementById('dept-active').value = btn.getAttribute('data-active') || 'true';\n"
                + "  document.getElementById('dept-modal-title').textContent = 'Editar Departamento';\n"
                + "  var b = document.getElementById('dept-modal-badge'); if (b) { b.textContent = 'Edición'; b.className = 'pill pill-warning'; }\n"
                + "  document.getElementById('dept-editing-alert').style.display = 'flex';\n"
                + "  document.getElementById('dept-editing-alert-text').textContent = '✏️ Editando departamento: ' + (btn.getAttribute('data-name') || '');\n"
                + "  document.getElementById('dept-modal-submit').textContent = '" + escapeJs(SaseipMessages.get("common.btn.save_changes")) + "';\n"
                + "  JettraFluxModal.open('" + modalId + "');\n"
                + "}\n"
        );

        return Column.of(dirCard, modal, confirmDelete, script)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column;"));
    }

    // =========================================================================
    // 4. USUARIOS Y ROLES POR DEPARTAMENTO: INSTITUCIÓN + SEDE + DEPARTAMENTO + ROL (/usuarios, RF-29)
    // =========================================================================

    public static Widget buildUsuarios(List<Map<String, Object>> institutions,
                                       List<Map<String, Object>> campuses,
                                       List<Map<String, Object>> departaments,
                                       List<Map<String, Object>> usuarios,
                                       String selectedDeptId,
                                       Map<String, Object> editingUser,
                                       String searchQuery,
                                       int page,
                                       int pageSize) {
        return buildUsuarios(institutions, campuses, departaments, usuarios, SYSTEM_ROLES,
                selectedDeptId, editingUser, searchQuery, page, pageSize);
    }

    public static Widget buildUsuarios(List<Map<String, Object>> institutions,
                                       List<Map<String, Object>> campuses,
                                       List<Map<String, Object>> departaments,
                                       List<Map<String, Object>> usuarios,
                                       List<String> availableRoles,
                                       String selectedDeptId,
                                       Map<String, Object> editingUser,
                                       String searchQuery,
                                       int page,
                                       int pageSize) {
        boolean isEditing = editingUser != null && !str(editingUser.get("id")).isBlank();
        String editId = isEditing ? str(editingUser.get("id")) : "";
        String editUsername = isEditing ? str(editingUser.get("username")) : "";
        String editFullName = isEditing ? str(editingUser.get("fullName")) : "";
        String editEmail = isEditing ? str(editingUser.get("email")) : "";
        String editPhone = isEditing ? str(editingUser.get("phone")) : "";
        boolean editActive = !isEditing || isTruthy(editingUser.get("active"));

        Set<String> roleOptionsSet = new LinkedHashSet<>(SYSTEM_ROLES);
        if (availableRoles != null) {
            for (String r : availableRoles) {
                if (r != null && !r.isBlank()) {
                    String norm = r.trim().toUpperCase();
                    if (!"USER".equals(norm) && !"ADMIN".equals(norm) && !"MANAGER".equals(norm) && !"DEMO".equals(norm)) {
                        roleOptionsSet.add(norm);
                    }
                }
            }
        }
        List<String> roleOptions = new ArrayList<>(roleOptionsSet);

        Map<String, String> instCodeById = new LinkedHashMap<>();
        for (Map<String, Object> i : institutions) {
            String id = str(i.get("id"));
            String code = str(i.get("code"));
            String name = str(i.get("name"));
            instCodeById.put(id, !code.isBlank() ? code : name);
        }
        Map<String, String> campNameById = new LinkedHashMap<>();
        for (Map<String, Object> c : campuses) {
            campNameById.put(str(c.get("id")), str(c.get("name")));
        }

        Map<String, Map<String, Object>> deptById = new LinkedHashMap<>();
        Map<String, String> deptFullLabelById = new LinkedHashMap<>();
        JettraFluxSelect filterDeptSel = SaseipFluxUi.selectCompact("departamentId", "min-width: 210px; width: auto;")
                .onChange("this.form.submit()");
        filterDeptSel.addOption("", "Todos los departamentos", selectedDeptId == null || selectedDeptId.isBlank());

        for (Map<String, Object> d : departaments) {
            String did = str(d.get("id"));
            String iid = str(d.get("institutionId"));
            String cid = str(d.get("campusId"));
            String dname = str(d.get("name"));
            String label = instCodeById.getOrDefault(iid, iid) + " • " + campNameById.getOrDefault(cid, cid) + " • " + dname;
            deptById.put(did.toUpperCase(), d);
            deptFullLabelById.put(did, label);
            filterDeptSel.addOption(did, label, did.equalsIgnoreCase(selectedDeptId));
        }

        List<Map<String, Object>> editAssignments = isEditing
                ? extractUserRoleAssignments(editingUser, deptById)
                : List.of();
        String editAssignmentsJson = JSON.toJson(editAssignments);

        // Selectores en cascada dentro del modal: Institución -> Sede/Campus -> Departamento + Rol
        String firstInstId = institutions.isEmpty() ? "" : str(institutions.get(0).get("id"));
        JettraFluxSelect assignInstSelect = SaseipFluxUi.select("usr-assign-inst", "assignInstitutionId")
                .onChange("saseipUsrCascadeInst()");
        for (Map<String, Object> inst : institutions) {
            String iid = str(inst.get("id"));
            String code = str(inst.get("code"));
            String name = str(inst.get("name"));
            String lbl = (!code.isBlank() && !name.equalsIgnoreCase(code)) ? (code + " — " + name) : name;
            assignInstSelect.addOption(iid, lbl, iid.equalsIgnoreCase(firstInstId));
        }

        List<Map<String, Object>> initialCampuses = campuses.stream()
                .filter(c -> firstInstId.isBlank() || firstInstId.equalsIgnoreCase(str(c.get("institutionId"))))
                .toList();
        if (initialCampuses.isEmpty()) initialCampuses = campuses;
        String firstCampId = initialCampuses.isEmpty() ? "" : str(initialCampuses.get(0).get("id"));

        JettraFluxSelect assignCampusSelect = SaseipFluxUi.select("usr-assign-campus", "assignCampusId")
                .onChange("saseipUsrCascadeCamp()");
        for (Map<String, Object> c : initialCampuses) {
            String cid = str(c.get("id"));
            assignCampusSelect.addOption(cid, str(c.get("name")), cid.equalsIgnoreCase(firstCampId));
        }

        List<Map<String, Object>> initialDepts = departaments.stream()
                .filter(d -> firstCampId.isBlank() || firstCampId.equalsIgnoreCase(str(d.get("campusId"))))
                .toList();
        if (initialDepts.isEmpty()) initialDepts = departaments;
        String firstDeptId = initialDepts.isEmpty() ? "" : str(initialDepts.get(0).get("id"));

        JettraFluxSelect assignDeptSelect = SaseipFluxUi.select("usr-assign-dept", "assignDepartamentId");
        for (Map<String, Object> d : initialDepts) {
            String did = str(d.get("id"));
            String dname = str(d.get("name"));
            String dcode = str(d.get("code"));
            String lbl = (!dcode.isBlank() && !dname.equalsIgnoreCase(dcode)) ? (dname + " (" + dcode + ")") : dname;
            assignDeptSelect.addOption(did, lbl, did.equalsIgnoreCase(firstDeptId));
        }

        JettraFluxSelect assignRoleSelect = SaseipFluxUi.select("usr-assign-role", "assignRole");
        for (int i = 0; i < roleOptions.size(); i++) {
            String r = roleOptions.get(i);
            assignRoleSelect.addOption(r, r, "SECRETARIA_RECEPCION".equalsIgnoreCase(r) || (i == 0 && !roleOptions.contains("SECRETARIA_RECEPCION")));
        }

        Button addAssignBtn = Button.of("➕ Agregar Rol por Departamento");
        addAssignBtn.id("btn-add-role-assignment");
        addAssignBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "saseipUsrAddAssignment()")
                .cssClass("app-btn-secondary app-btn-sm"));

        Div assignErrorBox = Div.of(Text.of(""));
        assignErrorBox.id("usr-assign-error");
        assignErrorBox.modifier(new Modifier()
                .style("display: none; margin-top: 0.45rem; padding: 0.45rem 0.65rem; border-radius: 6px; "
                        + "background: rgba(239, 68, 68, 0.14); border: 1px solid rgba(239, 68, 68, 0.45); "
                        + "color: #f87171; font-size: 0.8rem; font-weight: 500;"));

        Div assignGrid = Div.of(
                SaseipFluxUi.field("Institución *", assignInstSelect),
                SaseipFluxUi.field("Sede / Campus *", assignCampusSelect),
                SaseipFluxUi.field("Departamento *", assignDeptSelect),
                SaseipFluxUi.field("Rol en este Departamento *", assignRoleSelect)
        );
        assignGrid.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div assignmentsListBox = Div.of(
                Span.of("Aún no se han agregado asignaciones de rol por departamento.")
                        .modifier(new Modifier().cssClass("muted-xs"))
        );
        assignmentsListBox.id("usr-assignments-list");
        assignmentsListBox.modifier(new Modifier().style(
                "display: flex; flex-direction: column; gap: 0.4rem; margin-top: 0.6rem; "
                        + "padding: 0.6rem 0.7rem; border: 1px dashed var(--border-subtle); "
                        + "border-radius: 8px; background: var(--bg-surface); min-height: 44px;"));

        Div assignBuilderPanel = Div.of(
                Div.of(Text.of("Estructura: Institución + Sede + Departamento + Rol (solo un rol por departamento, múltiples departamentos permitidos)."))
                        .modifier(new Modifier().cssClass("muted-xs").style("margin-bottom: 0.55rem;")),
                assignGrid,
                Row.of(addAssignBtn).modifier(new Modifier().style("display: flex; justify-content: flex-end; margin-top: 0.35rem;")),
                assignErrorBox,
                assignmentsListBox
        );
        assignBuilderPanel.id("usr-role-assignments-builder");
        assignBuilderPanel.modifier(new Modifier().style(
                "padding: 0.75rem; border: 1px solid var(--border-subtle); border-radius: 10px; background: var(--bg-subtle);"));

        String modalId = "usuario-form-modal";
        InputHidden hiddenId = InputHidden.of("usuarioId", editId);
        hiddenId.id("usr-modal-id");
        InputHidden hiddenAssignmentsJson = InputHidden.of("roleAssignmentsJson", editAssignmentsJson);
        hiddenAssignmentsJson.id("usr-role-assignments-json");

        Alert editingAlert = SaseipFluxUi.modalEditingAlert(
                "usr-editing-alert", "usr-editing-alert-text", isEditing,
                isEditing ? "✏️ Editando usuario: " + editUsername : "");

        Div row1 = Div.of(
                SaseipFluxUi.field("Username (login) *", SaseipFluxUi.textInputWithId("usr-username", "username", "ej. juan.perez", editUsername, true)),
                SaseipFluxUi.field("Nombre Completo *", SaseipFluxUi.textInputWithId("usr-fullname", "fullName", "ej. Juan Pérez", editFullName, true))
        );
        row1.modifier(new Modifier().cssClass("saseip-grid-2"));

        PasswordField pwdField = PasswordField.of("password", "Contraseña (para usuario nuevo)");
        pwdField.id("usr-password");
        pwdField.modifier(new Modifier().cssClass("app-input"));

        Div row2 = Div.of(
                SaseipFluxUi.field("Correo Electrónico", SaseipFluxUi.textInputWithId("usr-email", "email", "usuario@utp.ac.pa", editEmail, false)),
                SaseipFluxUi.field("Teléfono", SaseipFluxUi.textInputWithId("usr-phone", "phone", "926-0560", editPhone, false))
        );
        row2.modifier(new Modifier().cssClass("saseip-grid-2"));

        JettraFluxSelect activeSelect = SaseipFluxUi.select("usr-active", "active")
                .addOption("true", "Activo", editActive)
                .addOption("false", "Inactivo", !editActive);

        Div row3 = Div.of(
                SaseipFluxUi.field("Contraseña (opcional en edición)", pwdField),
                SaseipFluxUi.field("Estado", activeSelect)
        );
        row3.modifier(new Modifier().cssClass("saseip-grid-2"));

        Row modalActions = SaseipFluxUi.modalActions(
                modalId, "usr-modal-submit", "usr-modal-cancel",
                isEditing, "💾 Registrar Usuario", "app-btn-primary", SaseipMessages.get("common.btn.save_changes"));

        Form form = Form.of(
                hiddenId, hiddenAssignmentsJson, editingAlert, row1, row2, row3,
                SaseipFluxUi.field("Roles por Departamento (Institución + Sede + Departamento + Rol) *", assignBuilderPanel),
                modalActions
        ).action(isEditing ? "/usuarios/editar" : "/usuarios").method("POST");
        form.id("usr-modal-form");
        form.modifier(new Modifier().attribute("onsubmit", "return saseipUsrBeforeSubmit()"));

        JettraFluxModal modal = JettraFluxModal.of(modalId)
                .header(SaseipFluxUi.modalHeader("🛡️", modalId,
                        "usr-modal-title", "usr-modal-badge", "usr-modal-subtitle",
                        isEditing ? "Editar Usuario y Roles por Departamento" : "Registro de Usuario y Roles",
                        isEditing ? "Edición" : "Nuevo",
                        "Asigne uno o más roles estructurados como Institución + Sede + Departamento + Rol (1 rol por departamento).",
                        isEditing))
                .maxWidth("760px")
                .borderColor("rgba(139, 92, 246, 0.45)")
                .glowColor("rgba(139, 92, 246, 0.18)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .open(isEditing)
                .addBody(form);

        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        TextInput searchInput = TextInput.builder()
                .name("q").placeholder("Buscar username, nombre o correo...")
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 150px; flex: 1 1 150px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("page", "1"), InputHidden.of("size", String.valueOf(safeSize)),
                filterDeptSel, searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.search"), "app-btn-secondary")
        ).action("/usuarios").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row search-form-row").style("flex-wrap: wrap;"));

        boolean canCreateUsr = PermissionContext.canCreate("usuarios");
        boolean canEditUsr = PermissionContext.canEdit("usuarios");
        boolean canDeleteUsr = PermissionContext.canDelete("usuarios");

        List<Widget> usrHeaderRight = new ArrayList<>();
        usrHeaderRight.add(filterForm);
        if (canCreateUsr) {
            Button newBtn = SaseipFluxUi.actionButton(SaseipMessages.get("common.btn.new"), "saseipOpenUsuarioNuevo()", "app-btn-primary app-btn-sm");
            newBtn.id("btn-nuevo-usuario");
            usrHeaderRight.add(newBtn);
        }

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin("Administración de Usuarios y Roles por Departamento"),
                Row.of(usrHeaderRight.toArray(new Widget[0])).modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"))
        );
        dirHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> u : usuarios) {
            String uid = str(u.get("id"));
            String uname = str(u.get("username"));
            String fname = str(u.get("fullName"));
            String email = str(u.get("email"));
            String phone = str(u.get("phone"));
            boolean active = isTruthy(u.get("active"));
            List<Map<String, Object>> rowAssignments = extractUserRoleAssignments(u, deptById);

            List<Widget> assignBadges = new ArrayList<>();
            for (Map<String, Object> a : rowAssignments) {
                String iid = str(a.get("institutionId"));
                String cid = str(a.get("campusId"));
                String did = str(a.get("departamentId"));
                String role = str(a.get("role"));
                String deptLbl = deptFullLabelById.getOrDefault(did,
                        instCodeById.getOrDefault(iid, iid) + " • " + campNameById.getOrDefault(cid, cid) + " • " + did);
                Widget rowChip = Row.of(
                        SaseipFluxUi.pill(deptLbl, "pill-success"),
                        SaseipFluxUi.pill(role, "pill-primary")
                ).modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.3rem;"));
                assignBadges.add(rowChip);
            }
            if (assignBadges.isEmpty()) {
                assignBadges.add(SaseipFluxUi.mutedInline("Sin asignación"));
            }
            Div assignmentsCell = Div.of(assignBadges.toArray(new Widget[0]));
            assignmentsCell.modifier(new Modifier().style("display: flex; flex-direction: column; gap: 0.3rem;"));

            List<Widget> usrRowBtns = new ArrayList<>();
            if (canEditUsr) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenUsuarioEditar(this)")
                        .attribute("data-id", SaseipLayoutView.esc(uid))
                        .attribute("data-username", SaseipLayoutView.esc(uname))
                        .attribute("data-fullname", SaseipLayoutView.esc(fname))
                        .attribute("data-email", SaseipLayoutView.esc(email))
                        .attribute("data-phone", SaseipLayoutView.esc(phone))
                        .attribute("data-assignments", SaseipLayoutView.esc(JSON.toJson(rowAssignments)))
                        .attribute("data-active", String.valueOf(active))
                        .cssClass("app-btn-primary app-btn-sm"));
                usrRowBtns.add(editBtn);
            }
            if (canDeleteUsr) {
                usrRowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-usuario", uid, uname + " — " + fname));
            }
            if (usrRowBtns.isEmpty()) usrRowBtns.add(SaseipFluxUi.mutedInline("—"));

            Widget nameCell = Column.of(
                    SaseipFluxUi.bold(fname),
                    SaseipFluxUi.muted(email.isBlank() ? "—" : email)
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            rows.add(List.of(
                    SaseipFluxUi.monoBold(uname),
                    nameCell,
                    assignmentsCell,
                    SaseipFluxUi.pill(active ? "Activo" : "Inactivo", active ? "pill-success" : "pill-danger"),
                    Row.of(usrRowBtns.toArray(new Widget[0])).modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"))
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (selectedDeptId != null && !selectedDeptId.isBlank()) preserved.put("departamentId", selectedDeptId);
        if (searchQuery != null && !searchQuery.isBlank()) preserved.put("q", searchQuery);

        Widget dirCard = SaseipFluxUi.card(
                dirHeader,
                SaseipFluxUi.paginatedDatatable("usuarios-datatable",
                        List.of("Usuario", "Nombre / Correo", "Institución • Sede • Departamento — Rol", "Estado", "Acciones"),
                        rows, page, safeSize, "/usuarios", preserved, "usuarios")
        );

        Widget confirmDelete = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-usuario", "Confirmar Eliminación de Usuario",
                "¿Está seguro de eliminar esta cuenta de usuario?",
                "Usuario a eliminar:", "/usuarios/eliminar", "usuarioId");

        RawScript script = RawScript.of(
                "window.__saseipUsrInstitutions = " + JSON.toJson(institutions) + ";\n"
                + "window.__saseipUsrCampuses = " + JSON.toJson(campuses) + ";\n"
                + "window.__saseipUsrDepartaments = " + JSON.toJson(departaments) + ";\n"
                + "window.__saseipUsrAssignments = " + editAssignmentsJson + ";\n"
                + "function saseipUsrShowAssignError(msg) {\n"
                + "  var el = document.getElementById('usr-assign-error');\n"
                + "  if (!el) return;\n"
                + "  if (msg) { el.textContent = '⚠️ ' + msg; el.style.display = 'block'; }\n"
                + "  else { el.textContent = ''; el.style.display = 'none'; }\n"
                + "}\n"
                + "function saseipUsrCascadeInst() {\n"
                + "  var instEl = document.getElementById('usr-assign-inst');\n"
                + "  var campEl = document.getElementById('usr-assign-campus');\n"
                + "  if (!instEl || !campEl) return;\n"
                + "  var iid = instEl.value;\n"
                + "  var list = (window.__saseipUsrCampuses || []).filter(function(c){ return !iid || String(c.institutionId).toLowerCase() === String(iid).toLowerCase(); });\n"
                + "  campEl.replaceChildren();\n"
                + "  list.forEach(function(c, i){\n"
                + "    var o = document.createElement('option');\n"
                + "    o.value = c.id; o.textContent = c.name || c.code || c.id;\n"
                + "    if (i === 0) o.selected = true;\n"
                + "    campEl.appendChild(o);\n"
                + "  });\n"
                + "  saseipUsrCascadeCamp();\n"
                + "}\n"
                + "function saseipUsrCascadeCamp() {\n"
                + "  var campEl = document.getElementById('usr-assign-campus');\n"
                + "  var deptEl = document.getElementById('usr-assign-dept');\n"
                + "  if (!campEl || !deptEl) return;\n"
                + "  var cid = campEl.value;\n"
                + "  var list = (window.__saseipUsrDepartaments || []).filter(function(d){ return !cid || String(d.campusId).toLowerCase() === String(cid).toLowerCase(); });\n"
                + "  deptEl.replaceChildren();\n"
                + "  list.forEach(function(d, i){\n"
                + "    var o = document.createElement('option');\n"
                + "    o.value = d.id;\n"
                + "    var lbl = (d.code && d.name && String(d.name).toLowerCase() !== String(d.code).toLowerCase()) ? (d.name + ' (' + d.code + ')') : (d.name || d.code || d.id);\n"
                + "    o.textContent = lbl;\n"
                + "    if (i === 0) o.selected = true;\n"
                + "    deptEl.appendChild(o);\n"
                + "  });\n"
                + "}\n"
                + "function saseipUsrFindLabel(list, id, preferCode) {\n"
                + "  for (var i = 0; i < (list || []).length; i++) {\n"
                + "    var item = list[i];\n"
                + "    if (String(item.id).toLowerCase() === String(id).toLowerCase()) {\n"
                + "      return preferCode ? (item.code || item.name || item.id) : (item.name || item.code || item.id);\n"
                + "    }\n"
                + "  }\n"
                + "  return id;\n"
                + "}\n"
                + "function saseipUsrSyncAssignmentsInput() {\n"
                + "  var inp = document.getElementById('usr-role-assignments-json');\n"
                + "  if (inp) inp.value = JSON.stringify(window.__saseipUsrAssignments || []);\n"
                + "}\n"
                + "function saseipUsrRenderAssignments() {\n"
                + "  var box = document.getElementById('usr-assignments-list');\n"
                + "  if (!box) return;\n"
                + "  box.replaceChildren();\n"
                + "  var items = window.__saseipUsrAssignments || [];\n"
                + "  saseipUsrSyncAssignmentsInput();\n"
                + "  if (items.length === 0) {\n"
                + "    var empty = document.createElement('span');\n"
                + "    empty.className = 'muted-xs';\n"
                + "    empty.textContent = 'Aún no se han agregado asignaciones de rol por departamento.';\n"
                + "    box.appendChild(empty);\n"
                + "    return;\n"
                + "  }\n"
                + "  items.forEach(function(a, idx){\n"
                + "    var row = document.createElement('div');\n"
                + "    row.style.cssText = 'display:flex; align-items:center; justify-content:space-between; gap:0.5rem; padding:0.4rem 0.6rem; border:1px solid var(--border-subtle); border-radius:8px; background:var(--bg-subtle); flex-wrap:wrap;';\n"
                + "    var left = document.createElement('div');\n"
                + "    left.style.cssText = 'display:flex; align-items:center; gap:0.4rem; flex-wrap:wrap;';\n"
                + "    var ctxPill = document.createElement('span');\n"
                + "    ctxPill.className = 'pill pill-success';\n"
                + "    var iLbl = saseipUsrFindLabel(window.__saseipUsrInstitutions, a.institutionId, true);\n"
                + "    var cLbl = saseipUsrFindLabel(window.__saseipUsrCampuses, a.campusId, false);\n"
                + "    var dLbl = saseipUsrFindLabel(window.__saseipUsrDepartaments, a.departamentId, false);\n"
                + "    ctxPill.textContent = iLbl + ' • ' + cLbl + ' • ' + dLbl;\n"
                + "    var rPill = document.createElement('span');\n"
                + "    rPill.className = 'pill pill-primary';\n"
                + "    rPill.textContent = a.role;\n"
                + "    left.appendChild(ctxPill);\n"
                + "    left.appendChild(rPill);\n"
                + "    var rmBtn = document.createElement('button');\n"
                + "    rmBtn.type = 'button';\n"
                + "    rmBtn.className = 'app-btn-danger app-btn-sm';\n"
                + "    rmBtn.textContent = '✕ Quitar';\n"
                + "    rmBtn.addEventListener('click', function(){ saseipUsrRemoveAssignment(idx); });\n"
                + "    row.appendChild(left);\n"
                + "    row.appendChild(rmBtn);\n"
                + "    box.appendChild(row);\n"
                + "  });\n"
                + "}\n"
                + "function saseipUsrAddAssignment() {\n"
                + "  var instEl = document.getElementById('usr-assign-inst');\n"
                + "  var campEl = document.getElementById('usr-assign-campus');\n"
                + "  var deptEl = document.getElementById('usr-assign-dept');\n"
                + "  var roleEl = document.getElementById('usr-assign-role');\n"
                + "  if (!deptEl || !roleEl || !deptEl.value || !roleEl.value) {\n"
                + "    saseipUsrShowAssignError('Seleccione Institución, Sede, Departamento y Rol.');\n"
                + "    return false;\n"
                + "  }\n"
                + "  var depId = deptEl.value;\n"
                + "  var dup = (window.__saseipUsrAssignments || []).some(function(a){ return String(a.departamentId).toLowerCase() === String(depId).toLowerCase(); });\n"
                + "  if (dup) {\n"
                + "    saseipUsrShowAssignError('Solo se permite un rol por departamento. Elimine la asignación anterior de este departamento si desea cambiar su rol.');\n"
                + "    return false;\n"
                + "  }\n"
                + "  window.__saseipUsrAssignments = (window.__saseipUsrAssignments || []).concat([{\n"
                + "    institutionId: instEl ? instEl.value : '',\n"
                + "    campusId: campEl ? campEl.value : '',\n"
                + "    departamentId: depId,\n"
                + "    role: roleEl.value\n"
                + "  }]);\n"
                + "  saseipUsrShowAssignError('');\n"
                + "  saseipUsrRenderAssignments();\n"
                + "  return true;\n"
                + "}\n"
                + "function saseipUsrRemoveAssignment(idx) {\n"
                + "  window.__saseipUsrAssignments = (window.__saseipUsrAssignments || []).filter(function(_, i){ return i !== idx; });\n"
                + "  saseipUsrShowAssignError('');\n"
                + "  saseipUsrRenderAssignments();\n"
                + "}\n"
                + "function saseipUsrBeforeSubmit() {\n"
                + "  if (!window.__saseipUsrAssignments || window.__saseipUsrAssignments.length === 0) {\n"
                + "    if (!saseipUsrAddAssignment()) return false;\n"
                + "  }\n"
                + "  saseipUsrSyncAssignmentsInput();\n"
                + "  return (window.__saseipUsrAssignments && window.__saseipUsrAssignments.length > 0);\n"
                + "}\n"
                + "function saseipOpenUsuarioNuevo() {\n"
                + "  var f = document.getElementById('usr-modal-form'); if (f) { f.action = '/usuarios'; f.reset(); }\n"
                + "  document.getElementById('usr-modal-id').value = '';\n"
                + "  document.getElementById('usr-active').value = 'true';\n"
                + "  window.__saseipUsrAssignments = [];\n"
                + "  saseipUsrShowAssignError('');\n"
                + "  saseipUsrCascadeInst();\n"
                + "  saseipUsrRenderAssignments();\n"
                + "  document.getElementById('usr-modal-title').textContent = 'Registro de Usuario y Roles';\n"
                + "  var b = document.getElementById('usr-modal-badge'); if (b) { b.textContent = 'Nuevo'; b.className = 'pill pill-primary'; }\n"
                + "  document.getElementById('usr-editing-alert').style.display = 'none';\n"
                + "  document.getElementById('usr-modal-submit').textContent = '💾 Registrar Usuario';\n"
                + "  JettraFluxModal.open('" + modalId + "');\n"
                + "}\n"
                + "function saseipOpenUsuarioEditar(btn) {\n"
                + "  var f = document.getElementById('usr-modal-form'); if (f) f.action = '/usuarios/editar';\n"
                + "  document.getElementById('usr-modal-id').value = btn.getAttribute('data-id') || '';\n"
                + "  document.getElementById('usr-username').value = btn.getAttribute('data-username') || '';\n"
                + "  document.getElementById('usr-fullname').value = btn.getAttribute('data-fullname') || '';\n"
                + "  document.getElementById('usr-email').value = btn.getAttribute('data-email') || '';\n"
                + "  document.getElementById('usr-phone').value = btn.getAttribute('data-phone') || '';\n"
                + "  document.getElementById('usr-password').value = '';\n"
                + "  document.getElementById('usr-active').value = btn.getAttribute('data-active') || 'true';\n"
                + "  try {\n"
                + "    var parsed = JSON.parse(btn.getAttribute('data-assignments') || '[]');\n"
                + "    window.__saseipUsrAssignments = Array.isArray(parsed) ? parsed : [];\n"
                + "  } catch (e) {\n"
                + "    window.__saseipUsrAssignments = [];\n"
                + "  }\n"
                + "  saseipUsrShowAssignError('');\n"
                + "  saseipUsrCascadeInst();\n"
                + "  saseipUsrRenderAssignments();\n"
                + "  document.getElementById('usr-modal-title').textContent = 'Editar Usuario y Roles por Departamento';\n"
                + "  var b = document.getElementById('usr-modal-badge'); if (b) { b.textContent = 'Edición'; b.className = 'pill pill-warning'; }\n"
                + "  document.getElementById('usr-editing-alert').style.display = 'flex';\n"
                + "  document.getElementById('usr-editing-alert-text').textContent = '✏️ Editando usuario: ' + (btn.getAttribute('data-username') || '');\n"
                + "  document.getElementById('usr-modal-submit').textContent = '" + escapeJs(SaseipMessages.get("common.btn.save_changes")) + "';\n"
                + "  JettraFluxModal.open('" + modalId + "');\n"
                + "}\n"
                + "document.addEventListener('DOMContentLoaded', function(){ saseipUsrRenderAssignments(); });\n"
        );

        return Column.of(dirCard, modal, confirmDelete, script)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column;"));
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> extractUserRoleAssignments(Map<String, Object> u,
                                                                        Map<String, Map<String, Object>> deptById) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (u == null) return out;
        Object raw = u.get("roleAssignments");
        if (raw instanceof List<?> list && !list.isEmpty()) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    String depId = str(m.get("departamentId"));
                    String role = str(m.get("role")).toUpperCase();
                    if (depId.isBlank() || role.isBlank()) continue;
                    String instId = str(m.get("institutionId"));
                    String campId = str(m.get("campusId"));
                    Map<String, Object> d = deptById.get(depId.toUpperCase());
                    if (d != null) {
                        if (instId.isBlank()) instId = str(d.get("institutionId"));
                        if (campId.isBlank()) campId = str(d.get("campusId"));
                    }
                    Map<String, Object> copy = new LinkedHashMap<>();
                    copy.put("institutionId", instId);
                    copy.put("campusId", campId);
                    copy.put("departamentId", depId);
                    copy.put("role", role);
                    out.add(copy);
                }
            }
        }
        if (!out.isEmpty()) return out;

        // Compatibilidad con registros legacy (roles + departamentIds)
        List<String> rolesList = toStringList(u.get("roles"));
        List<String> deptList = toStringList(u.get("departamentIds"));
        String primaryRole = rolesList.stream()
                .map(String::toUpperCase)
                .filter(r -> !"USER".equals(r) && !"ADMIN".equals(r) && !"MANAGER".equals(r) && !"DEMO".equals(r))
                .findFirst()
                .orElse(rolesList.isEmpty() ? "SECRETARIA_RECEPCION" : rolesList.get(0).toUpperCase());
        for (String depId : deptList) {
            Map<String, Object> d = deptById.get(depId.toUpperCase());
            Map<String, Object> copy = new LinkedHashMap<>();
            copy.put("institutionId", d != null ? str(d.get("institutionId")) : "INST-UTP");
            copy.put("campusId", d != null ? str(d.get("campusId")) : "CAMP-AZUERO");
            copy.put("departamentId", depId);
            copy.put("role", primaryRole);
            out.add(copy);
        }
        return out;
    }

    // ---- Helpers ----

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static boolean isTruthy(Object o) {
        return o == null || (!Boolean.FALSE.equals(o) && !"false".equalsIgnoreCase(String.valueOf(o)));
    }

    private static List<String> toStringList(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (Object it : list) {
                if (it != null && !String.valueOf(it).isBlank()) out.add(String.valueOf(it).trim());
            }
        }
        return out;
    }

    private static Set<String> toUpperSet(Object raw) {
        Set<String> out = new LinkedHashSet<>();
        for (String s : toStringList(raw)) out.add(s.toUpperCase());
        return out;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }

    private static String escapeJs(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n").replace("\r", "");
    }
}
