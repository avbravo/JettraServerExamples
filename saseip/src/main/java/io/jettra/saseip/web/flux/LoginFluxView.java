package io.jettra.saseip.web.flux;

import io.jettra.flux.core.FluxView;
import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.Alert;
import io.jettra.flux.widgets.Badge;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Center;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Form;
import io.jettra.flux.widgets.Header;
import io.jettra.flux.widgets.InputHidden;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.Label;
import io.jettra.flux.widgets.Link;
import io.jettra.flux.widgets.PasswordField;
import io.jettra.flux.widgets.RawHtml;
import io.jettra.flux.widgets.RawScript;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;
import io.jettra.json.JettraJson;
import io.jettra.saseip.web.i18n.SaseipMessages;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pantalla de Acceso Institucional SASEIP / LSEMA (Personal Autorizado)
 * construida íntegramente con componentes JettraFlux, centrada en el navegador
 * y estilizada en tema oscuro consistente con el panel operativo SASEIP.
 * <p>
 * RF-27 Accion-1:
 * <ul>
 *   <li>Paso 1 (inicial): formulario simplificado con solo Identificador y Contraseña.</li>
 *   <li>Si el usuario tiene 1 rol definido -> redirige directamente al Dashboard.</li>
 *   <li>Paso 2 (si el usuario tiene varios roles): muestra SelectOne en cascada para
 *       Institución, Campus / Sede Regional, Departamento Operativo (filtrados a los
 *       que pertenece el usuario) y selector de Rol.</li>
 * </ul>
 */
public class LoginFluxView extends FluxView {

    private static final JettraJson JSON = new JettraJson();

    private final String errorMessage;
    private final String backendUrl;
    private final boolean contextStep;
    private final String pendingLoginId;
    private final String authenticatedUsername;
    private final String authenticatedFullName;
    private final List<Map<String, Object>> roleAssignments;

    public LoginFluxView(String errorMessage, String backendUrl) {
        this.errorMessage = errorMessage;
        this.backendUrl = backendUrl;
        this.contextStep = false;
        this.pendingLoginId = "";
        this.authenticatedUsername = "";
        this.authenticatedFullName = "";
        this.roleAssignments = List.of();
    }

    /**
     * Paso 2 del login (RF-29 Accion-2): cuando el usuario tiene múltiples roles configurados
     * ({@code Institución + Sede + Departamento + Rol}), muestra la lista para que seleccione
     * con cuál combinación desea ingresar al Dashboard.
     */
    public static LoginFluxView forRoleAssignmentSelection(String pendingLoginId,
                                                           String username,
                                                           String fullName,
                                                           List<Map<String, Object>> roleAssignments,
                                                           String errorMessage,
                                                           String backendUrl) {
        return new LoginFluxView(errorMessage, backendUrl, true, pendingLoginId, username, fullName, roleAssignments);
    }

    private LoginFluxView(String errorMessage, String backendUrl, boolean contextStep,
                          String pendingLoginId, String username, String fullName,
                          List<Map<String, Object>> roleAssignments) {
        this.errorMessage = errorMessage;
        this.backendUrl = backendUrl;
        this.contextStep = contextStep;
        this.pendingLoginId = pendingLoginId != null ? pendingLoginId : "";
        this.authenticatedUsername = username != null ? username : "";
        this.authenticatedFullName = (fullName != null && !fullName.isBlank()) ? fullName : this.authenticatedUsername;
        this.roleAssignments = roleAssignments != null ? List.copyOf(roleAssignments) : List.of();
    }

    private static String str(Map<String, Object> m, String key) {
        Object v = m != null ? m.get(key) : null;
        return v != null ? String.valueOf(v).trim() : "";
    }

