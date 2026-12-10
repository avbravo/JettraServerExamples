package io.jettra.saseip.web.flux;

import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Form;
import io.jettra.flux.widgets.InputHidden;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.Row;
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
 * Vistas CRUD 100% JettraFlux para Empresas / Instituciones ({@code /empresas}) y
 * Sucursales asociadas a Empresas ({@code /sucursales}), siguiendo el mismo patrón
 * visual, paginación, impresión, exportación XLS y confirmación {@code JettraConfirmDialog}
 * de {@code /clientes}.
 */
public final class EmpresasSucursalesFluxView {

    private EmpresasSucursalesFluxView() {
    }

    public static Widget buildEmpresas(List<Map<String, Object>> empresas,
                                       Map<String, Object> editingEmpresa,
                                       String searchQuery,
                                       int page,
                                       int pageSize) {
        boolean isEditing = editingEmpresa != null && !str(editingEmpresa.get("id")).isBlank();
        String editId = isEditing ? str(editingEmpresa.get("id")) : "";
        String editNombre = isEditing ? str(editingEmpresa.get("nombre")) : "";
        String editSiglas = isEditing ? str(editingEmpresa.get("siglas")) : "";
        String editRuc = isEditing ? str(editingEmpresa.get("ruc")) : "";
        String editDv = isEditing && !str(editingEmpresa.get("dv")).isBlank() ? str(editingEmpresa.get("dv")) : "0";
        String editDir = isEditing ? str(editingEmpresa.get("direccionSedeCentral")) : "";

        // ---- Tarjeta Izquierda: Registro / Edición de Empresa ----
        Div rowNombreSiglas = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("empresas.field.nombre"),
                        SaseipFluxUi.textInput("nombre", SaseipMessages.get("empresas.field.nombre.placeholder"), editNombre, true)),
                SaseipFluxUi.field(SaseipMessages.get("empresas.field.siglas"),
                        SaseipFluxUi.textInput("siglas", SaseipMessages.get("empresas.field.siglas.placeholder"), editSiglas, false))
        );
        rowNombreSiglas.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowRucDv = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("empresas.field.ruc"),
                        SaseipFluxUi.textInput("ruc", SaseipMessages.get("empresas.field.ruc.placeholder"), editRuc, false)),
                SaseipFluxUi.field(SaseipMessages.get("empresas.field.dv"),
                        SaseipFluxUi.textInput("dv", "0", editDv, false))
        );
        rowRucDv.modifier(new Modifier().cssClass("saseip-grid-2"));

        List<Widget> formChildren = new ArrayList<>();
        if (isEditing) {
            formChildren.add(InputHidden.of("empresaId", editId));
            formChildren.add(SaseipFluxUi.infoAlert(SaseipMessages.format("empresas.editing.alert",
                    editNombre + (editSiglas.isBlank() ? "" : " (" + editSiglas + ")"))));
        }
        formChildren.add(rowNombreSiglas);
        formChildren.add(rowRucDv);
        formChildren.add(SaseipFluxUi.field(SaseipMessages.get("empresas.field.direccion"),
                SaseipFluxUi.textInput("direccionSedeCentral", SaseipMessages.get("empresas.field.direccion.placeholder"), editDir, false)));

        if (isEditing) {
            Row editActions = Row.of(
                    SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.save_changes"), "app-btn-warning"),
                    SaseipFluxUi.linkButton("/empresas", SaseipMessages.get("common.btn.cancel"), "app-btn-secondary", false)
            );
            editActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));
            formChildren.add(editActions);
        } else {
            formChildren.add(SaseipFluxUi.submitButton(SaseipMessages.get("empresas.btn.register"), "app-btn-primary btn-full"));
        }

        Form createOrEditForm = Form.of(formChildren.toArray(new Widget[0]))
                .action(isEditing ? "/empresas/editar" : "/empresas")
                .method("POST");

        Widget registerCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(isEditing
                        ? SaseipMessages.get("empresas.title.edit")
                        : SaseipMessages.get("empresas.title.create")),
                SaseipFluxUi.sectionSub(isEditing
                        ? SaseipMessages.get("empresas.sub.edit")
                        : SaseipMessages.get("empresas.sub.create")),
                createOrEditForm
        );

        // ---- Tarjeta Derecha: Directorio de Empresas con Datatable Paginado ----
        int safePage = Math.max(1, page);
        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        String qQuery = (searchQuery != null && !searchQuery.isBlank())
                ? "?q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8) : "";
        String encodedQ = (searchQuery != null && !searchQuery.isBlank())
                ? "&q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8) : "";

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

        Row exportActions = Row.of(
                SaseipFluxUi.linkButton("/empresas/imprimir" + qQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true),
                SaseipFluxUi.linkButton("/empresas/exportar-xls" + qQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false)
        );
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

            String editUrl = "/empresas?editId=" + URLEncoder.encode(id, StandardCharsets.UTF_8)
                    + "&page=" + safePage + "&size=" + safeSize + encodedQ;
            String sucursalesUrl = "/sucursales?empresaId=" + URLEncoder.encode(id, StandardCharsets.UTF_8);

            Widget editBtn = SaseipFluxUi.linkButton(editUrl, SaseipMessages.get("common.btn.edit"), "app-btn-primary app-btn-sm", false);
            Widget sucBtn = SaseipFluxUi.linkButton(sucursalesUrl, SaseipMessages.get("empresas.btn.sucursales"), "app-btn-secondary app-btn-sm", false);
            Button delBtn = SaseipFluxUi.confirmDeleteButton("confirm-delete-empresa", id,
                    nombre + (siglas.isBlank() ? "" : " (" + siglas + ")"));

            Widget actionsCell = Row.of(editBtn, sucBtn, delBtn)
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

        Div split = Div.of(registerCard, directoryCard);
        split.modifier(new Modifier().cssClass("saseip-split"));
        return Div.of(split, deleteDialog);
    }

    public static Widget buildSucursales(List<Map<String, Object>> empresas,
                                         List<Map<String, Object>> sucursales,
                                         String selectedEmpresaId,
                                         Map<String, Object> editingSucursal,
                                         String searchQuery,
                                         int page,
                                         int pageSize) {
        boolean isEditing = editingSucursal != null && !str(editingSucursal.get("id")).isBlank();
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
        JettraFluxSelect filterEmpresaSelect = SaseipFluxUi.selectCompact("empresaId", "min-width: 185px; width: auto;");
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

        // ---- Tarjeta Izquierda: Registro / Edición de Sucursal ----
        Div rowCodigoProv = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("sucursales.field.codigo"),
                        SaseipFluxUi.textInput("codigoCentro", SaseipMessages.get("sucursales.field.codigo.placeholder"), editCodigoCentro, false)),
                SaseipFluxUi.field(SaseipMessages.get("sucursales.field.provincia"),
                        SaseipFluxUi.textInput("provincia", SaseipMessages.get("sucursales.field.provincia.placeholder"), editProvincia, false))
        );
        rowCodigoProv.modifier(new Modifier().cssClass("saseip-grid-2"));

        List<Widget> formChildren = new ArrayList<>();
        if (isEditing) {
            formChildren.add(InputHidden.of("sucursalId", editId));
            formChildren.add(SaseipFluxUi.infoAlert(SaseipMessages.format("sucursales.editing.alert", editNombreSede)));
        }
        formChildren.add(SaseipFluxUi.field(SaseipMessages.get("sucursales.field.empresa"), createEmpresaSelect));
        formChildren.add(SaseipFluxUi.field(SaseipMessages.get("sucursales.field.nombre"),
                SaseipFluxUi.textInput("nombreSede", SaseipMessages.get("sucursales.field.nombre.placeholder"), editNombreSede, true)));
        formChildren.add(rowCodigoProv);
        formChildren.add(SaseipFluxUi.field(SaseipMessages.get("sucursales.field.direccion"),
                SaseipFluxUi.textInput("direccion", SaseipMessages.get("sucursales.field.direccion.placeholder"), editDireccion, false)));
        formChildren.add(SaseipFluxUi.field(SaseipMessages.get("sucursales.field.telefono"),
                SaseipFluxUi.textInput("telefono", SaseipMessages.get("sucursales.field.telefono.placeholder"), editTelefono, false)));

        if (isEditing) {
            Row editActions = Row.of(
                    SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.save_changes"), "app-btn-warning"),
                    SaseipFluxUi.linkButton("/sucursales", SaseipMessages.get("common.btn.cancel"), "app-btn-secondary", false)
            );
            editActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));
            formChildren.add(editActions);
        } else {
            formChildren.add(SaseipFluxUi.submitButton(SaseipMessages.get("sucursales.btn.register"), "app-btn-primary btn-full"));
        }

        Form createOrEditForm = Form.of(formChildren.toArray(new Widget[0]))
                .action(isEditing ? "/sucursales/editar" : "/sucursales")
                .method("POST");

        Widget registerCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(isEditing
                        ? SaseipMessages.get("sucursales.title.edit")
                        : SaseipMessages.get("sucursales.title.create")),
                SaseipFluxUi.sectionSub(isEditing
                        ? SaseipMessages.get("sucursales.sub.edit")
                        : SaseipMessages.get("sucursales.sub.create")),
                createOrEditForm
        );

        // ---- Tarjeta Derecha: Directorio de Sucursales con Filtro por Empresa y Paginación ----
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
        String extraParams = filterPairs.isEmpty() ? "" : "&" + String.join("&", filterPairs);

        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get("sucursales.search.placeholder"))
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 130px; flex: 1 1 130px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                filterEmpresaSelect,
                searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.filter"), "app-btn-secondary")
        ).action("/sucursales").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));

        Row exportActions = Row.of(
                SaseipFluxUi.linkButton("/sucursales/imprimir" + exportQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true),
                SaseipFluxUi.linkButton("/sucursales/exportar-xls" + exportQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false)
        );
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

            String editUrl = "/sucursales?editId=" + URLEncoder.encode(sid, StandardCharsets.UTF_8)
                    + "&page=" + safePage + "&size=" + safeSize + extraParams;
            Widget editBtn = SaseipFluxUi.linkButton(editUrl, SaseipMessages.get("common.btn.edit"), "app-btn-primary app-btn-sm", false);
            Button delBtn = SaseipFluxUi.confirmDeleteButton("confirm-delete-sucursal", sid,
                    nombreSede + (codigo.isBlank() ? "" : " (" + codigo + ")"));

            Widget actionsCell = Row.of(editBtn, delBtn)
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

        Div split = Div.of(registerCard, directoryCard);
        split.modifier(new Modifier().cssClass("saseip-split"));
        return Div.of(split, deleteDialog);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
