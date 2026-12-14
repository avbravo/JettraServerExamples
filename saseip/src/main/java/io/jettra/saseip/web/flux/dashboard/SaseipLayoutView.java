package io.jettra.saseip.web.flux.dashboard;

import io.jettra.flux.core.FluxView;
import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.sync.JettraPageSincronized;
import io.jettra.flux.widgets.Alert;
import io.jettra.flux.widgets.Badge;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Header;
import io.jettra.flux.widgets.Link;
import io.jettra.flux.widgets.Paragraph;
import io.jettra.flux.widgets.RawHtml;
import io.jettra.flux.widgets.RawScript;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.saseip.web.flux.PageSyncSupport;
import io.jettra.saseip.web.i18n.SaseipMessages;
import io.jettra.saseip.web.security.EffectivePermissions;
import io.jettra.saseip.web.security.UserSession;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Plantilla responsiva pura en **JettraFlux** para SASEIP / LSEMA (UTP Azuero),
 * inspirada en el diseño de {@code FluxTemplateView} de {@code JettraStoreExampleWeb}:
 * árbol de componentes {@link Widget}, menú hamburguesa colapsable/drawer móvil,
 * conmutador de tema Claro/Oscuro y estado de conexión JWT con {@code saseipback}.
 */
public class SaseipLayoutView extends FluxView {

    private final String pageTitle;
    private final String activeMenu;
    private final UserSession session;
    private final String backendUrl;
    private final String flashSuccess;
    private final String flashError;
    private final Widget contentWidget;
    private final EffectivePermissions permissions;

    public SaseipLayoutView(String pageTitle, String activeMenu, UserSession session,
                            String backendUrl, String flashSuccess, String flashError,
                            Widget contentWidget) {
        this(pageTitle, activeMenu, session, backendUrl, flashSuccess, flashError, contentWidget, EffectivePermissions.allowAll());
    }

    public SaseipLayoutView(String pageTitle, String activeMenu, UserSession session,
                            String backendUrl, String flashSuccess, String flashError,
                            Widget contentWidget, EffectivePermissions permissions) {
        this.pageTitle = pageTitle != null ? pageTitle : "SASEIP / LSEMA";
        this.activeMenu = activeMenu != null ? activeMenu : "dashboard";
        this.session = session;
        this.backendUrl = backendUrl != null ? backendUrl : "http://localhost:8084";
        this.flashSuccess = flashSuccess;
        this.flashError = flashError;
        this.contentWidget = contentWidget;
        this.permissions = permissions != null ? permissions : EffectivePermissions.allowAll();
    }

    @Override
    public Widget build() {
        Widget styles = RawHtml.of(getStyles());
        Widget scripts = RawScript.of(getScripts());

        Div backdrop = Div.of();
        backdrop.id("sidebarBackdrop");
        backdrop.modifier(new Modifier()
                .cssClass("sidebar-backdrop")
                .attribute("onclick", "toggleSidebar()"));

        Widget topbar = buildTopBar();
        Widget layoutWrapper = buildLayoutWrapper();
        Widget footer = buildFooter();
        Widget syncContainer = buildSyncPopupSupport();

        Div pageRoot = Div.of(styles, scripts, backdrop, topbar, layoutWrapper, footer, syncContainer);
        pageRoot.modifier(new Modifier()
                .cssClass("app-body flux-template-body")
                .style("margin: 0; display: flex; flex-direction: column; min-height: 100vh; width: 100%;"));
        return pageRoot;
    }

    private Widget buildTopBar() {
        // Botón hamburguesa responsivo (colapsa sidebar en desktop, abre drawer en móvil)
        Button hamburgerBtn = Button.of(
                Div.of().modifier(new Modifier().cssClass("hamburger-bar")),
                Div.of().modifier(new Modifier().cssClass("hamburger-bar")),
                Div.of().modifier(new Modifier().cssClass("hamburger-bar"))
        );
        hamburgerBtn.modifier(new Modifier()
                .cssClass("hamburger-btn")
                .attribute("type", "button")
                .attribute("onclick", "toggleSidebar()")
                .attribute("aria-label", SaseipMessages.get("layout.sidebar.toggle_aria"))
                .attribute("title", SaseipMessages.get("layout.sidebar.toggle_title")));

        Div brandBadge = Div.of(Text.of("SL"));
        brandBadge.modifier(new Modifier().cssClass("flux-brand-badge hide-xs"));

        Div brandTitle = Div.of(
                Text.of(SaseipMessages.get("layout.brand.name")).modifier(new Modifier()
                        .cssClass("flux-brand-name")
                        .style("font-weight: 800; font-size: 1.05rem; letter-spacing: -0.02em; color: #ffffff; white-space: nowrap;")),
                Badge.of(SaseipMessages.get("layout.brand.badge")).modifier(new Modifier()
                        .cssClass("hide-mobile")
                        .style("font-size: 0.72rem; font-weight: 700; background: rgba(168, 85, 247, 0.28); border: 1px solid rgba(192, 132, 252, 0.45); color: #f3e8ff; padding: 0.15rem 0.55rem; border-radius: 9999px;"))
        );
        brandTitle.modifier(new Modifier().style("display: flex; align-items: center; gap: 0.5rem; flex-wrap: nowrap; min-width: 0;"));

        Row leftGroup = Row.of(hamburgerBtn, brandBadge, brandTitle);
        leftGroup.modifier(new Modifier().cssClass("top-left-group"));

        // Botón conmutador de tema Claro / Oscuro
        Span themeIcon = Span.of("🌙");
        themeIcon.id("themeIcon");
        Span themeLabel = Span.of(SaseipMessages.get("layout.theme.dark"));
        themeLabel.id("themeLabel");
        themeLabel.modifier(new Modifier().cssClass("hide-mobile"));

        Button themeBtn = Button.of(themeIcon, Span.of(" "), themeLabel);
        themeBtn.id("btnThemeToggle");
        themeBtn.modifier(new Modifier()
                .cssClass("theme-toggle-btn")
                .attribute("type", "button")
                .attribute("onclick", "toggleTheme()")
                .attribute("title", SaseipMessages.get("layout.theme.toggle_title")));

        // Reloj del servidor (UTC-5 Panamá)
        String serverTime = ZonedDateTime.now(ZoneOffset.ofHours(-5))
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a 'UTC-5'"));
        Div clockBadge = Div.of(Text.of("🕒 " + serverTime));
        clockBadge.modifier(new Modifier()
                .cssClass("hide-tablet")
                .style("background: rgba(15, 23, 42, 0.45); border: 1px solid rgba(148, 163, 184, 0.25); color: #e2e8f0; font-size: 0.76rem; padding: 0.3rem 0.6rem; border-radius: 6px; font-family: monospace;"));

        // Indicador de sesión JWT activa con saseipback (enlace solo si el rol seleccionado tiene acceso a jwt-status)
        boolean hasJwt = session != null && session.jwtToken() != null && !session.jwtToken().isBlank();
        String jwtText = hasJwt ? SaseipMessages.get("layout.jwt.active") : SaseipMessages.get("layout.jwt.missing");
        Modifier jwtBadgeMod = new Modifier()
                .cssClass("hide-mobile")
                .style("text-decoration: none; background: " + (hasJwt ? "rgba(16, 185, 129, 0.22)" : "rgba(239, 68, 68, 0.25)")
                        + "; border: 1px solid " + (hasJwt ? "rgba(52, 211, 153, 0.55)" : "rgba(248, 113, 113, 0.55)")
                        + "; color: #ecfdf5; font-size: 0.75rem; font-weight: 700; padding: 0.3rem 0.65rem; border-radius: 9999px;");
        Widget jwtBadge = permissions.canRead("jwt-status")
                ? Link.of("/jwt-status", jwtText).modifier(jwtBadgeMod)
                : Span.of(jwtText).modifier(jwtBadgeMod);

        // Usuario autenticado y rol
        String userLabel = session != null
                ? "👤 " + esc(session.username()) + " (" + esc(session.primaryRole()) + ")"
                : "👤 " + SaseipMessages.get("layout.user.anon");
        Div userInfo = Div.of(Text.of(userLabel));
        userInfo.modifier(new Modifier()
                .cssClass("hide-mobile")
                .style("font-size: 0.82rem; color: #f1f5f9; font-weight: 600;"));

        Link logoutLink = Link.of("/logout", SaseipMessages.get("layout.btn.logout"));
        logoutLink.modifier(new Modifier()
                .cssClass("app-btn-danger top-logout-btn")
                .style("text-decoration: none; font-size: 0.78rem; padding: 0.35rem 0.72rem; color: #ffffff; border-radius: 6px; font-weight: 600; display: inline-flex; align-items: center; white-space: nowrap;"));

        Row rightGroup = Row.of(themeBtn, clockBadge, jwtBadge, userInfo, logoutLink);
        rightGroup.modifier(new Modifier().cssClass("top-right-group"));

        Div topbar = Div.of(leftGroup, rightGroup);
        topbar.modifier(new Modifier().cssClass("ui-layout-top flux-layout-top"));
        return topbar;
    }

