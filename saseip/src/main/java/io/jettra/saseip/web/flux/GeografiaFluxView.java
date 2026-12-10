package io.jettra.saseip.web.flux;

import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.Alert;
import io.jettra.flux.widgets.Badge;
import io.jettra.flux.widgets.Button;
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

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Vistas CRUD 100% JettraFlux para la División Territorial:
 * Países ({@code /paises}), Provincias ({@code /provincias}),
 * Distritos ({@code /distritos}) y Corregimientos ({@code /corregimientos}).
 * Cada vista presenta un directorio paginado a ancho completo con filtros, impresión,
 * exportación XLS, diálogo {@link JettraFluxModal} (Nuevo / Editar) y confirmación
 * {@code JettraConfirmDialog} (Eliminar).
 */
public final class GeografiaFluxView {

    private GeografiaFluxView() {
    }

    // ================= PAÍSES (/paises) =================

    public static Widget buildPaises(List<Map<String, Object>> paises,
                                     Map<String, Object> editingPais,
                                     String searchQuery,
                                     int page,
                                     int pageSize) {
        boolean isEditing = editingPais != null && !str(editingPais.get("id")).isBlank();
        String editId = isEditing ? str(editingPais.get("id")) : "";
        String editIso = isEditing ? str(editingPais.get("codigoIso")) : "";
        String editNombre = isEditing ? str(editingPais.get("nombre")) : "";
        String editTel = isEditing ? str(editingPais.get("codigoTelefonico")) : "";
        boolean editActivo = !isEditing || boolVal(editingPais.get("activo"), true);

        String modalId = "pais-form-modal";
        String titleCreate = SaseipMessages.get("paises.title.create");
        String titleEdit = SaseipMessages.get("paises.title.edit");
        String subCreate = SaseipMessages.get("paises.sub.create");
        String subEdit = SaseipMessages.get("paises.sub.edit");
        String badgeCreate = SaseipMessages.get("sucursales.modal.badge.create");
        String badgeEdit = SaseipMessages.get("sucursales.modal.badge.edit");
        String btnRegister = SaseipMessages.get("paises.btn.register");
        String btnSave = SaseipMessages.get("common.btn.save_changes");
        String alertPrefix = SaseipMessages.format("paises.editing.alert", "").trim();

        InputHidden hiddenId = InputHidden.of("paisId", editId);
        hiddenId.id("pais-modal-id");

        Alert editingAlert = buildEditingAlert("pais-editing-alert", "pais-editing-alert-text",
                isEditing, isEditing ? SaseipMessages.format("paises.editing.alert", editNombre) : "");

        JettraFluxSelect activoSelect = buildActivoSelect("pais-activo", editActivo);

        Div rowCodes = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("paises.field.iso"),
                        SaseipFluxUi.textInputWithId("pais-codigo-iso", "codigoIso",
                                SaseipMessages.get("paises.field.iso.placeholder"), editIso, false)),
                SaseipFluxUi.field(SaseipMessages.get("paises.field.telefono"),
                        SaseipFluxUi.textInputWithId("pais-codigo-tel", "codigoTelefonico",
                                SaseipMessages.get("paises.field.telefono.placeholder"), editTel, false))
        );
        rowCodes.modifier(new Modifier().cssClass("saseip-grid-2"));

        Row modalActions = buildModalActions(modalId, "pais-modal-submit", "pais-modal-cancel",
                isEditing, btnRegister, btnSave);

        Form form = Form.of(
                hiddenId,
                editingAlert,
                SaseipFluxUi.field(SaseipMessages.get("paises.field.nombre"),
                        SaseipFluxUi.textInputWithId("pais-nombre", "nombre",
                                SaseipMessages.get("paises.field.nombre.placeholder"), editNombre, true)),
                rowCodes,
                SaseipFluxUi.field(SaseipMessages.get("geo.field.estado"), activoSelect),
                modalActions
        ).action(isEditing ? "/paises/editar" : "/paises").method("POST");
        form.id("pais-modal-form");

        JettraFluxModal modal = JettraFluxModal.of(modalId)
                .header(buildModalHeader("🌎", modalId, "pais-modal-title", "pais-modal-badge", "pais-modal-subtitle",
                        isEditing ? titleEdit : titleCreate,
                        isEditing ? badgeEdit : badgeCreate,
                        isEditing ? subEdit : subCreate,
                        isEditing))
                .maxWidth("580px")
                .borderColor("rgba(139, 92, 246, 0.45)")
                .glowColor("rgba(139, 92, 246, 0.18)")
                .open(isEditing)
                .addBody(form);

        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        String qQuery = (searchQuery != null && !searchQuery.isBlank())
                ? "?q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8) : "";

        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get("paises.search.placeholder"))
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 150px; flex: 1 1 150px;"))
                .build();

        Form searchForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.search"), "app-btn-secondary")
        ).action("/paises").method("GET");
        searchForm.modifier(new Modifier().cssClass("input-row search-form-row"));

        Button newBtn = SaseipFluxUi.actionButton(
                SaseipMessages.get("common.btn.new"),
                "saseipOpenPaisNuevo()",
                "app-btn-primary app-btn-sm");
        newBtn.id("btn-nuevo-pais");

        Row actionsBar = Row.of(
                newBtn,
                SaseipFluxUi.linkButton("/paises/imprimir" + qQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true),
                SaseipFluxUi.linkButton("/paises/exportar-xls" + qQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false)
        );
        actionsBar.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(searchForm, actionsBar);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div dirHeader = Div.of(SaseipFluxUi.sectionTitleNoMargin(SaseipMessages.get("paises.dir.title")), toolbar);
        dirHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> p : paises) {
            String pid = str(p.get("id"));
            String iso = str(p.get("codigoIso"));
            String nombre = str(p.get("nombre"));
            String tel = str(p.get("codigoTelefonico"));
            boolean activo = boolVal(p.get("activo"), true);

            Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
            editBtn.modifier(new Modifier()
                    .attribute("type", "button")
                    .attribute("onclick", "saseipOpenPaisEditar(this)")
                    .attribute("data-id", SaseipLayoutView.esc(pid))
                    .attribute("data-iso", SaseipLayoutView.esc(iso))
                    .attribute("data-nombre", SaseipLayoutView.esc(nombre))
                    .attribute("data-tel", SaseipLayoutView.esc(tel))
                    .attribute("data-activo", String.valueOf(activo))
                    .cssClass("app-btn-primary app-btn-sm"));

            Widget provsBtn = SaseipFluxUi.linkButton(
                    "/provincias?paisId=" + URLEncoder.encode(pid, StandardCharsets.UTF_8),
                    SaseipMessages.get("paises.btn.provincias"),
                    "app-btn-secondary app-btn-sm",
                    false);

            Button delBtn = SaseipFluxUi.confirmDeleteButton("confirm-delete-pais", pid,
                    nombre + (iso.isBlank() ? "" : " (" + iso + ")"));

            Widget actionsCell = Row.of(editBtn, provsBtn, delBtn)
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            rows.add(List.of(
                    SaseipFluxUi.monoBold(iso.isBlank() ? "—" : iso),
                    SaseipFluxUi.bold(nombre),
                    SaseipFluxUi.monoBold(tel.isBlank() ? "—" : tel),
                    SaseipFluxUi.pill(activo ? SaseipMessages.get("geo.estado.activo") : SaseipMessages.get("geo.estado.inactivo"),
                            activo ? "pill-success" : "pill-danger"),
                    actionsCell
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (searchQuery != null && !searchQuery.isBlank()) preserved.put("q", searchQuery);

        Widget table = SaseipFluxUi.paginatedDatatable(
                "paises-datatable",
                List.of(
                        SaseipMessages.get("paises.col.iso"),
                        SaseipMessages.get("paises.col.nombre"),
                        SaseipMessages.get("paises.col.telefono"),
                        SaseipMessages.get("geo.col.estado"),
                        SaseipMessages.get("geo.col.acciones")),
                rows, page, pageSize, "/paises", preserved, SaseipMessages.get("paises.item.label"));

        Widget card = SaseipFluxUi.card(dirHeader, table);
        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-pais",
                SaseipMessages.get("paises.confirm.delete.title"),
                SaseipMessages.get("paises.confirm.delete.msg"),
                SaseipMessages.get("paises.confirm.delete.target"),
                "/paises/eliminar",
                "paisId");

        RawScript script = RawScript.of(buildPaisScript(
                modalId, titleCreate, titleEdit, subCreate, subEdit,
                badgeCreate, badgeEdit, btnRegister, btnSave, alertPrefix));

        return Div.of(card, modal, deleteDialog, script);
    }

    // ================= PROVINCIAS (/provincias) =================

    public static Widget buildProvincias(List<Map<String, Object>> paises,
                                         List<Map<String, Object>> provincias,
                                         String selectedPaisId,
                                         Map<String, Object> editingProvincia,
                                         String searchQuery,
                                         int page,
                                         int pageSize) {
        return buildHierarchicalGeoView(
                "provincia",
                "🗺️",
                "/provincias",
                "paisId",
                "provinciaId",
                paises,
                provincias,
                selectedPaisId,
                editingProvincia,
                searchQuery,
                page,
                pageSize,
                "/distritos?provinciaId=",
                SaseipMessages.get("provincias.btn.distritos"),
                "provincias");
    }

    // ================= DISTRITOS (/distritos) =================

    public static Widget buildDistritos(List<Map<String, Object>> provincias,
                                        List<Map<String, Object>> distritos,
                                        String selectedProvinciaId,
                                        Map<String, Object> editingDistrito,
                                        String searchQuery,
                                        int page,
                                        int pageSize) {
        return buildHierarchicalGeoView(
                "distrito",
                "🏘️",
                "/distritos",
                "provinciaId",
                "distritoId",
                provincias,
                distritos,
                selectedProvinciaId,
                editingDistrito,
                searchQuery,
                page,
                pageSize,
                "/corregimientos?distritoId=",
                SaseipMessages.get("distritos.btn.corregimientos"),
                "distritos");
    }

    // ================= CORREGIMIENTOS (/corregimientos) =================

    public static Widget buildCorregimientos(List<Map<String, Object>> distritos,
                                             List<Map<String, Object>> corregimientos,
                                             String selectedDistritoId,
                                             Map<String, Object> editingCorregimiento,
                                             String searchQuery,
                                             int page,
                                             int pageSize) {
        return buildHierarchicalGeoView(
                "corregimiento",
                "📍",
                "/corregimientos",
                "distritoId",
                "corregimientoId",
                distritos,
                corregimientos,
                selectedDistritoId,
                editingCorregimiento,
                searchQuery,
                page,
                pageSize,
                null,
                null,
                "corregimientos");
    }

    /**
     * Constructor unificado 100% JettraFlux para catálogos territoriales jerárquicos
     * (Provincia→País, Distrito→Provincia, Corregimiento→Distrito), evitando duplicación.
     */
    private static Widget buildHierarchicalGeoView(String key,
                                                   String iconEmoji,
                                                   String basePath,
                                                   String parentParamName,
                                                   String entityIdParamName,
                                                   List<Map<String, Object>> parents,
                                                   List<Map<String, Object>> items,
                                                   String selectedParentId,
                                                   Map<String, Object> editingItem,
                                                   String searchQuery,
                                                   int page,
                                                   int pageSize,
                                                   String childLinkPrefix,
                                                   String childBtnLabel,
                                                   String msgPrefix) {
        boolean isEditing = editingItem != null && !str(editingItem.get("id")).isBlank();
        String editId = isEditing ? str(editingItem.get("id")) : "";
        String editParentId = isEditing
                ? str(editingItem.get(parentParamName))
                : (selectedParentId != null ? selectedParentId : "");
        String editCodigo = isEditing ? str(editingItem.get("codigo")) : "";
        String editNombre = isEditing ? str(editingItem.get("nombre")) : "";
        boolean editActivo = !isEditing || boolVal(editingItem.get("activo"), true);

        Map<String, String> parentLabelById = new LinkedHashMap<>();
        JettraFluxSelect formParentSelect = SaseipFluxUi.select(key + "-parent-select", parentParamName).required(true);
        JettraFluxSelect filterParentSelect = SaseipFluxUi.selectCompact(parentParamName, "min-width: 175px; width: auto;");
        filterParentSelect.addOption("", SaseipMessages.get(msgPrefix + ".filter.all"),
                selectedParentId == null || selectedParentId.isBlank());

        for (Map<String, Object> p : parents) {
            String pid = str(p.get("id"));
            String pNombre = str(p.get("nombre"));
            String pCod = !str(p.get("codigoIso")).isBlank() ? str(p.get("codigoIso")) : str(p.get("codigo"));
            String label = pCod.isBlank() ? pNombre : (pCod + " — " + pNombre);
            parentLabelById.put(pid, label);
            formParentSelect.addOption(pid, label, pid.equals(editParentId));
            filterParentSelect.addOption(pid, label, pid.equals(selectedParentId));
        }

        String modalId = key + "-form-modal";
        String titleCreate = SaseipMessages.get(msgPrefix + ".title.create");
        String titleEdit = SaseipMessages.get(msgPrefix + ".title.edit");
        String subCreate = SaseipMessages.get(msgPrefix + ".sub.create");
        String subEdit = SaseipMessages.get(msgPrefix + ".sub.edit");
        String badgeCreate = SaseipMessages.get("sucursales.modal.badge.create");
        String badgeEdit = SaseipMessages.get("sucursales.modal.badge.edit");
        String btnRegister = SaseipMessages.get(msgPrefix + ".btn.register");
        String btnSave = SaseipMessages.get("common.btn.save_changes");
        String alertPrefix = SaseipMessages.format(msgPrefix + ".editing.alert", "").trim();

        InputHidden hiddenId = InputHidden.of(entityIdParamName, editId);
        hiddenId.id(key + "-modal-id");

        Alert editingAlert = buildEditingAlert(key + "-editing-alert", key + "-editing-alert-text",
                isEditing, isEditing ? SaseipMessages.format(msgPrefix + ".editing.alert", editNombre) : "");

        JettraFluxSelect activoSelect = buildActivoSelect(key + "-activo", editActivo);

        Div rowCodeStatus = Div.of(
                SaseipFluxUi.field(SaseipMessages.get(msgPrefix + ".field.codigo"),
                        SaseipFluxUi.textInputWithId(key + "-codigo", "codigo",
                                SaseipMessages.get(msgPrefix + ".field.codigo.placeholder"), editCodigo, false)),
                SaseipFluxUi.field(SaseipMessages.get("geo.field.estado"), activoSelect)
        );
        rowCodeStatus.modifier(new Modifier().cssClass("saseip-grid-2"));

        Row modalActions = buildModalActions(modalId, key + "-modal-submit", key + "-modal-cancel",
                isEditing, btnRegister, btnSave);

        Form form = Form.of(
                hiddenId,
                editingAlert,
                SaseipFluxUi.field(SaseipMessages.get(msgPrefix + ".field.parent"), formParentSelect),
                SaseipFluxUi.field(SaseipMessages.get(msgPrefix + ".field.nombre"),
                        SaseipFluxUi.textInputWithId(key + "-nombre", "nombre",
                                SaseipMessages.get(msgPrefix + ".field.nombre.placeholder"), editNombre, true)),
                rowCodeStatus,
                modalActions
        ).action(isEditing ? (basePath + "/editar") : basePath).method("POST");
        form.id(key + "-modal-form");

        JettraFluxModal modal = JettraFluxModal.of(modalId)
                .header(buildModalHeader(iconEmoji, modalId, key + "-modal-title", key + "-modal-badge", key + "-modal-subtitle",
                        isEditing ? titleEdit : titleCreate,
                        isEditing ? badgeEdit : badgeCreate,
                        isEditing ? subEdit : subCreate,
                        isEditing))
                .maxWidth("580px")
                .borderColor("rgba(139, 92, 246, 0.45)")
                .glowColor("rgba(139, 92, 246, 0.18)")
                .open(isEditing)
                .addBody(form);

        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        List<String> filterPairs = new ArrayList<>();
        if (selectedParentId != null && !selectedParentId.isBlank()) {
            filterPairs.add(parentParamName + "=" + URLEncoder.encode(selectedParentId, StandardCharsets.UTF_8));
        }
        if (searchQuery != null && !searchQuery.isBlank()) {
            filterPairs.add("q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8));
        }
        String exportQuery = filterPairs.isEmpty() ? "" : "?" + String.join("&", filterPairs);

        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get(msgPrefix + ".search.placeholder"))
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 135px; flex: 1 1 135px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                filterParentSelect,
                searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.filter"), "app-btn-secondary")
        ).action(basePath).method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));

        String openNewFn = "saseipOpenGeoNuevo_" + key;
        String openEditFn = "saseipOpenGeoEditar_" + key;
        String safeDefaultParent = escapeJs(selectedParentId != null ? selectedParentId : "");
        Button newBtn = SaseipFluxUi.actionButton(
                SaseipMessages.get("common.btn.new"),
                openNewFn + "('" + safeDefaultParent + "')",
                "app-btn-primary app-btn-sm");
        newBtn.id("btn-nuevo-" + key);

        Row actionsBar = Row.of(
                newBtn,
                SaseipFluxUi.linkButton(basePath + "/imprimir" + exportQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true),
                SaseipFluxUi.linkButton(basePath + "/exportar-xls" + exportQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false)
        );
        actionsBar.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(filterForm, actionsBar);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div dirHeader = Div.of(SaseipFluxUi.sectionTitleNoMargin(SaseipMessages.get(msgPrefix + ".dir.title")), toolbar);
        dirHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> item : items) {
            String itemId = str(item.get("id"));
            String pId = str(item.get(parentParamName));
            String codigo = str(item.get("codigo"));
            String nombre = str(item.get("nombre"));
            boolean activo = boolVal(item.get("activo"), true);
            String parentLabel = parentLabelById.getOrDefault(pId, pId);

            Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
            editBtn.modifier(new Modifier()
                    .attribute("type", "button")
                    .attribute("onclick", openEditFn + "(this)")
                    .attribute("data-id", SaseipLayoutView.esc(itemId))
                    .attribute("data-parent-id", SaseipLayoutView.esc(pId))
                    .attribute("data-codigo", SaseipLayoutView.esc(codigo))
                    .attribute("data-nombre", SaseipLayoutView.esc(nombre))
                    .attribute("data-activo", String.valueOf(activo))
                    .cssClass("app-btn-primary app-btn-sm"));

            Button delBtn = SaseipFluxUi.confirmDeleteButton("confirm-delete-" + key, itemId,
                    nombre + (codigo.isBlank() ? "" : " (" + codigo + ")"));

            List<Widget> rowBtns = new ArrayList<>();
            rowBtns.add(editBtn);
            if (childLinkPrefix != null && childBtnLabel != null) {
                rowBtns.add(SaseipFluxUi.linkButton(
                        childLinkPrefix + URLEncoder.encode(itemId, StandardCharsets.UTF_8),
                        childBtnLabel, "app-btn-secondary app-btn-sm", false));
            }
            rowBtns.add(delBtn);

            Widget actionsCell = Row.of(rowBtns.toArray(new Widget[0]))
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            rows.add(List.of(
                    SaseipFluxUi.monoBold(codigo.isBlank() ? "—" : codigo),
                    SaseipFluxUi.pill(parentLabel, "pill-primary"),
                    SaseipFluxUi.bold(nombre),
                    SaseipFluxUi.pill(activo ? SaseipMessages.get("geo.estado.activo") : SaseipMessages.get("geo.estado.inactivo"),
                            activo ? "pill-success" : "pill-danger"),
                    actionsCell
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (selectedParentId != null && !selectedParentId.isBlank()) preserved.put(parentParamName, selectedParentId);
        if (searchQuery != null && !searchQuery.isBlank()) preserved.put("q", searchQuery);

        Widget table = SaseipFluxUi.paginatedDatatable(
                msgPrefix + "-datatable",
                List.of(
                        SaseipMessages.get(msgPrefix + ".col.codigo"),
                        SaseipMessages.get(msgPrefix + ".col.parent"),
                        SaseipMessages.get(msgPrefix + ".col.nombre"),
                        SaseipMessages.get("geo.col.estado"),
                        SaseipMessages.get("geo.col.acciones")),
                rows, page, pageSize, basePath, preserved, SaseipMessages.get(msgPrefix + ".item.label"));

        Widget card = SaseipFluxUi.card(dirHeader, table);
        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-" + key,
                SaseipMessages.get(msgPrefix + ".confirm.delete.title"),
                SaseipMessages.get(msgPrefix + ".confirm.delete.msg"),
                SaseipMessages.get(msgPrefix + ".confirm.delete.target"),
                basePath + "/eliminar",
                entityIdParamName);

        RawScript script = RawScript.of(buildHierarchyScript(
                key, basePath, modalId, openNewFn, openEditFn,
                titleCreate, titleEdit, subCreate, subEdit,
                badgeCreate, badgeEdit, btnRegister, btnSave, alertPrefix));

        return Div.of(card, modal, deleteDialog, script);
    }

    private static Alert buildEditingAlert(String alertId, String textId, boolean visible, String text) {
        Text txt = Text.of(text);
        txt.id(textId);
        Alert alert = Alert.of(txt).severity("info");
        alert.id(alertId);
        alert.modifier(new Modifier()
                .cssClass("alert-info")
                .style(visible ? "display: flex;" : "display: none;"));
        return alert;
    }

    private static JettraFluxSelect buildActivoSelect(String id, boolean activo) {
        JettraFluxSelect sel = SaseipFluxUi.select(id, "activo");
        sel.addOption("true", SaseipMessages.get("geo.estado.activo"), activo);
        sel.addOption("false", SaseipMessages.get("geo.estado.inactivo"), !activo);
        return sel;
    }

    private static Row buildModalActions(String modalId, String submitId, String cancelId,
                                         boolean isEditing, String btnRegister, String btnSave) {
        Button submitBtn = Button.of(isEditing ? btnSave : btnRegister);
        submitBtn.id(submitId);
        submitBtn.modifier(new Modifier()
                .attribute("type", "submit")
                .cssClass(isEditing ? "app-btn-warning" : "app-btn-primary"));

        Button cancelBtn = SaseipFluxUi.actionButton(
                SaseipMessages.get("common.btn.cancel"),
                "JettraFluxModal.close('" + modalId + "')",
                "app-btn-secondary");
        cancelBtn.id(cancelId);

        Row row = Row.of(cancelBtn, submitBtn);
        row.modifier(new Modifier()
                .cssClass("input-row")
                .style("justify-content: flex-end; flex-wrap: wrap; gap: 0.55rem; margin-top: 0.9rem; "
                        + "padding-top: 0.85rem; border-top: 1px solid var(--border-subtle);"));
        return row;
    }

    private static Div buildModalHeader(String iconEmoji, String modalId,
                                        String titleId, String badgeId, String subId,
                                        String title, String badge, String subtitle,
                                        boolean isEditing) {
        Header h = Header.of(3, title);
        h.id(titleId);
        h.modifier(new Modifier().style("margin: 0; font-size: 1rem; font-weight: 800; color: var(--text-main);"));

        Badge b = Badge.of(badge);
        b.id(badgeId);
        b.modifier(new Modifier().cssClass(isEditing ? "pill pill-warning" : "pill pill-primary"));

        Row titleRow = Row.of(Span.of(iconEmoji), h, b);
        titleRow.modifier(new Modifier().style("display: flex; align-items: center; gap: 0.5rem; flex-wrap: wrap;"));

        Paragraph sub = Paragraph.of(subtitle);
        sub.id(subId);
        sub.modifier(new Modifier().style("margin: 0.25rem 0 0 0; font-size: 0.78rem; color: var(--text-muted);"));

        Div left = Div.of(titleRow, sub);
        Button closeBtn = Button.of("✕");
        closeBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "JettraFluxModal.close('" + modalId + "')")
                .attribute("aria-label", SaseipMessages.get("common.btn.cancel"))
                .cssClass("app-btn-secondary app-btn-sm")
                .style("padding: 0.25rem 0.55rem; font-weight: 800;"));

        Div header = Div.of(left, closeBtn);
        header.modifier(new Modifier().style(
                "padding: 1rem 1.25rem; border-bottom: 1px solid var(--border-subtle); "
                        + "background: var(--bg-subtle); display: flex; justify-content: space-between; align-items: flex-start; gap: 0.75rem;"));
        return header;
    }

    private static String buildPaisScript(String modalId,
                                          String titleCreate, String titleEdit,
                                          String subCreate, String subEdit,
                                          String badgeCreate, String badgeEdit,
                                          String btnRegister, String btnSave,
                                          String alertPrefix) {
        return """
            function saseipOpenPaisNuevo() {
              var f = document.getElementById('pais-modal-form');
              if (f) f.action = '/paises';
              var idEl = document.getElementById('pais-modal-id');
              if (idEl) idEl.value = '';
              var ab = document.getElementById('pais-editing-alert');
              if (ab) ab.style.display = 'none';
              var t = document.getElementById('pais-modal-title');
              if (t) t.textContent = '%s';
              var s = document.getElementById('pais-modal-subtitle');
              if (s) s.textContent = '%s';
              var b = document.getElementById('pais-modal-badge');
              if (b) { b.textContent = '%s'; b.className = 'pill pill-primary'; }
              var sb = document.getElementById('pais-modal-submit');
              if (sb) { sb.textContent = '%s'; sb.className = 'espresso-button btn btn-primary app-btn-primary'; }
              ['pais-nombre', 'pais-codigo-iso', 'pais-codigo-tel'].forEach(function(id) {
                var el = document.getElementById(id); if (el) el.value = '';
              });
              var act = document.getElementById('pais-activo');
              if (act) act.value = 'true';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            function saseipOpenPaisEditar(btn) {
              if (!btn) return;
              var d = btn.dataset || {};
              var f = document.getElementById('pais-modal-form');
              if (f) f.action = '/paises/editar';
              var idEl = document.getElementById('pais-modal-id');
              if (idEl) idEl.value = d.id || '';
              var ab = document.getElementById('pais-editing-alert');
              var at = document.getElementById('pais-editing-alert-text');
              if (at) at.textContent = '%s ' + (d.nombre || '');
              if (ab) ab.style.display = 'flex';
              var t = document.getElementById('pais-modal-title');
              if (t) t.textContent = '%s';
              var s = document.getElementById('pais-modal-subtitle');
              if (s) s.textContent = '%s';
              var b = document.getElementById('pais-modal-badge');
              if (b) { b.textContent = '%s'; b.className = 'pill pill-warning'; }
              var sb = document.getElementById('pais-modal-submit');
              if (sb) { sb.textContent = '%s'; sb.className = 'espresso-button btn btn-primary app-btn-warning'; }
              var n = document.getElementById('pais-nombre'); if (n) n.value = d.nombre || '';
              var iso = document.getElementById('pais-codigo-iso'); if (iso) iso.value = d.iso || '';
              var tel = document.getElementById('pais-codigo-tel'); if (tel) tel.value = d.tel || '';
              var act = document.getElementById('pais-activo'); if (act) act.value = (d.activo === 'false') ? 'false' : 'true';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            """.formatted(
                escapeJs(titleCreate), escapeJs(subCreate), escapeJs(badgeCreate), escapeJs(btnRegister), escapeJs(modalId),
                escapeJs(alertPrefix), escapeJs(titleEdit), escapeJs(subEdit), escapeJs(badgeEdit), escapeJs(btnSave), escapeJs(modalId)
        );
    }

    private static String buildHierarchyScript(String key, String basePath, String modalId,
                                               String openNewFn, String openEditFn,
                                               String titleCreate, String titleEdit,
                                               String subCreate, String subEdit,
                                               String badgeCreate, String badgeEdit,
                                               String btnRegister, String btnSave,
                                               String alertPrefix) {
        return """
            function %s(defaultParentId) {
              var f = document.getElementById('%s-modal-form');
              if (f) f.action = '%s';
              var idEl = document.getElementById('%s-modal-id');
              if (idEl) idEl.value = '';
              var ab = document.getElementById('%s-editing-alert');
              if (ab) ab.style.display = 'none';
              var t = document.getElementById('%s-modal-title');
              if (t) t.textContent = '%s';
              var s = document.getElementById('%s-modal-subtitle');
              if (s) s.textContent = '%s';
              var b = document.getElementById('%s-modal-badge');
              if (b) { b.textContent = '%s'; b.className = 'pill pill-primary'; }
              var sb = document.getElementById('%s-modal-submit');
              if (sb) { sb.textContent = '%s'; sb.className = 'espresso-button btn btn-primary app-btn-primary'; }
              var ps = document.getElementById('%s-parent-select');
              if (ps) {
                if (defaultParentId) ps.value = defaultParentId;
                else if (ps.options.length > 0) ps.selectedIndex = 0;
              }
              var n = document.getElementById('%s-nombre'); if (n) n.value = '';
              var c = document.getElementById('%s-codigo'); if (c) c.value = '';
              var act = document.getElementById('%s-activo'); if (act) act.value = 'true';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            function %s(btn) {
              if (!btn) return;
              var d = btn.dataset || {};
              var f = document.getElementById('%s-modal-form');
              if (f) f.action = '%s/editar';
              var idEl = document.getElementById('%s-modal-id');
              if (idEl) idEl.value = d.id || '';
              var ab = document.getElementById('%s-editing-alert');
              var at = document.getElementById('%s-editing-alert-text');
              if (at) at.textContent = '%s ' + (d.nombre || '');
              if (ab) ab.style.display = 'flex';
              var t = document.getElementById('%s-modal-title');
              if (t) t.textContent = '%s';
              var s = document.getElementById('%s-modal-subtitle');
              if (s) s.textContent = '%s';
              var b = document.getElementById('%s-modal-badge');
              if (b) { b.textContent = '%s'; b.className = 'pill pill-warning'; }
              var sb = document.getElementById('%s-modal-submit');
              if (sb) { sb.textContent = '%s'; sb.className = 'espresso-button btn btn-primary app-btn-warning'; }
              var ps = document.getElementById('%s-parent-select');
              if (ps && d.parentId) ps.value = d.parentId;
              var n = document.getElementById('%s-nombre'); if (n) n.value = d.nombre || '';
              var c = document.getElementById('%s-codigo'); if (c) c.value = d.codigo || '';
              var act = document.getElementById('%s-activo'); if (act) act.value = (d.activo === 'false') ? 'false' : 'true';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            """.formatted(
                openNewFn, key, escapeJs(basePath), key, key, key, escapeJs(titleCreate),
                key, escapeJs(subCreate), key, escapeJs(badgeCreate), key, escapeJs(btnRegister),
                key, key, key, key, escapeJs(modalId),
                openEditFn, key, escapeJs(basePath), key, key, key, escapeJs(alertPrefix),
                key, escapeJs(titleEdit), key, escapeJs(subEdit), key, escapeJs(badgeEdit),
                key, escapeJs(btnSave), key, key, key, key, escapeJs(modalId)
        );
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static boolean boolVal(Object o, boolean fallback) {
        if (o == null) return fallback;
        if (o instanceof Boolean b) return b;
        return !"false".equalsIgnoreCase(String.valueOf(o).trim());
    }

    private static String escapeJs(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\r", " ")
                .replace("\n", " ");
    }
}
