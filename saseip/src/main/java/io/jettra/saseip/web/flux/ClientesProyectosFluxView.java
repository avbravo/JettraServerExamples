package io.jettra.saseip.web.flux;

import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Form;
import io.jettra.flux.widgets.InputHidden;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.RadioButton;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Vistas 100% JettraFlux para Clientes (DG-LSEMA-013) — con {@code Datatable} paginado en
 * Directorio y Corrección de Cédula/RUC — y Proyectos de Obra.
 */
public final class ClientesProyectosFluxView {

    private ClientesProyectosFluxView() {
    }

    public static Widget buildClientes(List<Map<String, Object>> clientes,
                                       Map<String, Object> editingCliente,
                                       String searchQuery,
                                       int page,
                                       int pageSize) {
        boolean isEditing = editingCliente != null && !str(editingCliente.get("id")).isBlank();
        String editId = isEditing ? str(editingCliente.get("id")) : "";
        String editTipo = isEditing ? str(editingCliente.get("tipoCliente")) : "NATURAL";
        boolean isJuridico = "JURIDICO".equalsIgnoreCase(editTipo);
        String editIdent = isEditing ? str(editingCliente.get("identificacion")) : "";
        String editDv = isEditing ? str(editingCliente.get("digitoVerificador")) : "0";
        String editNombre = isEditing ? str(editingCliente.get("nombreORazonSocial")) : "";
        String editApellido = isEditing ? str(editingCliente.get("apellido")) : "";
        String editCorreo = isEditing ? str(editingCliente.get("correoElectronico")) : "";
        String editSede = isEditing && !str(editingCliente.get("sedeInstitucional")).isBlank()
                ? str(editingCliente.get("sedeInstitucional")) : "Centro Regional de Azuero";
        String editDir = isEditing ? str(editingCliente.get("direccionCompleta")) : "";
        String editTel = isEditing ? str(editingCliente.get("telefono")) : "";
        String editFax = isEditing ? str(editingCliente.get("fax")) : "";
        String editObs = isEditing ? str(editingCliente.get("observacion")) : "";

        // ---- Tarjeta Izquierda: Registro / Edición de Cliente DG-LSEMA-013 ----
        RadioButton radioNatural = RadioButton.create()
                .id("cli-tipo-natural")
                .name("tipoCliente")
                .value("NATURAL")
                .checked(!isJuridico)
                .label("Persona Natural");

        RadioButton radioJuridico = RadioButton.create()
                .id("cli-tipo-juridico")
                .name("tipoCliente")
                .value("JURIDICO")
                .checked(isJuridico)
                .label("Entidad Jurídica");

        Div radioBar = Div.of(Span.of("Tipo:"), radioNatural, radioJuridico);
        radioBar.modifier(new Modifier().cssClass("radio-bar"));

        TextInput identInput = SaseipFluxUi.textInputWithId("cli-ident", "identificacion", "77012345", editIdent, true);
        Button btnFormat = SaseipFluxUi.actionButton("Formatear", "formatCedulaInput('cli-ident')", "app-btn-secondary app-btn-sm");
        Div identRow = Div.of(identInput, btnFormat);
        identRow.modifier(new Modifier().cssClass("input-row"));

        Div rowIdent = Div.of(
                SaseipFluxUi.field("Cédula o RUC *", identRow),
                SaseipFluxUi.field("Dígito Verificador (DV)", SaseipFluxUi.textInput("digitoVerificador", "0", editDv, false))
        );
        rowIdent.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowNombres = Div.of(
                SaseipFluxUi.field("Nombre o Razón Social *", SaseipFluxUi.textInput("nombreORazonSocial", "", editNombre, true)),
                SaseipFluxUi.field("Apellido (si Natural)", SaseipFluxUi.textInput("apellido", "", editApellido, false))
        );
        rowNombres.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowCorreoSede = Div.of(
                SaseipFluxUi.field("Correo Electrónico * (Cotizaciones)", SaseipFluxUi.emailInput("correoElectronico", "cliente@empresa.pa", editCorreo, true)),
                SaseipFluxUi.field("Sede UTP / Regional", SaseipFluxUi.textInput("sedeInstitucional", "", editSede, false))
        );
        rowCorreoSede.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowTelFax = Div.of(
                SaseipFluxUi.field("Teléfono Principal", SaseipFluxUi.textInput("telefono", "6600-0000", editTel, false)),
                SaseipFluxUi.field("Fax", SaseipFluxUi.textInput("fax", "", editFax, false))
        );
        rowTelFax.modifier(new Modifier().cssClass("saseip-grid-2"));

        List<Widget> formChildren = new ArrayList<>();
        if (isEditing) {
            formChildren.add(InputHidden.of("clienteId", editId));
            formChildren.add(SaseipFluxUi.infoAlert("✏️ Editando cliente: " + editNombre + " (" + editIdent + ")"));
        }
        formChildren.add(SaseipFluxUi.formGroup(radioBar));
        formChildren.add(rowIdent);
        formChildren.add(rowNombres);
        formChildren.add(rowCorreoSede);
        formChildren.add(SaseipFluxUi.field("Dirección Completa",
                SaseipFluxUi.textInput("direccionCompleta", "Provincia, Distrito, Corregimiento...", editDir, false)));
        formChildren.add(rowTelFax);
        formChildren.add(SaseipFluxUi.field("Observaciones Generales",
                SaseipFluxUi.textArea("observacion", 2, "").value(editObs)));

        if (isEditing) {
            Row editActions = Row.of(
                    SaseipFluxUi.submitButton("💾 Guardar Cambios", "app-btn-warning"),
                    SaseipFluxUi.linkButton("/clientes", "Cancelar", "app-btn-secondary", false)
            );
            editActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));
            formChildren.add(editActions);
        } else {
            formChildren.add(SaseipFluxUi.submitButton("💾 Registrar Cliente", "app-btn-primary btn-full"));
        }

        Form createOrEditForm = Form.of(formChildren.toArray(new Widget[0]))
                .action(isEditing ? "/clientes/editar" : "/clientes")
                .method("POST");

        Widget registerCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(isEditing
                        ? "Editar Cliente — DG-LSEMA-013 (Rev. 01)"
                        : "Registro de Cliente — DG-LSEMA-013 (Rev. 01)"),
                SaseipFluxUi.sectionSub(isEditing
                        ? "Actualice los datos del cliente seleccionado y presione Guardar Cambios."
                        : "Soporta Persona Natural y Entidad Jurídica. Correo electrónico obligatorio para cotizaciones."),
                createOrEditForm
        );

        // ---- Tarjeta Derecha: Directorio y Corrección de Cédula/RUC con Datatable Paginado ----
        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder("Buscar Cédula, RUC o Nombre...")
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 0; flex: 1 1 160px;"))
                .build();

        int safePage = Math.max(1, page);
        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        String qQuery = (searchQuery != null && !searchQuery.isBlank())
                ? "?q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8)
                : "";
        String encodedQ = (searchQuery != null && !searchQuery.isBlank())
                ? "&q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8)
                : "";

        Form searchForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                searchInput,
                SaseipFluxUi.submitButton("🔍 Buscar", "app-btn-secondary")
        ).action("/clientes").method("GET");
        searchForm.modifier(new Modifier().cssClass("input-row search-form-row"));

        Row exportActions = Row.of(
                SaseipFluxUi.linkButton("/clientes/imprimir" + qQuery, "🖨️ Imprimir", "app-btn-secondary app-btn-sm", true),
                SaseipFluxUi.linkButton("/clientes/exportar-xls" + qQuery, "📥 Exportar XLS", "app-btn-success app-btn-sm", false)
        );
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(searchForm, exportActions);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin("Directorio de Clientes"),
                toolbar
        );
        dirHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> tableRows = new ArrayList<>();
        for (Map<String, Object> c : clientes) {
            String id = str(c.get("id"));
            String tipo = str(c.get("tipoCliente"));
            String ident = str(c.get("identificacion"));
            String dv = str(c.get("digitoVerificador"));
            String apellido = str(c.get("apellido"));
            String nombre = str(c.get("nombreORazonSocial")) + (apellido.isBlank() ? "" : " " + apellido);
            String correo = str(c.get("correoElectronico"));
            String tel = str(c.get("telefono"));
            String dir = str(c.get("direccionCompleta"));

            Widget identCell = Row.of(
                    SaseipFluxUi.monoBold(ident),
                    SaseipFluxUi.mutedInline(" DV:" + dv)
            ).modifier(new Modifier().style("display: flex; align-items: baseline; gap: 0.25rem; flex-wrap: wrap;"));

            Widget contactCell = Column.of(
                    Text.of(tel),
                    SaseipFluxUi.muted(dir)
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            // Botones CRUD: EDITAR y ELIMINAR (confirmación con componente JettraFlux JettraConfirmDialog)
            String editUrl = "/clientes?editId=" + URLEncoder.encode(id, StandardCharsets.UTF_8)
                    + "&page=" + safePage + "&size=" + safeSize + encodedQ;
            Widget editBtn = SaseipFluxUi.linkButton(editUrl, "✏️ Editar", "app-btn-primary app-btn-sm", false);
            Button delBtn = SaseipFluxUi.confirmDeleteButton("confirm-delete-cliente", id, nombre + " (" + ident + ")");

            Widget crudActionsCell = Row.of(editBtn, delBtn)
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            tableRows.add(List.of(
                    identCell,
                    SaseipFluxUi.pill(tipo, "pill-primary"),
                    SaseipFluxUi.bold(nombre),
                    Text.of(correo),
                    contactCell,
                    crudActionsCell
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (searchQuery != null && !searchQuery.isBlank()) {
            preserved.put("q", searchQuery);
        }

        Widget paginatedTable = SaseipFluxUi.paginatedDatatable(
                "clientes-datatable",
                List.of("Cédula / RUC", "Tipo", "Nombre / Razón Social", "Correo", "Contacto", "Acciones"),
                tableRows,
                page,
                pageSize,
                "/clientes",
                preserved,
                "clientes");

        Widget directoryCard = SaseipFluxUi.card(dirHeader, paginatedTable);
        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-cliente",
                "Confirmar Eliminación de Cliente",
                "¿Está seguro de que desea eliminar este cliente del directorio DG-LSEMA-013? Esta acción no se puede deshacer.",
                "Cliente a eliminar:",
                "/clientes/eliminar",
                "clienteId");

        Div split = Div.of(registerCard, directoryCard);
        split.modifier(new Modifier().cssClass("saseip-split"));
        return Div.of(split, deleteDialog);
    }

    public static Widget buildProyectos(List<Map<String, Object>> clientes,
                                        List<Map<String, Object>> proyectos,
                                        String selectedClienteId,
                                        Map<String, Object> editingProyecto,
                                        int page,
                                        int pageSize) {
        boolean isEditing = editingProyecto != null && !str(editingProyecto.get("id")).isBlank();
        String editId = isEditing ? str(editingProyecto.get("id")) : "";
        String editClienteId = isEditing ? str(editingProyecto.get("clienteId")) : (selectedClienteId != null ? selectedClienteId : "");
        String editNombre = isEditing ? str(editingProyecto.get("nombreProyecto")) : "";
        String editUbicacion = isEditing ? str(editingProyecto.get("direccionUbicacion")) : "";
        String editTel = isEditing ? str(editingProyecto.get("telefono")) : "";
        String editFax = isEditing ? str(editingProyecto.get("fax")) : "";
        @SuppressWarnings("unchecked")
        Map<String, Object> editRep = (isEditing && editingProyecto.get("representante") instanceof Map<?, ?> m)
                ? (Map<String, Object>) m : Map.of();
        String editRepNombre = str(editRep.get("nombreCompleto"));
        String editRepIdent = str(editRep.get("identificacion"));
        String editRepDv = !str(editRep.get("digitoVerificador")).isBlank() ? str(editRep.get("digitoVerificador")) : "0";
        String editRepTel = str(editRep.get("telefono"));

        JettraFluxSelect createClientSelect = SaseipFluxUi.select("pry-cliente-create", "clienteId").required(true);
        JettraFluxSelect filterClientSelect = SaseipFluxUi.selectCompact("clienteId", "min-width: 190px; width: auto;");
        filterClientSelect.addOption("", "Todos los clientes", selectedClienteId == null || selectedClienteId.isBlank());

        for (Map<String, Object> c : clientes) {
            String cid = str(c.get("id"));
            String label = str(c.get("identificacion")) + " — " + str(c.get("nombreORazonSocial"));
            createClientSelect.addOption(cid, label, cid.equals(editClienteId));
            filterClientSelect.addOption(cid, label, cid.equals(selectedClienteId));
        }

        Div rowTelFax = Div.of(
                SaseipFluxUi.field("Teléfono en Obra", SaseipFluxUi.textInput("telefono", "", editTel, false)),
                SaseipFluxUi.field("Fax", SaseipFluxUi.textInput("fax", "", editFax, false))
        );
        rowTelFax.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div repRow1 = Div.of(
                SaseipFluxUi.field("Nombre Completo *", SaseipFluxUi.textInput("representanteNombre", "", editRepNombre, true)),
                SaseipFluxUi.field("Cédula / RUC *", SaseipFluxUi.textInputWithId("rep-ident", "representanteIdentificacion", "", editRepIdent, true))
        );
        repRow1.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div repRow2 = Div.of(
                SaseipFluxUi.field("DV", SaseipFluxUi.textInput("representanteDv", "0", editRepDv, false)),
                SaseipFluxUi.field("Teléfono Directo", SaseipFluxUi.textInput("representanteTelefono", "", editRepTel, false))
        );
        repRow2.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div repSection = Div.of(
                Div.of(Text.of("Representante Técnico en Obra (Ing. / Arq. Residente)"))
                        .modifier(new Modifier().style("font-size: 0.78rem; font-weight: 800; color: var(--primary); margin-bottom: 0.5rem;")),
                repRow1,
                repRow2
        );
        repSection.modifier(new Modifier().style("border-top: 1px solid var(--border-subtle); padding-top: 0.75rem; margin-top: 0.5rem;"));

        List<Widget> formChildren = new ArrayList<>();
        if (isEditing) {
            formChildren.add(InputHidden.of("proyectoId", editId));
            formChildren.add(SaseipFluxUi.infoAlert("✏️ Editando proyecto: " + editNombre + " (" + str(editingProyecto.get("codigoProyecto")) + ")"));
        }
        formChildren.add(SaseipFluxUi.field("Cliente Asociado *", createClientSelect));
        formChildren.add(SaseipFluxUi.field("Denominación de la Obra / Proyecto *",
                SaseipFluxUi.textInput("nombreProyecto", "Ej. Construcción Puente sobre Río La Villa", editNombre, true)));
        formChildren.add(SaseipFluxUi.field("Ubicación Física Detallada",
                SaseipFluxUi.textInput("direccionUbicacion", "Prov. Los Santos, Distrito...", editUbicacion, false)));
        formChildren.add(rowTelFax);
        formChildren.add(repSection);
        if (isEditing) {
            Row editActions = Row.of(
                    SaseipFluxUi.submitButton("💾 Guardar Cambios", "app-btn-warning"),
                    SaseipFluxUi.linkButton("/proyectos", "Cancelar", "app-btn-secondary", false)
            );
            editActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));
            formChildren.add(editActions);
        } else {
            formChildren.add(SaseipFluxUi.submitButton("➕ Asignar Número y Registrar Proyecto", "app-btn-success btn-full"));
        }

        Form createOrEditForm = Form.of(formChildren.toArray(new Widget[0]))
                .action(isEditing ? "/proyectos/editar" : "/proyectos")
                .method("POST");

        Widget createCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(isEditing ? "Editar Proyecto por Cliente" : "Registro de Proyecto por Cliente"),
                SaseipFluxUi.sectionSub(isEditing
                        ? "Actualice los datos del proyecto seleccionado y presione Guardar Cambios."
                        : "Requiere cliente registrado. El número secuencial se asigna automáticamente."),
                createOrEditForm
        );

        // Barra de filtro, Imprimir y Exportar XLS
        int safePage = Math.max(1, page);
        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        String filterQuery = (selectedClienteId != null && !selectedClienteId.isBlank())
                ? "?clienteId=" + URLEncoder.encode(selectedClienteId, StandardCharsets.UTF_8)
                : "";
        String encodedClienteParam = (selectedClienteId != null && !selectedClienteId.isBlank())
                ? "&clienteId=" + URLEncoder.encode(selectedClienteId, StandardCharsets.UTF_8)
                : "";

        Form filterForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                filterClientSelect,
                SaseipFluxUi.submitButton("Filtrar", "app-btn-secondary")
        ).action("/proyectos").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row"));

        Row exportActions = Row.of(
                SaseipFluxUi.linkButton("/proyectos/imprimir" + filterQuery, "🖨️ Imprimir", "app-btn-secondary app-btn-sm", true),
                SaseipFluxUi.linkButton("/proyectos/exportar-xls" + filterQuery, "📥 Exportar XLS", "app-btn-success app-btn-sm", false)
        );
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(filterForm, exportActions);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div listHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin("Historial de Proyectos por Cliente"),
                toolbar
        );
        listHeader.modifier(new Modifier().style(
                "display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 0.5rem; margin-bottom: 0.85rem;"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> p : proyectos) {
            String pid = str(p.get("id"));
            String codigo = str(p.get("codigoProyecto"));
            String nombrePry = str(p.get("nombreProyecto"));
            @SuppressWarnings("unchecked")
            Map<String, Object> rep = p.get("representante") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();

            Widget codeCell = Row.of(
                    SaseipFluxUi.monoColored(codigo, "var(--success)"),
                    SaseipFluxUi.mutedInline(" (#" + str(p.get("numeroSecuencial")) + ")")
            ).modifier(new Modifier().style("display: flex; align-items: baseline; gap: 0.25rem;"));

            Widget locCell = Column.of(
                    Text.of(str(p.get("direccionUbicacion"))),
                    SaseipFluxUi.muted("Tel: " + str(p.get("telefono")))
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            Widget repCell = Column.of(
                    SaseipFluxUi.bold(str(rep.getOrDefault("nombreCompleto", "—"))),
                    SaseipFluxUi.muted("ID: " + str(rep.getOrDefault("identificacion", "—"))
                            + " | DV: " + str(rep.getOrDefault("digitoVerificador", "0"))
                            + " | Tel: " + str(rep.getOrDefault("telefono", "—")))
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            String editUrl = "/proyectos?editId=" + URLEncoder.encode(pid, StandardCharsets.UTF_8)
                    + "&page=" + safePage + "&size=" + safeSize + encodedClienteParam;
            Widget editBtn = SaseipFluxUi.linkButton(editUrl, "✏️ Editar", "app-btn-primary app-btn-sm", false);
            Button delBtn = SaseipFluxUi.confirmDeleteButton("confirm-delete-proyecto", pid, nombrePry + " (" + codigo + ")");

            Widget actionsCell = Row.of(editBtn, delBtn)
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            rows.add(List.of(
                    codeCell,
                    SaseipFluxUi.bold(nombrePry),
                    locCell,
                    repCell,
                    actionsCell
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (selectedClienteId != null && !selectedClienteId.isBlank()) {
            preserved.put("clienteId", selectedClienteId);
        }

        Widget table = SaseipFluxUi.paginatedDatatable(
                "proyectos-datatable",
                List.of("Código / No.", "Proyecto", "Ubicación / Contacto", "Residente de Obra", "Acciones"),
                rows,
                page,
                pageSize,
                "/proyectos",
                preserved,
                "proyectos");

        Widget listCard = SaseipFluxUi.card(listHeader, table);
        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-proyecto",
                "Confirmar Eliminación de Proyecto",
                "¿Está seguro de que desea eliminar este proyecto? Esta acción no se puede deshacer.",
                "Proyecto a eliminar:",
                "/proyectos/eliminar",
                "proyectoId");

        Div split = Div.of(createCard, listCard);
        split.modifier(new Modifier().cssClass("saseip-split"));
        return Div.of(split, deleteDialog);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
