package io.jettra.saseip.back.flux;

import io.jettra.flux.core.FluxView;
import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.Alert;
import io.jettra.flux.widgets.Badge;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Card;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Form;
import io.jettra.flux.widgets.Header;
import io.jettra.flux.widgets.JettraFluxModal;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.Label;
import io.jettra.flux.widgets.Link;
import io.jettra.flux.widgets.Paragraph;
import io.jettra.flux.widgets.PasswordField;
import io.jettra.flux.widgets.RawHtml;
import io.jettra.flux.widgets.RawScript;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;

/**
 * Formulario web 100% JettraFlux integrado en {@code saseipback} ({@code /backup})
 * para crear respaldos compactos {@code .jettraback} en un directorio del disco con la sintaxis
 * {@code <base-de-dato><fecha-hora-minutos-segundos>.jettraback} y restaurar/migrar
 * subiendo un archivo {@code .jettraback} desde el disco con el botón {@code MIGRAR}
 * y barra de progreso en tiempo real.
 */
public class BackupAdminFluxView extends FluxView {

    private final String database;
    private final String defaultDirectory;
    private final String sampleFileName;
    private final int totalBuckets;

    public BackupAdminFluxView(String database, String defaultDirectory, String sampleFileName, int totalBuckets) {
        this.database = database != null ? database : "saseip_lsema_db";
        this.defaultDirectory = defaultDirectory != null ? defaultDirectory : "~/saseip-backups";
        this.sampleFileName = sampleFileName != null ? sampleFileName : (this.database + "20261214143000.jettraback");
        this.totalBuckets = totalBuckets;
    }