    private Widget buildLayoutWrapper() {
        Widget sidebar = buildSidebar();
        Widget center = buildCenter();
        Div wrapper = Div.of(sidebar, center);
        wrapper.modifier(new Modifier().cssClass("ui-layout-wrapper flux-layout-wrapper"));
        return wrapper;
    }

    private Widget buildSidebar() {
        String deptContext = session != null ? esc(session.departamentContext()) : SaseipMessages.get("layout.sidebar.default_branch");
        Div banner = Div.of(
                Div.of(Text.of(SaseipMessages.get("layout.sidebar.title"))).modifier(new Modifier()
                        .style("font-weight: 800; font-size: 0.88rem; color: var(--primary);")),
                Div.of(Text.of(deptContext)).modifier(new Modifier()
                        .style("font-size: 0.75rem; color: var(--text-muted); margin-top: 0.2rem; font-weight: 600;"))
        );
        banner.modifier(new Modifier().cssClass("flux-sidebar-banner"));

        // RF-21 + RF-22 + RF-26: Menú izquierdo colapsable filtrado por permisos efectivos del rol
        List<Widget> sidebarItems = new ArrayList<>();
        sidebarItems.add(banner);

        addCategoryIfAllowed(sidebarItems, "MENU_ORGANIZACION", "organizacion", SaseipMessages.get("layout.menu.group.organizacion"),
                permittedLink("SUBMENU_INSTITUTIONS", "institutions", "/institutions", SaseipMessages.get("layout.menu.institutions"), isActive("institutions")),
                permittedLink("SUBMENU_CAMPUS", "campus", "/campus", SaseipMessages.get("layout.menu.campus"), isActive("campus")),
                permittedLink("SUBMENU_DEPARTAMENTS", "departaments", "/departaments", SaseipMessages.get("layout.menu.departaments"), isActive("departaments")),
                permittedLink("SUBMENU_USUARIOS", "usuarios", "/usuarios", SaseipMessages.get("layout.menu.usuarios"), isActive("usuarios")),
                permittedLink("SUBMENU_PERMISOS", "permisos", "/permisos", SaseipMessages.get("layout.menu.permisos"), isActive("permisos"))
        );

        // RF-32: Sección dedicada en el menú izquierdo para los formularios de Backup y Restore
        addCategoryIfAllowed(sidebarItems, "MENU_ORGANIZACION", "backup", SaseipMessages.get("layout.menu.group.backup"),
                permittedLink("SUBMENU_BACKUP", "backup", "/backup", SaseipMessages.get("layout.menu.backup"), isActive("backup")),
                permittedLink("SUBMENU_RESTORE", "restore", "/restore", SaseipMessages.get("layout.menu.restore"), isActive("restore"))
        );

        addCategoryIfAllowed(sidebarItems, "MENU_OPERACION_LSEMA", "general", SaseipMessages.get("layout.menu.group.general"),
                permittedLink("SUBMENU_DASHBOARD", "dashboard", "/dashboard", SaseipMessages.get("layout.menu.dashboard"), isActive("dashboard")),
                permittedLink("SUBMENU_EMPRESAS", "empresas", "/empresas", SaseipMessages.get("layout.menu.empresas"), isActive("empresas")),
                permittedLink("SUBMENU_SUCURSALES", "sucursales", "/sucursales", SaseipMessages.get("layout.menu.sucursales"), isActive("sucursales")),
                permittedLink("SUBMENU_PRODUCCION", "produccion", "/produccion", SaseipMessages.get("layout.menu.produccion"), isActive("produccion")),
                permittedLink("SUBMENU_CLIENTES", "clientes", "/clientes", SaseipMessages.get("layout.menu.clientes"), isActive("clientes")),
                permittedLink("SUBMENU_PROYECTOS", "proyectos", "/proyectos", SaseipMessages.get("layout.menu.proyectos"), isActive("proyectos")),
                permittedLink("SUBMENU_ACUERDOS", "acuerdos", "/acuerdos", SaseipMessages.get("layout.menu.acuerdos"), isActive("acuerdos")),
                permittedLink("SUBMENU_TECNICOS", "tecnicos", "/tecnicos", SaseipMessages.get("layout.menu.tecnicos"), isActive("tecnicos"))
        );

        addCategoryIfAllowed(sidebarItems, "MENU_GEOGRAFIA", "geografia", SaseipMessages.get("layout.menu.group.geografia"),
                permittedLink("SUBMENU_PAISES", "paises", "/paises", SaseipMessages.get("layout.menu.paises"), isActive("paises")),
                permittedLink("SUBMENU_PROVINCIAS", "provincias", "/provincias", SaseipMessages.get("layout.menu.provincias"), isActive("provincias")),
                permittedLink("SUBMENU_DISTRITOS", "distritos", "/distritos", SaseipMessages.get("layout.menu.distritos"), isActive("distritos")),
                permittedLink("SUBMENU_CORREGIMIENTOS", "corregimientos", "/corregimientos", SaseipMessages.get("layout.menu.corregimientos"), isActive("corregimientos"))
        );

        addCategoryIfAllowed(sidebarItems, "MENU_CENTRO_EI", "centro", SaseipMessages.get("layout.menu.group.centro"),
                permittedLink("SUBMENU_COTIZACIONES", "cotizaciones", "/centro-ei/cotizaciones", SaseipMessages.get("layout.menu.cotizaciones"), isActive("cotizaciones")),
                permittedLink("SUBMENU_ORDENES", "ordenes", "/centro-ei/ordenes", SaseipMessages.get("layout.menu.ordenes"), isActive("ordenes")),
                permittedLink("SUBMENU_CATEGORIAENSAYO", "categoriaensayo", "/categoriaensayo", SaseipMessages.get("layout.menu.categoriaensayo"), isActive("categoriaensayo")),
                permittedLink("SUBMENU_NORMAS", "normas", "/normas", SaseipMessages.get("layout.menu.normas"), isActive("normas")),
                permittedLink("SUBMENU_FACTURAS", "facturas", "/centro-ei/facturas", SaseipMessages.get("layout.menu.facturas"), isActive("facturas"))
        );

        addCategoryIfAllowed(sidebarItems, "MENU_INFORMES", "reportes", SaseipMessages.get("layout.menu.group.reportes"),
                permittedLink("SUBMENU_INFORMES", "informes", "/informes", SaseipMessages.get("layout.menu.informes"), isActive("informes")),
                permittedLink("SUBMENU_AGRIMENSURA", "agrimensura", "/agrimensura", SaseipMessages.get("layout.menu.agrimensura"), isActive("agrimensura"))
        );

        addCategoryIfAllowed(sidebarItems, "MENU_BACKEND", "backend", SaseipMessages.get("layout.menu.group.backend"),
                permittedLink("SUBMENU_JWT_STATUS", "jwt-status", "/jwt-status", SaseipMessages.get("layout.menu.jwt_status"), isActive("jwt-status")),
                (permissions.hasMenuAccess("MENU_BACKEND") && (permissions.canRead("backup") || permissions.canRead("restore")))
                        ? externalNavLink(backendUrl + "/backup", SaseipMessages.get("layout.menu.backend_backup"))
                        : null,
                permissions.hasMenuAccess("MENU_BACKEND") ? externalNavLink(backendUrl + "/swagger-ui", SaseipMessages.get("layout.menu.swagger")) : null
        );

        Div sipafNote = Div.of(
                Div.of(Text.of(SaseipMessages.get("layout.sipaf.acuerdo"))),
                Div.of(Text.of(SaseipMessages.get("layout.sipaf.caja")))
        );
        sipafNote.modifier(new Modifier().cssClass("flux-sipaf-note"));
        sidebarItems.add(sipafNote);

        Div sidebar = Div.of(sidebarItems.toArray(new Widget[0]));
        sidebar.id("appSidebar");
        sidebar.modifier(new Modifier().cssClass("ui-layout-left flux-layout-left"));
        return sidebar;
    }

