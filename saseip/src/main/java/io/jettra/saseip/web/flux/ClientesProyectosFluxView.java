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
import io.jettra.flux.widgets.RadioButton;
import io.jettra.flux.widgets.RawScript;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;
import io.jettra.json.JettraJson;
import io.jettra.saseip.web.i18n.SaseipMessages;
import io.jettra.saseip.web.security.PermissionContext;
import io.jettra.saseip.web.model.Cliente;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Vistas 100% JettraFlux para Clientes ({@code /clientes}) y Proyectos de Obra ({@code /proyectos}):
 * directorio paginado a ancho completo, formularios de Registro / Edición en diálogo
 * {@link JettraFluxModal} abiertos desde los botones Nuevo y Editar, confirmación con
 * {@code JettraConfirmDialog}, impresión y exportación XLS.
 */
@JettraPageSincronized(SyncType.ALL)
public final class ClientesProyectosFluxView {

    private static final JettraJson JSON = new JettraJson();

    private ClientesProyectosFluxView() {
    }

    public static Widget buildClientes(List<Map<String, Object>> clientes,
                                       List<Map<String, Object>> empresas,
                                       List<Map<String, Object>> sucursales,
                                       Map<String, Object> editingCliente,
                                       String searchQuery,
                                       int page,
                                       int pageSize) {
        List<Map<String, Object>> safeEmpresas = empresas != null ? empresas : List.of();
        List<Map<String, Object>> safeSucursales = sucursales != null ? sucursales : List.of();
        Cliente editModel = Cliente.fromMap(editingCliente);
        boolean canCreate = PermissionContext.canCreate("clientes");
        boolean canEdit = PermissionContext.canEdit("clientes");
        boolean canDelete = PermissionContext.canDelete("clientes");
        boolean isEditing = canEdit && editingCliente != null && !editModel.id().isBlank();
        String editId = isEditing ? editModel.id() : "";
        boolean isJuridico = isEditing && editModel.isJuridico();
        String editEmpresaId = isEditing ? editModel.empresaId() : "";
        String editSucursalId = isEditing ? editModel.sucursalId() : "";
        String editIdent = isEditing ? editModel.identificacion() : "";
        String editDv = isEditing ? editModel.digitoVerificador() : "0";
        String editNombre = isEditing ? editModel.nombreORazonSocial() : "";
        String editApellido = isEditing ? editModel.apellido() : "";
        String editCorreo = isEditing ? editModel.correoElectronico() : "";
        String editDir = isEditing ? editModel.direccionCompleta() : "";
        String editTel = isEditing ? editModel.telefono() : "";
        String editObs = isEditing ? editModel.observacion() : "";

        Map<String, String> empresaLabelById = new LinkedHashMap<>();
        JettraFluxSelect empresaSelect = SaseipFluxUi.select("cli-empresa-select", "empresaId")
                .onChange("saseipCliOnEmpresaChange()");
        empresaSelect.addOption("", SaseipMessages.get("clientes.field.empresa.select"), editEmpresaId.isBlank());
        for (Map<String, Object> e : safeEmpresas) {
            String eid = str(e.get("id"));
            String siglas = str(e.get("siglas"));
            String nom = str(e.get("nombre"));
            String label = siglas.isBlank() ? nom : (siglas + " — " + nom);
            empresaLabelById.put(eid, label);
            empresaSelect.addOption(eid, label, eid.equals(editEmpresaId));
        }

        Map<String, String> sucursalLabelById = new LinkedHashMap<>();
        JettraFluxSelect sucursalSelect = SaseipFluxUi.select("cli-sucursal-select", "sucursalId");
        sucursalSelect.addOption("", SaseipMessages.get("clientes.field.sucursal.select"), editSucursalId.isBlank());
        for (Map<String, Object> s : safeSucursales) {
            String sid = str(s.get("id"));
            String eid = str(s.get("empresaId"));
            String cod = str(s.get("codigoCentro"));
            String sedeNom = str(s.get("nombreSede"));
            String label = cod.isBlank() ? sedeNom : (cod + " — " + sedeNom);
            sucursalLabelById.put(sid, label);
            if (editEmpresaId.isBlank() || editEmpresaId.equals(eid)) {
                sucursalSelect.addOption(sid, label, sid.equals(editSucursalId));
            }
        }

        // ---- Diálogo Modal JettraFlux: Registro / Edición de Cliente (RF-07 Acción-1) ----
        String modalId = "cliente-form-modal";
        String titleCreate = SaseipMessages.get("clientes.title.create");
        String titleEdit = SaseipMessages.get("clientes.title.edit");
        String subCreate = SaseipMessages.get("clientes.sub.create");
        String subEdit = SaseipMessages.get("clientes.sub.edit");
        String badgeCreate = SaseipMessages.get("sucursales.modal.badge.create");
        String badgeEdit = SaseipMessages.get("sucursales.modal.badge.edit");
        String btnRegister = SaseipMessages.get("clientes.btn.register");
        String btnSaveChanges = SaseipMessages.get("common.btn.save_changes");
        String alertEditPrefix = SaseipMessages.format("clientes.editing.alert", "", "").replace("()", "").trim();

        InputHidden hiddenClienteId = InputHidden.of("clienteId", editId);
        hiddenClienteId.id("cliente-modal-id");

        Alert editingAlert = SaseipFluxUi.modalEditingAlert(
                "cliente-editing-alert",
                "cliente-editing-alert-text",
                isEditing,
                isEditing ? SaseipMessages.format("clientes.editing.alert", editNombre, editIdent) : "");

        RadioButton radioNatural = RadioButton.create()
                .id("cli-tipo-natural")
                .name("tipoCliente")
                .value("NATURAL")
                .checked(!isJuridico)
                .onChange("saseipToggleClienteJuridicoFields()")
                .label(SaseipMessages.get("clientes.radio.natural"));

        RadioButton radioJuridico = RadioButton.create()
                .id("cli-tipo-juridico")
                .name("tipoCliente")
                .value("JURIDICO")
                .checked(isJuridico)
                .onChange("saseipToggleClienteJuridicoFields()")
                .label(SaseipMessages.get("clientes.radio.juridico"));

        Div radioBar = Div.of(Span.of(SaseipMessages.get("clientes.radio.label")), radioNatural, radioJuridico);
        radioBar.modifier(new Modifier().cssClass("radio-bar"));

        // RF-10 Accion-1: Selects de Empresa y Sucursal visibles cuando se selecciona Entidad Jurídica
        Div rowJuridicoOrg = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.empresa"), empresaSelect),
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.sucursal"), sucursalSelect)
        );
        rowJuridicoOrg.id("cli-juridico-org-row");
        rowJuridicoOrg.modifier(new Modifier()
                .cssClass("saseip-grid-2")
                .style(isJuridico ? "display: grid;" : "display: none;"));