    @Override
    public Widget build() {
        Widget styles = RawHtml.of(getDarkLoginStyles());

        // Encabezado institucional UTP Azuero (tema oscuro púrpura-índigo)
        Div utpLabel = Div.of(Text.of(SaseipMessages.get("login.utp.label")));
        utpLabel.modifier(new Modifier().cssClass("login-utp-label"));

        Header title = Header.of(1, SaseipMessages.get("login.title"));
        title.modifier(new Modifier().cssClass("login-title"));

        Badge personalBadge = Badge.of(SaseipMessages.get("login.badge"));
        personalBadge.modifier(new Modifier().cssClass("login-badge"));

        Div cardHeader = Div.of(utpLabel, title, personalBadge);
        cardHeader.modifier(new Modifier().cssClass("login-card-header"));

        // Cuerpo del formulario en tema oscuro
        List<Widget> bodyChildren = new ArrayList<>();
        if (errorMessage != null && !errorMessage.isBlank()) {
            Alert errAlert = Alert.of(Text.of("⚠️ " + errorMessage)).severity("danger");
            errAlert.modifier(new Modifier().cssClass("login-error-alert"));
            bodyChildren.add(errAlert);
        }

        if (!contextStep) {
            // RF-27 Paso 1: Formulario simple (solo Identificador y Contraseña)
            TextInput usernameInput = TextInput.builder()
                    .id("login-username")
                    .name("username")
                    .placeholder(SaseipMessages.get("login.field.username.placeholder"))
                    .required(true)
                    .modifier(new Modifier().cssClass("login-input"))
                    .build();

            PasswordField passwordInput = PasswordField.of("password", "••••••••");
            passwordInput.id("login-password");
            passwordInput.modifier(new Modifier().attribute("required", "required").cssClass("login-input"));

            Button submitBtn = Button.of(SaseipMessages.get("login.btn.enter"));
            submitBtn.modifier(new Modifier()
                    .attribute("type", "submit")
                    .cssClass("login-submit-btn"));

            Form loginForm = Form.of(
                    loginField(SaseipMessages.get("login.field.username"), usernameInput),
                    loginField(SaseipMessages.get("login.field.password"), passwordInput),
                    submitBtn
            ).action("/login").method("POST");
            loginForm.id("saseip-login-step1-form");
            loginForm.modifier(new Modifier().cssClass("login-form"));
            bodyChildren.add(loginForm);
        } else {
            // RF-29 Accion-2: Usuario con múltiples roles -> SelectOne con cada asignación
            // Institución + Sede + Departamento + Rol para que el usuario la seleccione de la lista
            Alert welcomeBanner = Alert.of(Text.of(
                    SaseipMessages.format("login.context.welcome", authenticatedFullName, authenticatedUsername)))
                    .severity("info");
            welcomeBanner.id("login-context-welcome");
            welcomeBanner.modifier(new Modifier().cssClass("login-info-box").style("margin-top: 0; margin-bottom: 0.9rem; color: #e2e8f0;"));
            bodyChildren.add(welcomeBanner);

            JettraFluxSelect assignmentSelect = JettraFluxSelect.of("login-role-assignment", "selectedAssignment")
                    .modifier(new Modifier().cssClass("login-input"));
            for (int i = 0; i < roleAssignments.size(); i++) {
                Map<String, Object> a = roleAssignments.get(i);
                String iid = str(a, "institutionId");
                String cid = str(a, "campusId");
                String did = str(a, "departamentId");
                String role = str(a, "role");
                String label = str(a, "label");
                if (label.isBlank()) {
                    String iLbl = !str(a, "institutionCode").isBlank() ? str(a, "institutionCode") : iid;
                    String cLbl = !str(a, "campusName").isBlank() ? str(a, "campusName") : cid;
                    String dLbl = !str(a, "departamentName").isBlank() ? str(a, "departamentName") : did;
                    label = iLbl + " — " + cLbl + " — " + dLbl + " — " + role;
                }
                String val = iid + "|" + cid + "|" + did + "|" + role;
                assignmentSelect.addOption(val, label, i == 0);
            }

            Button continueBtn = Button.of(SaseipMessages.get("login.context.btn"));
            continueBtn.modifier(new Modifier()
                    .attribute("type", "submit")
                    .cssClass("login-submit-btn"));

            Link backLink = Link.of("/login", SaseipMessages.get("login.context.back"));
            backLink.modifier(new Modifier().style("display: block; text-align: center; margin-top: 0.5rem; color: #a78bfa; font-size: 0.8rem; text-decoration: none;"));

            Form contextForm = Form.of(
                    InputHidden.of("pendingLoginId", pendingLoginId),
                    loginField(SaseipMessages.get("login.field.role_assignment"), assignmentSelect),
                    continueBtn,
                    backLink
            ).action("/login/context").method("POST");
            contextForm.id("saseip-login-step2-form");
            contextForm.modifier(new Modifier().cssClass("login-form"));
            bodyChildren.add(contextForm);
        }

        // Panel oscuro de operadores concurrentes habilitados
        Div infoBox = Div.of(
                Div.of(Text.of(SaseipMessages.get("login.info.title")))
                        .modifier(new Modifier().cssClass("login-info-title")),
                credentialLine("saseip.admin", "pass123", "(ADMINISTRADOR)"),
                credentialLine("ing.lab", "lab2025", "(JEFE_LABORATORIO)"),
                credentialLine("lsema.recepcion", "lsema2025", "(SECRETARIA_RECEPCION)"),
                credentialLine("operador2", "op2025", "(Operador Concurrente #2)"),
                Div.of(Text.of(SaseipMessages.format("login.info.backend", backendUrl)))
                        .modifier(new Modifier().cssClass("login-backend-url"))
        );
        infoBox.modifier(new Modifier().cssClass("login-info-box"));
        bodyChildren.add(infoBox);

        Div cardBody = Div.of(bodyChildren.toArray(new Widget[0]));
        cardBody.modifier(new Modifier().cssClass("login-card-body"));

        Div loginCard = Div.of(cardHeader, cardBody);
        loginCard.id("saseipLoginCard");
        loginCard.modifier(new Modifier().cssClass("login-card"));

        Center centered = Center.of(loginCard);
        centered.modifier(new Modifier().cssClass("saseip-login-center"));

        Div screen = Div.of(styles, centered);
        screen.id("saseipLoginScreen");
        screen.modifier(new Modifier().cssClass("saseip-login-screen"));
        return screen;
    }

