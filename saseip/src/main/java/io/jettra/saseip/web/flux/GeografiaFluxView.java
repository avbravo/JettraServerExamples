package io.jettra.saseip.web.flux;

import io.jettra.saseip.web.flux.dashboard.SaseipLayoutView;
import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.sync.JettraPageSincronized;
import io.jettra.flux.sync.SyncType;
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
import io.jettra.json.JettraJson;
import io.jettra.saseip.web.i18n.SaseipMessages;
import io.jettra.saseip.web.security.PermissionContext;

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
@JettraPageSincronized(SyncType.ALL)
public final class GeografiaFluxView {

    private static final JettraJson JSON = new JettraJson();

    private GeografiaFluxView() {
    }

    // ================= PAÍSES (/paises) =================

    public static Widget buildPaises(List<Map<String, Object>> paises,
                                     Map<String, Object> editingPais,
                                     String searchQuery,
                                     int page,
                                     int pageSize) {
        boolean canCreate = PermissionContext.canCreate("paises");
        boolean canEdit = PermissionContext.canEdit("paises");
        boolean canDelete = PermissionContext.canDelete("paises");
        boolean canReadProvincias = PermissionContext.canRead("provincias");
        boolean isEditing = canEdit && editingPais != null && !str(editingPais.get("id")).isBlank();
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
                .closeOnClickOutside(false)
                .closeOnEsc(false)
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

        List<Widget> paisToolbarBtns = new ArrayList<>();
        if (canCreate) {
            Button newBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.new"),
                    "saseipOpenPaisNuevo()",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nuevo-pais");
            paisToolbarBtns.add(newBtn);
        }
        paisToolbarBtns.add(SaseipFluxUi.linkButton("/paises/imprimir" + qQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true));
        paisToolbarBtns.add(SaseipFluxUi.linkButton("/paises/exportar-xls" + qQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false));

        Row actionsBar = Row.of(paisToolbarBtns.toArray(new Widget[0]));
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

            List<Widget> rowBtns = new ArrayList<>();
            if (canEdit) {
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
                rowBtns.add(editBtn);
            }
            if (canReadProvincias) {
                rowBtns.add(SaseipFluxUi.linkButton(
                        "/provincias?paisId=" + URLEncoder.encode(pid, StandardCharsets.UTF_8),
                        SaseipMessages.get("paises.btn.provincias"),
                        "app-btn-secondary app-btn-sm",
                        false));
            }
            if (canDelete) {
                rowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-pais", pid,
                        nombre + (iso.isBlank() ? "" : " (" + iso + ")")));
            }
            if (rowBtns.isEmpty()) {
                rowBtns.add(SaseipFluxUi.mutedInline("—"));
            }

            Widget actionsCell = Row.of(rowBtns.toArray(new Widget[0]))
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

        List<Widget> out = new ArrayList<>();
        out.add(card);
        if (canCreate || canEdit) {
            out.add(modal);
            out.add(script);
        }
        if (canDelete) {
            out.add(deleteDialog);
        }
        return Div.of(out.toArray(new Widget[0]));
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

    // ================= DISTRITOS (/distritos) — RF-08 Cascada País -> Provincia -> Distrito =================

    public static Widget buildDistritos(List<Map<String, Object>> paises,
                                        List<Map<String, Object>> provincias,
                                        List<Map<String, Object>> allDistritos,
                                        List<Map<String, Object>> distritos,
                                        String selectedPaisId,
                                        String selectedProvinciaId,
                                        String selectedDistritoId,
                                        Map<String, Object> editingDistrito,
                                        String searchQuery,
                                        int page,
                                        int pageSize) {
        Map<String, String> provToPais = new LinkedHashMap<>();
        Map<String, String> provLabelById = new LinkedHashMap<>();
        for (Map<String, Object> pr : provincias) {
            String prid = str(pr.get("id"));
            provToPais.put(prid, str(pr.get("paisId")));
            provLabelById.put(prid, formatLabel(pr));
        }
        Map<String, String> distToProv = new LinkedHashMap<>();
        for (Map<String, Object> d : allDistritos) {
            distToProv.put(str(d.get("id")), str(d.get("provinciaId")));
        }

        // Resolver selección efectiva de filtro (País -> Provincia -> Distrito)
        String effProvId = notBlank(selectedProvinciaId)
                ? selectedProvinciaId.trim()
                : (notBlank(selectedDistritoId) ? distToProv.getOrDefault(selectedDistritoId.trim(), "") : "");
        String effPaisId = notBlank(selectedPaisId)
                ? selectedPaisId.trim()
                : (notBlank(effProvId) ? provToPais.getOrDefault(effProvId, "") : "");
        String effDistId = notBlank(selectedDistritoId) ? selectedDistritoId.trim() : "";

        boolean isEditing = editingDistrito != null && notBlank(str(editingDistrito.get("id")));
        String editId = isEditing ? str(editingDistrito.get("id")) : "";
        String editProvinciaId = isEditing ? str(editingDistrito.get("provinciaId")) : effProvId;
        String editPaisId = notBlank(editProvinciaId)
                ? provToPais.getOrDefault(editProvinciaId, effPaisId)
                : (notBlank(effPaisId) ? effPaisId : (!paises.isEmpty() ? str(paises.get(0).get("id")) : ""));
        String editCodigo = isEditing ? str(editingDistrito.get("codigo")) : "";
        String editNombre = isEditing ? str(editingDistrito.get("nombre")) : "";
        boolean editActivo = !isEditing || boolVal(editingDistrito.get("activo"), true);

        // ---- Selects del Diálogo Modal: País + Provincia ----
        JettraFluxSelect modalPaisSelect = SaseipFluxUi.select("distrito-pais-select", "paisId")
                .required(true)
                .onChange("saseipModalDistOnPaisChange()");
        for (Map<String, Object> p : paises) {
            String pid = str(p.get("id"));
            modalPaisSelect.addOption(pid, formatLabel(p), pid.equals(editPaisId));
        }

        JettraFluxSelect modalProvSelect = SaseipFluxUi.select("distrito-parent-select", "provinciaId").required(true);
        for (Map<String, Object> pr : provincias) {
            String prid = str(pr.get("id"));
            String pid = str(pr.get("paisId"));
            if (!notBlank(editPaisId) || editPaisId.equals(pid)) {
                modalProvSelect.addOption(prid, formatLabel(pr), prid.equals(editProvinciaId));
            }
        }

        String modalId = "distrito-form-modal";
        String titleCreate = SaseipMessages.get("distritos.title.create");
        String titleEdit = SaseipMessages.get("distritos.title.edit");
        String subCreate = SaseipMessages.get("distritos.sub.create");
        String subEdit = SaseipMessages.get("distritos.sub.edit");
        String badgeCreate = SaseipMessages.get("sucursales.modal.badge.create");
        String badgeEdit = SaseipMessages.get("sucursales.modal.badge.edit");
        String btnRegister = SaseipMessages.get("distritos.btn.register");
        String btnSave = SaseipMessages.get("common.btn.save_changes");
        String alertPrefix = SaseipMessages.format("distritos.editing.alert", "").trim();

        InputHidden hiddenId = InputHidden.of("distritoId", editId);
        hiddenId.id("distrito-modal-id");
        Alert editingAlert = buildEditingAlert("distrito-editing-alert", "distrito-editing-alert-text",
                isEditing, isEditing ? SaseipMessages.format("distritos.editing.alert", editNombre) : "");
        JettraFluxSelect activoSelect = buildActivoSelect("distrito-activo", editActivo);

        Div rowPaisProv = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("provincias.field.parent"), modalPaisSelect),
                SaseipFluxUi.field(SaseipMessages.get("distritos.field.parent"), modalProvSelect)
        );
        rowPaisProv.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowCodeStatus = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("distritos.field.codigo"),
                        SaseipFluxUi.textInputWithId("distrito-codigo", "codigo",
                                SaseipMessages.get("distritos.field.codigo.placeholder"), editCodigo, false)),
                SaseipFluxUi.field(SaseipMessages.get("geo.field.estado"), activoSelect)
        );
        rowCodeStatus.modifier(new Modifier().cssClass("saseip-grid-2"));

        Row modalActions = buildModalActions(modalId, "distrito-modal-submit", "distrito-modal-cancel",
                isEditing, btnRegister, btnSave);

        Form modalForm = Form.of(
                hiddenId,
                editingAlert,
                rowPaisProv,
                SaseipFluxUi.field(SaseipMessages.get("distritos.field.nombre"),
                        SaseipFluxUi.textInputWithId("distrito-nombre", "nombre",
                                SaseipMessages.get("distritos.field.nombre.placeholder"), editNombre, true)),
                rowCodeStatus,
                modalActions
        ).action(isEditing ? "/distritos/editar" : "/distritos").method("POST");
        modalForm.id("distrito-modal-form");

        JettraFluxModal modal = JettraFluxModal.of(modalId)
                .header(buildModalHeader("🏘️", modalId, "distrito-modal-title", "distrito-modal-badge", "distrito-modal-subtitle",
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
                .addBody(modalForm);

        // ---- Barra de Filtros en Cascada: Select One País + Select One Provincia + Select One Distrito ----
        JettraFluxSelect filterPaisSelect = SaseipFluxUi.selectCompactWithId(
                        "dist-filter-pais", "paisId", "min-width: 145px; width: auto;")
                .onChange("saseipFilterDistOnPaisChange()");
        filterPaisSelect.addOption("", SaseipMessages.get("provincias.filter.all"), !notBlank(effPaisId));
        for (Map<String, Object> p : paises) {
            String pid = str(p.get("id"));
            filterPaisSelect.addOption(pid, formatLabel(p), pid.equals(effPaisId));
        }

        JettraFluxSelect filterProvSelect = SaseipFluxUi.selectCompactWithId(
                        "dist-filter-provincia", "provinciaId", "min-width: 155px; width: auto;")
                .onChange("saseipFilterDistOnProvChange()");
        filterProvSelect.addOption("", SaseipMessages.get("distritos.filter.all"), !notBlank(effProvId));
        for (Map<String, Object> pr : provincias) {
            String prid = str(pr.get("id"));
            String pid = str(pr.get("paisId"));
            if (!notBlank(effPaisId) || effPaisId.equals(pid)) {
                filterProvSelect.addOption(prid, formatLabel(pr), prid.equals(effProvId));
            }
        }

        JettraFluxSelect filterDistSelect = SaseipFluxUi.selectCompactWithId(
                        "dist-filter-distrito", "distritoId", "min-width: 155px; width: auto;")
                .onChange("this.form.submit()");
        filterDistSelect.addOption("", SaseipMessages.get("corregimientos.filter.all"), !notBlank(effDistId));
        for (Map<String, Object> d : allDistritos) {
            String did = str(d.get("id"));
            String prid = str(d.get("provinciaId"));
            String pid = provToPais.getOrDefault(prid, "");
            boolean matchPais = !notBlank(effPaisId) || effPaisId.equals(pid);
            boolean matchProv = !notBlank(effProvId) || effProvId.equals(prid);
            if (matchPais && matchProv) {
                filterDistSelect.addOption(did, formatLabel(d), did.equals(effDistId));
            }
        }

        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        List<String> filterPairs = new ArrayList<>();
        Map<String, String> preserved = new LinkedHashMap<>();
        if (notBlank(selectedPaisId)) {
            filterPairs.add("paisId=" + URLEncoder.encode(selectedPaisId, StandardCharsets.UTF_8));
            preserved.put("paisId", selectedPaisId);
        }
        if (notBlank(selectedProvinciaId)) {
            filterPairs.add("provinciaId=" + URLEncoder.encode(selectedProvinciaId, StandardCharsets.UTF_8));
            preserved.put("provinciaId", selectedProvinciaId);
        }
        if (notBlank(selectedDistritoId)) {
            filterPairs.add("distritoId=" + URLEncoder.encode(selectedDistritoId, StandardCharsets.UTF_8));
            preserved.put("distritoId", selectedDistritoId);
        }
        if (notBlank(searchQuery)) {
            filterPairs.add("q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8));
            preserved.put("q", searchQuery);
        }
        String exportQuery = filterPairs.isEmpty() ? "" : "?" + String.join("&", filterPairs);

        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get("distritos.search.placeholder"))
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 130px; flex: 1 1 130px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                filterPaisSelect,
                filterProvSelect,
                filterDistSelect,
                searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.filter"), "app-btn-secondary")
        ).action("/distritos").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));

        boolean canCreate = PermissionContext.canCreate("distritos");
        boolean canEdit = PermissionContext.canEdit("distritos");
        boolean canDelete = PermissionContext.canDelete("distritos");
        boolean canReadCorr = PermissionContext.canRead("corregimientos");

        List<Widget> distToolbarBtns = new ArrayList<>();
        if (canCreate) {
            Button newBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.new"),
                    "saseipOpenGeoNuevo_distrito('" + escapeJs(effPaisId) + "','" + escapeJs(effProvId) + "')",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nuevo-distrito");
            distToolbarBtns.add(newBtn);
        }
        distToolbarBtns.add(SaseipFluxUi.linkButton("/distritos/imprimir" + exportQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true));
        distToolbarBtns.add(SaseipFluxUi.linkButton("/distritos/exportar-xls" + exportQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false));

        Row actionsBar = Row.of(distToolbarBtns.toArray(new Widget[0]));
        actionsBar.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(filterForm, actionsBar);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div dirHeader = Div.of(SaseipFluxUi.sectionTitleNoMargin(SaseipMessages.get("distritos.dir.title")), toolbar);
        dirHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> d : distritos) {
            String did = str(d.get("id"));
            String prid = str(d.get("provinciaId"));
            String pid = provToPais.getOrDefault(prid, "");
            String codigo = str(d.get("codigo"));
            String nombre = str(d.get("nombre"));
            boolean activo = boolVal(d.get("activo"), true);
            String provLabel = provLabelById.getOrDefault(prid, prid);

            List<Widget> distRowBtns = new ArrayList<>();
            if (canEdit) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenGeoEditar_distrito(this)")
                        .attribute("data-id", SaseipLayoutView.esc(did))
                        .attribute("data-pais-id", SaseipLayoutView.esc(pid))
                        .attribute("data-parent-id", SaseipLayoutView.esc(prid))
                        .attribute("data-codigo", SaseipLayoutView.esc(codigo))
                        .attribute("data-nombre", SaseipLayoutView.esc(nombre))
                        .attribute("data-activo", String.valueOf(activo))
                        .cssClass("app-btn-primary app-btn-sm"));
                distRowBtns.add(editBtn);
            }
            if (canReadCorr) {
                distRowBtns.add(SaseipFluxUi.linkButton(
                        "/corregimientos?distritoId=" + URLEncoder.encode(did, StandardCharsets.UTF_8),
                        SaseipMessages.get("distritos.btn.corregimientos"),
                        "app-btn-secondary app-btn-sm",
                        false));
            }
            if (canDelete) {
                distRowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-distrito", did,
                        nombre + (codigo.isBlank() ? "" : " (" + codigo + ")")));
            }
            if (distRowBtns.isEmpty()) distRowBtns.add(SaseipFluxUi.mutedInline("—"));

            Widget actionsCell = Row.of(distRowBtns.toArray(new Widget[0]))
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            rows.add(List.of(
                    SaseipFluxUi.monoBold(codigo.isBlank() ? "—" : codigo),
                    SaseipFluxUi.pill(provLabel, "pill-primary"),
                    SaseipFluxUi.bold(nombre),
                    SaseipFluxUi.pill(activo ? SaseipMessages.get("geo.estado.activo") : SaseipMessages.get("geo.estado.inactivo"),
                            activo ? "pill-success" : "pill-danger"),
                    actionsCell
            ));
        }

        Widget table = SaseipFluxUi.paginatedDatatable(
                "distritos-datatable",
                List.of(
                        SaseipMessages.get("distritos.col.codigo"),
                        SaseipMessages.get("distritos.col.parent"),
                        SaseipMessages.get("distritos.col.nombre"),
                        SaseipMessages.get("geo.col.estado"),
                        SaseipMessages.get("geo.col.acciones")),
                rows, page, pageSize, "/distritos", preserved, SaseipMessages.get("distritos.item.label"));

        Widget card = SaseipFluxUi.card(dirHeader, table);
        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-distrito",
                SaseipMessages.get("distritos.confirm.delete.title"),
                SaseipMessages.get("distritos.confirm.delete.msg"),
                SaseipMessages.get("distritos.confirm.delete.target"),
                "/distritos/eliminar",
                "distritoId");

        RawScript script = RawScript.of(buildDistritoCascadeScript(
                provincias, allDistritos, provToPais, modalId,
                titleCreate, titleEdit, subCreate, subEdit,
                badgeCreate, badgeEdit, btnRegister, btnSave, alertPrefix));

        List<Widget> out = new ArrayList<>();
        out.add(card);
        if (canCreate || canEdit) {
            out.add(modal);
            out.add(script);
        }
        if (canDelete) {
            out.add(deleteDialog);
        }
        return Div.of(out.toArray(new Widget[0]));
    }

    // ================= CORREGIMIENTOS (/corregimientos) — RF-08 Cascada País -> Provincia -> Distrito -> Corregimiento =================

    public static Widget buildCorregimientos(List<Map<String, Object>> paises,
                                             List<Map<String, Object>> provincias,
                                             List<Map<String, Object>> distritos,
                                             List<Map<String, Object>> allCorregimientos,
                                             List<Map<String, Object>> corregimientos,
                                             String selectedPaisId,
                                             String selectedProvinciaId,
                                             String selectedDistritoId,
                                             String selectedCorregimientoId,
                                             Map<String, Object> editingCorregimiento,
                                             String searchQuery,
                                             int page,
                                             int pageSize) {
        Map<String, String> provToPais = new LinkedHashMap<>();
        for (Map<String, Object> pr : provincias) {
            provToPais.put(str(pr.get("id")), str(pr.get("paisId")));
        }
        Map<String, String> distToProv = new LinkedHashMap<>();
        Map<String, String> distLabelById = new LinkedHashMap<>();
        for (Map<String, Object> d : distritos) {
            String did = str(d.get("id"));
            distToProv.put(did, str(d.get("provinciaId")));
            distLabelById.put(did, formatLabel(d));
        }
        Map<String, String> corrToDist = new LinkedHashMap<>();
        for (Map<String, Object> c : allCorregimientos) {
            corrToDist.put(str(c.get("id")), str(c.get("distritoId")));
        }

        // Resolver selección efectiva de filtro (País -> Provincia -> Distrito -> Corregimiento)
        String effCorrId = notBlank(selectedCorregimientoId) ? selectedCorregimientoId.trim() : "";
        String effDistId = notBlank(selectedDistritoId)
                ? selectedDistritoId.trim()
                : (notBlank(effCorrId) ? corrToDist.getOrDefault(effCorrId, "") : "");
        String effProvId = notBlank(selectedProvinciaId)
                ? selectedProvinciaId.trim()
                : (notBlank(effDistId) ? distToProv.getOrDefault(effDistId, "") : "");
        String effPaisId = notBlank(selectedPaisId)
                ? selectedPaisId.trim()
                : (notBlank(effProvId) ? provToPais.getOrDefault(effProvId, "") : "");

        boolean isEditing = editingCorregimiento != null && notBlank(str(editingCorregimiento.get("id")));
        String editId = isEditing ? str(editingCorregimiento.get("id")) : "";
        String editDistritoId = isEditing ? str(editingCorregimiento.get("distritoId")) : effDistId;
        String editProvinciaId = notBlank(editDistritoId)
                ? distToProv.getOrDefault(editDistritoId, effProvId)
                : effProvId;
        String editPaisId = notBlank(editProvinciaId)
                ? provToPais.getOrDefault(editProvinciaId, effPaisId)
                : (notBlank(effPaisId) ? effPaisId : (!paises.isEmpty() ? str(paises.get(0).get("id")) : ""));
        String editCodigo = isEditing ? str(editingCorregimiento.get("codigo")) : "";
        String editNombre = isEditing ? str(editingCorregimiento.get("nombre")) : "";
        boolean editActivo = !isEditing || boolVal(editingCorregimiento.get("activo"), true);

        // ---- Selects del Diálogo Modal: País + Provincia + Distrito ----
        JettraFluxSelect modalPaisSelect = SaseipFluxUi.select("corregimiento-pais-select", "paisId")
                .required(true)
                .onChange("saseipModalCorrOnPaisChange()");
        for (Map<String, Object> p : paises) {
            String pid = str(p.get("id"));
            modalPaisSelect.addOption(pid, formatLabel(p), pid.equals(editPaisId));
        }

        JettraFluxSelect modalProvSelect = SaseipFluxUi.select("corregimiento-provincia-select", "provinciaId")
                .required(true)
                .onChange("saseipModalCorrOnProvChange()");
        for (Map<String, Object> pr : provincias) {
            String prid = str(pr.get("id"));
            String pid = str(pr.get("paisId"));
            if (!notBlank(editPaisId) || editPaisId.equals(pid)) {
                modalProvSelect.addOption(prid, formatLabel(pr), prid.equals(editProvinciaId));
            }
        }

        JettraFluxSelect modalDistSelect = SaseipFluxUi.select("corregimiento-parent-select", "distritoId").required(true);
        for (Map<String, Object> d : distritos) {
            String did = str(d.get("id"));
            String prid = str(d.get("provinciaId"));
            String pid = provToPais.getOrDefault(prid, "");
            boolean matchPais = !notBlank(editPaisId) || editPaisId.equals(pid);
            boolean matchProv = !notBlank(editProvinciaId) || editProvinciaId.equals(prid);
            if (matchPais && matchProv) {
                modalDistSelect.addOption(did, formatLabel(d), did.equals(editDistritoId));
            }
        }

        String modalId = "corregimiento-form-modal";
        String titleCreate = SaseipMessages.get("corregimientos.title.create");
        String titleEdit = SaseipMessages.get("corregimientos.title.edit");
        String subCreate = SaseipMessages.get("corregimientos.sub.create");
        String subEdit = SaseipMessages.get("corregimientos.sub.edit");
        String badgeCreate = SaseipMessages.get("sucursales.modal.badge.create");
        String badgeEdit = SaseipMessages.get("sucursales.modal.badge.edit");
        String btnRegister = SaseipMessages.get("corregimientos.btn.register");
        String btnSave = SaseipMessages.get("common.btn.save_changes");
        String alertPrefix = SaseipMessages.format("corregimientos.editing.alert", "").trim();

        InputHidden hiddenId = InputHidden.of("corregimientoId", editId);
        hiddenId.id("corregimiento-modal-id");
        Alert editingAlert = buildEditingAlert("corregimiento-editing-alert", "corregimiento-editing-alert-text",
                isEditing, isEditing ? SaseipMessages.format("corregimientos.editing.alert", editNombre) : "");
        JettraFluxSelect activoSelect = buildActivoSelect("corregimiento-activo", editActivo);

        Div rowPaisProv = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("provincias.field.parent"), modalPaisSelect),
                SaseipFluxUi.field(SaseipMessages.get("distritos.field.parent"), modalProvSelect)
        );
        rowPaisProv.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowCodeStatus = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("corregimientos.field.codigo"),
                        SaseipFluxUi.textInputWithId("corregimiento-codigo", "codigo",
                                SaseipMessages.get("corregimientos.field.codigo.placeholder"), editCodigo, false)),
                SaseipFluxUi.field(SaseipMessages.get("geo.field.estado"), activoSelect)
        );
        rowCodeStatus.modifier(new Modifier().cssClass("saseip-grid-2"));

        Row modalActions = buildModalActions(modalId, "corregimiento-modal-submit", "corregimiento-modal-cancel",
                isEditing, btnRegister, btnSave);

        Form modalForm = Form.of(
                hiddenId,
                editingAlert,
                rowPaisProv,
                SaseipFluxUi.field(SaseipMessages.get("corregimientos.field.parent"), modalDistSelect),
                SaseipFluxUi.field(SaseipMessages.get("corregimientos.field.nombre"),
                        SaseipFluxUi.textInputWithId("corregimiento-nombre", "nombre",
                                SaseipMessages.get("corregimientos.field.nombre.placeholder"), editNombre, true)),
                rowCodeStatus,
                modalActions
        ).action(isEditing ? "/corregimientos/editar" : "/corregimientos").method("POST");
        modalForm.id("corregimiento-modal-form");

        JettraFluxModal modal = JettraFluxModal.of(modalId)
                .header(buildModalHeader("📍", modalId, "corregimiento-modal-title", "corregimiento-modal-badge", "corregimiento-modal-subtitle",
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
                .addBody(modalForm);

        // ---- Barra de Filtros en Cascada: País + Provincia + Distrito + Corregimiento ----
        JettraFluxSelect filterPaisSelect = SaseipFluxUi.selectCompactWithId(
                        "corr-filter-pais", "paisId", "min-width: 135px; width: auto;")
                .onChange("saseipFilterCorrOnPaisChange()");
        filterPaisSelect.addOption("", SaseipMessages.get("provincias.filter.all"), !notBlank(effPaisId));
        for (Map<String, Object> p : paises) {
            String pid = str(p.get("id"));
            filterPaisSelect.addOption(pid, formatLabel(p), pid.equals(effPaisId));
        }

        JettraFluxSelect filterProvSelect = SaseipFluxUi.selectCompactWithId(
                        "corr-filter-provincia", "provinciaId", "min-width: 145px; width: auto;")
                .onChange("saseipFilterCorrOnProvChange()");
        filterProvSelect.addOption("", SaseipMessages.get("distritos.filter.all"), !notBlank(effProvId));
        for (Map<String, Object> pr : provincias) {
            String prid = str(pr.get("id"));
            String pid = str(pr.get("paisId"));
            if (!notBlank(effPaisId) || effPaisId.equals(pid)) {
                filterProvSelect.addOption(prid, formatLabel(pr), prid.equals(effProvId));
            }
        }

        JettraFluxSelect filterDistSelect = SaseipFluxUi.selectCompactWithId(
                        "corr-filter-distrito", "distritoId", "min-width: 145px; width: auto;")
                .onChange("saseipFilterCorrOnDistChange()");
        filterDistSelect.addOption("", SaseipMessages.get("corregimientos.filter.all"), !notBlank(effDistId));
        for (Map<String, Object> d : distritos) {
            String did = str(d.get("id"));
            String prid = str(d.get("provinciaId"));
            String pid = provToPais.getOrDefault(prid, "");
            boolean matchPais = !notBlank(effPaisId) || effPaisId.equals(pid);
            boolean matchProv = !notBlank(effProvId) || effProvId.equals(prid);
            if (matchPais && matchProv) {
                filterDistSelect.addOption(did, formatLabel(d), did.equals(effDistId));
            }
        }

        JettraFluxSelect filterCorrSelect = SaseipFluxUi.selectCompactWithId(
                        "corr-filter-corregimiento", "corregimientoId", "min-width: 155px; width: auto;")
                .onChange("this.form.submit()");
        filterCorrSelect.addOption("", SaseipMessages.get("corregimientos.filter.all_corregimientos"), !notBlank(effCorrId));
        for (Map<String, Object> c : allCorregimientos) {
            String cid = str(c.get("id"));
            String did = str(c.get("distritoId"));
            String prid = distToProv.getOrDefault(did, "");
            String pid = provToPais.getOrDefault(prid, "");
            boolean matchPais = !notBlank(effPaisId) || effPaisId.equals(pid);
            boolean matchProv = !notBlank(effProvId) || effProvId.equals(prid);
            boolean matchDist = !notBlank(effDistId) || effDistId.equals(did);
            if (matchPais && matchProv && matchDist) {
                filterCorrSelect.addOption(cid, formatLabel(c), cid.equals(effCorrId));
            }
        }

        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        List<String> filterPairs = new ArrayList<>();
        Map<String, String> preserved = new LinkedHashMap<>();
        if (notBlank(selectedPaisId)) {
            filterPairs.add("paisId=" + URLEncoder.encode(selectedPaisId, StandardCharsets.UTF_8));
            preserved.put("paisId", selectedPaisId);
        }
        if (notBlank(selectedProvinciaId)) {
            filterPairs.add("provinciaId=" + URLEncoder.encode(selectedProvinciaId, StandardCharsets.UTF_8));
            preserved.put("provinciaId", selectedProvinciaId);
        }
        if (notBlank(selectedDistritoId)) {
            filterPairs.add("distritoId=" + URLEncoder.encode(selectedDistritoId, StandardCharsets.UTF_8));
            preserved.put("distritoId", selectedDistritoId);
        }
        if (notBlank(selectedCorregimientoId)) {
            filterPairs.add("corregimientoId=" + URLEncoder.encode(selectedCorregimientoId, StandardCharsets.UTF_8));
            preserved.put("corregimientoId", selectedCorregimientoId);
        }
        if (notBlank(searchQuery)) {
            filterPairs.add("q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8));
            preserved.put("q", searchQuery);
        }
        String exportQuery = filterPairs.isEmpty() ? "" : "?" + String.join("&", filterPairs);

        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get("corregimientos.search.placeholder"))
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 125px; flex: 1 1 125px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                filterPaisSelect,
                filterProvSelect,
                filterDistSelect,
                filterCorrSelect,
                searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.filter"), "app-btn-secondary")
        ).action("/corregimientos").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));

        boolean canCreate = PermissionContext.canCreate("corregimientos");
        boolean canEdit = PermissionContext.canEdit("corregimientos");
        boolean canDelete = PermissionContext.canDelete("corregimientos");

        List<Widget> corrToolbarBtns = new ArrayList<>();
        if (canCreate) {
            Button newBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.new"),
                    "saseipOpenGeoNuevo_corregimiento('" + escapeJs(effPaisId) + "','" + escapeJs(effProvId) + "','" + escapeJs(effDistId) + "')",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nuevo-corregimiento");
            corrToolbarBtns.add(newBtn);
        }
        corrToolbarBtns.add(SaseipFluxUi.linkButton("/corregimientos/imprimir" + exportQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true));
        corrToolbarBtns.add(SaseipFluxUi.linkButton("/corregimientos/exportar-xls" + exportQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false));

        Row actionsBar = Row.of(corrToolbarBtns.toArray(new Widget[0]));
        actionsBar.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(filterForm, actionsBar);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div dirHeader = Div.of(SaseipFluxUi.sectionTitleNoMargin(SaseipMessages.get("corregimientos.dir.title")), toolbar);
        dirHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> c : corregimientos) {
            String cid = str(c.get("id"));
            String did = str(c.get("distritoId"));
            String prid = distToProv.getOrDefault(did, "");
            String pid = provToPais.getOrDefault(prid, "");
            String codigo = str(c.get("codigo"));
            String nombre = str(c.get("nombre"));
            boolean activo = boolVal(c.get("activo"), true);
            String distLabel = distLabelById.getOrDefault(did, did);

            List<Widget> corrRowBtns = new ArrayList<>();
            if (canEdit) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenGeoEditar_corregimiento(this)")
                        .attribute("data-id", SaseipLayoutView.esc(cid))
                        .attribute("data-pais-id", SaseipLayoutView.esc(pid))
                        .attribute("data-provincia-id", SaseipLayoutView.esc(prid))
                        .attribute("data-parent-id", SaseipLayoutView.esc(did))
                        .attribute("data-codigo", SaseipLayoutView.esc(codigo))
                        .attribute("data-nombre", SaseipLayoutView.esc(nombre))
                        .attribute("data-activo", String.valueOf(activo))
                        .cssClass("app-btn-primary app-btn-sm"));
                corrRowBtns.add(editBtn);
            }
            if (canDelete) {
                corrRowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-corregimiento", cid,
                        nombre + (codigo.isBlank() ? "" : " (" + codigo + ")")));
            }
            if (corrRowBtns.isEmpty()) corrRowBtns.add(SaseipFluxUi.mutedInline("—"));

            Widget actionsCell = Row.of(corrRowBtns.toArray(new Widget[0]))
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            rows.add(List.of(
                    SaseipFluxUi.monoBold(codigo.isBlank() ? "—" : codigo),
                    SaseipFluxUi.pill(distLabel, "pill-primary"),
                    SaseipFluxUi.bold(nombre),
                    SaseipFluxUi.pill(activo ? SaseipMessages.get("geo.estado.activo") : SaseipMessages.get("geo.estado.inactivo"),
                            activo ? "pill-success" : "pill-danger"),
                    actionsCell
            ));
        }

        Widget table = SaseipFluxUi.paginatedDatatable(
                "corregimientos-datatable",
                List.of(
                        SaseipMessages.get("corregimientos.col.codigo"),
                        SaseipMessages.get("corregimientos.col.parent"),
                        SaseipMessages.get("corregimientos.col.nombre"),
                        SaseipMessages.get("geo.col.estado"),
                        SaseipMessages.get("geo.col.acciones")),
                rows, page, pageSize, "/corregimientos", preserved, SaseipMessages.get("corregimientos.item.label"));

        Widget card = SaseipFluxUi.card(dirHeader, table);
        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-corregimiento",
                SaseipMessages.get("corregimientos.confirm.delete.title"),
                SaseipMessages.get("corregimientos.confirm.delete.msg"),
                SaseipMessages.get("corregimientos.confirm.delete.target"),
                "/corregimientos/eliminar",
                "corregimientoId");

        RawScript script = RawScript.of(buildCorregimientoCascadeScript(
                provincias, distritos, allCorregimientos, provToPais, distToProv, modalId,
                titleCreate, titleEdit, subCreate, subEdit,
                badgeCreate, badgeEdit, btnRegister, btnSave, alertPrefix));

        List<Widget> out = new ArrayList<>();
        out.add(card);
        if (canCreate || canEdit) {
            out.add(modal);
            out.add(script);
        }
        if (canDelete) {
            out.add(deleteDialog);
        }
        return Div.of(out.toArray(new Widget[0]));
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
        JettraFluxSelect filterParentSelect = SaseipFluxUi.selectCompactWithId(
                        key + "-filter-parent", parentParamName, "min-width: 175px; width: auto;")
                .onChange("this.form.submit()");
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
                .closeOnClickOutside(false)
                .closeOnEsc(false)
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
                InputHidden.of("page", "1"),
                InputHidden.of("size", String.valueOf(safeSize)),
                filterParentSelect,
                searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.filter"), "app-btn-secondary")
        ).action(basePath).method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));

        boolean canCreate = PermissionContext.canCreate(msgPrefix);
        boolean canEdit = PermissionContext.canEdit(msgPrefix);
        boolean canDelete = PermissionContext.canDelete(msgPrefix);

        String openNewFn = "saseipOpenGeoNuevo_" + key;
        String openEditFn = "saseipOpenGeoEditar_" + key;
        String safeDefaultParent = escapeJs(selectedParentId != null ? selectedParentId : "");
        List<Widget> hierToolbarBtns = new ArrayList<>();
        if (canCreate) {
            Button newBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.new"),
                    openNewFn + "('" + safeDefaultParent + "')",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nuevo-" + key);
            hierToolbarBtns.add(newBtn);
        }
        hierToolbarBtns.add(SaseipFluxUi.linkButton(basePath + "/imprimir" + exportQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true));
        hierToolbarBtns.add(SaseipFluxUi.linkButton(basePath + "/exportar-xls" + exportQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false));

        Row actionsBar = Row.of(hierToolbarBtns.toArray(new Widget[0]));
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

            List<Widget> rowBtns = new ArrayList<>();
            if (canEdit) {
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
                rowBtns.add(editBtn);
            }
            if (childLinkPrefix != null && childBtnLabel != null) {
                rowBtns.add(SaseipFluxUi.linkButton(
                        childLinkPrefix + URLEncoder.encode(itemId, StandardCharsets.UTF_8),
                        childBtnLabel, "app-btn-secondary app-btn-sm", false));
            }
            if (canDelete) {
                rowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-" + key, itemId,
                        nombre + (codigo.isBlank() ? "" : " (" + codigo + ")")));
            }
            if (rowBtns.isEmpty()) rowBtns.add(SaseipFluxUi.mutedInline("—"));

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

        List<Widget> out = new ArrayList<>();
        out.add(card);
        if (canCreate || canEdit) {
            out.add(modal);
            out.add(script);
        }
        if (canDelete) {
            out.add(deleteDialog);
        }
        return Div.of(out.toArray(new Widget[0]));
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

    private static String buildDistritoCascadeScript(List<Map<String, Object>> provincias,
                                                     List<Map<String, Object>> distritos,
                                                     Map<String, String> provToPais,
                                                     String modalId,
                                                     String titleCreate, String titleEdit,
                                                     String subCreate, String subEdit,
                                                     String badgeCreate, String badgeEdit,
                                                     String btnRegister, String btnSave,
                                                     String alertPrefix) {
        String provsJson = toCascadeJson(provincias, "paisId", null);
        String distsJson = toCascadeJson(distritos, "provinciaId", provToPais);
        String allProvLabel = SaseipMessages.get("distritos.filter.all");
        String allDistLabel = SaseipMessages.get("corregimientos.filter.all");
        return """
            var __saseipDistProvs = %s;
            var __saseipDistItems = %s;
            function __saseipFillSelect(sel, list, emptyLabel, selectedVal) {
              if (!sel) return;
              sel.innerHTML = '';
              if (emptyLabel !== null) {
                var o0 = document.createElement('option');
                o0.value = '';
                o0.textContent = emptyLabel;
                sel.appendChild(o0);
              }
              list.forEach(function(it) {
                var o = document.createElement('option');
                o.value = it.id;
                o.textContent = it.label;
                if (selectedVal && it.id === selectedVal) o.selected = true;
                sel.appendChild(o);
              });
              if (selectedVal) sel.value = selectedVal;
            }
            function saseipFilterDistOnPaisChange() {
              var paisSel = document.getElementById('dist-filter-pais');
              var provSel = document.getElementById('dist-filter-provincia');
              var distSel = document.getElementById('dist-filter-distrito');
              var pid = paisSel ? paisSel.value : '';
              var filteredProvs = pid ? __saseipDistProvs.filter(function(p){ return p.parentId === pid; }) : __saseipDistProvs;
              var firstProvId = (pid && filteredProvs.length > 0) ? filteredProvs[0].id : '';
              __saseipFillSelect(provSel, filteredProvs, '%s', firstProvId);
              var filteredDists = __saseipDistItems.filter(function(d){
                if (firstProvId && d.parentId !== firstProvId) return false;
                if (pid && d.grandParentId !== pid) return false;
                return true;
              });
              __saseipFillSelect(distSel, filteredDists, '%s', '');
              if (paisSel && paisSel.form) paisSel.form.submit();
            }
            function saseipFilterDistOnProvChange() {
              var paisSel = document.getElementById('dist-filter-pais');
              var provSel = document.getElementById('dist-filter-provincia');
              var distSel = document.getElementById('dist-filter-distrito');
              var pid = paisSel ? paisSel.value : '';
              var prid = provSel ? provSel.value : '';
              var filteredDists = __saseipDistItems.filter(function(d){
                if (prid && d.parentId !== prid) return false;
                if (pid && d.grandParentId !== pid) return false;
                return true;
              });
              __saseipFillSelect(distSel, filteredDists, '%s', '');
              if (provSel && provSel.form) provSel.form.submit();
            }
            function saseipModalDistOnPaisChange(selectedProvId) {
              var paisSel = document.getElementById('distrito-pais-select');
              var provSel = document.getElementById('distrito-parent-select');
              var pid = paisSel ? paisSel.value : '';
              var filteredProvs = pid ? __saseipDistProvs.filter(function(p){ return p.parentId === pid; }) : __saseipDistProvs;
              __saseipFillSelect(provSel, filteredProvs, null, selectedProvId || '');
            }
            function saseipOpenGeoNuevo_distrito(defaultPaisId, defaultProvId) {
              var f = document.getElementById('distrito-modal-form');
              if (f) f.action = '/distritos';
              var idEl = document.getElementById('distrito-modal-id');
              if (idEl) idEl.value = '';
              var ab = document.getElementById('distrito-editing-alert');
              if (ab) ab.style.display = 'none';
              var t = document.getElementById('distrito-modal-title');
              if (t) t.textContent = '%s';
              var s = document.getElementById('distrito-modal-subtitle');
              if (s) s.textContent = '%s';
              var b = document.getElementById('distrito-modal-badge');
              if (b) { b.textContent = '%s'; b.className = 'pill pill-primary'; }
              var sb = document.getElementById('distrito-modal-submit');
              if (sb) { sb.textContent = '%s'; sb.className = 'espresso-button btn btn-primary app-btn-primary'; }
              var paisSel = document.getElementById('distrito-pais-select');
              if (paisSel) {
                if (defaultPaisId) paisSel.value = defaultPaisId;
                else if (paisSel.options.length > 0) paisSel.selectedIndex = 0;
              }
              saseipModalDistOnPaisChange(defaultProvId || '');
              var n = document.getElementById('distrito-nombre'); if (n) n.value = '';
              var c = document.getElementById('distrito-codigo'); if (c) c.value = '';
              var act = document.getElementById('distrito-activo'); if (act) act.value = 'true';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            function saseipOpenGeoEditar_distrito(btn) {
              if (!btn) return;
              var d = btn.dataset || {};
              var f = document.getElementById('distrito-modal-form');
              if (f) f.action = '/distritos/editar';
              var idEl = document.getElementById('distrito-modal-id');
              if (idEl) idEl.value = d.id || '';
              var ab = document.getElementById('distrito-editing-alert');
              var at = document.getElementById('distrito-editing-alert-text');
              if (at) at.textContent = '%s ' + (d.nombre || '');
              if (ab) ab.style.display = 'flex';
              var t = document.getElementById('distrito-modal-title');
              if (t) t.textContent = '%s';
              var s = document.getElementById('distrito-modal-subtitle');
              if (s) s.textContent = '%s';
              var b = document.getElementById('distrito-modal-badge');
              if (b) { b.textContent = '%s'; b.className = 'pill pill-warning'; }
              var sb = document.getElementById('distrito-modal-submit');
              if (sb) { sb.textContent = '%s'; sb.className = 'espresso-button btn btn-primary app-btn-warning'; }
              var paisSel = document.getElementById('distrito-pais-select');
              if (paisSel && d.paisId) paisSel.value = d.paisId;
              saseipModalDistOnPaisChange(d.parentId || '');
              var n = document.getElementById('distrito-nombre'); if (n) n.value = d.nombre || '';
              var c = document.getElementById('distrito-codigo'); if (c) c.value = d.codigo || '';
              var act = document.getElementById('distrito-activo'); if (act) act.value = (d.activo === 'false') ? 'false' : 'true';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            """.formatted(
                provsJson, distsJson,
                escapeJs(allProvLabel), escapeJs(allDistLabel), escapeJs(allDistLabel),
                escapeJs(titleCreate), escapeJs(subCreate), escapeJs(badgeCreate), escapeJs(btnRegister), escapeJs(modalId),
                escapeJs(alertPrefix), escapeJs(titleEdit), escapeJs(subEdit), escapeJs(badgeEdit), escapeJs(btnSave), escapeJs(modalId)
        );
    }

    private static String buildCorregimientoCascadeScript(List<Map<String, Object>> provincias,
                                                          List<Map<String, Object>> distritos,
                                                          List<Map<String, Object>> corregimientos,
                                                          Map<String, String> provToPais,
                                                          Map<String, String> distToProv,
                                                          String modalId,
                                                          String titleCreate, String titleEdit,
                                                          String subCreate, String subEdit,
                                                          String badgeCreate, String badgeEdit,
                                                          String btnRegister, String btnSave,
                                                          String alertPrefix) {
        String provsJson = toCascadeJson(provincias, "paisId", null);
        String distsJson = toCascadeJson(distritos, "provinciaId", provToPais);
        List<Map<String, Object>> corrNodes = new ArrayList<>();
        for (Map<String, Object> c : corregimientos) {
            String cid = str(c.get("id"));
            String did = str(c.get("distritoId"));
            String prid = distToProv.getOrDefault(did, "");
            String pid = provToPais.getOrDefault(prid, "");
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", cid);
            node.put("parentId", did);
            node.put("provId", prid);
            node.put("paisId", pid);
            node.put("label", formatLabel(c));
            corrNodes.add(node);
        }
        String corrsJson = JSON.toJson(corrNodes);
        String allProvLabel = SaseipMessages.get("distritos.filter.all");
        String allDistLabel = SaseipMessages.get("corregimientos.filter.all");
        String allCorrLabel = SaseipMessages.get("corregimientos.filter.all_corregimientos");
        return """
            var __saseipCorrProvs = %s;
            var __saseipCorrDists = %s;
            var __saseipCorrItems = %s;
            function __saseipFillCorrSelect(sel, list, emptyLabel, selectedVal) {
              if (!sel) return;
              sel.innerHTML = '';
              if (emptyLabel !== null) {
                var o0 = document.createElement('option');
                o0.value = '';
                o0.textContent = emptyLabel;
                sel.appendChild(o0);
              }
              list.forEach(function(it) {
                var o = document.createElement('option');
                o.value = it.id;
                o.textContent = it.label;
                if (selectedVal && it.id === selectedVal) o.selected = true;
                sel.appendChild(o);
              });
              if (selectedVal) sel.value = selectedVal;
            }
            function saseipFilterCorrOnPaisChange() {
              var paisSel = document.getElementById('corr-filter-pais');
              var provSel = document.getElementById('corr-filter-provincia');
              var distSel = document.getElementById('corr-filter-distrito');
              var corrSel = document.getElementById('corr-filter-corregimiento');
              var pid = paisSel ? paisSel.value : '';
              var provs = pid ? __saseipCorrProvs.filter(function(p){ return p.parentId === pid; }) : __saseipCorrProvs;
              var firstProvId = (pid && provs.length > 0) ? provs[0].id : '';
              __saseipFillCorrSelect(provSel, provs, '%s', firstProvId);
              var dists = __saseipCorrDists.filter(function(d){
                if (firstProvId && d.parentId !== firstProvId) return false;
                if (pid && d.grandParentId !== pid) return false;
                return true;
              });
              var firstDistId = (firstProvId && dists.length > 0) ? dists[0].id : '';
              __saseipFillCorrSelect(distSel, dists, '%s', firstDistId);
              var corrs = __saseipCorrItems.filter(function(c){
                if (firstDistId && c.parentId !== firstDistId) return false;
                if (firstProvId && c.provId !== firstProvId) return false;
                if (pid && c.paisId !== pid) return false;
                return true;
              });
              __saseipFillCorrSelect(corrSel, corrs, '%s', '');
              if (paisSel && paisSel.form) paisSel.form.submit();
            }
            function saseipFilterCorrOnProvChange() {
              var paisSel = document.getElementById('corr-filter-pais');
              var provSel = document.getElementById('corr-filter-provincia');
              var distSel = document.getElementById('corr-filter-distrito');
              var corrSel = document.getElementById('corr-filter-corregimiento');
              var pid = paisSel ? paisSel.value : '';
              var prid = provSel ? provSel.value : '';
              var dists = __saseipCorrDists.filter(function(d){
                if (prid && d.parentId !== prid) return false;
                if (pid && d.grandParentId !== pid) return false;
                return true;
              });
              var firstDistId = (prid && dists.length > 0) ? dists[0].id : '';
              __saseipFillCorrSelect(distSel, dists, '%s', firstDistId);
              var corrs = __saseipCorrItems.filter(function(c){
                if (firstDistId && c.parentId !== firstDistId) return false;
                if (prid && c.provId !== prid) return false;
                if (pid && c.paisId !== pid) return false;
                return true;
              });
              __saseipFillCorrSelect(corrSel, corrs, '%s', '');
              if (provSel && provSel.form) provSel.form.submit();
            }
            function saseipFilterCorrOnDistChange() {
              var paisSel = document.getElementById('corr-filter-pais');
              var provSel = document.getElementById('corr-filter-provincia');
              var distSel = document.getElementById('corr-filter-distrito');
              var corrSel = document.getElementById('corr-filter-corregimiento');
              var pid = paisSel ? paisSel.value : '';
              var prid = provSel ? provSel.value : '';
              var did = distSel ? distSel.value : '';
              var corrs = __saseipCorrItems.filter(function(c){
                if (did && c.parentId !== did) return false;
                if (prid && c.provId !== prid) return false;
                if (pid && c.paisId !== pid) return false;
                return true;
              });
              __saseipFillCorrSelect(corrSel, corrs, '%s', '');
              if (distSel && distSel.form) distSel.form.submit();
            }
            function saseipModalCorrOnPaisChange(selectedProvId, selectedDistId) {
              var paisSel = document.getElementById('corregimiento-pais-select');
              var provSel = document.getElementById('corregimiento-provincia-select');
              var pid = paisSel ? paisSel.value : '';
              var provs = pid ? __saseipCorrProvs.filter(function(p){ return p.parentId === pid; }) : __saseipCorrProvs;
              __saseipFillCorrSelect(provSel, provs, null, selectedProvId || '');
              saseipModalCorrOnProvChange(selectedDistId || '');
            }
            function saseipModalCorrOnProvChange(selectedDistId) {
              var paisSel = document.getElementById('corregimiento-pais-select');
              var provSel = document.getElementById('corregimiento-provincia-select');
              var distSel = document.getElementById('corregimiento-parent-select');
              var pid = paisSel ? paisSel.value : '';
              var prid = provSel ? provSel.value : '';
              var dists = __saseipCorrDists.filter(function(d){
                if (prid && d.parentId !== prid) return false;
                if (pid && d.grandParentId !== pid) return false;
                return true;
              });
              __saseipFillCorrSelect(distSel, dists, null, selectedDistId || '');
            }
            function saseipOpenGeoNuevo_corregimiento(defaultPaisId, defaultProvId, defaultDistId) {
              var f = document.getElementById('corregimiento-modal-form');
              if (f) f.action = '/corregimientos';
              var idEl = document.getElementById('corregimiento-modal-id');
              if (idEl) idEl.value = '';
              var ab = document.getElementById('corregimiento-editing-alert');
              if (ab) ab.style.display = 'none';
              var t = document.getElementById('corregimiento-modal-title');
              if (t) t.textContent = '%s';
              var s = document.getElementById('corregimiento-modal-subtitle');
              if (s) s.textContent = '%s';
              var b = document.getElementById('corregimiento-modal-badge');
              if (b) { b.textContent = '%s'; b.className = 'pill pill-primary'; }
              var sb = document.getElementById('corregimiento-modal-submit');
              if (sb) { sb.textContent = '%s'; sb.className = 'espresso-button btn btn-primary app-btn-primary'; }
              var paisSel = document.getElementById('corregimiento-pais-select');
              if (paisSel) {
                if (defaultPaisId) paisSel.value = defaultPaisId;
                else if (paisSel.options.length > 0) paisSel.selectedIndex = 0;
              }
              saseipModalCorrOnPaisChange(defaultProvId || '', defaultDistId || '');
              var n = document.getElementById('corregimiento-nombre'); if (n) n.value = '';
              var c = document.getElementById('corregimiento-codigo'); if (c) c.value = '';
              var act = document.getElementById('corregimiento-activo'); if (act) act.value = 'true';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            function saseipOpenGeoEditar_corregimiento(btn) {
              if (!btn) return;
              var d = btn.dataset || {};
              var f = document.getElementById('corregimiento-modal-form');
              if (f) f.action = '/corregimientos/editar';
              var idEl = document.getElementById('corregimiento-modal-id');
              if (idEl) idEl.value = d.id || '';
              var ab = document.getElementById('corregimiento-editing-alert');
              var at = document.getElementById('corregimiento-editing-alert-text');
              if (at) at.textContent = '%s ' + (d.nombre || '');
              if (ab) ab.style.display = 'flex';
              var t = document.getElementById('corregimiento-modal-title');
              if (t) t.textContent = '%s';
              var s = document.getElementById('corregimiento-modal-subtitle');
              if (s) s.textContent = '%s';
              var b = document.getElementById('corregimiento-modal-badge');
              if (b) { b.textContent = '%s'; b.className = 'pill pill-warning'; }
              var sb = document.getElementById('corregimiento-modal-submit');
              if (sb) { sb.textContent = '%s'; sb.className = 'espresso-button btn btn-primary app-btn-warning'; }
              var paisSel = document.getElementById('corregimiento-pais-select');
              if (paisSel && d.paisId) paisSel.value = d.paisId;
              saseipModalCorrOnPaisChange(d.provinciaId || '', d.parentId || '');
              var n = document.getElementById('corregimiento-nombre'); if (n) n.value = d.nombre || '';
              var c = document.getElementById('corregimiento-codigo'); if (c) c.value = d.codigo || '';
              var act = document.getElementById('corregimiento-activo'); if (act) act.value = (d.activo === 'false') ? 'false' : 'true';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            """.formatted(
                provsJson, distsJson, corrsJson,
                escapeJs(allProvLabel), escapeJs(allDistLabel), escapeJs(allCorrLabel),
                escapeJs(allDistLabel), escapeJs(allCorrLabel), escapeJs(allCorrLabel),
                escapeJs(titleCreate), escapeJs(subCreate), escapeJs(badgeCreate), escapeJs(btnRegister), escapeJs(modalId),
                escapeJs(alertPrefix), escapeJs(titleEdit), escapeJs(subEdit), escapeJs(badgeEdit), escapeJs(btnSave), escapeJs(modalId)
        );
    }

    private static String toCascadeJson(List<Map<String, Object>> items, String parentKey, Map<String, String> parentToGrandParent) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> item : items) {
            String id = str(item.get("id"));
            String parentId = str(item.get(parentKey));
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", id);
            node.put("parentId", parentId);
            if (parentToGrandParent != null) {
                node.put("grandParentId", parentToGrandParent.getOrDefault(parentId, ""));
            }
            node.put("label", formatLabel(item));
            list.add(node);
        }
        return JSON.toJson(list);
    }

    private static String formatLabel(Map<String, Object> item) {
        String nombre = str(item.get("nombre"));
        String cod = notBlank(str(item.get("codigoIso"))) ? str(item.get("codigoIso")) : str(item.get("codigo"));
        return cod.isBlank() ? nombre : (cod + " — " + nombre);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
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
