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
import io.jettra.flux.widgets.RawScript;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.TextInput;
import io.jettra.saseip.web.flux.dashboard.SaseipLayoutView;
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
 * Vista CRUD 100% JettraFlux para la administración de Categorías de Ensayo ({@code /categoriaensayo}),
 * con diálogo modal estricto ({@link JettraFluxModal}) para crear y editar, tabla paginada,
 * confirmación de eliminación ({@code JettraConfirmDialog}), impresión y exportación XLS.
 */
@JettraPageSincronized(SyncType.ALL)
public final class CategoriaEnsayoFluxView {

    private CategoriaEnsayoFluxView() {
    }

    public static Widget buildCategoriasEnsayo(List<Map<String, Object>> categorias,
                                               UserSession session,
                                               Map<String, Object> editingCategoria,
                                               String searchQuery,
                                               int page,
                                               int pageSize) {
        boolean isEditing = editingCategoria != null && !str(editingCategoria.get("id")).isBlank();
        String editId = isEditing ? str(editingCategoria.get("id")) : "";
        String editCodigo = isEditing ? str(editingCategoria.get("codigo")) : "";
        String editDescripcion = isEditing ? str(editingCategoria.get("descripcion")) : "";
        boolean editActivo = !isEditing || boolVal(editingCategoria.get("activo"), true);

        String modalId = "categoria-ensayo-form-modal";
        String titleCreate = SaseipMessages.get("categoriaensayo.title.create");
        String titleEdit = SaseipMessages.get("categoriaensayo.title.edit");
        String subCreate = SaseipMessages.get("categoriaensayo.sub.create");
        String subEdit = SaseipMessages.get("categoriaensayo.sub.edit");
        String badgeCreate = SaseipMessages.get("sucursales.modal.badge.create");
        String badgeEdit = SaseipMessages.get("sucursales.modal.badge.edit");
        String btnSave = SaseipMessages.get("categoriaensayo.btn.save");
        String btnSaveChanges = SaseipMessages.get("common.btn.save_changes");
        String alertEditPrefix = SaseipMessages.format("categoriaensayo.editing.alert", "").trim();

        boolean canCreate = PermissionContext.isEnforced() ? PermissionContext.canCreate("categoriaensayo") : session.isAdminOrLabChef();
        boolean canEdit = PermissionContext.isEnforced() ? PermissionContext.canEdit("categoriaensayo") : session.isAdminOrLabChef();
        boolean canDelete = PermissionContext.isEnforced() ? PermissionContext.canDelete("categoriaensayo") : session.isAdminOrLabChef();
        Widget modalBody;
        if (canCreate || canEdit) {
            InputHidden hiddenId = InputHidden.of("categoriaId", editId);
            hiddenId.id("cat-ensayo-modal-id");

            Alert editingAlert = SaseipFluxUi.modalEditingAlert(
                    "cat-ensayo-editing-alert",
                    "cat-ensayo-editing-alert-text",
                    isEditing,
                    isEditing ? SaseipMessages.format("categoriaensayo.editing.alert", editDescripcion) : "");

            JettraFluxSelect activoSelect = SaseipFluxUi.select("cat-ensayo-activo", "activo");
            activoSelect.addOption("true", SaseipMessages.get("geo.estado.activo"), editActivo);
            activoSelect.addOption("false", SaseipMessages.get("geo.estado.inactivo"), !editActivo);

            Row modalActions = SaseipFluxUi.modalActions(
                    modalId, "cat-ensayo-modal-submit", "cat-ensayo-modal-cancel",
                    isEditing, btnSave, "app-btn-primary", btnSaveChanges);

            Form form = Form.of(
                    hiddenId,
                    editingAlert,
                    SaseipFluxUi.field(SaseipMessages.get("categoriaensayo.field.codigo"),
                            SaseipFluxUi.textInputWithId("cat-ensayo-codigo", "codigo",
                                    SaseipMessages.get("categoriaensayo.field.codigo.placeholder"), editCodigo, true)),
                    SaseipFluxUi.field(SaseipMessages.get("categoriaensayo.field.descripcion"),
                            SaseipFluxUi.textInputWithId("cat-ensayo-descripcion", "descripcion",
                                    SaseipMessages.get("categoriaensayo.field.descripcion.placeholder"), editDescripcion, true)),
                    SaseipFluxUi.field(SaseipMessages.get("geo.field.estado"), activoSelect),
                    modalActions
            ).action(isEditing ? "/categoriaensayo/editar" : "/categoriaensayo").method("POST");
            form.id("cat-ensayo-modal-form");
            modalBody = form;
        } else {
            Button closeBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.cancel"),
                    "JettraFluxModal.close('" + modalId + "')",
                    "app-btn-secondary");
            Row closeRow = Row.of(closeBtn);
            closeRow.modifier(new Modifier().style("display: flex; justify-content: flex-end; margin-top: 1rem;"));
            modalBody = Column.of(
                    SaseipFluxUi.infoAlert(SaseipMessages.get("categoriaensayo.restricted.notice")),
                    closeRow
            ).modifier(new Modifier().style("display: flex; flex-direction: column; gap: 0.75rem;"));
        }

