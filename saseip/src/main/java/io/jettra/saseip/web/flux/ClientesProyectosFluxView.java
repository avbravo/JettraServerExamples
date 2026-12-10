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
import io.jettra.saseip.web.i18n.SaseipMessages;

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
                .label(SaseipMessages.get("clientes.radio.natural"));

        RadioButton radioJuridico = RadioButton.create()
                .id("cli-tipo-juridico")
                .name("tipoCliente")
                .value("JURIDICO")
                .checked(isJuridico)
                .label(SaseipMessages.get("clientes.radio.juridico"));

        Div radioBar = Div.of(Span.of(SaseipMessages.get("clientes.radio.label")), radioNatural, radioJuridico);
        radioBar.modifier(new Modifier().cssClass("radio-bar"));

        TextInput identInput = SaseipFluxUi.textInputWithId("cli-ident", "identificacion", "77012345", editIdent, true);
        Button btnFormat = SaseipFluxUi.actionButton(SaseipMessages.get("common.btn.format"), "formatCedulaInput('cli-ident')", "app-btn-secondary app-btn-sm");
        Div identRow = Div.of(identInput, btnFormat);
        identRow.modifier(new Modifier().cssClass("input-row"));

        Div rowIdent = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.ident"), identRow),
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.dv"), SaseipFluxUi.textInput("digitoVerificador", "0", editDv, false))
        );
        rowIdent.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowNombres = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.name"), SaseipFluxUi.textInput("nombreORazonSocial", "", editNombre, true)),
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.lastname"), SaseipFluxUi.textInput("apellido", "", editApellido, false))
        );
        rowNombres.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowCorreoSede = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.email"), SaseipFluxUi.emailInput("correoElectronico", SaseipMessages.get("clientes.field.email.placeholder"), editCorreo, true)),
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.sede"), SaseipFluxUi.textInput("sedeInstitucional", "", editSede, false))
        );
        rowCorreoSede.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowTelFax = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.phone"), SaseipFluxUi.textInput("telefono", "6600-0000", editTel, false)),
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.fax"), SaseipFluxUi.textInput("fax", "", editFax, false))
        );
        rowTelFax.modifier(new Modifier().cssClass("saseip-grid-2"));

        List<Widget> formChildren = new ArrayList<>();
        if (isEditing) {
            formChildren.add(InputHidden.of("clienteId", editId));
            formChildren.add(SaseipFluxUi.infoAlert(SaseipMessages.format("clientes.editing.alert", editNombre, editIdent)));
        }
        formChildren.add(SaseipFluxUi.formGroup(radioBar));
        formChildren.add(rowIdent);
        formChildren.add(rowNombres);
        formChildren.add(rowCorreoSede);
        formChildren.add(SaseipFluxUi.field(SaseipMessages.get("clientes.field.address"),
                SaseipFluxUi.textInput("direccionCompleta", SaseipMessages.get("clientes.field.address.placeholder"), editDir, false)));
        formChildren.add(rowTelFax);
        formChildren.add(SaseipFluxUi.field(SaseipMessages.get("clientes.field.obs"),
                SaseipFluxUi.textArea("observacion", 2, "").value(editObs)));

        if (isEditing) {
            Row editActions = Row.of(
                    SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.save_changes"), "app-btn-warning"),
                    SaseipFluxUi.linkButton("/clientes", SaseipMessages.get("common.btn.cancel"), "app-btn-secondary", false)
            );
            editActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));
            formChildren.add(editActions);
        } else {
            formChildren.add(SaseipFluxUi.submitButton(SaseipMessages.get("clientes.btn.register"), "app-btn-primary btn-full"));
        }

        Form createOrEditForm = Form.of(formChildren.toArray(new Widget[0]))
                .action(isEditing ? "/clientes/editar" : "/clientes")
                .method("POST");

        Widget registerCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(isEditing
                        ? SaseipMessages.get("clientes.title.edit")
                        : SaseipMessages.get("clientes.title.create")),
                SaseipFluxUi.sectionSub(isEditing
                        ? SaseipMessages.get("clientes.sub.edit")
                        : SaseipMessages.get("clientes.sub.create")),
                createOrEditForm
        );

        // ---- Tarjeta Derecha: Directorio y Corrección de Cédula/RUC con Datatable Paginado ----
        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get("clientes.search.placeholder"))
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
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.search"), "app-btn-secondary")
        ).action("/clientes").method("GET");
        searchForm.modifier(new Modifier().cssClass("input-row search-form-row"));

        Row exportActions = Row.of(
                SaseipFluxUi.linkButton("/clientes/imprimir" + qQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true),
                SaseipFluxUi.linkButton("/clientes/exportar-xls" + qQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false)
        );
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(searchForm, exportActions);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin(SaseipMessages.get("clientes.dir.title")),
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
            Widget editBtn = SaseipFluxUi.linkButton(editUrl, SaseipMessages.get("common.btn.edit"), "app-btn-primary app-btn-sm", false);
            
            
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
                List.of(
                        SaseipMessages.get("clientes.col.ident"),
                        SaseipMessages.get("clientes.col.tipo"),
                        SaseipMessages.get("clientes.col.nombre"),
                        SaseipMessages.get("clientes.col.correo"),
                        SaseipMessages.get("clientes.col.contacto"),
                        SaseipMessages.get("clientes.col.acciones")),
                tableRows,
                page,
                pageSize,
                "/clientes",
                preserved,
                SaseipMessages.get("clientes.item.label"));

        Widget directoryCard = SaseipFluxUi.card(dirHeader, paginatedTable);
        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-cliente",
                SaseipMessages.get("clientes.confirm.delete.title"),
                SaseipMessages.get("clientes.confirm.delete.msg"),
                SaseipMessages.get("clientes.confirm.delete.target"),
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
        filterClientSelect.addOption("", SaseipMessages.get("proyectos.filter.all"), selectedClienteId == null || selectedClienteId.isBlank());

        for (Map<String, Object> c : clientes) {
            String cid = str(c.get("id"));
            String label = str(c.get("identificacion")) + " — " + str(c.get("nombreORazonSocial"));
            createClientSelect.addOption(cid, label, cid.equals(editClienteId));
            filterClientSelect.addOption(cid, label, cid.equals(selectedClienteId));
        }

        Div rowTelFax = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("proyectos.field.telefono"), SaseipFluxUi.textInput("telefono", "", editTel, false)),
                SaseipFluxUi.field(SaseipMessages.get("proyectos.field.fax"), SaseipFluxUi.textInput("fax", "", editFax, false))
        );
        rowTelFax.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div repRow1 = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("proyectos.rep.nombre"), SaseipFluxUi.textInput("representanteNombre", "", editRepNombre, true)),
                SaseipFluxUi.field(SaseipMessages.get("proyectos.rep.ident"), SaseipFluxUi.textInputWithId("rep-ident", "representanteIdentificacion", "", editRepIdent, true))
        );
        repRow1.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div repRow2 = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("proyectos.rep.dv"), SaseipFluxUi.textInput("representanteDv", "0", editRepDv, false)),
                SaseipFluxUi.field(SaseipMessages.get("proyectos.rep.telefono"), SaseipFluxUi.textInput("representanteTelefono", "", editRepTel, false))
        );
        repRow2.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div repSection = Div.of(
                Div.of(Text.of(SaseipMessages.get("proyectos.rep.section")))
                        .modifier(new Modifier().style("font-size: 0.78rem; font-weight: 800; color: var(--primary); margin-bottom: 0.5rem;")),
                repRow1,
                repRow2
        );
        repSection.modifier(new Modifier().style("border-top: 1px solid var(--border-subtle); padding-top: 0.75rem; margin-top: 0.5rem;"));

        List<Widget> formChildren = new ArrayList<>();
        if (isEditing) {
            formChildren.add(InputHidden.of("proyectoId", editId));
            formChildren.add(SaseipFluxUi.infoAlert(SaseipMessages.format("proyectos.editing.alert", editNombre, str(editingProyecto.get("codigoProyecto")))));
        }
        formChildren.add(SaseipFluxUi.field(SaseipMessages.get("proyectos.field.cliente"), createClientSelect));
        formChildren.add(SaseipFluxUi.field(SaseipMessages.get("proyectos.field.nombre"),
                SaseipFluxUi.textInput("nombreProyecto", SaseipMessages.get("proyectos.field.nombre.placeholder"), editNombre, true)));
        formChildren.add(SaseipFluxUi.field(SaseipMessages.get("proyectos.field.ubicacion"),
                SaseipFluxUi.textInput("direccionUbicacion", SaseipMessages.get("proyectos.field.ubicacion.placeholder"), editUbicacion, false)));
        formChildren.add(rowTelFax);
        formChildren.add(repSection);
        if (isEditing) {
            Row editActions = Row.of(
                    SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.save_changes"), "app-btn-warning"),
                    SaseipFluxUi.linkButton("/proyectos", SaseipMessages.get("common.btn.cancel"), "app-btn-secondary", false)
            );
            editActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap;"));
            formChildren.add(editActions);
        } else {
            formChildren.add(SaseipFluxUi.submitButton(SaseipMessages.get("proyectos.btn.register"), "app-btn-success btn-full"));
        }

        Form createOrEditForm = Form.of(formChildren.toArray(new Widget[0]))
                .action(isEditing ? "/proyectos/editar" : "/proyectos")
                .method("POST");

        Widget createCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(isEditing ? SaseipMessages.get("proyectos.title.edit") : SaseipMessages.get("proyectos.title.create")),
                SaseipFluxUi.sectionSub(isEditing
                        ? SaseipMessages.get("proyectos.sub.edit")
                        : SaseipMessages.get("proyectos.sub.create")),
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
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.filter_short"), "app-btn-secondary")
        ).action("/proyectos").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row"));

        Row exportActions = Row.of(
                SaseipFluxUi.linkButton("/proyectos/imprimir" + filterQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true),
                SaseipFluxUi.linkButton("/proyectos/exportar-xls" + filterQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false)
        );
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(filterForm, exportActions);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div listHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin(SaseipMessages.get("proyectos.list.title")),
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
            Widget editBtn = SaseipFluxUi.linkButton(editUrl, SaseipMessages.get("common.btn.edit"), "app-btn-primary app-btn-sm", false);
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
                List.of(
                        SaseipMessages.get("proyectos.col.codigo"),
                        SaseipMessages.get("proyectos.col.proyecto"),
                        SaseipMessages.get("proyectos.col.ubicacion"),
                        SaseipMessages.get("proyectos.col.residente"),
                        SaseipMessages.get("proyectos.col.acciones")),
                rows,
                page,
                pageSize,
                "/proyectos",
                preserved,
                SaseipMessages.get("proyectos.item.label"));

        Widget listCard = SaseipFluxUi.card(listHeader, table);
        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-proyecto",
                SaseipMessages.get("proyectos.confirm.delete.title"),
                SaseipMessages.get("proyectos.confirm.delete.msg"),
                SaseipMessages.get("proyectos.confirm.delete.target"),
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
