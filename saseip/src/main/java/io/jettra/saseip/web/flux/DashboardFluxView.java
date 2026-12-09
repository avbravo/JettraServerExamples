package io.jettra.saseip.web.flux;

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
import io.jettra.saseip.web.security.UserSession;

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
                kpiCard("Clientes DG-013", clientes, "Personas naturales y jurídicas", "var(--primary)"),
                kpiCard("Proyectos Activos", proyectos, "Obras con residente técnico", "var(--success)"),
                kpiCard("Cotizaciones RC-001", cotizaciones, "Grilla dinámica N renglones", "var(--warning)"),
                kpiCard("Órdenes / Facturas", ordenes + " / " + facturas, "RA-LSEMA-018 y liquidaciones", "#38bdf8")
        ).modifier(new Modifier().cssClass("kpi-grid"));

        Widget cardsGrid = Div.of(
                navModuleCard(
                        "/centro-ei/cotizaciones",
                        "🧪",
                        "Centro Experimental de Ingeniería",
                        "Cotizaciones dinámicas (RC-LSEMA-001 / DG-LSEMA-003), Órdenes de Trabajo (RA-LSEMA-018) y Facturación Externa."),
                navModuleCard(
                        "/produccion",
                        "🏭",
                        "Taller de Producción & Maestranza",
                        "Órdenes de producción, asignación de técnicos (" + tecnicos + " registrados) y catálogo ASTM (" + normas + " tarifas activas)."),
                navModuleCard(
                        "/informes",
                        "📊",
                        "Informes RA-LSEMA-0002 & Excel",
                        "Matriz anual 12 meses x 8 categorías y planillas Excel (.xlsx) firmadas dinámicamente por " + session.username() + ".")
        ).modifier(new Modifier().cssClass("saseip-grid-3").style("margin-bottom: 1.25rem;"));

        boolean jwtValid = jwtMe != null && !jwtMe.containsKey("error") && jwtMe.get("username") != null;
        Widget jwtMessage;
        if (jwtValid) {
            Link detailLink = Link.of("/jwt-status", "Ver detalle JWT →");
            detailLink.modifier(new Modifier().style("color: var(--primary); font-weight: 700; text-decoration: none;"));
            jwtMessage = Div.of(
                    Span.of("🔐 "),
                    SaseipFluxUi.bold("Comunicación JWT Verificada con saseipback: "),
                    Span.of("Token Bearer válido para "),
                    SaseipFluxUi.bold(String.valueOf(jwtMe.get("username"))),
                    Span.of(" en "),
                    SaseipFluxUi.monoBold(backendUrl),
                    Span.of(" • Sesiones concurrentes activas: "),
                    SaseipFluxUi.bold(String.valueOf(activeSessions)),
                    Span.of(" • "),
                    detailLink
            );
        } else {
            Link diagLink = Link.of("/jwt-status", "Diagnosticar JWT →");
            diagLink.modifier(new Modifier().style("color: var(--warning); font-weight: 700; text-decoration: none;"));
            jwtMessage = Div.of(
                    Span.of("⚠️ "),
                    SaseipFluxUi.bold("Aviso de Conexión JWT: "),
                    Span.of("Verifique conectividad con "),
                    SaseipFluxUi.monoBold(backendUrl),
                    Span.of(" • "),
                    diagLink
            );
        }

        Widget sipafNote = SaseipFluxUi.muted("Módulos Acuerdo y Caja delegados a SIPAF");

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
