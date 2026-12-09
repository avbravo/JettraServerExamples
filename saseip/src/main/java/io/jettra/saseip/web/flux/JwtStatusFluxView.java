package io.jettra.saseip.web.flux;

import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.Card;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Header;
import io.jettra.flux.widgets.Paragraph;
import io.jettra.flux.widgets.Text;
import io.jettra.saseip.web.security.UserSession;

import java.util.List;
import java.util.Map;

/**
 * Vista JettraFlux pura de diagnóstico y verificación de comunicación JWT Token con {@code saseipback}.
 */
public final class JwtStatusFluxView {

    private JwtStatusFluxView() {
    }

    public static Widget buildContent(UserSession session, String backendUrl,
                                      Map<String, Object> pingResp, Map<String, Object> jwtMe) {
        boolean backendUp = pingResp != null && "UP".equalsIgnoreCase(String.valueOf(pingResp.get("status")));
        boolean jwtOk = jwtMe != null && !jwtMe.containsKey("error") && jwtMe.get("username") != null;

        String rawToken = session.jwtToken() != null ? session.jwtToken() : "";
        String maskedToken = rawToken.length() > 32
                ? rawToken.substring(0, 18) + "••••••••••••" + rawToken.substring(rawToken.length() - 12)
                : rawToken;

        String dbName = String.valueOf(pingResp != null ? pingResp.getOrDefault("database", "saseip_lsema_db") : "saseip_lsema_db");
        String serverTime = String.valueOf(pingResp != null ? pingResp.getOrDefault("serverTimeUtc5", "—") : "—");
        String operatorName = String.valueOf(jwtOk ? jwtMe.get("username") : session.username());

        Widget kpiGrid = Div.of(
                kpiCard("Estado Backend saseipback",
                        backendUp ? "● EN LÍNEA" : "● SIN CONEXIÓN",
                        backendUrl,
                        backendUp ? "var(--success)" : "var(--danger)",
                        true),
                kpiCard("Validación Bearer JWT (/api/auth/me)",
                        jwtOk ? "✓ JWT VÁLIDO" : "✕ JWT INVÁLIDO",
                        "Operador: " + operatorName,
                        jwtOk ? "var(--success)" : "var(--danger)",
                        false),
                kpiCard("Base de Datos JettraStore",
                        dbName,
                        "Hora servidor: " + serverTime,
                        "var(--text-main)",
                        false)
        ).modifier(new Modifier().cssClass("kpi-grid"));

        List<List<Widget>> detailRows = List.of(
                List.of(SaseipFluxUi.bold("Operador Autenticado"), SaseipFluxUi.monoBold(session.username())),
                List.of(SaseipFluxUi.bold("Roles Emitidos por JettraSecurityDB"), Text.of(String.join(", ", session.roles()))),
                List.of(SaseipFluxUi.bold("Sucursal / Sede"), Text.of(session.sucursal())),
                List.of(SaseipFluxUi.bold("Inicio de Sesión"), SaseipFluxUi.monoBold(String.valueOf(session.loginAt()))),
                List.of(SaseipFluxUi.bold("Token JWT (enmascarado)"), SaseipFluxUi.monoBold(maskedToken)),
                List.of(SaseipFluxUi.bold("Endpoint Validación Backend"), SaseipFluxUi.monoBold("GET " + backendUrl + "/api/auth/me")),
                List.of(SaseipFluxUi.bold("Swagger-UI Backend"),
                        SaseipFluxUi.linkButton(backendUrl + "/swagger-ui", "📖 Abrir Swagger-UI de saseipback", "app-btn-primary app-btn-sm", true))
        );

        Widget detailTable = SaseipFluxUi.datatable(
                "jwt-status-table",
                List.of("Parámetro de Seguridad", "Valor / Estado"),
                detailRows,
                null);

        Widget detailCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle("Detalle del Contexto JWT de la Sesión Activa"),
                SaseipFluxUi.sectionSub("Cada petición desde el frontend SASEIP hacia saseipback incluye automáticamente el encabezado Authorization: Bearer <token>."),
                detailTable
        );

        return Column.of(kpiGrid, detailCard)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column; gap: 0.75rem;"));
    }

    private static Widget kpiCard(String title, String value, String sub, String color, boolean monoSub) {
        Modifier subMod = new Modifier().cssClass(monoSub ? "kpi-sub mono" : "kpi-sub").style("margin: 0;");
        return Card.of(
                Column.of(
                        Text.of(title).modifier(new Modifier().cssClass("kpi-title")),
                        Header.of(2, value).modifier(new Modifier().cssClass("kpi-value").style("color: " + color + ";")),
                        Paragraph.of(sub).modifier(subMod)
                )
        ).modifier(new Modifier().cssClass("ui-card"));
    }
}
