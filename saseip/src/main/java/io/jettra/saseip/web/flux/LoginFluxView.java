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
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.Label;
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
 * Incluye selección en cascada Institution -> Campus -> Departament (RF-22).
 */
public class LoginFluxView extends FluxView {

    private static final JettraJson JSON = new JettraJson();

    private final String errorMessage;
    private final String backendUrl;
    private final List<Map<String, Object>> institutions;
    private final List<Map<String, Object>> campuses;
    private final List<Map<String, Object>> departaments;

    public LoginFluxView(String errorMessage, String backendUrl) {
        this(errorMessage, backendUrl, List.of(), List.of(), List.of());
    }

    public LoginFluxView(String errorMessage, String backendUrl,
                         List<Map<String, Object>> institutions,
                         List<Map<String, Object>> campuses,
                         List<Map<String, Object>> departaments) {
        this.errorMessage = errorMessage;
        this.backendUrl = backendUrl;
        this.institutions = (institutions == null || institutions.isEmpty()) ? defaultInstitutions() : institutions;
        this.campuses = (campuses == null || campuses.isEmpty()) ? defaultCampuses() : campuses;
        this.departaments = (departaments == null || departaments.isEmpty()) ? defaultDepartaments() : departaments;
    }

    private static List<Map<String, Object>> defaultInstitutions() {
        return List.of(Map.of("id", "INST-UTP", "code", "UTP", "name", "Universidad Tecnológica de Panamá"));
    }

    private static List<Map<String, Object>> defaultCampuses() {
        return List.of(
                Map.of("id", "CAMP-AZUERO", "institutionId", "INST-UTP", "code", "AZUERO", "name", "Azuero"),
                Map.of("id", "CAMP-VERAGUAS", "institutionId", "INST-UTP", "code", "VERAGUAS", "name", "Veraguas")
        );
    }

    private static List<Map<String, Object>> defaultDepartaments() {
        return List.of(
                Map.of("id", "DEPT-AZUERO-LSEMA", "institutionId", "INST-UTP", "campusId", "CAMP-AZUERO", "code", "LSEMA", "name", "LSEMA"),
                Map.of("id", "DEPT-AZUERO-TALLER", "institutionId", "INST-UTP", "campusId", "CAMP-AZUERO", "code", "TALLER_PROD", "name", "TALLER DE PRODUCCION"),
                Map.of("id", "DEPT-AZUERO-FATLAB", "institutionId", "INST-UTP", "campusId", "CAMP-AZUERO", "code", "FATLAB_AZ", "name", "FATLAB"),
                Map.of("id", "DEPT-VERAGUAS-FATLAB", "institutionId", "INST-UTP", "campusId", "CAMP-VERAGUAS", "code", "FATLAB_VER", "name", "FATLAB")
        );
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

        // RF-22: Selectores en cascada Institution -> Campus -> Departament
        String defaultInstId = institutions.isEmpty() ? "INST-UTP" : str(institutions.get(0), "id");
        JettraFluxSelect institutionSelect = JettraFluxSelect.of("login-institution", "institutionId")
                .modifier(new Modifier().cssClass("login-input").attribute("onchange", "saseipLoginCascadeInstitution()"));
        for (Map<String, Object> inst : institutions) {
            String id = str(inst, "id");
            String code = str(inst, "code");
            String name = str(inst, "name");
            String label = (!code.isBlank() && !name.equalsIgnoreCase(code)) ? code + " — " + name : name;
            institutionSelect.addOption(id, label, id.equalsIgnoreCase(defaultInstId));
        }

        List<Map<String, Object>> initialCampuses = campuses.stream()
                .filter(c -> defaultInstId.equalsIgnoreCase(str(c, "institutionId")))
                .toList();
        if (initialCampuses.isEmpty()) initialCampuses = campuses;
        String defaultCampId = initialCampuses.isEmpty() ? "CAMP-AZUERO" : str(initialCampuses.get(0), "id");

        JettraFluxSelect campusSelect = JettraFluxSelect.of("login-campus", "campusId")
                .modifier(new Modifier().cssClass("login-input").attribute("onchange", "saseipLoginCascadeCampus()"));
        for (Map<String, Object> camp : initialCampuses) {
            String id = str(camp, "id");
            String name = str(camp, "name");
            campusSelect.addOption(id, name, id.equalsIgnoreCase(defaultCampId));
        }

        List<Map<String, Object>> initialDepts = departaments.stream()
                .filter(d -> defaultCampId.equalsIgnoreCase(str(d, "campusId")))
                .toList();
        if (initialDepts.isEmpty()) initialDepts = departaments;
        String defaultDeptId = initialDepts.isEmpty() ? "DEPT-AZUERO-LSEMA" : str(initialDepts.get(0), "id");

        JettraFluxSelect departamentSelect = JettraFluxSelect.of("login-departament", "departamentId")
                .modifier(new Modifier().cssClass("login-input"));
        for (Map<String, Object> dep : initialDepts) {
            String id = str(dep, "id");
            String name = str(dep, "name");
            String code = str(dep, "code");
            String label = (!code.isBlank() && !name.equalsIgnoreCase(code)) ? name + " (" + code + ")" : name;
            departamentSelect.addOption(id, label, id.equalsIgnoreCase(defaultDeptId));
        }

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
                loginField(SaseipMessages.get("login.field.institution"), institutionSelect),
                loginField(SaseipMessages.get("login.field.campus"), campusSelect),
                loginField(SaseipMessages.get("login.field.departament"), departamentSelect),
                loginField(SaseipMessages.get("login.field.username"), usernameInput),
                loginField(SaseipMessages.get("login.field.password"), passwordInput),
                submitBtn
        ).action("/login").method("POST");
        loginForm.modifier(new Modifier().cssClass("login-form"));
        bodyChildren.add(loginForm);

