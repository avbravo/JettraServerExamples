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
            // RF-30: Paso 1 en el formulario de login — ingresar username y password, consultar al backend saseipback
            // (/login/consultar-roles) y mostrar inmediatamente en la misma pantalla la lista de roles
            // (Institución + Sede + Departamento + Rol) para que el usuario seleccione con cuál iniciar sesión.
            Div ajaxErrAlert = Div.of(Text.of(""));
            ajaxErrAlert.id("login-ajax-error");
            ajaxErrAlert.modifier(new Modifier()
                    .cssClass("login-error-alert")
                    .style("display: none;"));
            bodyChildren.add(ajaxErrAlert);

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
            submitBtn.id("login-btn-consultar");
            submitBtn.modifier(new Modifier()
                    .attribute("type", "submit")
                    .cssClass("login-submit-btn"));

            Form loginForm = Form.of(
                    loginField(SaseipMessages.get("login.field.username"), usernameInput),
                    loginField(SaseipMessages.get("login.field.password"), passwordInput),
                    submitBtn
            ).action("/login").method("POST");
            loginForm.id("saseip-login-step1-form");
            loginForm.modifier(new Modifier()
                    .cssClass("login-form")
                    .attribute("onsubmit", "return saseipLookupLoginRoles(event)"));
            bodyChildren.add(loginForm);

            // Panel inline de selección de rol (Institución + Sede + Departamento + Rol) revelado tras consultar saseipback
            Div inlineWelcome = Div.of(Text.of(""));
            inlineWelcome.id("login-roles-welcome");
            inlineWelcome.modifier(new Modifier()
                    .cssClass("login-info-box")
                    .style("margin-top: 0; margin-bottom: 0.75rem; color: #e2e8f0;"));

            InputHidden inlinePendingId = InputHidden.of("pendingLoginId", "");
            inlinePendingId.id("login-inline-pending-id");

            JettraFluxSelect inlineRoleSelect = JettraFluxSelect.of("login-role-assignment", "selectedAssignment")
                    .modifier(new Modifier().cssClass("login-input"));

            Div inlineRadioList = Div.of();
            inlineRadioList.id("login-roles-radio-list");
            inlineRadioList.modifier(new Modifier()
                    .style("display: flex; flex-direction: column; gap: 0.45rem; margin-top: 0.35rem;"));

            Button startSessionBtn = Button.of(SaseipMessages.get("login.context.btn"));
            startSessionBtn.id("login-btn-start-session");
            startSessionBtn.modifier(new Modifier()
                    .attribute("type", "submit")
                    .cssClass("login-submit-btn"));

            Button changeUserBtn = Button.of(SaseipMessages.get("login.context.back"));
            changeUserBtn.id("login-btn-change-user");
            changeUserBtn.modifier(new Modifier()
                    .attribute("type", "button")
                    .attribute("onclick", "saseipResetLoginLookup()")
                    .style("width: 100%; margin-top: 0.35rem; padding: 0.55rem 0.9rem; border-radius: 9px; "
                            + "border: 1px solid #334155; background: transparent; color: #a78bfa; "
                            + "font-size: 0.82rem; font-weight: 600; cursor: pointer;"));

            Form inlineContextForm = Form.of(
                    inlinePendingId,
                    loginField(SaseipMessages.get("login.field.role_assignment"), inlineRoleSelect),
                    inlineRadioList,
                    startSessionBtn,
                    changeUserBtn
            ).action("/login/context").method("POST");
            inlineContextForm.id("saseip-login-inline-context-form");
            inlineContextForm.modifier(new Modifier().cssClass("login-form"));

            Div rolesPanel = Div.of(inlineWelcome, inlineContextForm);
            rolesPanel.id("login-roles-panel");
            rolesPanel.modifier(new Modifier().style("display: none;"));
            bodyChildren.add(rolesPanel);

            Widget lookupScript = RawScript.of(
                    "async function saseipLookupLoginRoles(ev) {\n"
                    + "  if (ev) ev.preventDefault();\n"
                    + "  var uEl = document.getElementById('login-username');\n"
                    + "  var pEl = document.getElementById('login-password');\n"
                    + "  var btn = document.getElementById('login-btn-consultar');\n"
                    + "  var errBox = document.getElementById('login-ajax-error');\n"
                    + "  if (errBox) { errBox.style.display = 'none'; errBox.textContent = ''; }\n"
                    + "  var username = uEl ? uEl.value.trim() : '';\n"
                    + "  var password = pEl ? pEl.value : '';\n"
                    + "  if (!username || !password) {\n"
                    + "    if (errBox) { errBox.textContent = '⚠️ Ingrese su usuario y contraseña.'; errBox.style.display = 'block'; }\n"
                    + "    return false;\n"
                    + "  }\n"
                    + "  var origText = btn ? btn.textContent : '';\n"
                    + "  if (btn) { btn.disabled = true; btn.textContent = '⏳ Consultando roles en SASEIPBACK...'; }\n"
                    + "  try {\n"
                    + "    var resp = await fetch('/login/consultar-roles', {\n"
                    + "      method: 'POST',\n"
                    + "      headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },\n"
                    + "      body: JSON.stringify({ username: username, password: password })\n"
                    + "    });\n"
                    + "    var data = await resp.json();\n"
                    + "    if (!resp.ok || !data || !data.ok) {\n"
                    + "      if (errBox) { errBox.textContent = '⚠️ ' + ((data && data.error) ? data.error : 'Credenciales inválidas'); errBox.style.display = 'block'; }\n"
                    + "      return false;\n"
                    + "    }\n"
                    + "    saseipRenderLoginRoleList(data);\n"
                    + "  } catch (e) {\n"
                    + "    if (errBox) { errBox.textContent = '⚠️ Error consultando roles: ' + (e && e.message ? e.message : e); errBox.style.display = 'block'; }\n"
                    + "  } finally {\n"
                    + "    if (btn) { btn.disabled = false; btn.textContent = origText; }\n"
                    + "  }\n"
                    + "  return false;\n"
                    + "}\n"
                    + "function saseipRenderLoginRoleList(data) {\n"
                    + "  var step1 = document.getElementById('saseip-login-step1-form');\n"
                    + "  var panel = document.getElementById('login-roles-panel');\n"
                    + "  var welcome = document.getElementById('login-roles-welcome');\n"
                    + "  var pendingInp = document.getElementById('login-inline-pending-id');\n"
                    + "  var sel = document.getElementById('login-role-assignment');\n"
                    + "  var radioBox = document.getElementById('login-roles-radio-list');\n"
                    + "  if (!panel || !sel || !radioBox) return;\n"
                    + "  if (pendingInp) pendingInp.value = data.pendingLoginId || '';\n"
                    + "  var list = Array.isArray(data.roleAssignments) ? data.roleAssignments : [];\n"
                    + "  if (welcome) {\n"
                    + "    welcome.textContent = '👤 ' + (data.fullName || data.username) + ' (' + (data.username || '') + ') — '\n"
                    + "      + list.length + ' rol(es) disponible(s). Seleccione Institución, Sede, Departamento y Rol para iniciar sesión.';\n"
                    + "  }\n"
                    + "  sel.replaceChildren();\n"
                    + "  radioBox.replaceChildren();\n"
                    + "  list.forEach(function(item, idx){\n"
                    + "    var val = item.value || ((item.institutionId || '') + '|' + (item.campusId || '') + '|' + (item.departamentId || '') + '|' + (item.role || ''));\n"
                    + "    var lbl = item.label || ((item.institutionId || '') + ' — ' + (item.campusId || '') + ' — ' + (item.departamentId || '') + ' — ' + (item.role || ''));\n"
                    + "    var opt = document.createElement('option');\n"
                    + "    opt.value = val; opt.textContent = lbl; if (idx === 0) opt.selected = true;\n"
                    + "    sel.appendChild(opt);\n"
                    + "    var card = document.createElement('label');\n"
                    + "    card.style.cssText = 'display:flex; align-items:center; gap:0.55rem; padding:0.6rem 0.75rem; border-radius:9px; cursor:pointer; border:1px solid ' + (idx === 0 ? '#7c3aed' : '#334155') + '; background:' + (idx === 0 ? 'rgba(124,58,237,0.16)' : '#0f172a') + '; color:#f1f5f9; font-size:0.84rem; transition:border-color 0.15s, background 0.15s;';\n"
                    + "    card.setAttribute('data-role-card', val);\n"
                    + "    var radio = document.createElement('input');\n"
                    + "    radio.type = 'radio'; radio.name = 'roleOptionVisual'; radio.value = val; radio.checked = (idx === 0);\n"
                    + "    radio.style.accentColor = '#7c3aed';\n"
                    + "    radio.addEventListener('change', function(){\n"
                    + "      sel.value = val;\n"
                    + "      saseipHighlightRoleCard(val);\n"
                    + "    });\n"
                    + "    var span = document.createElement('span');\n"
                    + "    span.textContent = lbl;\n"
                    + "    card.appendChild(radio);\n"
                    + "    card.appendChild(span);\n"
                    + "    radioBox.appendChild(card);\n"
                    + "  });\n"
                    + "  sel.onchange = function(){ saseipHighlightRoleCard(sel.value); };\n"
                    + "  if (step1) step1.style.display = 'none';\n"
                    + "  panel.style.display = 'block';\n"
                    + "}\n"
                    + "function saseipHighlightRoleCard(val) {\n"
                    + "  document.querySelectorAll('#login-roles-radio-list label[data-role-card]').forEach(function(c){\n"
                    + "    var active = c.getAttribute('data-role-card') === val;\n"
                    + "    c.style.borderColor = active ? '#7c3aed' : '#334155';\n"
                    + "    c.style.background = active ? 'rgba(124,58,237,0.16)' : '#0f172a';\n"
                    + "    var r = c.querySelector('input[type=\"radio\"]');\n"
                    + "    if (r) r.checked = active;\n"
                    + "  });\n"
                    + "}\n"
                    + "function saseipResetLoginLookup() {\n"
                    + "  var step1 = document.getElementById('saseip-login-step1-form');\n"
                    + "  var panel = document.getElementById('login-roles-panel');\n"
                    + "  var errBox = document.getElementById('login-ajax-error');\n"
                    + "  if (errBox) { errBox.style.display = 'none'; errBox.textContent = ''; }\n"
                    + "  if (panel) panel.style.display = 'none';\n"
                    + "  if (step1) step1.style.display = 'flex';\n"
                    + "}\n"
            );
            bodyChildren.add(lookupScript);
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