    private void addCategoryIfAllowed(List<Widget> target, String menuCode, String groupId, String headingText, Widget... links) {
        if (!permissions.hasMenuAccess(menuCode)) {
            return;
        }
        List<Widget> visible = new ArrayList<>();
        for (Widget w : links) {
            if (w != null) visible.add(w);
        }
        if (!visible.isEmpty()) {
            target.add(collapsibleMenuCategory(groupId, headingText, visible.toArray(new Widget[0])));
        }
    }

    private Widget permittedLink(String submenuCode, String formCode, String href, String label, boolean active) {
        if (!permissions.hasSubmenuAccess(submenuCode)) {
            return null;
        }
        // RF-32 ACCION-1: Activar el enlace de menú solo si el rol seleccionado tiene permiso de lectura sobre el formulario
        if (formCode != null && !formCode.isBlank() && !"dashboard".equals(formCode) && !permissions.canRead(formCode)) {
            return null;
        }
        return navLink(href, label, active);
    }

    private Widget collapsibleMenuCategory(String groupId, String headingText, Widget... links) {
        Span label = Span.of(headingText);
        label.modifier(new Modifier().cssClass("flux-menu-heading-label"));

        Span chevron = Span.of("▾");
        chevron.modifier(new Modifier().cssClass("flux-menu-chevron").attribute("aria-hidden", "true"));

        Div header = Div.of(label, chevron);
        header.id("nav-toggle-" + groupId);
        header.modifier(new Modifier()
                .cssClass("flux-menu-heading flux-menu-toggle")
                .attribute("role", "button")
                .attribute("tabindex", "0")
                .attribute("aria-expanded", "true")
                .attribute("aria-controls", "nav-group-" + groupId)
                .attribute("onclick", "toggleMenuCategory('" + groupId + "')")
                .attribute("onkeydown", "if(event.key==='Enter'||event.key===' '){event.preventDefault();toggleMenuCategory('" + groupId + "');}"));

        Div navGroup = Div.of(links);
        navGroup.id("nav-group-" + groupId);
        navGroup.modifier(new Modifier().cssClass("flux-nav-group"));

        Div section = Div.of(header, navGroup);
        section.id("nav-section-" + groupId);
        section.modifier(new Modifier().cssClass("flux-menu-section").attribute("data-menu-group", groupId));
        return section;
    }

    private Widget buildCenter() {
        Badge pillBadge = Badge.of(SaseipMessages.get("layout.center.pill"));
        pillBadge.modifier(new Modifier().cssClass("flux-pill-badge"));

        Header titleHeader = Header.of(1, pageTitle);
        titleHeader.modifier(new Modifier().style("font-size: 1.4rem; font-weight: 800; color: var(--text-main); margin: 0;"));

        Div titleRow = Div.of(pillBadge, titleHeader);
        titleRow.modifier(new Modifier().style("display: flex; align-items: center; gap: 0.55rem; flex-wrap: wrap;"));

        String op = session != null ? esc(session.displayName()) : SaseipMessages.get("layout.user.anon");
        String ctx = session != null ? esc(session.departamentContext()) : SaseipMessages.get("layout.sidebar.default_branch");
        Paragraph subtitle = Paragraph.of(SaseipMessages.format("layout.center.audit_sub", op + " [" + ctx + "]", esc(backendUrl)));
        subtitle.modifier(new Modifier().style("color: var(--text-muted); margin: 0.25rem 0 0 0; font-size: 0.83rem;"));

        Div toolbarLeft = Div.of(titleRow, subtitle);

        // Pestañas rápidas responsivas filtradas por permisos efectivos (RF-26)
        List<Widget> tabWidgets = new ArrayList<>();
        if (permissions.canRead("dashboard")) tabWidgets.add(tabLink("/dashboard", SaseipMessages.get("layout.tab.dashboard"), isActive("dashboard")));
        if (permissions.canRead("empresas")) tabWidgets.add(tabLink("/empresas", SaseipMessages.get("layout.tab.empresas"), isActive("empresas")));
        if (permissions.canRead("sucursales")) tabWidgets.add(tabLink("/sucursales", SaseipMessages.get("layout.tab.sucursales"), isActive("sucursales")));
        if (permissions.canRead("clientes")) tabWidgets.add(tabLink("/clientes", SaseipMessages.get("layout.tab.clientes"), isActive("clientes")));
        if (permissions.canRead("proyectos")) tabWidgets.add(tabLink("/proyectos", SaseipMessages.get("layout.tab.proyectos"), isActive("proyectos")));
        if (permissions.canRead("cotizaciones")) tabWidgets.add(tabLink("/centro-ei/cotizaciones", SaseipMessages.get("layout.tab.cotizaciones"), isActive("cotizaciones")));
        if (permissions.canRead("ordenes")) tabWidgets.add(tabLink("/centro-ei/ordenes", SaseipMessages.get("layout.tab.ordenes"), isActive("ordenes")));
        if (permissions.canRead("facturas")) tabWidgets.add(tabLink("/centro-ei/facturas", SaseipMessages.get("layout.tab.facturas"), isActive("facturas")));
        if (permissions.canRead("informes")) tabWidgets.add(tabLink("/informes", SaseipMessages.get("layout.tab.informes"), isActive("informes")));
        if (permissions.canRead("backup")) tabWidgets.add(tabLink("/backup", SaseipMessages.get("layout.tab.backup"), isActive("backup")));
        if (permissions.canRead("restore")) tabWidgets.add(tabLink("/restore", SaseipMessages.get("layout.tab.restore"), isActive("restore")));
        Div tabs = Div.of(tabWidgets.toArray(new Widget[0]));
        tabs.modifier(new Modifier().cssClass("flux-tabs"));

        Div toolbar = Div.of(toolbarLeft, tabs);
        toolbar.modifier(new Modifier().cssClass("flux-center-toolbar"));

        // Mensajes Flash (éxito / error) usando widgets JettraFlux Alert
        Widget flashBox = Div.of();
        if (flashSuccess != null && !flashSuccess.isBlank()) {
            flashBox = Alert.of(Text.of("✅ " + flashSuccess))
                    .severity("success")
                    .modifier(new Modifier().cssClass("alert-success"));
        } else if (flashError != null && !flashError.isBlank()) {
            flashBox = Alert.of(Text.of("⚠️ " + flashError))
                    .severity("danger")
                    .modifier(new Modifier().cssClass("alert-error"));
        }

        // RF-26: Banner de solo lectura y refuerzo declarativo de acciones CRUD en el formulario activo
        EffectivePermissions.FormCrud activeFormPerm = permissions.form(activeMenu);
        List<Widget> surfaceChildren = new ArrayList<>();
        surfaceChildren.add(flashBox);
        if (permissions.enforced() && activeFormPerm.isReadOnly()
                && !"dashboard".equalsIgnoreCase(activeMenu)
                && !"informes".equalsIgnoreCase(activeMenu)
                && !"jwt-status".equalsIgnoreCase(activeMenu)) {
            surfaceChildren.add(Alert.of(Text.of(SaseipMessages.get("permisos.readonly.banner")))
                    .severity("info")
                    .modifier(new Modifier().cssClass("alert-info saseip-readonly-banner")));
        }
        surfaceChildren.add(contentWidget != null ? contentWidget : Div.of());
        if (permissions.enforced() && activeFormPerm.canRead()
                && (!activeFormPerm.canCreate() || !activeFormPerm.canEdit() || !activeFormPerm.canDelete())) {
            surfaceChildren.add(RawScript.of(buildCrudEnforcementScript(activeFormPerm)));
        }

        Div contentSurface = Div.of(surfaceChildren.toArray(new Widget[0]));
        contentSurface.id("fluxContentSurface");
        contentSurface.modifier(new Modifier()
                .cssClass("ui-card flux-content-surface")
                .attribute("data-perm-read", String.valueOf(activeFormPerm.canRead()))
                .attribute("data-perm-create", String.valueOf(activeFormPerm.canCreate()))
                .attribute("data-perm-edit", String.valueOf(activeFormPerm.canEdit()))
                .attribute("data-perm-delete", String.valueOf(activeFormPerm.canDelete())));

        Div center = Div.of(toolbar, contentSurface);
        center.modifier(new Modifier().cssClass("ui-layout-center flux-layout-center"));
        return center;
    }

