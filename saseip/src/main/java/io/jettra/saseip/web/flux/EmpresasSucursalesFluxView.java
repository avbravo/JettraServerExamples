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
                SaseipFluxUi.field("Nombre de la Empresa / Institución *",
                        SaseipFluxUi.textInput("nombre", "Ej. Universidad Tecnológica de Panamá", editNombre, true)),
                SaseipFluxUi.field("Siglas",
                        SaseipFluxUi.textInput("siglas", "Ej. UTP", editSiglas, false))
        );
        rowNombreSiglas.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowRucDv = Div.of(
                SaseipFluxUi.field("RUC",
                        SaseipFluxUi.textInput("ruc", "Ej. 8-NT-1-12515", editRuc, false)),
                SaseipFluxUi.field("Dígito Verificador (DV)",
                        SaseipFluxUi.textInput("dv", "0", editDv, false))
        );
        rowRucDv.modifier(new Modifier().cssClass("saseip-grid-2"));

        List<Widget> formChildren = new ArrayList<>();
        if (isEditing) {
            formChildren.add(InputHidden.of("empresaId", editId));
            formChildren.add(SaseipFluxUi.infoAlert("✏️ Editando empresa: " + editNombre
                    + (editSiglas.isBlank() ? "" : " (" + editSiglas + ")")));
        }
        formChildren.add(rowNombreSiglas);
        formChildren.add(rowRucDv);
        formChildren.add(SaseipFluxUi.field("Dirección Sede Central",
                SaseipFluxUi.textInput("direccionSedeCentral", "Provincia, Distrito, Dirección física...", editDir, false)));

        if (isEditing) {
            Row editActions = Row.of(
                    SaseipFluxUi.submitButton("💾 Guardar Cambios", "app-btn-warning"),
                    SaseipFluxUi.linkButton("/empresas", "Cancelar", "app-btn-secondary", false)
            );
            editActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));
            formChildren.add(editActions);
        } else {
            formChildren.add(SaseipFluxUi.submitButton("💾 Registrar Empresa", "app-btn-primary btn-full"));
        }

        Form createOrEditForm = Form.of(formChildren.toArray(new Widget[0]))
                .action(isEditing ? "/empresas/editar" : "/empresas")
                .method("POST");

        Widget registerCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(isEditing
                        ? "Editar Empresa / Institución"
                        : "Registro de Empresa / Institución"),
                SaseipFluxUi.sectionSub(isEditing
                        ? "Actualice los datos de la empresa seleccionada y presione Guardar Cambios."
                        : "Administre las empresas e instituciones padre a las cuales se asocian las sucursales."),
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
                .placeholder("Buscar Nombre, Siglas o RUC...")
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 0; flex: 1 1 160px;"))
                .build();

        Form searchForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                searchInput,
                SaseipFluxUi.submitButton("🔍 Buscar", "app-btn-secondary")
        ).action("/empresas").method("GET");
        searchForm.modifier(new Modifier().cssClass("input-row search-form-row"));

        Row exportActions = Row.of(
                SaseipFluxUi.linkButton("/empresas/imprimir" + qQuery, "🖨️ Imprimir", "app-btn-secondary app-btn-sm", true),
                SaseipFluxUi.linkButton("/empresas/exportar-xls" + qQuery, "📥 Exportar XLS", "app-btn-success app-btn-sm", false)
        );
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(searchForm, exportActions);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin("Directorio de Empresas / Instituciones"),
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

            Widget editBtn = SaseipFluxUi.linkButton(editUrl, "✏️ Editar", "app-btn-primary app-btn-sm", false);
            Widget sucBtn = SaseipFluxUi.linkButton(sucursalesUrl, "🏬 Sucursales", "app-btn-secondary app-btn-sm", false);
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
                List.of("RUC / DV", "Siglas", "Nombre / Institución", "Sede Central", "Acciones"),
                tableRows,
                page,
                pageSize,
                "/empresas",
                preserved,
                "empresas");

        Widget directoryCard = SaseipFluxUi.card(dirHeader, paginatedTable);
        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-empresa",
                "Confirmar Eliminación de Empresa",
                "¿Está seguro de que desea eliminar esta empresa? Solo puede eliminarse si no tiene sucursales asociadas.",
                "Empresa a eliminar:",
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
        filterEmpresaSelect.addOption("", "Todas las empresas", selectedEmpresaId == null || selectedEmpresaId.isBlank());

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
                SaseipFluxUi.field("Código de Centro / Sede",
                        SaseipFluxUi.textInput("codigoCentro", "Ej. CRA-01", editCodigoCentro, false)),
                SaseipFluxUi.field("Provincia",
                        SaseipFluxUi.textInput("provincia", "Ej. Los Santos", editProvincia, false))
        );
        rowCodigoProv.modifier(new Modifier().cssClass("saseip-grid-2"));

        List<Widget> formChildren = new ArrayList<>();
        if (isEditing) {
            formChildren.add(InputHidden.of("sucursalId", editId));
            formChildren.add(SaseipFluxUi.infoAlert("✏️ Editando sucursal: " + editNombreSede));
        }
        formChildren.add(SaseipFluxUi.field("Empresa Asociada *", createEmpresaSelect));
        formChildren.add(SaseipFluxUi.field("Nombre de la Sucursal / Sede *",
                SaseipFluxUi.textInput("nombreSede", "Ej. Centro Regional de Azuero", editNombreSede, true)));
        formChildren.add(rowCodigoProv);
        formChildren.add(SaseipFluxUi.field("Dirección Física",
                SaseipFluxUi.textInput("direccion", "Vía principal, edificio...", editDireccion, false)));
        formChildren.add(SaseipFluxUi.field("Teléfono",
                SaseipFluxUi.textInput("telefono", "Ej. 926-0561", editTelefono, false)));

        if (isEditing) {
            Row editActions = Row.of(
                    SaseipFluxUi.submitButton("💾 Guardar Cambios", "app-btn-warning"),
                    SaseipFluxUi.linkButton("/sucursales", "Cancelar", "app-btn-secondary", false)
            );
            editActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));
            formChildren.add(editActions);
        } else {
            formChildren.add(SaseipFluxUi.submitButton("💾 Registrar Sucursal", "app-btn-primary btn-full"));
        }

        Form createOrEditForm = Form.of(formChildren.toArray(new Widget[0]))
                .action(isEditing ? "/sucursales/editar" : "/sucursales")
                .method("POST");

        Widget registerCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(isEditing
                        ? "Editar Sucursal"
                        : "Registro de Sucursal por Empresa"),
                SaseipFluxUi.sectionSub(isEditing
                        ? "Actualice los datos de la sucursal y su empresa asociada."
                        : "Cada sucursal o sede regional debe estar asociada a una empresa registrada."),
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
                .placeholder("Buscar Sede, Código o Provincia...")
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 130px; flex: 1 1 130px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                filterEmpresaSelect,
                searchInput,
                SaseipFluxUi.submitButton("🔍 Filtrar", "app-btn-secondary")
        ).action("/sucursales").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));

        Row exportActions = Row.of(
                SaseipFluxUi.linkButton("/sucursales/imprimir" + exportQuery, "🖨️ Imprimir", "app-btn-secondary app-btn-sm", true),
                SaseipFluxUi.linkButton("/sucursales/exportar-xls" + exportQuery, "📥 Exportar XLS", "app-btn-success app-btn-sm", false)
        );
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(filterForm, exportActions);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin("Directorio de Sucursales por Empresa"),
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
            Widget editBtn = SaseipFluxUi.linkButton(editUrl, "✏️ Editar", "app-btn-primary app-btn-sm", false);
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
                List.of("Código", "Empresa Asociada", "Sucursal / Sede", "Ubicación / Teléfono", "Acciones"),
                tableRows,
                page,
                pageSize,
                "/sucursales",
                preserved,
                "sucursales");

        Widget directoryCard = SaseipFluxUi.card(dirHeader, paginatedTable);
        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-sucursal",
                "Confirmar Eliminación de Sucursal",
                "¿Está seguro de que desea eliminar esta sucursal? Esta acción no se puede deshacer.",
                "Sucursal a eliminar:",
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
