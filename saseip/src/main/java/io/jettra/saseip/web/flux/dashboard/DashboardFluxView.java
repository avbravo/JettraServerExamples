package io.jettra.saseip.web.flux.dashboard;

import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.Alert;
import io.jettra.flux.widgets.Card;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Header;
import io.jettra.flux.widgets.Link;
import io.jettra.flux.widgets.Paragraph;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.saseip.web.flux.SaseipFluxUi;
import io.jettra.saseip.web.i18n.SaseipMessages;
import io.jettra.saseip.web.security.PermissionContext;
import io.jettra.saseip.web.security.UserSession;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Dashboard principal de SASEIP / LSEMA construido íntegramente con widgets JettraFlux.
 */
public final class DashboardFluxView {

    private DashboardFluxView() {
    }

    public static Widget buildContent(Map<String, Object> sysInfo, Map<String, Object> jwtMe,
                                      UserSession session, String backendUrl, int activeSessions) {
        String clientes = String.valueOf(sysInfo.getOrDefault("clientesCount", 0));
        String proyectos = String.valueOf(sysInfo.getOrDefault("proyectosCount", 0));
        String tecnicos = String.valueOf(sysInfo.getOrDefault("tecnicosCount", 0));
        String normas = String.valueOf(sysInfo.getOrDefault("normasCount", 0));
        String cotizaciones = String.valueOf(sysInfo.getOrDefault("cotizacionesCount", 0));
        String ordenes = String.valueOf(sysInfo.getOrDefault("ordenesCount", 0));
        String facturas = String.valueOf(sysInfo.getOrDefault("facturasCount", 0));

        Widget kpiGrid = Div.of(
                kpiCard(SaseipMessages.get("dashboard.kpi.clientes.title"), clientes, SaseipMessages.get("dashboard.kpi.clientes.sub"), "var(--primary)"),
                kpiCard(SaseipMessages.get("dashboard.kpi.proyectos.title"), proyectos, SaseipMessages.get("dashboard.kpi.proyectos.sub"), "var(--success)"),
                kpiCard(SaseipMessages.get("dashboard.kpi.cotizaciones.title"), cotizaciones, SaseipMessages.get("dashboard.kpi.cotizaciones.sub"), "var(--warning)"),
                kpiCard(SaseipMessages.get("dashboard.kpi.ordenes.title"), ordenes + " / " + facturas, SaseipMessages.get("dashboard.kpi.ordenes.sub"), "#38bdf8")
        ).modifier(new Modifier().cssClass("kpi-grid"));

        List<Widget> moduleCards = new ArrayList<>();
        if (PermissionContext.canRead("cotizaciones")) {
            moduleCards.add(navModuleCard(
                    "/centro-ei/cotizaciones",
                    "🧪",
                    SaseipMessages.get("dashboard.card.centro.title"),
                    SaseipMessages.get("dashboard.card.centro.desc")));
        }
        if (PermissionContext.canRead("produccion")) {
            moduleCards.add(navModuleCard(
                    "/produccion",
                    "🏭",
                    SaseipMessages.get("dashboard.card.produccion.title"),
                    SaseipMessages.format("dashboard.card.produccion.desc", tecnicos, normas)));
        }
        if (PermissionContext.canRead("informes")) {
            moduleCards.add(navModuleCard(
                    "/informes",
                    "📊",
                    SaseipMessages.get("dashboard.card.informes.title"),
                    SaseipMessages.format("dashboard.card.informes.desc", session.username())));
        }
        if (PermissionContext.canRead("backup")) {
            moduleCards.add(navModuleCard(
                    "/backup",
                    "💾",
                    SaseipMessages.get("backup.export.title"),
                    SaseipMessages.get("backup.export.sub")));
        }
        if (PermissionContext.canRead("restore")) {
            moduleCards.add(navModuleCard(
                    "/restore",
                    "♻️",
                    SaseipMessages.get("backup.restore.title"),
                    SaseipMessages.get("backup.restore.sub")));
        }
        Widget cardsGrid = moduleCards.isEmpty()
                ? Div.of()
                : Div.of(moduleCards.toArray(new Widget[0]))
                        .modifier(new Modifier().cssClass("saseip-grid-3").style("margin-bottom: 1.25rem;"));

        boolean jwtValid = jwtMe != null && !jwtMe.containsKey("error") && jwtMe.get("username") != null;
        boolean canViewJwtStatus = PermissionContext.canRead("jwt-status");
        Widget jwtMessage;
        if (jwtValid) {
            List<Widget> jwtParts = new ArrayList<>(List.of(
                    Span.of("🔐 "),
                    SaseipFluxUi.bold(SaseipMessages.get("dashboard.jwt.ok.title")),
                    Span.of(SaseipMessages.get("dashboard.jwt.ok.valid_for")),
                    SaseipFluxUi.bold(String.valueOf(jwtMe.get("username"))),
                    Span.of(SaseipMessages.get("dashboard.jwt.ok.in")),
                    SaseipFluxUi.monoBold(backendUrl),
                    Span.of(SaseipMessages.get("dashboard.jwt.ok.sessions")),
                    SaseipFluxUi.bold(String.valueOf(activeSessions))
            ));
            if (canViewJwtStatus) {
                Link detailLink = Link.of("/jwt-status", SaseipMessages.get("dashboard.jwt.ok.detail_link"));
                detailLink.modifier(new Modifier().style("color: var(--primary); font-weight: 700; text-decoration: none;"));
                jwtParts.add(Span.of(" • "));
                jwtParts.add(detailLink);
            }
            jwtMessage = Div.of(jwtParts.toArray(new Widget[0]));
        } else {
            List<Widget> warnParts = new ArrayList<>(List.of(
                    Span.of("⚠️ "),
                    SaseipFluxUi.bold(SaseipMessages.get("dashboard.jwt.warn.title")),
                    Span.of(SaseipMessages.get("dashboard.jwt.warn.check")),
                    SaseipFluxUi.monoBold(backendUrl)
            ));
            if (canViewJwtStatus) {
                Link diagLink = Link.of("/jwt-status", SaseipMessages.get("dashboard.jwt.warn.diag_link"));
                diagLink.modifier(new Modifier().style("color: var(--warning); font-weight: 700; text-decoration: none;"));
                warnParts.add(Span.of(" • "));
                warnParts.add(diagLink);
            }
            jwtMessage = Div.of(warnParts.toArray(new Widget[0]));
        }

        Widget sipafNote = SaseipFluxUi.muted(SaseipMessages.get("dashboard.sipaf.note"));

        Widget auditBanner = Alert.of(jwtMessage, sipafNote)
                .severity("info")
                .modifier(new Modifier()
                        .cssClass("alert-info")
                        .style("display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.5rem;"));

        return Column.of(kpiGrid, cardsGrid, auditBanner)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column;"));
    }

    private static Widget navModuleCard(String href, String icon, String title, String description) {
        Widget iconBox = Div.of(Text.of(icon)).modifier(new Modifier().style("font-size: 1.5rem;"));
        Widget h = Header.of(3, title).modifier(new Modifier().cssClass("section-title").style("margin-top: 0.4rem;"));
        Widget p = Paragraph.of(description).modifier(new Modifier().cssClass("section-sub").style("margin-bottom: 0;"));
        Link card = Link.of(href, iconBox, h, p);
        card.modifier(new Modifier().cssClass("ui-card-link"));
        return card;
    }

    private static Widget kpiCard(String title, String value, String sub, String color) {
        return Card.of(
                Column.of(
                        Text.of(title).modifier(new Modifier().cssClass("kpi-title")),
                        Header.of(2, value).modifier(new Modifier().cssClass("kpi-value").style("color: " + color + ";")),
                        Paragraph.of(sub).modifier(new Modifier().cssClass("kpi-sub").style("margin: 0;"))
                )
        ).modifier(new Modifier().cssClass("ui-card"));
    }
}