    private Widget buildFooter() {
        Span left = Span.of(SaseipMessages.get("layout.footer.text"));
        left.modifier(new Modifier().cssClass("flux-footer-left"));
        Span backendBadge = Span.of("● " + backendUrl);
        backendBadge.modifier(new Modifier().style("color: var(--success); font-weight: 700;"));
        Span right = Span.of(Span.of(SaseipMessages.get("layout.footer.backend")), backendBadge);
        right.modifier(new Modifier().cssClass("flux-footer-right"));
        Div footer = Div.of(left, right);
        footer.modifier(new Modifier().cssClass("flux-layout-footer"));
        return footer;
    }

    /**
     * RF-28: Diálogo flotante no invasivo activado automáticamente cuando la vista del formulario
     * está anotada con {@link JettraPageSincronized}.
     */
    private Widget buildSyncPopupSupport() {
        JettraPageSincronized syncAnno = PageSyncSupport.getSyncAnnotation(activeMenu);
        if (syncAnno == null) {
            return Div.of();
        }
        String entity = PageSyncSupport.resolveEntity(activeMenu);
        String syncType = syncAnno.value().name();
        String currentUser = session != null ? session.username() : "";
        long loadTime = System.currentTimeMillis();

        Div container = Div.of();
        container.id("j-sync-popup-container");
        container.modifier(new Modifier()
                .attribute("aria-live", "polite")
                .attribute("data-sync-entity", entity)
                .attribute("data-sync-type", syncType));

        String title = esc(SaseipMessages.get("sync.dialog.title"));
        String question = esc(SaseipMessages.get("sync.dialog.question"));
        String btnRefresh = esc(SaseipMessages.get("sync.dialog.btn.refresh"));
        String btnDismiss = esc(SaseipMessages.get("sync.dialog.btn.dismiss"));

        String js = """
            (function() {
              const J_SYNC_ENTITY = '%s';
              const J_SYNC_TYPE = '%s';
              const J_SYNC_CURRENT_USER = '%s';
              let jSyncLastSeenTs = %d;
              let jSyncDismissedTs = 0;

              function actionLabel(type) {
                switch (type) {
                  case 'CREATE': return 'creó un nuevo registro';
                  case 'UPDATE': return 'actualizó un registro';
                  case 'DELETE': return 'eliminó un registro';
                  case 'MOVE': return 'movió un registro';
                  default: return 'realizó cambios';
                }
              }

              function showJettraSyncPopup(data) {
                const container = document.getElementById('j-sync-popup-container');
                if (!container) return;
                container.replaceChildren();

                const box = document.createElement('div');
                box.id = 'j-sync-toast';
                box.setAttribute('role', 'status');
                box.style.cssText = 'position:fixed;bottom:48px;right:20px;z-index:9999;max-width:390px;'
                  + 'background:var(--bg-card);color:var(--text-main);border:1px solid var(--primary);'
                  + 'border-radius:12px;padding:0.9rem 1rem;box-shadow:0 12px 32px rgba(0,0,0,0.42);'
                  + 'display:flex;flex-direction:column;gap:0.55rem;font-size:0.82rem;';

                const hdr = document.createElement('div');
                hdr.style.cssText = 'display:flex;align-items:center;justify-content:space-between;gap:0.5rem;font-weight:800;color:var(--primary);';
                hdr.textContent = '🔄 %s';

                const body = document.createElement('div');
                body.style.cssText = 'line-height:1.4;color:var(--text-main);';
                const who = data.user || 'Otro usuario';
                body.textContent = who + ' ' + actionLabel(data.type) + '. %s';

                const actions = document.createElement('div');
                actions.style.cssText = 'display:flex;justify-content:flex-end;gap:0.45rem;margin-top:0.15rem;';

                const btnLater = document.createElement('button');
                btnLater.type = 'button';
                btnLater.className = 'app-btn-secondary app-btn-sm';
                btnLater.textContent = '%s';
                btnLater.addEventListener('click', function() {
                  jSyncDismissedTs = data.ts || Date.now();
                  container.replaceChildren();
                });

                const btnNow = document.createElement('button');
                btnNow.type = 'button';
                btnNow.className = 'app-btn-primary app-btn-sm';
                btnNow.textContent = '%s';
                btnNow.addEventListener('click', function() {
                  window.location.reload();
                });

                actions.append(btnLater, btnNow);
                box.append(hdr, body, actions);
                container.appendChild(box);
              }

              function checkJettraSync() {
                if (document.hidden) return;
                fetch('/api/sync/check?entity=' + encodeURIComponent(J_SYNC_ENTITY), { credentials: 'same-origin' })
                  .then(function(r) { return r.ok ? r.json() : null; })
                  .then(function(data) {
                    if (!data || !data.synchronized || !data.ts) return;
                    if (data.actorUsername && J_SYNC_CURRENT_USER && data.actorUsername.toLowerCase() === J_SYNC_CURRENT_USER.toLowerCase()) return;
                    if (data.ts > jSyncLastSeenTs && data.ts > jSyncDismissedTs) {
                      if (J_SYNC_TYPE === 'ALL' || J_SYNC_TYPE === data.type) {
                        jSyncLastSeenTs = data.ts;
                        showJettraSyncPopup(data);
                      }
                    }
                  })
                  .catch(function() {});
              }

              setInterval(checkJettraSync, 4000);
            })();
            """.formatted(esc(entity), esc(syncType), esc(currentUser), loadTime, title, question, btnDismiss, btnRefresh);

        return Div.of(container, RawScript.of(js));
    }

    private Link navLink(String href, String label, boolean active) {
        Link link = Link.of(href, label);
        link.modifier(new Modifier().cssClass(active ? "nav-link active" : "nav-link"));
        return link;
    }

    private Link externalNavLink(String href, String label) {
        Link link = Link.of(href, label);
        link.target("_blank");
        link.modifier(new Modifier().cssClass("nav-link"));
        return link;
    }

