package io.jettra.saseip.web.flux;

import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.RawHtml;
import io.jettra.saseip.web.security.UserSession;

import java.util.Map;

/**
 * Vista JettraFlux de diagnóstico y verificación de comunicación JWT Token con {@code saseipback}.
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

        String html = """
            <div class="kpi-grid">
              <div class="ui-card">
                <div class="kpi-title">Estado Backend saseipback</div>
                <div class="kpi-value" style="color: %s;">%s</div>
                <div class="kpi-sub mono">%s</div>
              </div>
              <div class="ui-card">
                <div class="kpi-title">Validación Bearer JWT (/api/auth/me)</div>
                <div class="kpi-value" style="color: %s;">%s</div>
                <div class="kpi-sub">Operador: %s</div>
              </div>
              <div class="ui-card">
                <div class="kpi-title">Base de Datos JettraStore</div>
                <div class="kpi-value" style="font-size: 1.2rem;">%s</div>
                <div class="kpi-sub">Hora servidor: %s</div>
              </div>
            </div>

            <div class="ui-card">
              <h3 class="section-title">Detalle del Contexto JWT de la Sesión Activa</h3>
              <p class="section-sub">Cada petición desde el frontend SASEIP hacia <code>saseipback</code> incluye automáticamente el encabezado <code>Authorization: Bearer &lt;token&gt;</code>.</p>
              <div class="table-responsive">
                <table class="app-table">
                  <tbody>
                    <tr><th style="width: 240px;">Operador Autenticado</th><td class="mono"><strong>%s</strong></td></tr>
                    <tr><th>Roles Emitidos por JettraSecurityDB</th><td>%s</td></tr>
                    <tr><th>Sucursal / Sede</th><td>%s</td></tr>
                    <tr><th>Inicio de Sesión</th><td class="mono">%s</td></tr>
                    <tr><th>Token JWT (enmascarado)</th><td class="mono">%s</td></tr>
                    <tr><th>Endpoint Validación Backend</th><td class="mono">GET %s/api/auth/me</td></tr>
                    <tr><th>Swagger-UI Backend</th><td><a href="%s/swagger-ui" target="_blank" class="app-btn-primary app-btn-sm">📖 Abrir Swagger-UI de saseipback</a></td></tr>
                  </tbody>
                </table>
              </div>
            </div>
            """.formatted(
                backendUp ? "var(--success)" : "var(--danger)",
                backendUp ? "● EN LÍNEA" : "● SIN CONEXIÓN",
                SaseipLayoutView.esc(backendUrl),
                jwtOk ? "var(--success)" : "var(--danger)",
                jwtOk ? "✓ JWT VÁLIDO" : "✕ JWT INVÁLIDO",
                SaseipLayoutView.esc(jwtOk ? jwtMe.get("username") : session.username()),
                SaseipLayoutView.esc(pingResp != null ? pingResp.getOrDefault("database", "saseip_lsema_db") : "saseip_lsema_db"),
                SaseipLayoutView.esc(pingResp != null ? pingResp.getOrDefault("serverTimeUtc5", "—") : "—"),
                SaseipLayoutView.esc(session.username()),
                SaseipLayoutView.esc(String.join(", ", session.roles())),
                SaseipLayoutView.esc(session.sucursal()),
                SaseipLayoutView.esc(session.loginAt()),
                SaseipLayoutView.esc(maskedToken),
                SaseipLayoutView.esc(backendUrl),
                SaseipLayoutView.esc(backendUrl)
        );
        return RawHtml.of(html);
    }
}