    @Override
    public Widget build() {
        Widget styles = RawHtml.of(getStyles());

        // ---- Encabezado ----
        Badge dbBadge = Badge.of("🗄️ BD: " + database + " (" + totalBuckets + " buckets • .jettraback)");
        dbBadge.modifier(new Modifier().cssClass("bk-badge"));

        Link swaggerLink = Link.of("/swagger-ui", "📖 Swagger-UI");
        swaggerLink.modifier(new Modifier().cssClass("bk-link-btn"));

        Div topBar = Div.of(
                Column.of(
                        Header.of(1, "💾 SASEIPBACK — Backup y Migración (.jettraback)")
                                .modifier(new Modifier().cssClass("bk-title")),
                        Paragraph.of("Genere respaldos compactos con sintaxis <base-de-dato><fecha-hora-minutos-segundos>.jettraback y restaure subiendo un archivo .jettraback.")
                                .modifier(new Modifier().cssClass("bk-subtitle"))
                ),
                Row.of(dbBadge, swaggerLink).modifier(new Modifier().cssClass("bk-row-wrap"))
        );
        topBar.modifier(new Modifier().cssClass("bk-header"));

        // ---- Barra de Autenticación Administrador JWT ----
        TextInput authUser = TextInput.builder()
                .id("bk-auth-user")
                .name("username")
                .placeholder("saseip.admin")
                .value("saseip.admin")
                .modifier(new Modifier().cssClass("bk-input"))
                .build();

        PasswordField authPass = PasswordField.of("password", "Contraseña de administrador");
        authPass.id("bk-auth-pass");
        authPass.modifier(new Modifier().cssClass("bk-input"));

        Button authBtn = Button.of("🔐 Conectar Administrador");
        authBtn.id("bk-auth-btn");
        authBtn.modifier(new Modifier()
                .attribute("type", "submit")
                .cssClass("bk-btn bk-btn-primary"));

        Button logoutBtn = Button.of("Cerrar sesión");
        logoutBtn.id("bk-logout-btn");
        logoutBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "bkAdminLogout()")
                .cssClass("bk-btn bk-btn-secondary")
                .style("display: none;"));

        Span authStatus = Span.of("⚠️ Inicie sesión como ADMINISTRADOR para habilitar Backup y MIGRAR.");
        authStatus.id("bk-auth-status");
        authStatus.modifier(new Modifier().cssClass("bk-status-pill"));

        Form authForm = Form.of(
                field("Usuario Admin", authUser),
                field("Contraseña", authPass),
                Div.of(authBtn, logoutBtn).modifier(new Modifier().cssClass("bk-row-wrap").style("align-items: flex-end;"))
        ).action("/api/auth/login").method("POST");
        authForm.id("bk-auth-form");
        authForm.modifier(new Modifier()
                .cssClass("bk-auth-grid")
                .attribute("onsubmit", "return bkAdminLogin(event)"));

        Card authCard = Card.of(Column.of(
                Div.of(
                        Header.of(3, "1. Autenticación Administrativa (JWT)").modifier(new Modifier().cssClass("bk-card-title")),
                        authStatus
                ).modifier(new Modifier().cssClass("bk-card-header-row")),
                authForm
        ));
        authCard.modifier(new Modifier().cssClass("bk-card"));

        // ---- Sección 2: Crear Backup compacto .jettraback en Directorio del Disco ----
        TextInput dirInput = TextInput.builder()
                .id("bk-directory")
                .name("directory")
                .placeholder("~/saseip-backups o /ruta/directorio/backup")
                .value(defaultDirectory)
                .modifier(new Modifier().cssClass("bk-input"))
                .build();

        Button pickDirBtn = Button.of("📂 Seleccionar Directorio");
        pickDirBtn.id("btn-pick-directory");
        pickDirBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "bkPickDirectory()")
                .cssClass("bk-btn bk-btn-secondary"));

        Button listDirBtn = Button.of("🔄 Ver Respaldos");
        listDirBtn.id("btn-list-backups");
        listDirBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "bkLoadDirectoryFiles()")
                .cssClass("bk-btn bk-btn-secondary"));

        Button createBackupBtn = Button.of("💾 Crear Backup (.jettraback)");
        createBackupBtn.id("btn-create-backup");
        createBackupBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "bkCreateBackupOnDisk()")
                .cssClass("bk-btn bk-btn-primary"));

        Button downloadBackupBtn = Button.of("⬇️ Descargar .jettraback");
        downloadBackupBtn.id("btn-download-backup");
        downloadBackupBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "bkDownloadBackupFile()")
                .cssClass("bk-btn bk-btn-secondary"));

        Span filenamePreview = Span.of("Archivo compacto a generar: " + sampleFileName);
        filenamePreview.id("bk-filename-preview");
        filenamePreview.modifier(new Modifier().cssClass("bk-mono-hint"));

        Widget createProgress = buildProgressBar("bk-create-progress", "Preparando generación de respaldo .jettraback...");

        Div createResult = Div.of(Text.of(""));
        createResult.id("bk-create-result");
        createResult.modifier(new Modifier().cssClass("bk-result-box").style("display: none;"));

        Div filesContainer = Div.of(
                Span.of("Presione 'Ver Respaldos' o genere un backup para listar los archivos .jettraback del directorio.")
                        .modifier(new Modifier().cssClass("bk-muted"))
        );
        filesContainer.id("bk-files-list");
        filesContainer.modifier(new Modifier().cssClass("bk-files-box"));

        Card backupCard = Card.of(Column.of(
                Header.of(3, "2. Crear Backup Compacto (.jettraback) en Disco").modifier(new Modifier().cssClass("bk-card-title")),
                Paragraph.of("Seleccione o indique el directorio donde se generará el respaldo simplificado y comprimido con sintaxis <base-de-dato><fecha-hora-minutos-segundos>.jettraback.")
                        .modifier(new Modifier().cssClass("bk-muted")),
                field("Directorio de destino en disco *", dirInput),
                Div.of(filenamePreview).modifier(new Modifier().style("margin-bottom: 0.75rem;")),
                Row.of(pickDirBtn, createBackupBtn, downloadBackupBtn, listDirBtn)
                        .modifier(new Modifier().cssClass("bk-row-wrap")),
                createProgress,
                createResult,
                Div.of(
                        Label.of("Respaldos .jettraback en el directorio seleccionado").modifier(new Modifier().cssClass("bk-label")),
                        filesContainer
                ).modifier(new Modifier().style("margin-top: 0.9rem;"))
        ));
        backupCard.id("bk-create-card");
        backupCard.modifier(new Modifier().cssClass("bk-card"));

        // ---- Sección 3: Subir Respaldo .jettraback desde Disco y Botón MIGRAR ----
        TextInput fileInput = TextInput.builder()
                .id("bk-upload-file")
                .name("backupFile")
                .inputType("file")
                .attribute("accept", ".jettraback")
                .modifier(new Modifier()
                        .cssClass("bk-input")
                        .attribute("onchange", "bkHandleUploadFile(this)"))
                .build();

        Div uploadInfo = Div.of(Span.of("Seleccione un archivo de respaldo (.jettraback) desde el disco para habilitar la migración.")
                .modifier(new Modifier().cssClass("bk-muted")));
        uploadInfo.id("bk-upload-info");
        uploadInfo.modifier(new Modifier().cssClass("bk-upload-preview"));

        JettraFluxSelect migrateModeSelect = JettraFluxSelect.of("bk-migrate-mode", "mode")
                .addOption("MERGE", "MERGE — Combinar y actualizar registros sin borrar existentes", true)
                .addOption("REPLACE", "REPLACE — Reemplazar completamente los buckets incluidos en el respaldo", false)
                .modifier(new Modifier().cssClass("bk-input"));

        Button migrarBtn = Button.of("🚀 MIGRAR");
        migrarBtn.id("btn-migrar-db");
        migrarBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "bkOpenMigrateConfirm()")
                .cssClass("bk-btn bk-btn-danger"));

        Widget migrateProgress = buildProgressBar("bk-migrate-progress", "Preparando migración desde archivo .jettraback...");

        Div migrateResult = Div.of(Text.of(""));
        migrateResult.id("bk-migrate-result");
        migrateResult.modifier(new Modifier().cssClass("bk-result-box").style("display: none;"));

        Card restoreCard = Card.of(Column.of(
                Header.of(3, "3. Restaurar / Migrar Base de Datos (.jettraback)").modifier(new Modifier().cssClass("bk-card-title")),
                Paragraph.of("Busque el archivo .jettraback en el disco, súbalo al formulario y presione el botón MIGRAR para restaurar los datos en JettraStore.")
                        .modifier(new Modifier().cssClass("bk-muted")),
                Alert.of(Text.of("⚠️ Solo se aceptan archivos con extensión .jettraback válidos (cabecera JTBK0001). El modo REPLACE sustituye todos los documentos de los buckets incluidos."))
                        .severity("warning")
                        .modifier(new Modifier().cssClass("bk-alert")),
                Div.of(
                        field("Buscar archivo de respaldo en disco (.jettraback) *", fileInput),
                        field("Modo de Migración", migrateModeSelect)
                ).modifier(new Modifier().cssClass("bk-grid-2")),
                uploadInfo,
                Row.of(migrarBtn).modifier(new Modifier().style("display: flex; justify-content: flex-end; margin-top: 0.85rem;")),
                migrateProgress,
                migrateResult
        ));
        restoreCard.id("bk-restore-card");
        restoreCard.modifier(new Modifier().cssClass("bk-card"));

        // ---- Diálogo Modal Estricto JettraFlux de Confirmación de MIGRAR ----
        String modalId = "confirm-migrate-modal";
        Text confirmSummary = Text.of("¿Confirma que desea ejecutar MIGRAR con el respaldo .jettraback cargado?");
        confirmSummary.id("bk-confirm-migrate-summary");

        Button cancelModalBtn = Button.of("Cancelar");
        cancelModalBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "JettraFluxModal.close('" + modalId + "')")
                .cssClass("bk-btn bk-btn-secondary"));

        Button confirmMigrarBtn = Button.of("🚀 Confirmar MIGRAR");
        confirmMigrarBtn.id("btn-confirm-migrar-exec");
        confirmMigrarBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "bkExecuteMigrate()")
                .cssClass("bk-btn bk-btn-danger"));

        JettraFluxModal confirmModal = JettraFluxModal.of(modalId)
                .header(Div.of(
                        Header.of(3, "⚠️ Confirmar Migración (.jettraback)").modifier(new Modifier().style("margin: 0; font-size: 1rem; color: #f8fafc;")),
                        Button.of("✕").modifier(new Modifier()
                                .attribute("type", "button")
                                .attribute("onclick", "JettraFluxModal.close('" + modalId + "')")
                                .style("background: transparent; border: none; color: #94a3b8; font-size: 1.1rem; cursor: pointer;"))
                ).modifier(new Modifier().style("display: flex; align-items: center; justify-content: space-between; width: 100%;")))
                .maxWidth("540px")
                .borderColor("rgba(239, 68, 68, 0.55)")
                .glowColor("rgba(239, 68, 68, 0.22)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .addBody(Column.of(
                        Div.of(confirmSummary).modifier(new Modifier().style("color: #e2e8f0; font-size: 0.9rem; line-height: 1.5; margin-bottom: 1rem;")),
                        Row.of(cancelModalBtn, confirmMigrarBtn).modifier(new Modifier().style("display: flex; justify-content: flex-end; gap: 0.5rem;"))
                ));

        RawScript script = RawScript.of(buildClientScript(database, modalId));

        Div container = Div.of(topBar, authCard, backupCard, restoreCard, confirmModal);
        container.modifier(new Modifier().cssClass("bk-container"));

        Div root = Div.of(styles, container, script);
        root.id("saseipbackBackupApp");
        root.modifier(new Modifier().cssClass("bk-screen"));
        return root;
    }

    private Widget buildProgressBar(String prefix, String initialLabel) {
        Span label = Span.of(initialLabel);
        label.id(prefix + "-label");
        label.modifier(new Modifier().cssClass("bk-progress-label"));

        Span pct = Span.of("0%");
        pct.id(prefix + "-pct");
        pct.modifier(new Modifier().cssClass("bk-progress-pct"));

        Div header = Div.of(label, pct);
        header.modifier(new Modifier().cssClass("bk-progress-header"));

        Div fill = Div.of();
        fill.id(prefix + "-bar");
        fill.modifier(new Modifier()
                .cssClass("bk-progress-fill")
                .attribute("role", "progressbar")
                .attribute("aria-valuemin", "0")
                .attribute("aria-valuemax", "100")
                .attribute("aria-valuenow", "0")
                .style("width: 0%;"));

        Div track = Div.of(fill);
        track.modifier(new Modifier().cssClass("bk-progress-track"));

        Div box = Div.of(header, track);
        box.id(prefix);
        box.modifier(new Modifier().cssClass("bk-progress-wrap").style("display: none;"));
        return box;
    }

    private Widget field(String labelText, Widget control) {
        Label lbl = Label.of(labelText);
        lbl.modifier(new Modifier().cssClass("bk-label"));
        return Column.of(lbl, control).modifier(new Modifier().cssClass("bk-field"));
    }

    private static String buildClientScript(String dbName, String modalId) {
        String safeDb = dbName.replace("'", "");
        return "window.__bkToken = sessionStorage.getItem('saseipback_bk_jwt') || '';\n"
                + "window.__bkUser = sessionStorage.getItem('saseipback_bk_user') || '';\n"
                + "window.__bkUploadedBase64 = '';\n"
                + "window.__bkUploadedFileName = '';\n"
                + "window.__bkDirHandle = null;\n"
                + "function bkNowStamp() {\n"
                + "  var d = new Date();\n"
                + "  function p(n){ return String(n).padStart(2, '0'); }\n"
                + "  return d.getFullYear() + p(d.getMonth() + 1) + p(d.getDate()) + p(d.getHours()) + p(d.getMinutes()) + p(d.getSeconds());\n"
                + "}\n"
                + "function bkUpdatePreview() {\n"
                + "  var el = document.getElementById('bk-filename-preview');\n"
                + "  if (el) el.textContent = 'Archivo compacto a generar: " + safeDb + "' + bkNowStamp() + '.jettraback';\n"
                + "}\n"
                + "function bkSetProgress(prefix, pct, text, state) {\n"
                + "  var box = document.getElementById(prefix);\n"
                + "  var bar = document.getElementById(prefix + '-bar');\n"
                + "  var pctEl = document.getElementById(prefix + '-pct');\n"
                + "  var lblEl = document.getElementById(prefix + '-label');\n"
                + "  if (box) box.style.display = 'block';\n"
                + "  var v = Math.max(0, Math.min(100, Math.round(pct)));\n"
                + "  if (bar) {\n"
                + "    bar.style.width = v + '%';\n"
                + "    bar.setAttribute('aria-valuenow', String(v));\n"
                + "    bar.style.background = state === 'error' ? 'linear-gradient(90deg,#dc2626,#ef4444)' : (state === 'done' ? 'linear-gradient(90deg,#059669,#10b981)' : 'linear-gradient(90deg,#6366f1,#8b5cf6)');\n"
                + "  }\n"
                + "  if (pctEl) pctEl.textContent = v + '%';\n"
                + "  if (lblEl && text) lblEl.textContent = text;\n"
                + "}\n"
                + "function bkBytesToBase64(uint8) {\n"
                + "  var chunks = []; var step = 0x8000;\n"
                + "  for (var i = 0; i < uint8.length; i += step) {\n"
                + "    chunks.push(String.fromCharCode.apply(null, uint8.subarray(i, i + step)));\n"
                + "  }\n"
                + "  return btoa(chunks.join(''));\n"
                + "}\n"
                + "function bkUpdateAuthUi() {\n"
                + "  var st = document.getElementById('bk-auth-status');\n"
                + "  var lo = document.getElementById('bk-logout-btn');\n"
                + "  if (window.__bkToken) {\n"
                + "    if (st) { st.textContent = '✅ Conectado como ' + (window.__bkUser || 'ADMINISTRADOR'); st.style.borderColor = '#10b981'; st.style.color = '#6ee7b7'; }\n"
                + "    if (lo) lo.style.display = 'inline-flex';\n"
                + "  } else {\n"
                + "    if (st) { st.textContent = '⚠️ Inicie sesión como ADMINISTRADOR para habilitar Backup y MIGRAR.'; st.style.borderColor = '#f59e0b'; st.style.color = '#fcd34d'; }\n"
                + "    if (lo) lo.style.display = 'none';\n"
                + "  }\n"
                + "}\n"
                + "function bkShowResult(elId, ok, msg) {\n"
                + "  var el = document.getElementById(elId);\n"
                + "  if (!el) return;\n"
                + "  el.textContent = msg;\n"
                + "  el.style.display = 'block';\n"
                + "  el.style.borderColor = ok ? 'rgba(16,185,129,0.55)' : 'rgba(239,68,68,0.55)';\n"
                + "  el.style.background = ok ? 'rgba(16,185,129,0.12)' : 'rgba(239,68,68,0.12)';\n"
                + "  el.style.color = ok ? '#6ee7b7' : '#fca5a5';\n"
                + "}\n"
                + "async function bkAdminLogin(ev) {\n"
                + "  if (ev) ev.preventDefault();\n"
                + "  var u = document.getElementById('bk-auth-user').value.trim();\n"
                + "  var p = document.getElementById('bk-auth-pass').value;\n"
                + "  if (!u || !p) { bkShowResult('bk-create-result', false, '⚠️ Ingrese usuario y contraseña de administrador.'); return false; }\n"
                + "  try {\n"
                + "    var r = await fetch('/api/auth/login', { method: 'POST', headers: {'Content-Type':'application/json'}, body: JSON.stringify({username:u, password:p}) });\n"
                + "    var d = await r.json();\n"
                + "    var tok = d.rawToken || (d.token ? String(d.token).replace('Bearer ','') : '');\n"
                + "    if (!r.ok || !tok) { bkShowResult('bk-create-result', false, '⚠️ ' + (d.error || d.message || 'Credenciales inválidas')); return false; }\n"
                + "    window.__bkToken = tok; window.__bkUser = d.username || u;\n"
                + "    sessionStorage.setItem('saseipback_bk_jwt', tok); sessionStorage.setItem('saseipback_bk_user', window.__bkUser);\n"
                + "    bkUpdateAuthUi();\n"
                + "    bkShowResult('bk-create-result', true, '✅ Autenticado correctamente como ' + window.__bkUser + '.');\n"
                + "    bkLoadDirectoryFiles();\n"
                + "  } catch (e) {\n"
                + "    bkShowResult('bk-create-result', false, '⚠️ Error de conexión: ' + e.message);\n"
                + "  }\n"
                + "  return false;\n"
                + "}\n"
                + "function bkAdminLogout() {\n"
                + "  window.__bkToken = ''; window.__bkUser = '';\n"
                + "  sessionStorage.removeItem('saseipback_bk_jwt'); sessionStorage.removeItem('saseipback_bk_user');\n"
                + "  bkUpdateAuthUi();\n"
                + "}\n"
                + "async function bkPickDirectory() {\n"
                + "  if (window.showDirectoryPicker) {\n"
                + "    try {\n"
                + "      var handle = await window.showDirectoryPicker({ mode: 'readwrite' });\n"
                + "      window.__bkDirHandle = handle;\n"
                + "      var inp = document.getElementById('bk-directory');\n"
                + "      if (inp && handle && handle.name && !inp.value.endsWith('/' + handle.name)) inp.value = '~/' + handle.name;\n"
                + "      bkShowResult('bk-create-result', true, '📂 Directorio seleccionado: ' + handle.name + '.');\n"
                + "      return;\n"
                + "    } catch (e) { if (e && e.name === 'AbortError') return; }\n"
                + "  }\n"
                + "  var inp = document.getElementById('bk-directory'); if (inp) inp.focus();\n"
                + "  bkShowResult('bk-create-result', true, '📂 Ajuste la ruta del directorio local y presione Crear Backup (.jettraback).');\n"
                + "}\n"
                + "async function bkCreateBackupOnDisk() {\n"
                + "  if (!window.__bkToken) { bkShowResult('bk-create-result', false, '⚠️ Primero inicie sesión como ADMINISTRADOR en la sección 1.'); return; }\n"
                + "  var dir = (document.getElementById('bk-directory').value || '').trim();\n"
                + "  bkSetProgress('bk-create-progress', 20, 'Extrayendo buckets de " + safeDb + "...', 'active');\n"
                + "  try {\n"
                + "    var timer = setInterval(function(){\n"
                + "      var cur = parseInt((document.getElementById('bk-create-progress-bar')||{}).getAttribute('aria-valuenow')||'20', 10);\n"
                + "      if (cur < 85) bkSetProgress('bk-create-progress', cur + 15, 'Compactando y comprimiendo respaldo .jettraback...', 'active');\n"
                + "    }, 180);\n"
                + "    var r = await fetch('/api/v1/system/backup/save', {\n"
                + "      method: 'POST',\n"
                + "      headers: { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + window.__bkToken },\n"
                + "      body: JSON.stringify({ directory: dir })\n"
                + "    });\n"
                + "    clearInterval(timer);\n"
                + "    var d = await r.json();\n"
                + "    if (!r.ok || d.error) {\n"
                + "      bkSetProgress('bk-create-progress', 100, 'Error creando backup .jettraback', 'error');\n"
                + "      bkShowResult('bk-create-result', false, '⚠️ ' + (d.error || d.message || ('HTTP ' + r.status))); return;\n"
                + "    }\n"
                + "    if (window.__bkDirHandle && d.fileName) {\n"
                + "      try {\n"
                + "        var rawResp = await fetch('/api/v1/system/backup/download', { headers: { 'Authorization': 'Bearer ' + window.__bkToken } });\n"
                + "        var buf = await rawResp.arrayBuffer();\n"
                + "        var fh = await window.__bkDirHandle.getFileHandle(d.fileName, { create: true });\n"
                + "        var wr = await fh.createWritable(); await wr.write(buf); await wr.close();\n"
                + "      } catch (ignored) {}\n"
                + "    }\n"
                + "    bkSetProgress('bk-create-progress', 100, 'Respaldo .jettraback generado (' + d.spaceSavedPercent + '% espacio ahorrado)', 'done');\n"
                + "    bkShowResult('bk-create-result', true, '✅ Backup .jettraback creado: ' + d.fullPath + ' (' + d.totalRecords + ' registros, ' + d.sizeBytes + ' bytes vs ' + d.rawJsonBytes + ' bytes JSON — ahorro ' + d.spaceSavedPercent + '%).');\n"
                + "    bkUpdatePreview(); bkLoadDirectoryFiles();\n"
                + "  } catch (e) {\n"
                + "    bkSetProgress('bk-create-progress', 100, 'Error en respaldo', 'error');\n"
                + "    bkShowResult('bk-create-result', false, '⚠️ Error creando backup: ' + e.message);\n"
                + "  }\n"
                + "}\n"
                + "async function bkDownloadBackupFile() {\n"
                + "  if (!window.__bkToken) { bkShowResult('bk-create-result', false, '⚠️ Primero inicie sesión como ADMINISTRADOR.'); return; }\n"
                + "  bkSetProgress('bk-create-progress', 25, 'Generando archivo binario .jettraback...', 'active');\n"
                + "  try {\n"
                + "    var r = await fetch('/api/v1/system/backup/download', { headers: { 'Authorization': 'Bearer ' + window.__bkToken } });\n"
                + "    if (!r.ok) { bkSetProgress('bk-create-progress', 100, 'Error en descarga', 'error'); bkShowResult('bk-create-result', false, '⚠️ Error descargando backup: HTTP ' + r.status); return; }\n"
                + "    bkSetProgress('bk-create-progress', 75, 'Descargando paquete comprimido .jettraback...', 'active');\n"
                + "    var blob = await r.blob();\n"
                + "    var fn = r.headers.get('X-Jettraback-Filename') || ('" + safeDb + "' + bkNowStamp() + '.jettraback');\n"
                + "    var savedPct = r.headers.get('X-Jettraback-Saved-Percent') || '';\n"
                + "    var url = URL.createObjectURL(blob);\n"
                + "    var a = document.createElement('a'); a.href = url; a.download = fn; document.body.appendChild(a); a.click(); a.remove();\n"
                + "    URL.revokeObjectURL(url);\n"
                + "    bkSetProgress('bk-create-progress', 100, 'Descarga .jettraback completada', 'done');\n"
                + "    bkShowResult('bk-create-result', true, '⬇️ Backup descargado: ' + fn + ' (' + blob.size + ' bytes' + (savedPct ? ', ahorro ' + savedPct + '%' : '') + ').');\n"
                + "  } catch (e) {\n"
                + "    bkSetProgress('bk-create-progress', 100, 'Error descargando', 'error');\n"
                + "    bkShowResult('bk-create-result', false, '⚠️ Error descargando: ' + e.message);\n"
                + "  }\n"
                + "}\n"
                + "async function bkLoadDirectoryFiles() {\n"
                + "  if (!window.__bkToken) return;\n"
                + "  var dir = (document.getElementById('bk-directory').value || '').trim();\n"
                + "  var box = document.getElementById('bk-files-list'); if (!box) return;\n"
                + "  try {\n"
                + "    var r = await fetch('/api/v1/system/backup/files?directory=' + encodeURIComponent(dir), { headers: { 'Authorization': 'Bearer ' + window.__bkToken } });\n"
                + "    var d = await r.json();\n"
                + "    box.replaceChildren();\n"
                + "    var files = (d && Array.isArray(d.files)) ? d.files : [];\n"
                + "    if (files.length === 0) {\n"
                + "      var sp = document.createElement('span'); sp.className = 'bk-muted';\n"
                + "      sp.textContent = 'No hay respaldos .jettraback todavía en ' + (d.directory || dir);\n"
                + "      box.appendChild(sp); return;\n"
                + "    }\n"
                + "    files.forEach(function(f){\n"
                + "      var row = document.createElement('div'); row.className = 'bk-file-row';\n"
                + "      var nameEl = document.createElement('span'); nameEl.className = 'bk-mono'; nameEl.textContent = '📦 ' + f.fileName;\n"
                + "      var metaEl = document.createElement('span'); metaEl.className = 'bk-muted'; metaEl.textContent = f.sizeBytes + ' bytes • ' + (f.lastModified || '');\n"
                + "      row.appendChild(nameEl); row.appendChild(metaEl); box.appendChild(row);\n"
                + "    });\n"
                + "  } catch (ignored) {}\n"
                + "}\n"
                + "function bkHandleUploadFile(inp) {\n"
                + "  var info = document.getElementById('bk-upload-info');\n"
                + "  if (!inp || !inp.files || !inp.files[0]) { window.__bkUploadedBase64 = ''; window.__bkUploadedFileName = ''; return; }\n"
                + "  var file = inp.files[0];\n"
                + "  if (!file.name.toLowerCase().endsWith('.jettraback')) {\n"
                + "    window.__bkUploadedBase64 = ''; window.__bkUploadedFileName = '';\n"
                + "    bkShowResult('bk-migrate-result', false, '⚠️ Extensión inválida (' + file.name + '). Solo se permiten archivos .jettraback.');\n"
                + "    return;\n"
                + "  }\n"
                + "  bkSetProgress('bk-migrate-progress', 15, 'Leyendo y verificando cabecera JTBK0001...', 'active');\n"
                + "  var reader = new FileReader();\n"
                + "  reader.onload = function(ev) {\n"
                + "    var bytes = new Uint8Array(ev.target.result);\n"
                + "    var magic = bytes.length >= 8 ? String.fromCharCode.apply(null, bytes.subarray(0, 8)) : '';\n"
                + "    if (magic !== 'JTBK0001') {\n"
                + "      window.__bkUploadedBase64 = ''; window.__bkUploadedFileName = '';\n"
                + "      bkSetProgress('bk-migrate-progress', 100, 'Archivo .jettraback inválido', 'error');\n"
                + "      bkShowResult('bk-migrate-result', false, '⚠️ El archivo seleccionado no posee una firma .jettraback válida (JTBK0001).');\n"
                + "      return;\n"
                + "    }\n"
                + "    window.__bkUploadedBase64 = bkBytesToBase64(bytes);\n"
                + "    window.__bkUploadedFileName = file.name;\n"
                + "    bkSetProgress('bk-migrate-progress', 30, 'Archivo .jettraback verificado y listo para MIGRAR', 'active');\n"
                + "    if (info) info.textContent = '✅ Archivo .jettraback verificado: ' + file.name + ' (' + file.size + ' bytes, firma JTBK0001). Listo para presionar MIGRAR.';\n"
                + "    var mr = document.getElementById('bk-migrate-result'); if (mr) mr.style.display = 'none';\n"
                + "  };\n"
                + "  reader.readAsArrayBuffer(file);\n"
                + "}\n"
                + "function bkOpenMigrateConfirm() {\n"
                + "  if (!window.__bkToken) { bkShowResult('bk-migrate-result', false, '⚠️ Primero inicie sesión como ADMINISTRADOR en la sección 1.'); return; }\n"
                + "  if (!window.__bkUploadedBase64) { bkShowResult('bk-migrate-result', false, '⚠️ Seleccione un archivo .jettraback válido desde el disco antes de presionar MIGRAR.'); return; }\n"
                + "  var mode = document.getElementById('bk-migrate-mode').value || 'MERGE';\n"
                + "  var sum = document.getElementById('bk-confirm-migrate-summary');\n"
                + "  if (sum) sum.textContent = 'Archivo: ' + (window.__bkUploadedFileName || 'respaldo.jettraback') + ' | Modo: ' + mode + '. ¿Confirma que desea ejecutar MIGRAR sobre " + safeDb + "?';\n"
                + "  JettraFluxModal.open('" + modalId + "');\n"
                + "}\n"
                + "async function bkExecuteMigrate() {\n"
                + "  JettraFluxModal.close('" + modalId + "');\n"
                + "  var mode = document.getElementById('bk-migrate-mode').value || 'MERGE';\n"
                + "  bkSetProgress('bk-migrate-progress', 45, 'Enviando archivo .jettraback al servidor...', 'active');\n"
                + "  try {\n"
                + "    var timer = setInterval(function(){\n"
                + "      var cur = parseInt((document.getElementById('bk-migrate-progress-bar')||{}).getAttribute('aria-valuenow')||'45', 10);\n"
                + "      if (cur < 90) bkSetProgress('bk-migrate-progress', cur + 15, 'Descomprimiendo y restaurando buckets en JettraStore...', 'active');\n"
                + "    }, 180);\n"
                + "    var r = await fetch('/api/v1/system/backup/migrate', {\n"
                + "      method: 'POST',\n"
                + "      headers: { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + window.__bkToken },\n"
                + "      body: JSON.stringify({ mode: mode, fileName: window.__bkUploadedFileName, backupBase64: window.__bkUploadedBase64 })\n"
                + "    });\n"
                + "    clearInterval(timer);\n"
                + "    var d = await r.json();\n"
                + "    if (!r.ok || d.error) {\n"
                + "      bkSetProgress('bk-migrate-progress', 100, 'Error durante la migración', 'error');\n"
                + "      bkShowResult('bk-migrate-result', false, '⚠️ Error en MIGRAR: ' + (d.error || d.message || ('HTTP ' + r.status))); return;\n"
                + "    }\n"
                + "    bkSetProgress('bk-migrate-progress', 100, 'Migración completada (' + d.restoredRecords + ' registros en ' + d.restoredBuckets + ' buckets)', 'done');\n"
                + "    bkShowResult('bk-migrate-result', true, '✅ Migración completada (' + d.mode + '): ' + d.restoredRecords + ' registros restaurados en ' + d.restoredBuckets + ' buckets de ' + d.database + '.');\n"
                + "  } catch (e) {\n"
                + "    bkSetProgress('bk-migrate-progress', 100, 'Error ejecutando MIGRAR', 'error');\n"
                + "    bkShowResult('bk-migrate-result', false, '⚠️ Error ejecutando MIGRAR: ' + e.message);\n"
                + "  }\n"
                + "}\n"
                + "document.addEventListener('DOMContentLoaded', function(){ bkUpdatePreview(); bkUpdateAuthUi(); setInterval(bkUpdatePreview, 1000); if (window.__bkToken) bkLoadDirectoryFiles(); });\n";
    }

    private static String getStyles() {
        return """
                <style>
                  *, *::before, *::after { box-sizing: border-box; }
                  html, body { margin: 0; padding: 0; background: #090d16; color: #f1f5f9; font-family: 'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; }
                  .bk-screen { min-height: 100vh; padding: 1.5rem 1rem 3rem; background: radial-gradient(circle at top center, rgba(124,58,237,0.16) 0%, #090d16 55%); }
                  .bk-container { max-width: 980px; margin: 0 auto; display: flex; flex-direction: column; gap: 1rem; }
                  .bk-header { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 1rem; padding: 1.25rem 1.4rem; background: #111827; border: 1px solid #1f2937; border-radius: 14px; }
                  .bk-title { margin: 0; font-size: 1.3rem; font-weight: 800; color: #f8fafc; }
                  .bk-subtitle { margin: 0.35rem 0 0; font-size: 0.85rem; color: #94a3b8; }
                  .bk-badge { display: inline-flex; align-items: center; padding: 0.35rem 0.75rem; border-radius: 999px; background: rgba(124,58,237,0.2); border: 1px solid rgba(167,139,250,0.4); color: #ddd6fe; font-size: 0.78rem; font-weight: 700; }
                  .bk-link-btn { display: inline-flex; align-items: center; padding: 0.4rem 0.85rem; border-radius: 8px; background: #1e293b; border: 1px solid #334155; color: #e2e8f0; text-decoration: none; font-size: 0.8rem; font-weight: 600; }
                  .bk-link-btn:hover { background: #334155; }
                  .bk-card { background: #111827; border: 1px solid #1f2937; border-radius: 14px; padding: 1.25rem 1.4rem; }
                  .bk-card-title { margin: 0 0 0.5rem; font-size: 1.02rem; font-weight: 700; color: #f8fafc; }
                  .bk-card-header-row { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 0.5rem; margin-bottom: 0.65rem; }
                  .bk-status-pill { font-size: 0.78rem; padding: 0.25rem 0.65rem; border-radius: 999px; border: 1px solid #f59e0b; color: #fcd34d; background: rgba(15,23,42,0.8); }
                  .bk-auth-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(210px, 1fr)); gap: 0.75rem; align-items: end; }
                  .bk-grid-2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); gap: 0.85rem; margin-top: 0.65rem; }
                  .bk-field { display: flex; flex-direction: column; gap: 0.3rem; }
                  .bk-label { font-size: 0.8rem; font-weight: 600; color: #cbd5e1; }
                  .bk-input { width: 100%; padding: 0.6rem 0.78rem; border-radius: 9px; border: 1px solid #334155; background: #0f172a; color: #f8fafc; font-size: 0.88rem; }
                  .bk-input:focus { outline: none; border-color: #8b5cf6; box-shadow: 0 0 0 3px rgba(139,92,246,0.22); }
                  select, select option { background: #0f172a; color: #f8fafc; }
                  .bk-row-wrap { display: flex; flex-wrap: wrap; gap: 0.55rem; align-items: center; }
                  .bk-btn { display: inline-flex; align-items: center; justify-content: center; gap: 0.35rem; padding: 0.62rem 1rem; border-radius: 9px; border: 1px solid transparent; font-size: 0.85rem; font-weight: 700; cursor: pointer; }
                  .bk-btn-primary { background: linear-gradient(135deg, #6366f1 0%, #7c3aed 100%); color: #fff; }
                  .bk-btn-primary:hover { filter: brightness(1.08); }
                  .bk-btn-secondary { background: #1e293b; border-color: #334155; color: #e2e8f0; }
                  .bk-btn-secondary:hover { background: #334155; }
                  .bk-btn-danger { background: linear-gradient(135deg, #dc2626 0%, #b91c1c 100%); color: #fff; min-width: 150px; }
                  .bk-btn-danger:hover { filter: brightness(1.08); }
                  .bk-muted { font-size: 0.82rem; color: #94a3b8; }
                  .bk-mono { font-family: 'JetBrains Mono', ui-monospace, monospace; font-size: 0.8rem; color: #c4b5fd; }
                  .bk-mono-hint { display: inline-block; margin-top: 0.45rem; font-family: 'JetBrains Mono', ui-monospace, monospace; font-size: 0.8rem; color: #a78bfa; background: rgba(124,58,237,0.12); padding: 0.25rem 0.6rem; border-radius: 6px; border: 1px solid rgba(139,92,246,0.3); }
                  .bk-progress-wrap { margin-top: 0.8rem; padding: 0.7rem 0.85rem; border-radius: 10px; background: #0f172a; border: 1px solid #334155; }
                  .bk-progress-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 0.45rem; gap: 0.5rem; }
                  .bk-progress-label { font-size: 0.8rem; font-weight: 600; color: #e2e8f0; }
                  .bk-progress-pct { font-family: ui-monospace, monospace; font-size: 0.8rem; font-weight: 700; color: #a78bfa; }
                  .bk-progress-track { width: 100%; height: 11px; border-radius: 999px; background: #1e293b; overflow: hidden; }
                  .bk-progress-fill { height: 100%; border-radius: 999px; transition: width 0.25s ease; background: linear-gradient(90deg, #6366f1, #8b5cf6); }
                  .bk-result-box { margin-top: 0.75rem; padding: 0.7rem 0.9rem; border-radius: 9px; border: 1px solid #334155; font-size: 0.84rem; font-weight: 600; word-break: break-word; }
                  .bk-files-box { margin-top: 0.35rem; padding: 0.75rem; border-radius: 9px; border: 1px dashed #334155; background: #0f172a; display: flex; flex-direction: column; gap: 0.45rem; }
                  .bk-file-row { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 0.5rem; padding: 0.45rem 0.6rem; border-radius: 7px; background: #111827; border: 1px solid #1f2937; }
                  .bk-upload-preview { margin-top: 0.65rem; padding: 0.65rem 0.8rem; border-radius: 8px; border: 1px solid #334155; background: #0f172a; font-size: 0.83rem; color: #cbd5e1; }
                  .bk-alert { margin-bottom: 0.65rem; padding: 0.65rem 0.85rem; border-radius: 9px; background: rgba(245,158,11,0.12); border: 1px solid rgba(245,158,11,0.4); color: #fde68a; font-size: 0.82rem; }
                </style>
                """;
    }
}
