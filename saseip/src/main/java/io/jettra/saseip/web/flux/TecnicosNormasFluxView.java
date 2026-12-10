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
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;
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
        boolean isEditing = editingTecnico != null && !str(editingTecnico.get("id")).isBlank();
        String editId = isEditing ? str(editingTecnico.get("id")) : "";
        String editCedula = isEditing ? str(editingTecnico.get("cedula")) : "";
        String editNombre = isEditing ? str(editingTecnico.get("nombreCompleto")) : "";
        String editCargo = isEditing ? str(editingTecnico.get("cargo")) : "";
        boolean editCond = isEditing && Boolean.TRUE.equals(editingTecnico.get("esConductor"));
        boolean editAyu = isEditing && Boolean.TRUE.equals(editingTecnico.get("esAyudante"));

        TextInput cedInput = SaseipFluxUi.textInputWithId("tec-ced", "cedula", "77012345", editCedula, true);
        Button btnFormat = SaseipFluxUi.actionButton("Formatear", "formatCedulaInput('tec-ced')", "app-btn-secondary app-btn-sm");
        Div cedRow = Div.of(cedInput, btnFormat);
        cedRow.modifier(new Modifier().cssClass("input-row"));

        Div rolesBar = Div.of(
                SaseipFluxUi.checkboxOption("esConductor", "true", "Rol Conductor", editCond),
                SaseipFluxUi.checkboxOption("esAyudante", "true", "Rol Ayudante", editAyu)
        );
        rolesBar.modifier(new Modifier().cssClass("radio-bar"));

        List<Widget> formChildren = new ArrayList<>();
        if (isEditing) {
            formChildren.add(InputHidden.of("tecnicoId", editId));
            formChildren.add(SaseipFluxUi.infoAlert("✏️ Editando técnico: " + editNombre + " (" + editCedula + ")"));
        }
        formChildren.add(SaseipFluxUi.field("Cédula *", cedRow));
        formChildren.add(SaseipFluxUi.field("Nombre Completo *",
                SaseipFluxUi.textInput("nombreCompleto", "Nombre y Apellido consolidado", editNombre, true)));
        formChildren.add(SaseipFluxUi.field("Cargo Operativo *",
                SaseipFluxUi.textInput("cargo", "Ej. Analista de Suelos / Técnico Senior", editCargo, true)));
        formChildren.add(SaseipFluxUi.formGroup(rolesBar));
        if (isEditing) {
            Row editActions = Row.of(
                    SaseipFluxUi.submitButton("💾 Guardar Cambios", "app-btn-warning"),
                    SaseipFluxUi.linkButton("/tecnicos", "Cancelar", "app-btn-secondary", false)
            );
            editActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));
            formChildren.add(editActions);
        } else {
            formChildren.add(SaseipFluxUi.submitButton("💾 Guardar Técnico", "app-btn-primary btn-full"));
        }

        Form form = Form.of(formChildren.toArray(new Widget[0]))
                .action(isEditing ? "/tecnicos/editar" : "/tecnicos")
                .method("POST");

        Widget formCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(isEditing ? "Editar Técnico" : "Registro Simplificado de Técnicos"),
                SaseipFluxUi.sectionSub(isEditing
                        ? "Actualice los datos del técnico seleccionado y presione Guardar Cambios."
                        : "Depurado según requerimiento LSEMA (eliminados Salario, Rata x Hora, Supervisar y Resumen)."),
                form
        );

        int safePage = Math.max(1, page);
        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        String qParam = (searchQuery != null && !searchQuery.isBlank())
                ? "?q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8) : "";
        String encodedQ = (searchQuery != null && !searchQuery.isBlank())
                ? "&q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8) : "";

        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder("Buscar Cédula, Nombre o Cargo...")
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 0; flex: 1 1 160px;"))
                .build();

        Form searchForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                searchInput,
                SaseipFluxUi.submitButton("🔍 Buscar", "app-btn-secondary")
        ).action("/tecnicos").method("GET");
        searchForm.modifier(new Modifier().cssClass("input-row search-form-row"));

        Row exportActions = Row.of(
                SaseipFluxUi.linkButton("/tecnicos/imprimir" + qParam, "🖨️ Imprimir", "app-btn-secondary app-btn-sm", true),
                SaseipFluxUi.linkButton("/tecnicos/exportar-xls" + qParam, "📥 Exportar XLS", "app-btn-success app-btn-sm", false)
        );
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(searchForm, exportActions);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div listHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin("Personal Técnico y Logística Activo (@RestRepository)"),
                toolbar
        );
        listHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> t : tecnicos) {
            String tid = str(t.get("id"));
            String ced = str(t.get("cedula"));
            String nombre = str(t.get("nombreCompleto"));
            boolean cond = Boolean.TRUE.equals(t.get("esConductor"));
            boolean ayu = Boolean.TRUE.equals(t.get("esAyudante"));
            List<Widget> roleBadges = new ArrayList<>();
            if (cond) roleBadges.add(SaseipFluxUi.pill("🚗 Conductor", "pill-primary"));
            if (ayu) roleBadges.add(SaseipFluxUi.pill("🧰 Ayudante", "pill-success"));
            if (roleBadges.isEmpty()) roleBadges.add(SaseipFluxUi.mutedInline("Especialista Lab."));

            Widget badgesRow = Row.of(roleBadges.toArray(new Widget[0]))
                    .modifier(new Modifier().style("display: flex; gap: 0.35rem; flex-wrap: wrap; align-items: center;"));

            String editUrl = "/tecnicos?editId=" + URLEncoder.encode(tid, StandardCharsets.UTF_8)
                    + "&page=" + safePage + "&size=" + safeSize + encodedQ;
            Widget editBtn = SaseipFluxUi.linkButton(editUrl, "✏️ Editar", "app-btn-primary app-btn-sm", false);
            Button delBtn = SaseipFluxUi.confirmDeleteButton("confirm-delete-tecnico", tid, nombre + " (" + ced + ")");

            Widget actionsCell = Row.of(editBtn, delBtn)
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            rows.add(List.of(
                    SaseipFluxUi.monoBold(ced),
                    SaseipFluxUi.bold(nombre),
                    Text.of(str(t.get("cargo"))),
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
                        List.of("Cédula", "Nombre Completo", "Cargo Operativo", "Rol Logístico", "Acciones"),
                        rows,
                        page,
                        pageSize,
                        "/tecnicos",
                        preserved,
                        "técnicos")
        );

        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-tecnico",
                "Confirmar Eliminación de Técnico",
                "¿Está seguro de que desea eliminar este técnico del registro? Esta acción no se puede deshacer.",
                "Técnico a eliminar:",
                "/tecnicos/eliminar",
                "tecnicoId");

        Div split = Div.of(formCard, tableCard);
        split.modifier(new Modifier().cssClass("saseip-split"));
        return Div.of(split, deleteDialog);
    }

    public static Widget buildNormas(List<Map<String, Object>> normas,
                                     List<Map<String, Object>> clausulas,
                                     UserSession session,
                                     Map<String, Object> editingNorma,
                                     String selectedCategoria,
                                     String searchQuery,
                                     int page,
                                     int pageSize) {
        boolean isEditing = editingNorma != null && !str(editingNorma.get("id")).isBlank();
        String editId = isEditing ? str(editingNorma.get("id")) : "";
        String editCat = isEditing ? str(editingNorma.get("categoria")) : CATEGORIAS[0][0];
        String editCod = isEditing ? str(editingNorma.get("codigoNorma")) : "";
        String editDesc = isEditing ? str(editingNorma.get("descripcion")) : "";
        String editPrecio = isEditing && editingNorma.get("precioUnitario") != null
                ? String.valueOf(editingNorma.get("precioUnitario")) : "50.00";

        Widget formOrNotice;
        if (session.isAdminOrLabChef()) {
            JettraFluxSelect catSelect = SaseipFluxUi.select("norma-cat", "categoria");
            for (String[] c : CATEGORIAS) {
                catSelect.addOption(c[0], c[1], c[0].equalsIgnoreCase(editCat));
            }

            Div rowCodPrecio = Div.of(
                    SaseipFluxUi.field("Código Norma ASTM/AASHTO *",
                            SaseipFluxUi.textInput("codigoNorma", "ASTM D1586", editCod, true)),
                    SaseipFluxUi.field("Precio Unitario (B/.) *",
                            SaseipFluxUi.numberInput(null, "precioUnitario", "50.00", editPrecio, "0", null, "0.01", true, "mono"))
            );
            rowCodPrecio.modifier(new Modifier().cssClass("saseip-grid-2"));

            List<Widget> formChildren = new ArrayList<>();
            if (isEditing) {
                formChildren.add(InputHidden.of("normaId", editId));
                formChildren.add(SaseipFluxUi.infoAlert("✏️ Editando norma: " + editCod));
            }
            formChildren.add(SaseipFluxUi.field("Categoría de Ensayo (8 Normadas)", catSelect));
            formChildren.add(rowCodPrecio);
            formChildren.add(SaseipFluxUi.field("Descripción del Ensayo *",
                    SaseipFluxUi.textInput("descripcion", "", editDesc, true)));
            if (isEditing) {
                Row editActions = Row.of(
                        SaseipFluxUi.submitButton("💾 Guardar Cambios", "app-btn-warning"),
                        SaseipFluxUi.linkButton("/normas", "Cancelar", "app-btn-secondary", false)
                );
                editActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));
                formChildren.add(editActions);
            } else {
                formChildren.add(SaseipFluxUi.submitButton("💾 Guardar Norma / Tarifa", "app-btn-primary btn-full"));
            }

            formOrNotice = Form.of(formChildren.toArray(new Widget[0]))
                    .action(isEditing ? "/normas/editar" : "/normas")
                    .method("POST");
        } else {
            formOrNotice = SaseipFluxUi.infoAlert(
                    "🔒 El mantenimiento de Normas y Tarifas está restringido a ADMINISTRADOR o JEFE_LABORATORIO.");
        }

        Widget maintCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(isEditing ? "Editar Norma y Tarifa" : "Mantenimiento de Normas y Tarifas"),
                formOrNotice
        );

        List<Widget> clauseItems = new ArrayList<>();
        for (Map<String, Object> cl : clausulas) {
            boolean gen = Boolean.TRUE.equals(cl.get("esGeneral"));
            Widget badge = gen
                    ? SaseipFluxUi.pill("General", "pill-success")
                    : SaseipFluxUi.pill("Específica: " + str(cl.get("categoriaAsociada")), "pill-warning");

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
                SaseipFluxUi.sectionTitle("Cláusulas DG-LSEMA-003 Precargadas"),
                clausesBox
        );

        Widget leftCol = Column.of(maintCard, clausesCard)
                .modifier(new Modifier().style("display: flex; flex-direction: column; gap: 1rem;"));

        int safePage = Math.max(1, page);
        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);

        List<String> exportQueryPairs = new ArrayList<>();
        if (selectedCategoria != null && !selectedCategoria.isBlank()) {
            exportQueryPairs.add("categoria=" + URLEncoder.encode(selectedCategoria, StandardCharsets.UTF_8));
        }
        if (searchQuery != null && !searchQuery.isBlank()) {
            exportQueryPairs.add("q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8));
        }
        String exportQuery = exportQueryPairs.isEmpty() ? "" : "?" + String.join("&", exportQueryPairs);
        String extraParams = exportQueryPairs.isEmpty() ? "" : "&" + String.join("&", exportQueryPairs);

        JettraFluxSelect filterCatSelect = SaseipFluxUi.selectCompact("categoria", "min-width: 170px; width: auto;");
        filterCatSelect.addOption("", "Todas las categorías", selectedCategoria == null || selectedCategoria.isBlank());
        for (String[] c : CATEGORIAS) {
            filterCatSelect.addOption(c[0], c[1], c[0].equalsIgnoreCase(selectedCategoria));
        }

        TextInput filterSearchInput = TextInput.builder()
                .name("q")
                .placeholder("Buscar código o ensayo...")
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 130px; flex: 1 1 130px;"))
                .build();

        Form filterForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                filterCatSelect,
                filterSearchInput,
                SaseipFluxUi.submitButton("🔍 Filtrar", "app-btn-secondary")
        ).action("/normas").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));

        Row exportActions = Row.of(
                SaseipFluxUi.linkButton("/normas/imprimir" + exportQuery, "🖨️ Imprimir", "app-btn-secondary app-btn-sm", true),
                SaseipFluxUi.linkButton("/normas/exportar-xls" + exportQuery, "📥 Exportar XLS", "app-btn-success app-btn-sm", false)
        );
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(filterForm, exportActions);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div catalogHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin("Catálogo Vigente de Normas ASTM / AASHTO"),
                toolbar
        );
        catalogHeader.modifier(new Modifier().style(
                "display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 0.5rem; margin-bottom: 0.85rem;"));

        List<List<Widget>> normaRows = new ArrayList<>();
        for (Map<String, Object> n : normas) {
            String nid = str(n.get("id"));
            String cod = str(n.get("codigoNorma"));
            String desc = str(n.get("descripcion"));
            String editUrl = "/normas?editId=" + URLEncoder.encode(nid, StandardCharsets.UTF_8)
                    + "&page=" + safePage + "&size=" + safeSize + extraParams;
            Widget editBtn = SaseipFluxUi.linkButton(editUrl, "✏️ Editar", "app-btn-primary app-btn-sm", false);
            Button delBtn = SaseipFluxUi.confirmDeleteButton("confirm-delete-norma", nid, cod + " — " + desc);
            Widget actionsCell = Row.of(editBtn, delBtn)
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            normaRows.add(List.of(
                    SaseipFluxUi.monoBold(cod),
                    SaseipFluxUi.pill(str(n.getOrDefault("categoriaDescripcion", n.get("categoria"))), "pill-primary"),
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
                        List.of("Norma", "Categoría", "Descripción del Ensayo", "Tarifa (B/.)", "Acciones"),
                        normaRows,
                        page,
                        pageSize,
                        "/normas",
                        preserved,
                        "normas")
        );

        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-norma",
                "Confirmar Eliminación de Norma",
                "¿Está seguro de que desea eliminar esta norma ASTM/AASHTO del catálogo vigente? Esta acción no se puede deshacer.",
                "Norma a eliminar:",
                "/normas/eliminar",
                "normaId");

        Div split = Div.of(leftCol, catalogCard);
        split.modifier(new Modifier().cssClass("saseip-split"));
        return Div.of(split, deleteDialog);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
