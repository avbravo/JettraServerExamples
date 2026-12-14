package io.jettra.saseip.web.flux;

import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.sync.JettraPageSincronized;
import io.jettra.flux.sync.SyncType;
import io.jettra.flux.widgets.Alert;
import io.jettra.flux.widgets.Badge;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.JettraFluxModal;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.RawHtml;
import io.jettra.flux.widgets.RawScript;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;
import io.jettra.json.JettraJson;
import io.jettra.saseip.web.i18n.SaseipMessages;

import java.util.List;
import java.util.Map;

/**
 * Vista 100% JettraFlux + JavaScript nativo (cero jQuery) para la gestión granular
 * de permisos por rol (RF-26): menús principales, submenús, formularios y acciones CRUD
 * (Lectura, Crear, Editar, Eliminar).
 */
@JettraPageSincronized(SyncType.ALL)
public final class PermisosFluxView {

    private static final JettraJson JSON = new JettraJson();

    private PermisosFluxView() {
    }

    public static Widget buildPermisosAdmin(Map<String, Object> catalog,
                                            String initialRoleId,
                                            Map<String, Object> initialMatrix,
                                            boolean canSave) {
        String selectedRole = (initialRoleId != null && !initialRoleId.isBlank()) ? initialRoleId.trim().toUpperCase() : "VISITANTE";

        // ---- Selector de Rol y Filtros ----
        JettraFluxSelect roleSelect = SaseipFluxUi.select("perm-role-select", "roleId");
        if (catalog != null && catalog.get("roles") instanceof List<?> roles) {
            for (Object r : roles) {
                if (r instanceof Map<?, ?> rm) {
                    String rid = String.valueOf(rm.get("id"));
                    String desc = rm.get("description") != null ? String.valueOf(rm.get("description")) : "";
                    String label = desc.isBlank() ? rid : rid + " — " + desc;
                    roleSelect.addOption(rid, label, rid.equalsIgnoreCase(selectedRole));
                }
            }
        } else {
            roleSelect.addOption("ADMINISTRADOR", "ADMINISTRADOR", "ADMINISTRADOR".equalsIgnoreCase(selectedRole));
            roleSelect.addOption("VISITANTE", "VISITANTE", "VISITANTE".equalsIgnoreCase(selectedRole));
        }

        JettraFluxSelect menuFilterSelect = SaseipFluxUi.select("perm-menu-filter", "menuFilter");
        menuFilterSelect.addOption("", SaseipMessages.get("permisos.filter.all_menus"), true);
        if (catalog != null && catalog.get("menus") instanceof List<?> menus) {
            for (Object m : menus) {
                if (m instanceof Map<?, ?> mm) {
                    menuFilterSelect.addOption(String.valueOf(mm.get("menuCode")), String.valueOf(mm.get("label")), false);
                }
            }
        }

        TextInput formSearchInput = TextInput.builder()
                .id("perm-form-search")
                .name("q")
                .placeholder(SaseipMessages.get("permisos.search.placeholder"))
                .modifier(new Modifier().cssClass("app-input"))
                .build();

        Div filterGrid = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("permisos.field.role"), roleSelect),
                SaseipFluxUi.field(SaseipMessages.get("permisos.field.menu_filter"), menuFilterSelect),
                SaseipFluxUi.field(SaseipMessages.get("permisos.field.search"), formSearchInput)
        );
        filterGrid.modifier(new Modifier().cssClass("saseip-grid-3"));

        // ---- Barra de acciones rápidas, estado de cambios sin guardar y botón Guardar ----
        Badge dirtyBadge = Badge.of(SaseipMessages.get("permisos.dirty.badge"));
        dirtyBadge.id("perm-dirty-badge");
        dirtyBadge.modifier(new Modifier().cssClass("pill pill-warning").style("display: none; align-items: center;"));

        Button btnAllowAll = SaseipFluxUi.actionButton(SaseipMessages.get("permisos.btn.allow_all"), "permSetAll(true)", "app-btn-secondary app-btn-sm");
        Button btnDenyAll = SaseipFluxUi.actionButton(SaseipMessages.get("permisos.btn.deny_all"), "permSetAll(false)", "app-btn-secondary app-btn-sm");
        Button btnReadOnlyAll = SaseipFluxUi.actionButton(SaseipMessages.get("permisos.btn.readonly_all"), "permSetReadOnlyAll()", "app-btn-secondary app-btn-sm");
        Button btnDiscard = Button.of(SaseipMessages.get("permisos.btn.discard"));
        btnDiscard.id("perm-btn-discard");
        btnDiscard.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "permDiscardChanges()")
                .attribute("disabled", "disabled")
                .cssClass("app-btn-secondary app-btn-sm"));
        Button btnSave = Button.of(SaseipMessages.get("permisos.btn.save"));
        btnSave.id("perm-btn-save");
        btnSave.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "permSaveChanges()")
                .cssClass("app-btn-primary"));
        if (!canSave) {
            btnSave.modifier(new Modifier()
                    .attribute("type", "button")
                    .attribute("disabled", "disabled")
                    .cssClass("app-btn-secondary"));
        }

        Div quickActions = Div.of(dirtyBadge, btnAllowAll, btnDenyAll, btnReadOnlyAll, btnDiscard, btnSave);
        quickActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; justify-content: flex-end; align-items: center; gap: 0.45rem;"));

        // ---- Diálogo Modal Estricto JettraFlux: Advertencia de cambios sin guardar al cambiar de rol (RF-25) ----
        String unsavedModalId = "perm-unsaved-modal";
        Button btnConfirmSwitch = Button.of(SaseipMessages.get("permisos.unsaved.discard"));
        btnConfirmSwitch.id("perm-unsaved-confirm");
        btnConfirmSwitch.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "permConfirmRoleSwitch()")
                .cssClass("app-btn-danger"));
        Button btnCancelSwitch = Button.of(SaseipMessages.get("permisos.unsaved.stay"));
        btnCancelSwitch.id("perm-unsaved-cancel");
        btnCancelSwitch.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "permCancelRoleSwitch()")
                .cssClass("app-btn-secondary"));
        JettraFluxModal unsavedModal = JettraFluxModal.of(unsavedModalId)
                .header(SaseipFluxUi.modalHeader("⚠️", unsavedModalId,
                        "perm-unsaved-title", "perm-unsaved-badge", "perm-unsaved-sub",
                        SaseipMessages.get("permisos.unsaved.title"),
                        "Atención",
                        SaseipMessages.get("permisos.unsaved.msg"),
                        true))
                .maxWidth("480px")
                .borderColor("rgba(245, 158, 11, 0.55)")
                .glowColor("rgba(245, 158, 11, 0.2)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .open(false)
                .addBody(Div.of(
                        Alert.of(Text.of(SaseipMessages.get("permisos.unsaved.msg"))).severity("warning")
                                .modifier(new Modifier().cssClass("alert-info")),
                        Row.of(btnCancelSwitch, btnConfirmSwitch)
                                .modifier(new Modifier().style("display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 1rem;"))
                ));

        Div feedbackBox = Div.of();
        feedbackBox.id("perm-feedback");
        feedbackBox.modifier(new Modifier().style("display: none; margin-top: 0.75rem;"));

        Widget policyBanner = SaseipFluxUi.infoAlert(SaseipMessages.get("permisos.policy.notice"));

        Widget controlCard = SaseipFluxUi.cardWithStyle(
                "margin-bottom: 1rem;",
                SaseipFluxUi.sectionTitle(SaseipMessages.get("permisos.title")),
                SaseipFluxUi.sectionSub(SaseipMessages.get("permisos.sub")),
                policyBanner,
                filterGrid,
                quickActions,
                feedbackBox
        );

        // ---- Sección 1: Menús y Submenús ----
        Div menusContainer = Div.of();
        menusContainer.id("perm-menus-container");
        menusContainer.modifier(new Modifier().cssClass("perm-menus-grid"));

        Widget menusCard = SaseipFluxUi.cardWithStyle(
                "margin-bottom: 1rem;",
                SaseipFluxUi.sectionTitle(SaseipMessages.get("permisos.section.menus.title")),
                SaseipFluxUi.sectionSub(SaseipMessages.get("permisos.section.menus.sub")),
                menusContainer
        );

        // ---- Sección 2: Formularios y Acciones CRUD ----
        Div formsTableHost = Div.of();
        formsTableHost.id("perm-forms-container");
        formsTableHost.modifier(new Modifier().cssClass("table-responsive"));

        Widget formsCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(SaseipMessages.get("permisos.section.forms.title")),
                SaseipFluxUi.sectionSub(SaseipMessages.get("permisos.section.forms.sub")),
                formsTableHost
        );

        Widget css = RawHtml.of(getPermisosStyles());
        String catalogJson = JSON.toJson(catalog != null ? catalog : Map.of());
        String matrixJson = JSON.toJson(initialMatrix != null ? initialMatrix : Map.of());
        Widget script = RawScript.of(buildNativeJs(catalogJson, matrixJson, selectedRole, canSave));

        return Column.of(css, controlCard, menusCard, formsCard, unsavedModal, script)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column;"));
    }

    public static Widget buildAccessDenied(String formLabel, String route) {
        Widget alert = Alert.of(Text.of(SaseipMessages.format("permisos.denied.msg", formLabel, route)))
                .severity("danger")
                .modifier(new Modifier().cssClass("alert-error"));
        Widget backBtn = SaseipFluxUi.linkButton("/dashboard", SaseipMessages.get("permisos.denied.back"), "app-btn-primary", false);
        return SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(SaseipMessages.get("permisos.denied.title")),
                alert,
                Div.of(backBtn).modifier(new Modifier().style("margin-top: 0.75rem;"))
        );
    }

    private static String getPermisosStyles() {
        return """
            <style>
              .perm-menus-grid {
                display: grid; grid-template-columns: repeat(auto-fit, minmax(min(300px, 100%), 1fr));
                gap: 0.85rem; width: 100%;
              }
              .perm-menu-card {
                background: var(--bg-body); border: 1px solid var(--border-subtle);
                border-radius: 10px; padding: 0.8rem 0.9rem; display: flex; flex-direction: column; gap: 0.5rem;
              }
              .perm-menu-card.menu-denied { border-color: var(--danger); opacity: 0.82; }
              .perm-menu-header {
                display: flex; justify-content: space-between; align-items: center; gap: 0.5rem;
                padding-bottom: 0.5rem; border-bottom: 1px solid var(--border-subtle);
              }
              .perm-menu-title { font-weight: 800; font-size: 0.86rem; color: var(--text-main); }
              .perm-submenu-list { display: flex; flex-direction: column; gap: 0.35rem; }
              .perm-submenu-row {
                display: flex; justify-content: space-between; align-items: center; gap: 0.5rem;
                font-size: 0.8rem; color: var(--text-muted); padding: 0.2rem 0.25rem; border-radius: 6px;
              }
              .perm-submenu-row.cascaded-off { opacity: 0.5; text-decoration: line-through; }
              .perm-switch {
                display: inline-flex; align-items: center; gap: 0.4rem; cursor: pointer; font-size: 0.74rem; font-weight: 700;
              }
              .perm-switch input[type="checkbox"] { width: 16px; height: 16px; accent-color: var(--primary); cursor: pointer; }
              .perm-badge-allow { color: var(--success); }
              .perm-badge-deny { color: var(--danger); }
              .perm-row-cascaded { opacity: 0.55; }
              .perm-check-cell { text-align: center; vertical-align: middle !important; }
              .perm-check-cell input[type="checkbox"] { width: 16px; height: 16px; accent-color: var(--primary); cursor: pointer; }
            </style>
            """;
    }

    private static String buildNativeJs(String catalogJson, String matrixJson, String initialRole, boolean canSave) {
        return """
            const PERM_CATALOG = %s;
            let PERM_STATE = %s;
            let PERM_ROLE = %s;
            const PERM_CAN_SAVE = %s;

            function permNormalizeMatrix(mx) {
              const menuMap = {};
              (mx && mx.menus || []).forEach(m => { menuMap[m.menuCode] = !!m.menuAccess; });
              const subMap = {};
              (mx && mx.submenus || []).forEach(s => { subMap[s.submenuCode] = !!s.submenuAccess; });
              const formMap = {};
              (mx && mx.forms || []).forEach(f => {
                const r = !!f.canRead;
                formMap[f.formCode] = {
                  formCode: f.formCode,
                  menuCode: f.menuCode || '',
                  submenuCode: f.submenuCode || '',
                  canRead: r,
                  canCreate: r && !!f.canCreate,
                  canEdit: r && !!f.canEdit,
                  canDelete: r && !!f.canDelete
                };
              });
              return { menuMap, subMap, formMap };
            }

            let stateMaps = permNormalizeMatrix(PERM_STATE);
            let PERM_DIRTY = false;
            let PERM_PENDING_ROLE = null;

            function permSetDirty(dirty) {
              PERM_DIRTY = !!dirty;
              const badge = document.getElementById('perm-dirty-badge');
              if (badge) badge.style.display = PERM_DIRTY ? 'inline-flex' : 'none';
              const disc = document.getElementById('perm-btn-discard');
              if (disc) disc.disabled = !PERM_DIRTY || !PERM_CAN_SAVE;
            }

            function permDiscardChanges() {
              stateMaps = permNormalizeMatrix(PERM_STATE);
              permSetDirty(false);
              permRenderAll();
              permShowFeedback('Cambios descartados para el rol ' + PERM_ROLE + '.', false);
            }

            function permConfirmRoleSwitch() {
              const target = PERM_PENDING_ROLE;
              PERM_PENDING_ROLE = null;
              if (window.JettraFluxModal) JettraFluxModal.close('perm-unsaved-modal');
              if (target) permLoadRole(target);
            }

            function permCancelRoleSwitch() {
              PERM_PENDING_ROLE = null;
              const roleSel = document.getElementById('perm-role-select');
              if (roleSel) roleSel.value = PERM_ROLE;
              if (window.JettraFluxModal) JettraFluxModal.close('perm-unsaved-modal');
            }

            function permShowFeedback(msg, isError) {
              const box = document.getElementById('perm-feedback');
              if (!box) return;
              box.style.display = 'block';
              box.className = isError ? 'alert-error' : 'alert-success';
              box.textContent = (isError ? '⚠️ ' : '✅ ') + msg;
            }

            function permRenderAll() {
              permRenderMenus();
              permRenderForms();
            }

            function permRenderMenus() {
              const host = document.getElementById('perm-menus-container');
              if (!host) return;
              const filterMenu = (document.getElementById('perm-menu-filter') || {}).value || '';
              const menus = (PERM_CATALOG && PERM_CATALOG.menus) || [];
              host.replaceChildren();

              menus.forEach(menu => {
                if (filterMenu && menu.menuCode !== filterMenu) return;
                const mAllowed = !!stateMaps.menuMap[menu.menuCode];

                const card = document.createElement('div');
                card.className = 'perm-menu-card' + (mAllowed ? '' : ' menu-denied');

                const hdr = document.createElement('div');
                hdr.className = 'perm-menu-header';

                const title = document.createElement('span');
                title.className = 'perm-menu-title';
                title.textContent = menu.label;

                const sw = document.createElement('label');
                sw.className = 'perm-switch';
                const cb = document.createElement('input');
                cb.type = 'checkbox';
                cb.checked = mAllowed;
                cb.disabled = !PERM_CAN_SAVE;
                cb.dataset.menuCode = menu.menuCode;
                cb.addEventListener('change', () => {
                  stateMaps.menuMap[menu.menuCode] = cb.checked;
                  permSetDirty(true);
                  permRenderAll();
                });
                const st = document.createElement('span');
                st.className = mAllowed ? 'perm-badge-allow' : 'perm-badge-deny';
                st.textContent = mAllowed ? 'Permitido' : 'Denegado';
                sw.append(cb, st);

                hdr.append(title, sw);
                card.appendChild(hdr);

                const subList = document.createElement('div');
                subList.className = 'perm-submenu-list';
                (menu.submenus || []).forEach(sub => {
                  const sAllowed = !!stateMaps.subMap[sub.submenuCode];
                  const row = document.createElement('div');
                  row.className = 'perm-submenu-row' + (!mAllowed ? ' cascaded-off' : '');

                  const lbl = document.createElement('span');
                  lbl.textContent = sub.label + ' (' + sub.route + ')';

                  const sSw = document.createElement('label');
                  sSw.className = 'perm-switch';
                  const sCb = document.createElement('input');
                  sCb.type = 'checkbox';
                  sCb.checked = sAllowed;
                  sCb.disabled = !PERM_CAN_SAVE || !mAllowed;
                  sCb.dataset.submenuCode = sub.submenuCode;
                  sCb.addEventListener('change', () => {
                    stateMaps.subMap[sub.submenuCode] = sCb.checked;
                    permSetDirty(true);
                    permRenderForms();
                  });
                  const sSt = document.createElement('span');
                  const eff = mAllowed && sAllowed;
                  sSt.className = eff ? 'perm-badge-allow' : 'perm-badge-deny';
                  sSt.textContent = eff ? 'Permitido' : (mAllowed ? 'Denegado' : 'Bloq. Menú');
                  sSw.append(sCb, sSt);

                  row.append(lbl, sSw);
                  subList.appendChild(row);
                });

                card.appendChild(subList);
                host.appendChild(card);
              });
            }

            function permRenderForms() {
              const host = document.getElementById('perm-forms-container');
              if (!host) return;
              const filterMenu = (document.getElementById('perm-menu-filter') || {}).value || '';
              const q = ((document.getElementById('perm-form-search') || {}).value || '').trim().toLowerCase();
              const forms = (PERM_CATALOG && PERM_CATALOG.forms) || [];
              const menuLabelByCode = {};
              ((PERM_CATALOG && PERM_CATALOG.menus) || []).forEach(m => { menuLabelByCode[m.menuCode] = m.label; });

              const table = document.createElement('table');
              table.className = 'app-table';
              const thead = document.createElement('thead');
              const headTr = document.createElement('tr');
              [
                ['Formulario / Ruta', ''],
                ['Menú Padre', ''],
                ['Lectura', 'text-center'],
                ['Crear', 'text-center'],
                ['Editar', 'text-center'],
                ['Eliminar', 'text-center'],
                ['Acciones Rápidas', 'text-center']
              ].forEach(([txt, cls]) => {
                const th = document.createElement('th');
                if (cls) th.className = cls;
                th.textContent = txt;
                headTr.appendChild(th);
              });
              thead.appendChild(headTr);
              table.appendChild(thead);

              const tbody = document.createElement('tbody');
              forms.forEach(f => {
                if (filterMenu && f.menuCode !== filterMenu) return;
                if (q && !(f.label.toLowerCase().includes(q) || f.formCode.toLowerCase().includes(q) || f.route.toLowerCase().includes(q))) return;

                const mAllowed = !!stateMaps.menuMap[f.menuCode];
                const sAllowed = !!stateMaps.subMap[f.submenuCode];
                const parentActive = mAllowed && sAllowed;
                const fp = stateMaps.formMap[f.formCode] || {
                  formCode: f.formCode, menuCode: f.menuCode, submenuCode: f.submenuCode,
                  canRead: false, canCreate: false, canEdit: false, canDelete: false
                };
                stateMaps.formMap[f.formCode] = fp;

                const tr = document.createElement('tr');
                if (!parentActive) tr.className = 'perm-row-cascaded';

                const tdName = document.createElement('td');
                const strong = document.createElement('strong');
                strong.textContent = f.label;
                const subLine = document.createElement('div');
                subLine.className = 'muted-xs mono';
                subLine.textContent = f.route + (parentActive ? '' : ' • Denegado por jerarquía Menú/Submenú');
                tdName.append(strong, subLine);

                const tdMenu = document.createElement('td');
                const pill = document.createElement('span');
                pill.className = 'pill ' + (parentActive ? 'pill-primary' : 'pill-danger');
                pill.textContent = menuLabelByCode[f.menuCode] || f.menuCode;
                tdMenu.appendChild(pill);

                function makeCheck(field, disabled) {
                  const td = document.createElement('td');
                  td.className = 'perm-check-cell';
                  const cb = document.createElement('input');
                  cb.type = 'checkbox';
                  cb.checked = !!fp[field];
                  cb.disabled = !PERM_CAN_SAVE || disabled;
                  cb.dataset.formCode = f.formCode;
                  cb.dataset.action = field;
                  cb.addEventListener('change', () => {
                    fp[field] = cb.checked;
                    if (field === 'canRead' && !cb.checked) {
                      fp.canCreate = false;
                      fp.canEdit = false;
                      fp.canDelete = false;
                    }
                    if (field !== 'canRead' && cb.checked) {
                      fp.canRead = true;
                    }
                    permSetDirty(true);
                    permRenderForms();
                  });
                  td.appendChild(cb);
                  return td;
                }

                const tdRead = makeCheck('canRead', !parentActive);
                const writeDisabled = !parentActive || !fp.canRead || !f.supportsCrud;
                const tdCreate = makeCheck('canCreate', writeDisabled);
                const tdEdit = makeCheck('canEdit', writeDisabled);
                const tdDelete = makeCheck('canDelete', writeDisabled);

                const tdQuick = document.createElement('td');
                tdQuick.className = 'text-center';
                const rowWrap = document.createElement('div');
                rowWrap.className = 'input-row';
                rowWrap.style.justifyContent = 'center';

                const btnRowAll = document.createElement('button');
                btnRowAll.type = 'button';
                btnRowAll.className = 'app-btn-secondary app-btn-sm';
                btnRowAll.textContent = 'Todo';
                btnRowAll.title = 'Seleccionar todo en fila';
                btnRowAll.disabled = !PERM_CAN_SAVE || !parentActive;
                btnRowAll.addEventListener('click', () => {
                  fp.canRead = true;
                  fp.canCreate = !!f.supportsCrud;
                  fp.canEdit = !!f.supportsCrud;
                  fp.canDelete = !!f.supportsCrud;
                  permSetDirty(true);
                  permRenderForms();
                });

                const btnRowNone = document.createElement('button');
                btnRowNone.type = 'button';
                btnRowNone.className = 'app-btn-danger app-btn-sm';
                btnRowNone.textContent = 'Denegar';
                btnRowNone.title = 'Denegar toda la fila';
                btnRowNone.disabled = !PERM_CAN_SAVE;
                btnRowNone.addEventListener('click', () => {
                  fp.canRead = false;
                  fp.canCreate = false;
                  fp.canEdit = false;
                  fp.canDelete = false;
                  permSetDirty(true);
                  permRenderForms();
                });

                rowWrap.append(btnRowAll, btnRowNone);
                tdQuick.appendChild(rowWrap);

                tr.append(tdName, tdMenu, tdRead, tdCreate, tdEdit, tdDelete, tdQuick);
                tbody.appendChild(tr);
              });
              table.appendChild(tbody);
              host.replaceChildren(table);
            }

            function permSetAll(allowed) {
              if (!PERM_CAN_SAVE) return;
              ((PERM_CATALOG && PERM_CATALOG.menus) || []).forEach(m => {
                stateMaps.menuMap[m.menuCode] = allowed;
                (m.submenus || []).forEach(s => { stateMaps.subMap[s.submenuCode] = allowed; });
              });
              ((PERM_CATALOG && PERM_CATALOG.forms) || []).forEach(f => {
                stateMaps.formMap[f.formCode] = {
                  formCode: f.formCode, menuCode: f.menuCode, submenuCode: f.submenuCode,
                  canRead: allowed,
                  canCreate: allowed && !!f.supportsCrud,
                  canEdit: allowed && !!f.supportsCrud,
                  canDelete: allowed && !!f.supportsCrud
                };
              });
              permSetDirty(true);
              permRenderAll();
            }

            function permSetReadOnlyAll() {
              if (!PERM_CAN_SAVE) return;
              ((PERM_CATALOG && PERM_CATALOG.menus) || []).forEach(m => {
                stateMaps.menuMap[m.menuCode] = true;
                (m.submenus || []).forEach(s => { stateMaps.subMap[s.submenuCode] = true; });
              });
              ((PERM_CATALOG && PERM_CATALOG.forms) || []).forEach(f => {
                stateMaps.formMap[f.formCode] = {
                  formCode: f.formCode, menuCode: f.menuCode, submenuCode: f.submenuCode,
                  canRead: true, canCreate: false, canEdit: false, canDelete: false
                };
              });
              permSetDirty(true);
              permRenderAll();
            }

            async function permLoadRole(roleId) {
              PERM_ROLE = roleId;
              try {
                const res = await fetch('/api/permisos/roles/' + encodeURIComponent(roleId), { credentials: 'same-origin' });
                const data = await res.json();
                if (!res.ok || data.error) {
                  permShowFeedback(data.error || 'Error cargando permisos del rol', true);
                  return;
                }
                PERM_STATE = data;
                stateMaps = permNormalizeMatrix(data);
                permSetDirty(false);
                permRenderAll();
                permShowFeedback('Matriz cargada para el rol ' + roleId, false);
              } catch (e) {
                permShowFeedback('Error de red al consultar permisos: ' + e.message, true);
              }
            }

            async function permSaveChanges() {
              if (!PERM_CAN_SAVE) return;
              const btn = document.getElementById('perm-btn-save');
              if (btn) btn.disabled = true;
              const payload = {
                roleId: PERM_ROLE,
                menus: ((PERM_CATALOG && PERM_CATALOG.menus) || []).map(m => ({
                  menuCode: m.menuCode,
                  menuAccess: !!stateMaps.menuMap[m.menuCode]
                })),
                submenus: ((PERM_CATALOG && PERM_CATALOG.menus) || []).flatMap(m => (m.submenus || []).map(s => ({
                  submenuCode: s.submenuCode,
                  menuCode: m.menuCode,
                  submenuAccess: !!stateMaps.subMap[s.submenuCode]
                }))),
                forms: ((PERM_CATALOG && PERM_CATALOG.forms) || []).map(f => {
                  const fp = stateMaps.formMap[f.formCode] || {};
                  const canRead = !!fp.canRead;
                  return {
                    formCode: f.formCode,
                    menuCode: f.menuCode,
                    submenuCode: f.submenuCode,
                    canRead: canRead,
                    canCreate: canRead && !!fp.canCreate,
                    canEdit: canRead && !!fp.canEdit,
                    canDelete: canRead && !!fp.canDelete
                  };
                })
              };
              try {
                const res = await fetch('/api/permisos/roles/' + encodeURIComponent(PERM_ROLE), {
                  method: 'PUT',
                  credentials: 'same-origin',
                  headers: { 'Content-Type': 'application/json' },
                  body: JSON.stringify(payload)
                });
                const data = await res.json();
                if (!res.ok || data.error) {
                  permShowFeedback(data.error || 'No se pudieron guardar los permisos', true);
                } else {
                  PERM_STATE = data;
                  stateMaps = permNormalizeMatrix(data);
                  permSetDirty(false);
                  permRenderAll();
                  permShowFeedback('Permisos del rol ' + PERM_ROLE + ' guardados y aplicados correctamente.', false);
                }
              } catch (e) {
                permShowFeedback('Error de red al guardar permisos: ' + e.message, true);
              } finally {
                if (btn) btn.disabled = false;
              }
            }

            document.addEventListener('DOMContentLoaded', function() {
              const roleSel = document.getElementById('perm-role-select');
              if (roleSel) {
                roleSel.addEventListener('change', function() {
                  const nextRole = roleSel.value;
                  if (PERM_DIRTY && window.JettraFluxModal) {
                    PERM_PENDING_ROLE = nextRole;
                    JettraFluxModal.open('perm-unsaved-modal');
                  } else {
                    permLoadRole(nextRole);
                  }
                });
              }
              const menuFilter = document.getElementById('perm-menu-filter');
              if (menuFilter) menuFilter.addEventListener('change', permRenderAll);
              const searchInput = document.getElementById('perm-form-search');
              if (searchInput) searchInput.addEventListener('input', permRenderForms);
              permRenderAll();
            });
            """.formatted(catalogJson, matrixJson, JSON.toJson(initialRole), canSave);
    }
}