    private Link tabLink(String href, String label, boolean active) {
        Link link = Link.of(href, label);
        link.modifier(new Modifier().cssClass(active ? "tab-pill active" : "tab-pill"));
        return link;
    }

    private boolean isActive(String key) {
        return key.equalsIgnoreCase(activeMenu);
    }

    private static String buildCrudEnforcementScript(EffectivePermissions.FormCrud fp) {
        return """
            (function() {
              const canCreate = %s;
              const canEdit = %s;
              const canDelete = %s;
              function applyFormPerms() {
                const root = document.getElementById('fluxContentSurface');
                if (!root) return;
                if (!canEdit) {
                  root.querySelectorAll('a[href*="editId="]').forEach(el => { el.style.display = 'none'; });
                  root.querySelectorAll('form[method="POST"], form[method="post"]').forEach(f => {
                    const act = (f.getAttribute('action') || '').toLowerCase();
                    if (act.endsWith('/editar') || act.endsWith('/ajuste')) {
                      f.querySelectorAll('input, select, textarea, button').forEach(c => { c.disabled = true; });
                      f.style.display = 'none';
                    }
                  });
                }
                if (!canDelete) {
                  root.querySelectorAll('button[onclick*="JettraConfirmDialog.open"]').forEach(el => { el.style.display = 'none'; });
                  root.querySelectorAll('form[method="POST"], form[method="post"]').forEach(f => {
                    const act = (f.getAttribute('action') || '').toLowerCase();
                    if (act.endsWith('/eliminar') || act.endsWith('/anular')) {
                      f.style.display = 'none';
                    }
                  });
                }
                if (!canCreate) {
                  root.querySelectorAll('form[method="POST"], form[method="post"]').forEach(f => {
                    const act = (f.getAttribute('action') || '').toLowerCase();
                    if (!act.endsWith('/editar') && !act.endsWith('/eliminar') && !act.endsWith('/ajuste') && !act.endsWith('/anular')) {
                      f.querySelectorAll('input, select, textarea').forEach(c => { c.disabled = true; });
                      f.querySelectorAll('button[type="submit"], input[type="submit"]').forEach(b => { b.style.display = 'none'; });
                    }
                  });
                }
              }
              if (document.readyState === 'loading') {
                document.addEventListener('DOMContentLoaded', applyFormPerms);
              } else {
                applyFormPerms();
              }
            })();
            """.formatted(fp.canCreate(), fp.canEdit(), fp.canDelete());
    }