        JettraFluxModal modal = JettraFluxModal.of(modalId)
                .header(SaseipFluxUi.modalHeader("🏷️", modalId,
                        "cat-ensayo-modal-title", "cat-ensayo-modal-badge", "cat-ensayo-modal-subtitle",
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
                .addBody(modalBody);

        int safeSize = SaseipFluxUi.normalizePageSize(pageSize);
        String qQuery = (searchQuery != null && !searchQuery.isBlank())
                ? "?q=" + URLEncoder.encode(searchQuery, StandardCharsets.UTF_8) : "";

        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder(SaseipMessages.get("categoriaensayo.search.placeholder"))
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 150px; flex: 1 1 150px;"))
                .build();

        Form searchForm = Form.of(
                InputHidden.of("size", String.valueOf(safeSize)),
                searchInput,
                SaseipFluxUi.submitButton(SaseipMessages.get("common.btn.search"), "app-btn-secondary")
        ).action("/categoriaensayo").method("GET");
        searchForm.modifier(new Modifier().cssClass("input-row search-form-row"));

        List<Widget> catToolbarBtns = new ArrayList<>();
        if (canCreate) {
            Button newBtn = SaseipFluxUi.actionButton(
                    SaseipMessages.get("common.btn.new"),
                    "saseipOpenCategoriaEnsayoNuevo()",
                    "app-btn-primary app-btn-sm");
            newBtn.id("btn-nueva-categoria-ensayo");
            catToolbarBtns.add(newBtn);
        }
        catToolbarBtns.add(SaseipFluxUi.linkButton("/categoriaensayo/imprimir" + qQuery, SaseipMessages.get("common.btn.print"), "app-btn-secondary app-btn-sm", true));
        catToolbarBtns.add(SaseipFluxUi.linkButton("/categoriaensayo/exportar-xls" + qQuery, SaseipMessages.get("common.btn.export_xls"), "app-btn-success app-btn-sm", false));

        Row actionsBar = Row.of(catToolbarBtns.toArray(new Widget[0]));
        actionsBar.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.4rem;"));

        Row toolbar = Row.of(searchForm, actionsBar);
        toolbar.modifier(new Modifier().style("display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem;"));

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin(SaseipMessages.get("categoriaensayo.dir.title")),
                toolbar
        );
        dirHeader.modifier(new Modifier().cssClass("section-header-bar"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> c : categorias) {
            String cid = str(c.get("id"));
            String codigo = str(c.get("codigo"));
            String descripcion = str(c.get("descripcion"));
            boolean activo = boolVal(c.get("activo"), true);

            List<Widget> rowBtns = new ArrayList<>();
            if (canEdit) {
                Button editBtn = Button.of(SaseipMessages.get("common.btn.edit"));
                editBtn.modifier(new Modifier()
                        .attribute("type", "button")
                        .attribute("onclick", "saseipOpenCategoriaEnsayoEditar(this)")
                        .attribute("data-id", SaseipLayoutView.esc(cid))
                        .attribute("data-codigo", SaseipLayoutView.esc(codigo))
                        .attribute("data-descripcion", SaseipLayoutView.esc(descripcion))
                        .attribute("data-activo", String.valueOf(activo))
                        .cssClass("app-btn-primary app-btn-sm"));
                rowBtns.add(editBtn);
            }
            if (canDelete) {
                rowBtns.add(SaseipFluxUi.confirmDeleteButton("confirm-delete-categoria-ensayo", cid,
                        descripcion + " (" + codigo + ")"));
            }
            if (rowBtns.isEmpty()) {
                rowBtns.add(SaseipFluxUi.mutedInline("—"));
            }

            Widget actionsCell = Row.of(rowBtns.toArray(new Widget[0]))
                    .modifier(new Modifier().cssClass("input-row").style("flex-wrap: nowrap; gap: 0.35rem;"));

            Widget estadoPill = activo
                    ? SaseipFluxUi.pill(SaseipMessages.get("geo.estado.activo"), "pill-success")
                    : SaseipFluxUi.pill(SaseipMessages.get("geo.estado.inactivo"), "pill-danger");

            rows.add(List.of(
                    SaseipFluxUi.monoBold(codigo),
                    SaseipFluxUi.bold(descripcion),
                    estadoPill,
                    actionsCell
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (searchQuery != null && !searchQuery.isBlank()) {
            preserved.put("q", searchQuery);
        }

        Widget dirCard = SaseipFluxUi.card(
                dirHeader,
                SaseipFluxUi.paginatedDatatable(
                        "categorias-ensayo-datatable",
                        List.of(
                                SaseipMessages.get("categoriaensayo.col.codigo"),
                                SaseipMessages.get("categoriaensayo.col.descripcion"),
                                SaseipMessages.get("categoriaensayo.col.estado"),
                                SaseipMessages.get("categoriaensayo.col.acciones")),
                        rows,
                        page,
                        pageSize,
                        "/categoriaensayo",
                        preserved,
                        SaseipMessages.get("categoriaensayo.item.label"))
        );

        Widget deleteDialog = SaseipFluxUi.confirmDeleteDialog(
                "confirm-delete-categoria-ensayo",
                SaseipMessages.get("categoriaensayo.confirm.delete.title"),
                SaseipMessages.get("categoriaensayo.confirm.delete.msg"),
                SaseipMessages.get("categoriaensayo.confirm.delete.target"),
                "/categoriaensayo/eliminar",
                "categoriaId");

        RawScript modalScript = RawScript.of(buildModalScript(
                modalId, titleCreate, titleEdit, subCreate, subEdit,
                badgeCreate, badgeEdit, btnSave, btnSaveChanges, alertEditPrefix));

        List<Widget> out = new ArrayList<>();
        out.add(dirCard);
        if (canCreate || canEdit) {
            out.add(modal);
            out.add(modalScript);
        }
        if (canDelete) {
            out.add(deleteDialog);
        }
        return Div.of(out.toArray(new Widget[0]));
    }

    private static String buildModalScript(String modalId,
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
            function saseipOpenCategoriaEnsayoNuevo() {
              var form = document.getElementById('cat-ensayo-modal-form');
              if (form) form.action = '/categoriaensayo';
              var idField = document.getElementById('cat-ensayo-modal-id');
              if (idField) idField.value = '';
              var alertBox = document.getElementById('cat-ensayo-editing-alert');
              if (alertBox) alertBox.style.display = 'none';
              var titleEl = document.getElementById('cat-ensayo-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('cat-ensayo-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('cat-ensayo-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-primary'; }
              var submitBtn = document.getElementById('cat-ensayo-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-primary';
              }
              var cod = document.getElementById('cat-ensayo-codigo'); if (cod) cod.value = '';
              var desc = document.getElementById('cat-ensayo-descripcion'); if (desc) desc.value = '';
              var act = document.getElementById('cat-ensayo-activo'); if (act) act.value = 'true';
              if (window.JettraFluxModal) JettraFluxModal.open('%s');
            }

            function saseipOpenCategoriaEnsayoEditar(btn) {
              if (!btn) return;
              var d = btn.dataset || {};
              var form = document.getElementById('cat-ensayo-modal-form');
              if (form) form.action = '/categoriaensayo/editar';
              var idField = document.getElementById('cat-ensayo-modal-id');
              if (idField) idField.value = d.id || '';
              var alertBox = document.getElementById('cat-ensayo-editing-alert');
              var alertTxt = document.getElementById('cat-ensayo-editing-alert-text');
              if (alertTxt) alertTxt.textContent = '%s ' + (d.descripcion || d.codigo || '');
              if (alertBox) alertBox.style.display = 'flex';
              var titleEl = document.getElementById('cat-ensayo-modal-title');
              if (titleEl) titleEl.textContent = '%s';
              var subEl = document.getElementById('cat-ensayo-modal-subtitle');
              if (subEl) subEl.textContent = '%s';
              var badgeEl = document.getElementById('cat-ensayo-modal-badge');
              if (badgeEl) { badgeEl.textContent = '%s'; badgeEl.className = 'pill pill-warning'; }
              var submitBtn = document.getElementById('cat-ensayo-modal-submit');
              if (submitBtn) {
                submitBtn.textContent = '%s';
                submitBtn.className = 'espresso-button btn btn-primary app-btn-warning';
              }
              var cod = document.getElementById('cat-ensayo-codigo'); if (cod) cod.value = d.codigo || '';
              var desc = document.getElementById('cat-ensayo-descripcion'); if (desc) desc.value = d.descripcion || '';
              var act = document.getElementById('cat-ensayo-activo'); if (act) act.value = d.activo === 'false' ? 'false' : 'true';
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

    private static boolean boolVal(Object o, boolean fallback) {
        if (o == null) return fallback;
        if (o instanceof Boolean b) return b;
        return !"false".equalsIgnoreCase(String.valueOf(o).trim());
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
