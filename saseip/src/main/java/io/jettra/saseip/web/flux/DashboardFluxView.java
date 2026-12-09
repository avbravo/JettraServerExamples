package io.jettra.saseip.web.flux;

import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.Card;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Header;
import io.jettra.flux.widgets.Paragraph;
import io.jettra.flux.widgets.RawHtml;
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

        Widget cardsGrid = RawHtml.of("""
            <div class="saseip-grid-3" style="margin-bottom: 1.25rem;">
              <a href="/centro-ei/cotizaciones" class="ui-card-link">
                <div style="font-size: 1.5rem;">🧪</div>
                <h3 class="section-title" style="margin-top: 0.4rem;">Centro Experimental de Ingeniería</h3>
                <p class="section-sub" style="margin-bottom: 0;">Cotizaciones dinámicas (RC-LSEMA-001 / DG-LSEMA-003), Órdenes de Trabajo (RA-LSEMA-018) y Facturación Externa.</p>
              </a>
              <a href="/produccion" class="ui-card-link">
                <div style="font-size: 1.5rem;">🏭</div>
                <h3 class="section-title" style="margin-top: 0.4rem;">Taller de Producción & Maestranza</h3>
                <p class="section-sub" style="margin-bottom: 0;">Órdenes de producción, asignación de técnicos (%s registrados) y catálogo ASTM (%s tarifas activas).</p>
              </a>
              <a href="/informes" class="ui-card-link">
                <div style="font-size: 1.5rem;">📊</div>
                <h3 class="section-title" style="margin-top: 0.4rem;">Informes RA-LSEMA-0002 & Excel</h3>
                <p class="section-sub" style="margin-bottom: 0;">Matriz anual 12 meses x 8 categorías y planillas Excel (.xlsx) firmadas dinámicamente por <strong>%s</strong>.</p>
              </a>
            </div>
            """.formatted(tecnicos, normas, SaseipLayoutView.esc(session.username())));

        boolean jwtValid = jwtMe != null && !jwtMe.containsKey("error") && jwtMe.get("username") != null;
        String jwtBannerText = jwtValid
                ? "🔐 <strong>Comunicación JWT Verificada con saseipback:</strong> Token Bearer válido para <strong>"
                + SaseipLayoutView.esc(jwtMe.get("username")) + "</strong> en <code>" + SaseipLayoutView.esc(backendUrl)
                + "</code> • Sesiones concurrentes activas: <strong>" + activeSessions + "</strong> • "
                + "<a href=\"/jwt-status\" style=\"color: var(--primary); font-weight: 700;\">Ver detalle JWT →</a>"
                : "⚠️ <strong>Aviso de Conexión JWT:</strong> Verifique conectividad con <code>" + SaseipLayoutView.esc(backendUrl)
                + "</code> • <a href=\"/jwt-status\" style=\"color: var(--warning); font-weight: 700;\">Diagnosticar JWT →</a>";

        Widget auditBanner = RawHtml.of("<div class=\"alert-info\" style=\"display:flex; justify-content:space-between; flex-wrap:wrap; gap:0.5rem;\">"
                + "<div>" + jwtBannerText + "</div>"
                + "<div class=\"muted-xs\">Módulos <em>Acuerdo</em> y <em>Caja</em> delegados a SIPAF</div>"
                + "</div>");

        return Div.of(kpiGrid, cardsGrid, auditBanner);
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