    public static String esc(Object o) {
        if (o == null) return "";
        return String.valueOf(o)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    public static String money(Object o) {
        if (o instanceof Number n) return String.format("B/. %.2f", n.doubleValue());
        try {
            return String.format("B/. %.2f", Double.parseDouble(String.valueOf(o)));
        } catch (Exception e) {
            return "B/. 0.00";
        }
    }

    private static String getStyles() {
        return """
          <style>
            :root, [data-theme="dark"] {
              color-scheme: dark;
              --bg-body: #090d16;
              --bg-card: #131c31;
              --bg-subtle: #1e293b;
              --bg-input: #0f172a;
              --background-color: #090d16;
              --surface-color: #0f172a;
              --on-surface-color: #f8fafc;
              --j-bg-body: #0f172a;
              --bg-top: linear-gradient(90deg, #2e1065 0%, #4c1d95 45%, #0f172a 100%);
              --bg-sidebar: #0f172a;
              --bg-footer: #060911;
              --text-main: #f8fafc;
              --text-muted: #94a3b8;
              --text-light: #a78bfa;
              --border-subtle: #2e3b52;
              --primary: #8b5cf6;
              --primary-hover: #7c3aed;
              --primary-light: rgba(139, 92, 246, 0.18);
              --success: #10b981;
              --success-light: rgba(16, 185, 129, 0.16);
              --warning: #f59e0b;
              --warning-light: rgba(245, 158, 11, 0.16);
              --danger: #ef4444;
              --danger-light: rgba(239, 68, 68, 0.16);
              --shadow-sm: 0 4px 12px rgba(0, 0, 0, 0.35);
              --sidebar-width: 268px;
              --j-bg-surface: #131c31;
              --j-bg-subsurface: #1e293b;
              --j-border: #2e3b52;
              --j-text-primary: #f8fafc;
              --j-text-muted: #94a3b8;
            }

            [data-theme="white"] {
              color-scheme: light;
              --bg-body: #f5f3ff;
              --bg-card: #ffffff;
              --bg-subtle: #f8fafc;
              --bg-input: #ffffff;
              --background-color: #f5f3ff;
              --surface-color: #ffffff;
              --on-surface-color: #0f172a;
              --j-bg-body: #ffffff;
              --bg-top: linear-gradient(90deg, #4f46e5 0%, #7c3aed 55%, #0284c7 100%);
              --bg-sidebar: #ffffff;
              --bg-footer: #ede9fe;
              --text-main: #0f172a;
              --text-muted: #475569;
              --text-light: #6d28d9;
              --border-subtle: #ddd6fe;
              --primary: #7c3aed;
              --primary-hover: #6d28d9;
              --primary-light: #ede9fe;
              --success: #059669;
              --success-light: #d1fae5;
              --warning: #d97706;
              --warning-light: #fef3c7;
              --danger: #dc2626;
              --danger-light: #fee2e2;
              --shadow-sm: 0 2px 8px rgba(109, 40, 217, 0.08);
              --j-bg-surface: #ffffff;
              --j-bg-subsurface: #f8fafc;
              --j-border: #ddd6fe;
              --j-text-primary: #0f172a;
              --j-text-muted: #475569;
            }

            * { box-sizing: border-box; }
            html, body, body.flux-template-body, .flux-template-body {
              margin: 0;
              padding: 0;
              width: 100%;
              max-width: 100%;
              overflow-x: clip;
              font-family: 'Inter', system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Noto Sans", "Helvetica Neue", Arial, sans-serif, 'Apple Color Emoji', 'Segoe UI Emoji', 'Segoe UI Symbol', 'Noto Color Emoji';
              background-color: var(--bg-body) !important;
              color: var(--text-main) !important;
              transition: background-color 0.2s ease, color 0.2s ease;
            }
            #jettra-flux-root {
              min-height: 100vh; width: 100%; max-width: 100%;
              display: flex; flex-direction: column; overflow-x: clip;
            }

            .flux-layout-top {
              height: 62px;
              width: 100%;
              max-width: 100%;
              background: var(--bg-top);
              color: #ffffff;
              display: flex;
              align-items: center;
              justify-content: space-between;
              gap: 0.5rem;
              padding: 0 1.25rem;
              position: sticky;
              top: 0;
              z-index: 100;
              box-shadow: 0 2px 10px rgba(0,0,0,0.3);
              border-bottom: 1px solid rgba(167, 139, 250, 0.25);
            }
            .flux-brand-badge {
              background: linear-gradient(135deg, #a855f7, #38bdf8);
              color: #ffffff;
              width: 36px; height: 36px; border-radius: 10px;
              display: flex; align-items: center; justify-content: center; flex-shrink: 0;
              font-weight: 900; font-size: 0.92rem;
              box-shadow: 0 2px 8px rgba(168, 85, 247, 0.45);
            }
            .top-left-group { display: flex; align-items: center; gap: 0.65rem; min-width: 0; }
            .top-right-group { display: flex; align-items: center; gap: 0.55rem; flex-shrink: 0; }

            .hamburger-btn {
              display: inline-flex !important; flex-direction: column !important; justify-content: space-around !important;
              width: 36px !important; height: 36px !important;
              background: rgba(255, 255, 255, 0.12) !important;
              border: 1px solid rgba(255, 255, 255, 0.25) !important;
              border-radius: 8px !important; cursor: pointer !important; padding: 8px !important;
              transition: background 0.2s !important;
            }
            .hamburger-btn:hover { background: rgba(255, 255, 255, 0.24) !important; }
            .hamburger-bar { width: 100%; height: 2px; background-color: #ffffff; border-radius: 2px; display: block; }

            .theme-toggle-btn {
              background: rgba(255, 255, 255, 0.14) !important; color: #ffffff !important;
              border: 1px solid rgba(255, 255, 255, 0.28) !important;
              padding: 0.35rem 0.75rem !important; border-radius: 9999px !important;
              cursor: pointer !important; font-size: 0.8rem !important; font-weight: 600 !important;
              display: inline-flex !important; align-items: center !important; gap: 0.35rem !important;
            }

            .flux-layout-wrapper { display: flex; flex: 1; position: relative; width: 100%; max-width: 100%; min-width: 0; }
            .flux-layout-left {
              width: var(--sidebar-width);
              background: var(--bg-sidebar);
              border-right: 1px solid var(--border-subtle);
              padding: 1.15rem 0.95rem;
              flex-shrink: 0;
              overflow-y: auto;
              transition: margin-left 0.28s ease, transform 0.28s ease, opacity 0.25s ease;
            }
            .flux-sidebar-banner {
              background: var(--primary-light);
              border: 1px solid rgba(139, 92, 246, 0.35);
              border-radius: 10px; padding: 0.7rem 0.85rem; margin-bottom: 1.1rem;
            }
            .flux-menu-section { margin-bottom: 0.85rem; }
            .flux-menu-heading {
              font-size: 0.71rem; text-transform: uppercase; font-weight: 800;
              color: var(--text-light); margin-bottom: 0.35rem; letter-spacing: 0.06em;
            }
            .flux-menu-toggle {
              display: flex; align-items: center; justify-content: space-between; gap: 0.4rem;
              padding: 0.34rem 0.45rem; border-radius: 6px; cursor: pointer; user-select: none;
              transition: background 0.15s ease, color 0.15s ease;
            }
            .flux-menu-toggle:hover { background: var(--bg-subtle); color: var(--text-main); }
            .flux-menu-heading-label { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
            .flux-menu-chevron {
              font-size: 0.8rem; line-height: 1; flex-shrink: 0;
              transition: transform 0.2s ease; color: var(--text-muted);
            }
            .flux-menu-section.collapsed .flux-menu-chevron { transform: rotate(-90deg); }
            .flux-menu-section.collapsed .flux-nav-group { display: none; }
            .flux-nav-group { display: flex; flex-direction: column; gap: 0.22rem; margin-bottom: 0.25rem; }
            .flux-sipaf-note {
              border-top: 1px solid var(--border-subtle); padding-top: 0.75rem; margin-top: 0.5rem;
              font-size: 0.72rem; color: var(--text-muted); opacity: 0.75; display: flex; flex-direction: column; gap: 0.25rem;
            }

            .nav-link {
              display: flex; align-items: center; gap: 0.5rem;
              padding: 0.52rem 0.78rem; border-radius: 8px;
              color: var(--text-muted); text-decoration: none;
              font-size: 0.85rem; font-weight: 500; transition: all 0.15s ease;
            }
            .nav-link:hover { background: var(--bg-subtle); color: var(--text-main); }
            .nav-link.active {
              background: var(--primary-light); color: var(--primary);
              font-weight: 700; border-left: 3px solid var(--primary);
            }

            .flux-layout-center {
              flex: 1; min-width: 0; max-width: 1460px; width: 100%;
              padding: 1.5rem; overflow-x: clip; margin: 0 auto;
            }
            .flux-center-toolbar {
              display: flex; justify-content: space-between; align-items: center;
              flex-wrap: wrap; gap: 0.9rem; margin-bottom: 1.25rem; min-width: 0; max-width: 100%;
              padding-bottom: 0.9rem; border-bottom: 1px solid var(--border-subtle);
            }
            .flux-pill-badge {
              background: linear-gradient(135deg, #7c3aed, #2563eb);
              color: #ffffff; padding: 0.2rem 0.6rem; border-radius: 6px;
              font-size: 0.7rem; font-weight: 800; letter-spacing: 0.04em;
            }
            .flux-content-surface {
              background: var(--bg-card); padding: 1.5rem; min-width: 0; max-width: 100%;
              border-radius: 14px; border: 1px solid var(--border-subtle); box-shadow: var(--shadow-sm);
            }
            .flux-tabs { display: flex; gap: 0.4rem; flex-wrap: wrap; max-width: 100%; }
            .tab-pill {
              padding: 0.36rem 0.75rem; border-radius: 9999px; font-size: 0.78rem; white-space: nowrap;
              font-weight: 600; text-decoration: none; color: var(--text-muted);
              background: var(--bg-card); border: 1px solid var(--border-subtle); transition: all 0.15s ease;
            }
            .tab-pill:hover { color: var(--text-main); border-color: var(--primary); }
            .tab-pill.active { background: var(--primary); color: #ffffff; border-color: var(--primary); }

            .flux-layout-footer {
              background: var(--bg-footer); border-top: 1px solid var(--border-subtle);
              color: var(--text-muted); padding: 0 1rem !important; font-size: 0.74rem; line-height: 1 !important;
              height: 36px !important; min-height: 36px !important; max-height: 36px !important;
              display: flex !important; flex-direction: row !important; justify-content: space-between !important;
              align-items: center !important; flex-wrap: nowrap !important; gap: 0.75rem;
              width: 100%; max-width: 100%; flex-shrink: 0; overflow: hidden; white-space: nowrap;
            }
            .flux-footer-left {
              min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
            }
            .flux-footer-right {
              flex-shrink: 0; display: inline-flex; align-items: center; gap: 0.25rem; white-space: nowrap;
            }

            /* Componentes JettraFlux reutilizables y responsivos (min-width:0 evita desbordes en móvil 360px) */
            .kpi-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(195px, 100%), 1fr)); gap: 1rem; margin-bottom: 1.35rem; width: 100%; }
            .saseip-split { display: grid; grid-template-columns: minmax(320px, 5fr) minmax(0, 7fr); gap: 1.25rem; align-items: start; width: 100%; }
            .saseip-grid-2 { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0.75rem; width: 100%; }
            .saseip-grid-3 { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 0.75rem; width: 100%; }
            .saseip-grid-4 { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 0.75rem; width: 100%; }
            .saseip-grid-6 { display: grid; grid-template-columns: repeat(6, minmax(0, 1fr)); gap: 0.65rem; width: 100%; }
            .saseip-split > *, .saseip-grid-2 > *, .saseip-grid-3 > *, .saseip-grid-4 > *, .saseip-grid-6 > *, .kpi-grid > * {
              min-width: 0; max-width: 100%;
            }
            .section-header-bar {
              display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center;
              gap: 0.55rem; margin-bottom: 0.85rem; width: 100%;
            }
            .search-form-row { display: flex; gap: 0.45rem; align-items: center; max-width: 100%; }
            .ui-card {
              background: var(--bg-subtle); border: 1px solid var(--border-subtle);
              border-radius: 12px; padding: 1.15rem; min-width: 0; max-width: 100%;
            }
            .ui-card-link {
              display: block; text-decoration: none; color: inherit;
              background: var(--bg-subtle); border: 1px solid var(--border-subtle);
              border-radius: 12px; padding: 1.15rem; transition: border-color 0.15s ease, transform 0.15s ease;
            }
            .ui-card-link:hover { border-color: var(--primary); transform: translateY(-2px); }
            .section-title { margin: 0 0 0.25rem 0; font-size: 1.05rem; font-weight: 800; color: var(--text-main); }
            .section-sub { margin: 0 0 1rem 0; font-size: 0.8rem; color: var(--text-muted); }
            .kpi-title { font-size: 0.73rem; text-transform: uppercase; color: var(--text-muted); font-weight: 700; letter-spacing: 0.04em; }
            .kpi-value { font-size: 1.65rem; font-weight: 800; margin: 0.3rem 0; color: var(--primary); }
            .kpi-sub { font-size: 0.76rem; color: var(--text-muted); }

            .form-group { margin-bottom: 0.75rem; }
            .form-label { display: block; font-size: 0.76rem; font-weight: 700; color: var(--text-muted); margin-bottom: 0.3rem; }
            .input-row { display: flex; gap: 0.45rem; align-items: center; }
            .app-input, .app-select, .app-textarea {
              width: 100%; padding: 0.5rem 0.7rem; border-radius: 7px;
              border: 1px solid var(--border-subtle); background: var(--bg-body);
              color: var(--text-main); font-size: 0.84rem; outline: none; font-family: inherit;
            }
            .app-input:focus, .app-select:focus, .app-textarea:focus { border-color: var(--primary); }
            /* RF-09: Visibilidad garantizada de opciones desplegadas en todos los SelectOne (tema oscuro y claro) */
            select, select.app-select, select.jettra-flux-select, select.form-select {
              background-color: var(--bg-input) !important;
              color: var(--text-main) !important;
              border: 1px solid var(--border-subtle) !important;
            }
            select option, select optgroup,
            select.app-select option, select.jettra-flux-select option, select.form-select option {
              background-color: var(--bg-input) !important;
              color: var(--text-main) !important;
            }
            [data-theme="dark"] select,
            [data-theme="dark"] select option,
            [data-theme="dark"] select optgroup {
              background-color: #0f172a !important;
              color: #f8fafc !important;
            }
            [data-theme="white"] select,
            [data-theme="white"] select option,
            [data-theme="white"] select optgroup {
              background-color: #ffffff !important;
              color: #0f172a !important;
            }
            .radio-bar {
              display: flex; flex-wrap: wrap; gap: 0.9rem; align-items: center;
              background: var(--bg-body); border: 1px solid var(--border-subtle);
              padding: 0.55rem 0.8rem; border-radius: 8px; font-size: 0.8rem; font-weight: 600;
            }

            .app-btn-primary, .app-btn-success, .app-btn-warning, .app-btn-danger, .app-btn-secondary {
              display: inline-flex; align-items: center; justify-content: center; gap: 0.35rem;
              border: none; padding: 0.52rem 0.95rem; border-radius: 7px;
              font-weight: 700; cursor: pointer; font-size: 0.82rem; text-decoration: none; white-space: nowrap;
            }
            .app-btn-primary { background: var(--primary); color: #ffffff; }
            .app-btn-primary:hover { background: var(--primary-hover); }
            .app-btn-success { background: var(--success); color: #ffffff; }
            .app-btn-warning { background: var(--warning); color: #111827; }
            .app-btn-danger { background: var(--danger); color: #ffffff; }
            .app-btn-secondary { background: var(--bg-card); color: var(--text-main); border: 1px solid var(--border-subtle); }
            .app-btn-sm { padding: 0.3rem 0.6rem; font-size: 0.74rem; border-radius: 6px; }
            .btn-full { width: 100%; }

            .table-responsive {
              display: block; width: 100%; max-width: 100%;
              overflow-x: auto; -webkit-overflow-scrolling: touch;
              border-radius: 8px; border: 1px solid var(--border-subtle);
            }
            .app-table { width: 100%; border-collapse: collapse; text-align: left; font-size: 0.82rem; }
            .app-table th {
              background: var(--bg-body); color: var(--text-muted); font-size: 0.71rem;
              text-transform: uppercase; padding: 0.65rem 0.75rem; border-bottom: 1px solid var(--border-subtle); white-space: nowrap;
            }
            .app-table td { padding: 0.65rem 0.75rem; border-bottom: 1px solid var(--border-subtle); vertical-align: top; }
            .app-table tr:hover td { background: var(--primary-light); }
            .mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; }
            .text-right { text-align: right; }
            .text-center { text-align: center; }
            .muted-xs { font-size: 0.73rem; color: var(--text-muted); }

            .pill { display: inline-block; padding: 0.16rem 0.5rem; border-radius: 9999px; font-size: 0.7rem; font-weight: 700; }
            .pill-primary { background: var(--primary-light); color: var(--primary); }
            .pill-success { background: var(--success-light); color: var(--success); }
            .pill-warning { background: var(--warning-light); color: var(--warning); }
            .pill-danger { background: var(--danger-light); color: var(--danger); }

            .alert-success, .alert-error, .alert-info {
              padding: 0.75rem 1rem; border-radius: 9px; font-size: 0.84rem; font-weight: 600; margin-bottom: 1rem;
            }
            .alert-success { background: var(--success-light); color: var(--success); border: 1px solid var(--success); }
            .alert-error { background: var(--danger-light); color: var(--danger); border: 1px solid var(--danger); }
            .alert-info { background: var(--primary-light); color: var(--text-main); border: 1px solid var(--primary); }

            @media (min-width: 901px) {
              body.sidebar-collapsed .flux-layout-left {
                margin-left: calc(-1 * var(--sidebar-width));
                opacity: 0; pointer-events: none;
              }
            }
            @media (max-width: 1120px) {
              .hide-tablet { display: none !important; }
              .saseip-split { grid-template-columns: minmax(0, 1fr); }
              .saseip-grid-6 { grid-template-columns: repeat(2, minmax(0, 1fr)); }
              .saseip-grid-4 { grid-template-columns: repeat(2, minmax(0, 1fr)); }
            }
            .espresso-radio-container {
              display: inline-flex; align-items: center; gap: 0.35rem; margin: 0;
            }
            .espresso-radio-container label {
              margin: 0; font-size: 0.82rem; font-weight: 600; color: var(--text-main); cursor: pointer;
            }
            .espresso-datatable { width: 100%; border-collapse: collapse; }
            @media (max-width: 900px) {
              .hide-mobile { display: none !important; }
              .flux-layout-center { padding: 0.85rem; }
              .flux-content-surface { padding: 0.9rem; }
              .saseip-grid-2, .saseip-grid-3 { grid-template-columns: minmax(0, 1fr); }
              .flux-layout-left {
                position: fixed; top: 62px; left: 0; bottom: 0; z-index: 1001;
                width: min(268px, 84vw);
                transform: translateX(-100%); box-shadow: 4px 0 18px rgba(0,0,0,0.5);
              }
              body.mobile-sidebar-open .flux-layout-left { transform: translateX(0); }
              .sidebar-backdrop {
                display: none; position: fixed; inset: 62px 0 0 0;
                background: rgba(0,0,0,0.55); z-index: 1000;
              }
              body.mobile-sidebar-open .sidebar-backdrop { display: block; }
            }
            @media (max-width: 600px) {
              .flux-layout-top { height: 56px; padding: 0 0.65rem; gap: 0.4rem; }
              .flux-layout-left { top: 56px; }
              .sidebar-backdrop { inset: 56px 0 0 0; }
              .top-left-group { gap: 0.45rem; }
              .top-right-group { gap: 0.35rem; }
              .flux-brand-name { font-size: 0.92rem !important; }
              .hamburger-btn { width: 34px !important; height: 34px !important; padding: 7px !important; }
              .theme-toggle-btn { padding: 0.28rem 0.5rem !important; font-size: 0.78rem !important; }
              .top-logout-btn { padding: 0.3rem 0.52rem !important; font-size: 0.72rem !important; }
              .flux-layout-center { padding: 0.55rem; }
              .flux-content-surface { padding: 0.65rem; border-radius: 10px; }
              .ui-card { padding: 0.78rem; border-radius: 10px; }
              .flux-center-toolbar { gap: 0.55rem; margin-bottom: 0.85rem; padding-bottom: 0.65rem; }
              .flux-center-toolbar h1 { font-size: 1.05rem !important; line-height: 1.25; }
              .flux-tabs {
                width: 100%; flex-wrap: nowrap; overflow-x: auto;
                -webkit-overflow-scrolling: touch; padding-bottom: 0.2rem;
              }
              .tab-pill { flex-shrink: 0; font-size: 0.74rem; padding: 0.3rem 0.62rem; }
              .section-header-bar { flex-direction: column; align-items: stretch; }
              .search-form-row { width: 100%; }
              .saseip-grid-4, .saseip-grid-6 { grid-template-columns: minmax(0, 1fr); }
              .app-table th, .app-table td { padding: 0.48rem 0.52rem; font-size: 0.76rem; }
              .datatable-pagination { flex-direction: column; align-items: stretch !important; gap: 0.55rem !important; }
              .flux-layout-footer { padding: 0 0.65rem !important; font-size: 0.7rem; height: 32px !important; min-height: 32px !important; max-height: 32px !important; }
              .flux-footer-right { display: none !important; }
            }
            /* Iconos autocontenidos para widgets JettraFlux (JettraConfirmDialog / Icon fas fa-*) sin CDN externo ni 404 */
            i.fas, i.far, i.fab {
              display: inline-flex;
              align-items: center;
              justify-content: center;
              font-style: normal;
              line-height: 1;
              vertical-align: middle;
            }
            i.fas.fa-exclamation-triangle::before { content: "⚠️"; }
            i.fas.fa-database::before { content: "🗄️"; }
            i.fas.fa-trash-alt::before, i.fas.fa-trash::before { content: "🗑️"; }
            i.fas.fa-times::before { content: "✕"; font-weight: 800; }
            i.fas.fa-check::before, i.fas.fa-check-circle::before { content: "✓"; font-weight: 800; }
            i.fas.fa-edit::before { content: "✏️"; }
            i.fas.fa-search::before { content: "🔍"; }
            i.fas.fa-user::before { content: "👤"; }
            i.fas.fa-users::before { content: "👥"; }
            i.fas.fa-save::before { content: "💾"; }
            i.fas.fa-info-circle::before { content: "ℹ️"; }
            i.fas.fa-chevron-left::before { content: "◀"; }
            i.fas.fa-chevron-right::before { content: "▶"; }
            i.fas.fa-building::before { content: "🏬"; }
            i.fas.fa-plus::before { content: "➕"; }
            @keyframes jettraModalZoomIn {
              from { opacity: 0; transform: scale(0.95) translateY(8px); }
              to { opacity: 1; transform: scale(1) translateY(0); }
            }
            @media (max-width: 480px) {
              .hide-xs { display: none !important; }
              .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0.6rem; }
              .kpi-value { font-size: 1.25rem; }
              .kpi-title { font-size: 0.66rem; }
              .kpi-sub { font-size: 0.69rem; }
              .radio-bar { gap: 0.55rem; padding: 0.45rem 0.6rem; }
            }
          </style>
        """;
    }

    private static String getScripts() {
        return """
            (function() {
              const savedTheme = localStorage.getItem('jettra-theme') || 'dark';
              document.documentElement.setAttribute('data-theme', savedTheme);
              if (document.body) {
                document.body.classList.add('flux-template-body', 'app-body');
              }
              // RF-12: Diálogos estrictamente modales (solo cierran mediante botón X, Cerrar/Cancelar o evento interno)
              if (!window.JettraFluxModal) {
                window.JettraFluxModal = {
                  open: function(id) {
                    var m = document.getElementById(id);
                    if (m) {
                      if (m.parentElement && m.parentElement !== document.body) {
                        document.body.appendChild(m);
                      }
                      m.style.display = 'flex';
                      document.body.style.overflow = 'hidden';
                      var firstInput = m.querySelector('input:not([type=hidden]), textarea, select');
                      if (firstInput) setTimeout(function(){ firstInput.focus(); }, 80);
                    }
                  },
                  close: function(id) {
                    var m = document.getElementById(id);
                    if (m) {
                      m.style.display = 'none';
                      var anyOpen = false;
                      document.querySelectorAll('.jettra-flux-modal-overlay').forEach(function(el) {
                        if (el.style.display === 'flex') anyOpen = true;
                      });
                      if (!anyOpen) document.body.style.overflow = '';
                    }
                  }
                };
              }
            })();

            function updateThemeButtonUI(theme) {
              const icon = document.getElementById('themeIcon');
              const label = document.getElementById('themeLabel');
              if (icon) icon.textContent = theme === 'white' ? '☀️' : '🌙';
              if (label) label.textContent = theme === 'white' ? 'Claro' : 'Oscuro';
            }

            function toggleTheme() {
              const current = document.documentElement.getAttribute('data-theme') || 'dark';
              const next = current === 'dark' ? 'white' : 'dark';
              document.documentElement.setAttribute('data-theme', next);
              localStorage.setItem('jettra-theme', next);
              document.cookie = "jettra_theme=" + next + "; path=/; max-age=31536000";
              updateThemeButtonUI(next);
            }

            function toggleSidebar() {
              if (window.innerWidth <= 900) {
                document.body.classList.toggle('mobile-sidebar-open');
              } else {
                const collapsed = document.body.classList.toggle('sidebar-collapsed');
                localStorage.setItem('jettra_sidebar_collapsed', collapsed ? 'true' : 'false');
              }
            }

            // RF-21: Colapsar / expandir categorías del menú izquierdo (expandidas por defecto)
            function getCollapsedMenuGroups() {
              try {
                var raw = localStorage.getItem('saseip_collapsed_menu_groups');
                return raw ? JSON.parse(raw) : {};
              } catch (e) { return {}; }
            }

            function toggleMenuCategory(groupId) {
              var section = document.getElementById('nav-section-' + groupId);
              var toggle = document.getElementById('nav-toggle-' + groupId);
              if (!section) return;
              var isCollapsed = section.classList.toggle('collapsed');
              if (toggle) toggle.setAttribute('aria-expanded', isCollapsed ? 'false' : 'true');
              var state = getCollapsedMenuGroups();
              if (isCollapsed) state[groupId] = true;
              else delete state[groupId];
              try { localStorage.setItem('saseip_collapsed_menu_groups', JSON.stringify(state)); } catch (e) {}
            }

            function restoreMenuCategories() {
              var state = getCollapsedMenuGroups();
              document.querySelectorAll('.flux-menu-section[data-menu-group]').forEach(function(section) {
                var gid = section.getAttribute('data-menu-group');
                var toggle = document.getElementById('nav-toggle-' + gid);
                if (state && state[gid] === true) {
                  section.classList.add('collapsed');
                  if (toggle) toggle.setAttribute('aria-expanded', 'false');
                } else {
                  section.classList.remove('collapsed');
                  if (toggle) toggle.setAttribute('aria-expanded', 'true');
                }
              });
            }

            function formatCedulaInput(id) {
              const el = document.getElementById(id);
              if (!el) return;
              let v = el.value.trim().toUpperCase().replace(/\\s+/g, '');
              if (!v.includes('-') && /^[0-9]{6,}$/.test(v)) {
                v = v.substring(0, 1) + '-' + v.substring(1, 4) + '-' + v.substring(4);
              }
              el.value = v;
            }

            window.addEventListener('DOMContentLoaded', function() {
              if (document.body) {
                document.body.classList.add('flux-template-body', 'app-body');
              }
              updateThemeButtonUI(document.documentElement.getAttribute('data-theme') || 'dark');
              if (window.innerWidth > 900 && localStorage.getItem('jettra_sidebar_collapsed') === 'true') {
                document.body.classList.add('sidebar-collapsed');
              }
              restoreMenuCategories();
            });
        """;
    }
}