        // Script en cascada para Institution -> Campus -> Departament
        String campusesJson = JSON.toJson(campuses);
        String deptsJson = JSON.toJson(departaments);
        Widget cascadeScript = RawScript.of(
                "window.__saseipLoginCampuses = " + campusesJson + ";\n"
                + "window.__saseipLoginDepartaments = " + deptsJson + ";\n"
                + "function saseipLoginCascadeInstitution() {\n"
                + "  var instEl = document.getElementById('login-institution');\n"
                + "  var campEl = document.getElementById('login-campus');\n"
                + "  if (!instEl || !campEl) return;\n"
                + "  var instId = instEl.value;\n"
                + "  var list = (window.__saseipLoginCampuses || []).filter(function(c){ return !instId || String(c.institutionId).toLowerCase() === String(instId).toLowerCase(); });\n"
                + "  campEl.innerHTML = '';\n"
                + "  list.forEach(function(c, i){\n"
                + "    var opt = document.createElement('option');\n"
                + "    opt.value = c.id; opt.textContent = c.name || c.code || c.id; if (i === 0) opt.selected = true;\n"
                + "    campEl.appendChild(opt);\n"
                + "  });\n"
                + "  saseipLoginCascadeCampus();\n"
                + "}\n"
                + "function saseipLoginCascadeCampus() {\n"
                + "  var campEl = document.getElementById('login-campus');\n"
                + "  var depEl = document.getElementById('login-departament');\n"
                + "  if (!campEl || !depEl) return;\n"
                + "  var campId = campEl.value;\n"
                + "  var list = (window.__saseipLoginDepartaments || []).filter(function(d){ return !campId || String(d.campusId).toLowerCase() === String(campId).toLowerCase(); });\n"
                + "  depEl.innerHTML = '';\n"
                + "  list.forEach(function(d, i){\n"
                + "    var opt = document.createElement('option');\n"
                + "    opt.value = d.id;\n"
                + "    var lbl = (d.code && d.name && String(d.name).toLowerCase() !== String(d.code).toLowerCase()) ? (d.name + ' (' + d.code + ')') : (d.name || d.code || d.id);\n"
                + "    opt.textContent = lbl; if (i === 0) opt.selected = true;\n"
                + "    depEl.appendChild(opt);\n"
                + "  });\n"
                + "}\n"
        );
        bodyChildren.add(cascadeScript);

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