        TextInput identInput = SaseipFluxUi.textInputWithId("cli-ident", "identificacion", "77012345", editIdent, true);
        Button btnFormat = SaseipFluxUi.actionButton(SaseipMessages.get("common.btn.format"), "formatCedulaInput('cli-ident')", "app-btn-secondary app-btn-sm");
        Div identRow = Div.of(identInput, btnFormat);
        identRow.modifier(new Modifier().cssClass("input-row"));

        Div rowIdent = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.ident"), identRow),
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.dv"),
                        SaseipFluxUi.textInputWithId("cli-dv", "digitoVerificador", "0", editDv, false))
        );
        rowIdent.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div apellidoField = Div.of(SaseipFluxUi.field(SaseipMessages.get("clientes.field.lastname"),
                SaseipFluxUi.textInputWithId("cli-apellido", "apellido", "", isJuridico ? "" : editApellido, false)));
        apellidoField.id("cli-apellido-group");
        apellidoField.modifier(new Modifier().style(isJuridico ? "display: none;" : "display: block;"));

        Div rowNombres = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.name"),
                        SaseipFluxUi.textInputWithId("cli-nombre", "nombreORazonSocial", "", editNombre, true)),
                apellidoField
        );
        rowNombres.id("cli-nombres-row");
        rowNombres.modifier(new Modifier()
                .cssClass("saseip-grid-2")
                .style(isJuridico ? "grid-template-columns: minmax(0, 1fr);" : ""));

        Div rowCorreoTel = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.email"),
                        SaseipFluxUi.emailInputWithId("cli-correo", "correoElectronico",
                                SaseipMessages.get("clientes.field.email.placeholder"), editCorreo, true)),
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.phone"),
                        SaseipFluxUi.textInputWithId("cli-telefono", "telefono", "6600-0000", editTel, false))
        );
        rowCorreoTel.modifier(new Modifier().cssClass("saseip-grid-2"));

        Row modalActions = SaseipFluxUi.modalActions(
                modalId, "cliente-modal-submit", "cliente-modal-cancel",
                isEditing, btnRegister, "app-btn-primary", btnSaveChanges);

        Form createOrEditForm = Form.of(
                hiddenClienteId,
                editingAlert,
                SaseipFluxUi.formGroup(radioBar),
                rowJuridicoOrg,
                rowIdent,
                rowNombres,
                rowCorreoTel,
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.address"),
                        SaseipFluxUi.textInputWithId("cli-direccion", "direccionCompleta",
                                SaseipMessages.get("clientes.field.address.placeholder"), editDir, false)),
                SaseipFluxUi.field(SaseipMessages.get("clientes.field.obs"),
                        SaseipFluxUi.textAreaWithId("cli-observacion", "observacion", 2, "").value(editObs)),
                modalActions
        ).action(isEditing ? "/clientes/editar" : "/clientes").method("POST");
        createOrEditForm.id("cliente-modal-form");

        JettraFluxModal clienteModal = JettraFluxModal.of(modalId)
                .header(SaseipFluxUi.modalHeader("👥", modalId,
                        "cliente-modal-title", "cliente-modal-badge", "cliente-modal-subtitle",
                        isEditing ? titleEdit : titleCreate,
                        isEditing ? badgeEdit : badgeCreate,
                        isEditing ? subEdit : subCreate,
                        isEditing))
                .maxWidth("700px")
                .borderColor("rgba(139, 92, 246, 0.45)")
                .glowColor("rgba(139, 92, 246, 0.18)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .open(isEditing)
                .addBody(createOrEditForm);

        // ---- Tarjeta Principal: Directorio de Clientes con Botón Nuevo y Datatable Paginado ----
        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get("clientes.search.placeholder"))
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 0; flex: 1 1 160px;"))
                .build();

        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        String qQuery = (searchQuery != null && !searchQuery.isBlank())
                ? "?q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8)
                : "";

        Form searchForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.search"), "app-btn-secondary")
        ).action("/clientes").method("GET");
        searchForm.modifier(new Modifier().cssClass("input-row search-form-row"));

        List<Widget> cliToolbarBtns = new ArrayList<>();
        if (canCreate) {
            Button newBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.new"),
                    "saseipOpenClienteNuevo()",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nuevo-cliente");
            cliToolbarBtns.add(newBtn);
        }
        cliToolbarBtns.add(SaseipFluxUi.linkButton("/clientes/imprimir" + qQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true));
        cliToolbarBtns.add(SaseipFluxUi.linkButton("/clientes/exportar-xls" + qQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false));

        Row exportActions = Row.of(cliToolbarBtns.toArray(new Widget[0]));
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
            String empId = str(c.get("empresaId"));
            String sucId = str(c.get("sucursalId"));
            String ident = str(c.get("identificacion"));
            String dv = str(c.get("digitoVerificador"));
            String nombreBase = str(c.get("nombreORazonSocial"));
            String apellido = str(c.get("apellido"));
            String nombre = nombreBase + (apellido.isBlank() ? "" : " " + apellido);
            String correo = str(c.get("correoElectronico"));
            String tel = str(c.get("telefono"));
            String dir = str(c.get("direccionCompleta"));
            String obs = str(c.get("observacion"));

            Widget identCell = Row.of(
                    SaseipFluxUi.monoBold(ident),
                    SaseipFluxUi.mutedInline(" DV:" + dv)
            ).modifier(new Modifier().style("display: flex; align-items: baseline; gap: 0.25rem; flex-wrap: wrap;"));

            Widget contactCell = Column.of(
                    Text.of(tel),
                    SaseipFluxUi.muted(dir)
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            Widget nameCell;
            if ("JURIDICO".equalsIgnoreCase(tipo) && (!empId.isBlank() || sucursalLabelById.containsKey(sucId))) {
                String empTxt = empresaLabelById.getOrDefault(empId, empId);
                String sucTxt = sucursalLabelById.getOrDefault(sucId, sucId);
                String orgSub = (!empTxt.isBlank() && !sucTxt.isBlank())
                        ? (empTxt + " • " + sucTxt)
                        : (!empTxt.isBlank() ? empTxt : sucTxt);
                nameCell = Column.of(SaseipFluxUi.bold(nombre), SaseipFluxUi.muted(orgSub))
                        .modifier(new Modifier().style("display: flex; flex-direction: column;"));
            } else {
                nameCell = SaseipFluxUi.bold(nombre);
            }

            List<Widget> rowBtns = new ArrayList<>();
            if (canEdit) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenClienteEditar(this)")
                        .attribute("data-id", SaseipLayoutView.esc(id))
                        .attribute("data-tipo", SaseipLayoutView.esc(tipo.isBlank() ? "NATURAL" : tipo))
                        .attribute("data-empresa-id", SaseipLayoutView.esc(empId))
                        .attribute("data-sucursal-id", SaseipLayoutView.esc(sucId))
                        .attribute("data-ident", SaseipLayoutView.esc(ident))
                        .attribute("data-dv", SaseipLayoutView.esc(dv.isBlank() ? "0" : dv))
                        .attribute("data-nombre", SaseipLayoutView.esc(nombreBase))
                        .attribute("data-apellido", SaseipLayoutView.esc(apellido))
                        .attribute("data-correo", SaseipLayoutView.esc(correo))
                        .attribute("data-direccion", SaseipLayoutView.esc(dir))
                        .attribute("data-telefono", SaseipLayoutView.esc(tel))
                        .attribute("data-observacion", SaseipLayoutView.esc(obs))
                        .cssClass("app-btn-primary app-btn-sm"));
                rowBtns.add(editBtn);
            }
            if (canDelete) {
                rowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-cliente", id, nombre + " (" + ident + ")"));
            }
            if (rowBtns.isEmpty()) {
                rowBtns.add(SaseipFluxUi.mutedInline("—"));
            }

            Widget crudActionsCell = Row.of(rowBtns.toArray(new Widget[0]))
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            tableRows.add(List.of(
                    identCell,
                    SaseipFluxUi.pill(tipo, "pill-primary"),
                    nameCell,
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

        RawScript modalScript = RawScript.of(buildClienteModalScript(
                safeSucursales, modalId, titleCreate, titleEdit, subCreate, subEdit,
                badgeCreate, badgeEdit, btnRegister, btnSaveChanges, alertEditPrefix));

        List<Widget> out = new ArrayList<>();
        out.add(directoryCard);
        if (canCreate || canEdit) {
            out.add(clienteModal);
            out.add(modalScript);
        }
        if (canDelete) {
            out.add(deleteDialog);
        }
        return Div.of(out.toArray(new Widget[0]));
    }

    public static Widget buildProyectos(List<Map<String, Object>> clientes,
                                        List<Map<String, Object>> proyectos,
                                        String selectedClienteId,
                                        Map<String, Object> editingProyecto,
                                        int page,
                                        int pageSize) {
        boolean canCreate = PermissionContext.canCreate("proyectos");
        boolean canEdit = PermissionContext.canEdit("proyectos");
        boolean canDelete = PermissionContext.canDelete("proyectos");
        boolean isEditing = canEdit && editingProyecto != null && !str(editingProyecto.get("id")).isBlank();
        String editId = isEditing ? str(editingProyecto.get("id")) : "";
        String editClienteId = isEditing ? str(editingProyecto.get("clienteId")) : (selectedClienteId != null ? selectedClienteId : "");
        String editNombre = isEditing ? str(editingProyecto.get("nombreProyecto")) : "";
        String editUbicacion = isEditing ? str(editingProyecto.get("direccionUbicacion")) : "";
        String editTel = isEditing ? str(editingProyecto.get("telefono")) : "";
        String editEmail = isEditing ? str(editingProyecto.get("email")) : "";
        @SuppressWarnings("unchecked")
        Map<String, Object> editRep = (isEditing && editingProyecto.get("representante") instanceof Map<?, ?> m)
                ? (Map<String, Object>) m : Map.of();
        String editRepNombre = str(editRep.get("nombreCompleto"));
        String editRepIdent = str(editRep.get("identificacion"));
        String editRepDv = !str(editRep.get("digitoVerificador")).isBlank() ? str(editRep.get("digitoVerificador")) : "0";
        String editRepTel = str(editRep.get("telefono"));

        JettraFluxSelect createClientSelect = SaseipFluxUi.select("pry-cliente-create", "clienteId").required(true);
        JettraFluxSelect filterClientSelect = SaseipFluxUi.selectCompact("clienteId", "min-width: 190px; width: auto;");
        filterClientSelect.onChange("this.form.submit()");
        filterClientSelect.addOption("", SaseipMessages.get("proyectos.filter.all"), selectedClienteId == null || selectedClienteId.isBlank());

        for (Map<String, Object> c : clientes) {
            String cid = str(c.get("id"));
            String label = str(c.get("identificacion")) + " — " + str(c.get("nombreORazonSocial"));
            createClientSelect.addOption(cid, label, cid.equals(editClienteId));
            filterClientSelect.addOption(cid, label, cid.equals(selectedClienteId));
        }

        // ---- Diálogo Modal JettraFlux: Registro / Edición de Proyecto por Cliente (RF-07 Acción-2) ----
        String modalId = "proyecto-form-modal";
        String titleCreate = SaseipMessages.get("proyectos.title.create");
        String titleEdit = SaseipMessages.get("proyectos.title.edit");
        String subCreate = SaseipMessages.get("proyectos.sub.create");
        String subEdit = SaseipMessages.get("proyectos.sub.edit");
        String badgeCreate = SaseipMessages.get("sucursales.modal.badge.create");
        String badgeEdit = SaseipMessages.get("sucursales.modal.badge.edit");
        String btnRegister = SaseipMessages.get("proyectos.btn.register");
        String btnSaveChanges = SaseipMessages.get("common.btn.save_changes");
        String alertEditPrefix = SaseipMessages.format("proyectos.editing.alert", "", "").replace("()", "").trim();

        InputHidden hiddenProyectoId = InputHidden.of("proyectoId", editId);
        hiddenProyectoId.id("proyecto-modal-id");

        Alert editingAlert = SaseipFluxUi.modalEditingAlert(
                "proyecto-editing-alert",
                "proyecto-editing-alert-text",
                isEditing,
                isEditing ? SaseipMessages.format("proyectos.editing.alert", editNombre, str(editingProyecto.get("codigoProyecto"))) : "");

        Div rowTelEmail = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("proyectos.field.telefono"),
                        SaseipFluxUi.textInputWithId("pry-telefono", "telefono", "", editTel, false)),
                SaseipFluxUi.field(SaseipMessages.get("proyectos.field.email"),
                        SaseipFluxUi.emailInputWithId("pry-email", "email",
                                SaseipMessages.get("proyectos.field.email.placeholder"), editEmail, false))
        );
        rowTelEmail.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div repRow1 = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("proyectos.rep.nombre"),
                        SaseipFluxUi.textInputWithId("pry-rep-nombre", "representanteNombre", "", editRepNombre, true)),
                SaseipFluxUi.field(SaseipMessages.get("proyectos.rep.ident"),
                        SaseipFluxUi.textInputWithId("rep-ident", "representanteIdentificacion", "", editRepIdent, true))
        );
        repRow1.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div repRow2 = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("proyectos.rep.dv"),
                        SaseipFluxUi.textInputWithId("pry-rep-dv", "representanteDv", "0", editRepDv, false)),
                SaseipFluxUi.field(SaseipMessages.get("proyectos.rep.telefono"),
                        SaseipFluxUi.textInputWithId("pry-rep-telefono", "representanteTelefono", "", editRepTel, false))
        );
        repRow2.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div repSection = Div.of(
                Div.of(Text.of(SaseipMessages.get("proyectos.rep.section")))
                        .modifier(new Modifier().style("font-size: 0.78rem; font-weight: 800; color: var(--primary); margin-bottom: 0.5rem;")),
                repRow1,
                repRow2
        );
        repSection.modifier(new Modifier().style("border-top: 1px solid var(--border-subtle); padding-top: 0.75rem; margin-top: 0.5rem;"));

        Row modalActions = SaseipFluxUi.modalActions(
                modalId, "proyecto-modal-submit", "proyecto-modal-cancel",
                isEditing, btnRegister, "app-btn-success", btnSaveChanges);

        Form createOrEditForm = Form.of(
                hiddenProyectoId,
                editingAlert,
                SaseipFluxUi.field(SaseipMessages.get("proyectos.field.cliente"), createClientSelect),
                SaseipFluxUi.field(SaseipMessages.get("proyectos.field.nombre"),
                        SaseipFluxUi.textInputWithId("pry-nombre", "nombreProyecto",
                                SaseipMessages.get("proyectos.field.nombre.placeholder"), editNombre, true)),
                SaseipFluxUi.field(SaseipMessages.get("proyectos.field.ubicacion"),
                        SaseipFluxUi.textInputWithId("pry-ubicacion", "direccionUbicacion",
                                SaseipMessages.get("proyectos.field.ubicacion.placeholder"), editUbicacion, false)),
                rowTelEmail,
                repSection,
                modalActions
        ).action(isEditing ? "/proyectos/editar" : "/proyectos").method("POST");
        createOrEditForm.id("proyecto-modal-form");

        JettraFluxModal proyectoModal = JettraFluxModal.of(modalId)
                .header(SaseipFluxUi.modalHeader("🏗️", modalId,
                        "proyecto-modal-title", "proyecto-modal-badge", "proyecto-modal-subtitle",
                        isEditing ? titleEdit : titleCreate,
                        isEditing ? badgeEdit : badgeCreate,
                        isEditing ? subEdit : subCreate,
                        isEditing))
                .maxWidth("680px")
                .borderColor("rgba(139, 92, 246, 0.45)")
                .glowColor("rgba(139, 92, 246, 0.18)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .open(isEditing)
                .addBody(createOrEditForm);

        // Barra de filtro, Botón Nuevo, Imprimir y Exportar XLS
        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        String filterQuery = (selectedClienteId != null && !selectedClienteId.isBlank())
                ? "?clienteId=" + URLEncoder.encode(selectedClienteId, StandardCharsets.UTF_8)
                : "";

        Form filterForm = Form.of(
                InputHidden.of("page", "1"),
                InputHidden.of("size", String.valueOf(safeSize)),
                filterClientSelect
        ).action("/proyectos").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row"));

        String safeDefaultCliente = escapeJs(selectedClienteId != null ? selectedClienteId : "");
        List<Widget> pryToolbarBtns = new ArrayList<>();
        if (canCreate) {
            Button newBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.new"),
                    "saseipOpenProyectoNuevo('" + safeDefaultCliente + "')",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nuevo-proyecto");
            pryToolbarBtns.add(newBtn);
        }
        pryToolbarBtns.add(SaseipFluxUi.linkButton("/proyectos/imprimir" + filterQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true));
        pryToolbarBtns.add(SaseipFluxUi.linkButton("/proyectos/exportar-xls" + filterQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false));

        Row exportActions = Row.of(pryToolbarBtns.toArray(new Widget[0]));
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
            String cid = str(p.get("clienteId"));
            String codigo = str(p.get("codigoProyecto"));
            String nombrePry = str(p.get("nombreProyecto"));
            String ubicacion = str(p.get("direccionUbicacion"));
            String tel = str(p.get("telefono"));
            String email = str(p.get("email"));
            @SuppressWarnings("unchecked")
            Map<String, Object> rep = p.get("representante") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            String repNombre = str(rep.get("nombreCompleto"));
            String repIdent = str(rep.get("identificacion"));
            String repDv = !str(rep.get("digitoVerificador")).isBlank() ? str(rep.get("digitoVerificador")) : "0";
            String repTel = str(rep.get("telefono"));

            Widget codeCell = Row.of(
                    SaseipFluxUi.monoColored(codigo, "var(--success)"),
                    SaseipFluxUi.mutedInline(" (#" + str(p.get("numeroSecuencial")) + ")")
            ).modifier(new Modifier().style("display: flex; align-items: baseline; gap: 0.25rem;"));

            String contactLine = "Tel: " + (tel.isBlank() ? "—" : tel)
                    + (email.isBlank() ? "" : " | Email: " + email);
            Widget locCell = Column.of(
                    Text.of(ubicacion),
                    SaseipFluxUi.muted(contactLine)
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            Widget repCell = Column.of(
                    SaseipFluxUi.bold(repNombre.isBlank() ? "—" : repNombre),
                    SaseipFluxUi.muted("ID: " + (repIdent.isBlank() ? "—" : repIdent)
                            + " | DV: " + repDv
                            + " | Tel: " + (repTel.isBlank() ? "—" : repTel))
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            List<Widget> rowBtns = new ArrayList<>();
            if (canEdit) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenProyectoEditar(this)")
                        .attribute("data-id", SaseipLayoutView.esc(pid))
                        .attribute("data-cliente-id", SaseipLayoutView.esc(cid))
                        .attribute("data-codigo", SaseipLayoutView.esc(codigo))
                        .attribute("data-nombre", SaseipLayoutView.esc(nombrePry))
                        .attribute("data-ubicacion", SaseipLayoutView.esc(ubicacion))
                        .attribute("data-telefono", SaseipLayoutView.esc(tel))
                        .attribute("data-email", SaseipLayoutView.esc(email))
                        .attribute("data-rep-nombre", SaseipLayoutView.esc(repNombre))
                        .attribute("data-rep-ident", SaseipLayoutView.esc(repIdent))
                        .attribute("data-rep-dv", SaseipLayoutView.esc(repDv))
                        .attribute("data-rep-telefono", SaseipLayoutView.esc(repTel))
                        .cssClass("app-btn-primary app-btn-sm"));
                rowBtns.add(editBtn);
            }
            if (canDelete) {
                rowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-proyecto", pid, nombrePry + " (" + codigo + ")"));
            }
            if (rowBtns.isEmpty()) {
                rowBtns.add(SaseipFluxUi.mutedInline("—"));
            }

            Widget actionsCell = Row.of(rowBtns.toArray(new Widget[0]))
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

        RawScript modalScript = RawScript.of(buildProyectoModalScript(
                modalId, titleCreate, titleEdit, subCreate, subEdit,
                badgeCreate, badgeEdit, btnRegister, btnSaveChanges, alertEditPrefix));

        List<Widget> out = new ArrayList<>();
        out.add(listCard);
        if (canCreate || canEdit) {
            out.add(proyectoModal);
            out.add(modalScript);
        }
        if (canDelete) {
            out.add(deleteDialog);
        }
        return Div.of(out.toArray(new Widget[0]));
    }

    private static String buildClienteModalScript(List<Map<String, Object>> sucursales,
                                                  String modalId,
                                                  String titleCreate,
                                                  String titleEdit,
                                                  String subCreate,
                                                  String subEdit,
                                                  String badgeCreate,
                                                  String badgeEdit,
                                                  String btnRegister,
                                                  String btnSaveChanges,
                                                  String alertEditPrefix) {
        List<Map<String, Object>> sucNodes = new ArrayList<>();
        for (Map<String, Object> s : sucursales) {
            String sid = str(s.get("id"));
            String eid = str(s.get("empresaId"));
            String cod = str(s.get("codigoCentro"));
            String nom = str(s.get("nombreSede"));
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", sid);
            node.put("empresaId", eid);
            node.put("label", cod.isBlank() ? nom : (cod + " — " + nom));
            sucNodes.add(node);
        }
        String sucsJson = JSON.toJson(sucNodes);
        String selectSucPlaceholder = SaseipMessages.get("clientes.field.sucursal.select");
        return """
            var __saseipCliSucursales = %s;
            function saseipToggleClienteJuridicoFields() {
              var rJur = document.getElementById('cli-tipo-juridico');
              var show = !!(rJur && rJur.checked);
              var row = document.getElementById('cli-juridico-org-row');
              if (row) {
                row.style.display = show ? 'grid' : 'none';
              }
              var apGroup = document.getElementById('cli-apellido-group');
              if (apGroup) {
                apGroup.style.display = show ? 'none' : 'block';
              }
              var apInput = document.getElementById('cli-apellido');
              if (show && apInput) {
                apInput.value = '';
              }
              var nombresRow = document.getElementById('cli-nombres-row');
              if (nombresRow) {
                nombresRow.style.gridTemplateColumns = show ? 'minmax(0, 1fr)' : '';
              }
              if (show) {
                var sucSel = document.getElementById('cli-sucursal-select');
                var currentSuc = sucSel ? sucSel.value : '';
                saseipCliOnEmpresaChange(currentSuc);
              }
            }
            function saseipCliOnEmpresaChange(selectedSucursalId) {
              var empSel = document.getElementById('cli-empresa-select');
              var sucSel = document.getElementById('cli-sucursal-select');
              if (!sucSel) return;
              var eid = empSel ? empSel.value : '';
              var list = eid ? __saseipCliSucursales.filter(function(s){ return s.empresaId === eid; }) : __saseipCliSucursales;
              sucSel.innerHTML = '';
              var o0 = document.createElement('option');
              o0.value = '';
              o0.textContent = '%s';
              sucSel.appendChild(o0);
              list.forEach(function(s) {
                var o = document.createElement('option');
                o.value = s.id;
                o.textContent = s.label;
                if (selectedSucursalId && s.id === selectedSucursalId) o.selected = true;
                sucSel.appendChild(o);
              });
              if (selectedSucursalId) sucSel.value = selectedSucursalId;
            }
            function saseipOpenClienteNuevo() {
              var form = document.getElementById('cliente-modal-form');
              if (form) form.action = '/clientes';
              var idField = document.getElementById('cliente-modal-id');
              if (idField) idField.value = '';
              var alertBox = document.getElementById('cliente-editing-alert');
              if (alertBox) alertBox.style.display = 'none';
              var titleEl = document.getElementById('cliente-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('cliente-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('cliente-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-primary'; }
              var submitBtn = document.getElementById('cliente-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-primary';
              }
              var rNat = document.getElementById('cli-tipo-natural');
              var rJur = document.getElementById('cli-tipo-juridico');
              if (rNat) rNat.checked = true;
              if (rJur) rJur.checked = false;
              var empSel = document.getElementById('cli-empresa-select');
              if (empSel) empSel.value = '';
              saseipCliOnEmpresaChange('');
              saseipToggleClienteJuridicoFields();
              ['cli-ident', 'cli-nombre', 'cli-apellido', 'cli-correo', 'cli-direccion', 'cli-telefono', 'cli-observacion'].forEach(function(fid) {
                var el = document.getElementById(fid);
                if (el) el.value = '';
              });
              var dv = document.getElementById('cli-dv');
              if (dv) dv.value = '0';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }

            function saseipOpenClienteEditar(btn) {
              if (!btn) return;
              var d = btn.dataset || {};
              var form = document.getElementById('cliente-modal-form');
              if (form) form.action = '/clientes/editar';
              var idField = document.getElementById('cliente-modal-id');
              if (idField) idField.value = d.id || '';
              var alertBox = document.getElementById('cliente-editing-alert');
              var alertTxt = document.getElementById('cliente-editing-alert-text');
              if (alertTxt) alertTxt.textContent = '%s ' + (d.nombre || '') + (d.ident ? ' (' + d.ident + ')' : '');
              if (alertBox) alertBox.style.display = 'flex';
              var titleEl = document.getElementById('cliente-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('cliente-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('cliente-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-warning'; }
              var submitBtn = document.getElementById('cliente-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-warning';
              }
              var isJur = (d.tipo || '').toUpperCase() === 'JURIDICO';
              var rNat = document.getElementById('cli-tipo-natural');
              var rJur = document.getElementById('cli-tipo-juridico');
              if (rNat) rNat.checked = !isJur;
              if (rJur) rJur.checked = isJur;
              var empSel = document.getElementById('cli-empresa-select');
              if (empSel) empSel.value = isJur ? (d.empresaId || '') : '';
              saseipCliOnEmpresaChange(isJur ? (d.sucursalId || '') : '');
              saseipToggleClienteJuridicoFields();
              var map = {
                'cli-ident': d.ident || '',
                'cli-dv': d.dv || '0',
                'cli-nombre': d.nombre || '',
                'cli-apellido': d.apellido || '',
                'cli-correo': d.correo || '',
                'cli-direccion': d.direccion || '',
                'cli-telefono': d.telefono || '',
                'cli-observacion': d.observacion || ''
              };
              Object.keys(map).forEach(function(fid) {
                var el = document.getElementById(fid);
                if (el) el.value = map[fid];
              });
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            """.formatted(
                sucsJson, escapeJs(selectSucPlaceholder),
                escapeJs(titleCreate), escapeJs(subCreate), escapeJs(badgeCreate), escapeJs(btnRegister), escapeJs(modalId),
                escapeJs(alertEditPrefix), escapeJs(titleEdit), escapeJs(subEdit), escapeJs(badgeEdit), escapeJs(btnSaveChanges), escapeJs(modalId)
        );
    }

    private static String buildProyectoModalScript(String modalId,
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
            function saseipOpenProyectoNuevo(defaultClienteId) {
              var form = document.getElementById('proyecto-modal-form');
              if (form) form.action = '/proyectos';
              var idField = document.getElementById('proyecto-modal-id');
              if (idField) idField.value = '';
              var alertBox = document.getElementById('proyecto-editing-alert');
              if (alertBox) alertBox.style.display = 'none';
              var titleEl = document.getElementById('proyecto-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('proyecto-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('proyecto-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-primary'; }
              var submitBtn = document.getElementById('proyecto-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-success';
              }
              var cliSel = document.getElementById('pry-cliente-create');
              if (cliSel) {
                if (defaultClienteId) cliSel.value = defaultClienteId;
                else if (cliSel.options.length > 0) cliSel.selectedIndex = 0;
              }
              ['pry-nombre', 'pry-ubicacion', 'pry-telefono', 'pry-email', 'pry-rep-nombre', 'rep-ident', 'pry-rep-telefono'].forEach(function(fid) {
                var el = document.getElementById(fid);
                if (el) el.value = '';
              });
              var repDv = document.getElementById('pry-rep-dv');
              if (repDv) repDv.value = '0';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }

            function saseipOpenProyectoEditar(btn) {
              if (!btn) return;
              var d = btn.dataset || {};
              var form = document.getElementById('proyecto-modal-form');
              if (form) form.action = '/proyectos/editar';
              var idField = document.getElementById('proyecto-modal-id');
              if (idField) idField.value = d.id || '';
              var alertBox = document.getElementById('proyecto-editing-alert');
              var alertTxt = document.getElementById('proyecto-editing-alert-text');
              if (alertTxt) alertTxt.textContent = '%s ' + (d.nombre || '') + (d.codigo ? ' (' + d.codigo + ')' : '');
              if (alertBox) alertBox.style.display = 'flex';
              var titleEl = document.getElementById('proyecto-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('proyecto-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('proyecto-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-warning'; }
              var submitBtn = document.getElementById('proyecto-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-warning';
              }
              var cliSel = document.getElementById('pry-cliente-create');
              if (cliSel && d.clienteId) cliSel.value = d.clienteId;
              var map = {
                'pry-nombre': d.nombre || '',
                'pry-ubicacion': d.ubicacion || '',
                'pry-telefono': d.telefono || '',
                'pry-email': d.email || '',
                'pry-rep-nombre': d.repNombre || '',
                'rep-ident': d.repIdent || '',
                'pry-rep-dv': d.repDv || '0',
                'pry-rep-telefono': d.repTelefono || ''
              };
              Object.keys(map).forEach(function(fid) {
                var el = document.getElementById(fid);
                if (el) el.value = map[fid];
              });
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }
            """.formatted(
                escapeJs(titleCreate), escapeJs(subCreate), escapeJs(badgeCreate), escapeJs(btnRegister), escapeJs(modalId),
                escapeJs(alertEditPrefix), escapeJs(titleEdit), escapeJs(subEdit), escapeJs(badgeEdit), escapeJs(btnSaveChanges), escapeJs(modalId)
        );
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static String escapeJs(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\r", " ")
                .replace("\n", " ");
    }
}