    private Widget loginField(String labelText, Widget input) {
        Label lbl = Label.of(labelText);
        lbl.modifier(new Modifier().cssClass("login-label"));
        return Column.of(lbl, input).modifier(new Modifier().cssClass("login-field"));
    }

    private Widget credentialLine(String user, String pass, String role) {
        return Div.of(
                Span.of("• "),
                Span.of(user).modifier(new Modifier().cssClass("login-code")),
                Span.of(" / "),
                Span.of(pass).modifier(new Modifier().cssClass("login-code")),
                Span.of(" " + role)
        ).modifier(new Modifier().cssClass("login-cred-line"));
    }

    private static String getDarkLoginStyles() {
        return """
          <style>
            html, body {
              color-scheme: dark;
              --surface-color: #0f172a;
              --on-surface-color: #f8fafc;
              margin: 0 !important;
              padding: 0 !important;
              width: 100% !important;
              min-height: 100vh !important;
              background: #090d16 !important;
              color: #f8fafc !important;
              font-family: 'Inter', system-ui, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Noto Sans', 'Helvetica Neue', Arial, sans-serif, 'Apple Color Emoji', 'Segoe UI Emoji', 'Segoe UI Symbol', 'Noto Color Emoji' !important;
            }
            select, select option, select optgroup {
              background-color: #0f172a !important;
              color: #f8fafc !important;
            }
            #jettra-flux-root {
              width: 100% !important;
              min-height: 100vh !important;
              margin: 0 !important;
              padding: 0 !important;
              display: flex !important;
              align-items: center !important;
              justify-content: center !important;
            }
            .saseip-login-screen {
              width: 100%;
              min-height: 100vh;
              display: flex;
              align-items: center;
              justify-content: center;
              padding: 1.5rem;
              box-sizing: border-box;
              background:
                radial-gradient(circle at 18% 18%, rgba(124, 58, 237, 0.28), transparent 45%),
                radial-gradient(circle at 82% 82%, rgba(56, 189, 248, 0.16), transparent 45%),
                linear-gradient(135deg, #090d16 0%, #111827 50%, #1e1b4b 100%);
            }
            .saseip-login-center {
              width: 100%;
              display: flex !important;
              align-items: center !important;
              justify-content: center !important;
            }
            .login-card {
              width: 100%;
              max-width: 480px;
              margin: 0 auto;
              background: #131c31;
              border: 1px solid #2e3b52;
              border-radius: 16px;
              overflow: hidden;
              box-shadow: 0 24px 60px rgba(0, 0, 0, 0.65), 0 0 0 1px rgba(139, 92, 246, 0.14);
            }
            .login-card-header {
              background: linear-gradient(120deg, #2e1065 0%, #4c1d95 55%, #1e1b4b 100%);
              padding: 1.5rem 1.5rem 1.35rem 1.5rem;
              text-align: center;
              border-bottom: 1px solid rgba(167, 139, 250, 0.22);
            }
            .login-utp-label {
              font-size: 0.72rem;
              text-transform: uppercase;
              letter-spacing: 0.12em;
              color: #ddd6fe;
              font-weight: 700;
            }
            .login-title {
              font-size: 1.06rem !important;
              font-weight: 800 !important;
              margin: 0.45rem 0 0 0 !important;
              line-height: 1.4 !important;
              color: #ffffff !important;
            }
            .login-badge {
              display: inline-block;
              margin-top: 0.65rem;
              background: rgba(139, 92, 246, 0.28) !important;
              color: #f5f3ff !important;
              border: 1px solid rgba(196, 181, 253, 0.35) !important;
              padding: 0.24rem 0.8rem;
              border-radius: 999px;
              font-size: 0.73rem;
              font-weight: 700;
            }
            .login-card-body {
              padding: 1.5rem;
            }
            .login-error-alert {
              margin-bottom: 1rem;
              padding: 0.75rem 0.9rem;
              border-radius: 8px;
              background: rgba(239, 68, 68, 0.15) !important;
              border: 1px solid rgba(239, 68, 68, 0.45) !important;
              color: #fecaca !important;
              font-size: 0.84rem;
              font-weight: 600;
            }
            .login-form {
              display: flex;
              flex-direction: column;
              gap: 0.95rem;
            }
            .login-field {
              display: flex;
              flex-direction: column;
              width: 100%;
              gap: 0.32rem;
            }
            .login-label {
              display: block;
              font-size: 0.8rem !important;
              font-weight: 700 !important;
              color: #cbd5e1 !important;
              margin: 0 !important;
            }
            .login-input,
            .login-card input.login-input,
            .login-card select.login-input {
              width: 100% !important;
              box-sizing: border-box !important;
              background: #0f172a !important;
              color: #f8fafc !important;
              border: 1px solid #334155 !important;
              border-radius: 8px !important;
              padding: 0.6rem 0.8rem !important;
              font-size: 0.88rem !important;
              outline: none !important;
              transition: border-color 0.15s ease, box-shadow 0.15s ease;
            }
            .login-card input.login-input::placeholder {
              color: #64748b !important;
            }
            .login-card input.login-input:focus,
            .login-card select.login-input:focus {
              border-color: #8b5cf6 !important;
              box-shadow: 0 0 0 3px rgba(139, 92, 246, 0.22) !important;
            }
            .login-submit-btn {
              width: 100% !important;
              margin-top: 0.25rem;
              background: linear-gradient(135deg, #7c3aed 0%, #4f46e5 100%) !important;
              color: #ffffff !important;
              font-weight: 700 !important;
              padding: 0.72rem 1rem !important;
              border-radius: 8px !important;
              border: none !important;
              cursor: pointer !important;
              font-size: 0.92rem !important;
              box-shadow: 0 8px 20px rgba(124, 58, 237, 0.35) !important;
              transition: filter 0.15s ease, transform 0.1s ease;
            }
            .login-submit-btn:hover {
              filter: brightness(1.1);
            }
            .login-info-box {
              margin-top: 1.25rem;
              padding: 0.85rem 0.95rem;
              background: #0f172a;
              border: 1px solid #2e3b52;
              border-radius: 10px;
              font-size: 0.76rem;
              color: #94a3b8;
              display: flex;
              flex-direction: column;
              gap: 0.28rem;
            }
            .login-info-title {
              font-weight: 700;
              color: #e2e8f0;
              margin-bottom: 0.2rem;
            }
            .login-cred-line {
              line-height: 1.45;
            }
            .login-code {
              font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
              background: rgba(139, 92, 246, 0.18);
              color: #c4b5fd;
              border: 1px solid rgba(139, 92, 246, 0.3);
              padding: 0.06rem 0.35rem;
              border-radius: 4px;
            }
            .login-backend-url {
              padding-top: 0.4rem;
              margin-top: 0.2rem;
              border-top: 1px solid #1e293b;
              font-size: 0.72rem;
              color: #64748b;
              font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
              word-break: break-all;
            }
            @media (max-width: 480px) {
              .saseip-login-screen { padding: 0.75rem; }
              .login-card { border-radius: 12px; }
              .login-card-header { padding: 1.15rem 1rem; }
              .login-title { font-size: 0.94rem !important; }
              .login-card-body { padding: 1.1rem 1rem; }
              .login-info-box { padding: 0.7rem 0.75rem; font-size: 0.72rem; }
            }
          </style>
        """;
    }
}
