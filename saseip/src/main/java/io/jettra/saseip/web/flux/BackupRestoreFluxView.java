package io.jettra.saseip.web.flux;

import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.sync.JettraPageSincronized;
import io.jettra.flux.sync.SyncType;
import io.jettra.flux.widgets.Alert;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Card;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Form;
import io.jettra.flux.widgets.Header;
import io.jettra.flux.widgets.InputHidden;
import io.jettra.flux.widgets.JettraFluxModal;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.Paragraph;
import io.jettra.flux.widgets.RawScript;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;
import io.jettra.saseip.web.i18n.SaseipMessages;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Vista 100% JettraFlux para Backup compacto ({@code .jettraback}) y Restore / Migración
 * de la base de datos JettraStore ({@code saseip_lsema_db}), con barras de progreso en tiempo real.
 */
@JettraPageSincronized(SyncType.ALL)
public final class BackupRestoreFluxView {

    private BackupRestoreFluxView() {
    }

    public static Widget buildBackupRestore(Map<String, Object> backupPreview, boolean canRestore) {
        Widget kpiGrid = buildKpiGrid(backupPreview);
        Widget exportCard = buildExportCard(backupPreview);
        Widget restoreCard = buildRestoreCard("/backup/restaurar", canRestore);
        Widget confirmModal = buildConfirmModal();
        Widget script = RawScript.of(buildClientScript("/api/restore/migrar"));

        return Column.of(kpiGrid, exportCard, restoreCard, confirmModal, script)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column; gap: 0.75rem;"));
    }

    /**
     * Vista dedicada para {@code /restore}: buscar respaldo {@code .jettraback} del disco,
     * subirlo y ejecutar la migración con el botón {@code MIGRAR} y barra de progreso.
     */
    public static Widget buildRestoreView(Map<String, Object> backupPreview, boolean canRestore) {
        Widget kpiGrid = buildKpiGrid(backupPreview);
        Widget restoreCard = buildRestoreCard("/restore/migrar", canRestore);
        Widget confirmModal = buildConfirmModal();
        Widget script = RawScript.of(buildClientScript("/api/restore/migrar"));

        return Column.of(kpiGrid, restoreCard, confirmModal, script)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column; gap: 0.75rem;"));
    }

    private static Widget buildKpiGrid(Map<String, Object> backupPreview) {
        String dbName = backupPreview != null && backupPreview.get("database") != null
                ? String.valueOf(backupPreview.get("database")) : "saseip_lsema_db";
        Object bucketCountObj = backupPreview != null ? backupPreview.getOrDefault("bucketCount", 0) : 0;
        Object totalRecordsObj = backupPreview != null ? backupPreview.getOrDefault("totalRecords", 0) : 0;
        String exportedAt = backupPreview != null && backupPreview.get("exportedAt") != null
                ? String.valueOf(backupPreview.get("exportedAt")) : "—";

        return Div.of(
                kpiCard(SaseipMessages.get("backup.kpi.db"), dbName, SaseipMessages.get("backup.kpi.db.sub"), "var(--primary)"),
                kpiCard(SaseipMessages.get("backup.kpi.buckets"), String.valueOf(bucketCountObj), SaseipMessages.get("backup.kpi.buckets.sub"), "var(--text-main)"),
                kpiCard(SaseipMessages.get("backup.kpi.records"), String.valueOf(totalRecordsObj), SaseipMessages.format("backup.kpi.records.sub", exportedAt), "var(--success)")
        ).modifier(new Modifier().cssClass("kpi-grid"));
    }

    private static Widget buildExportCard(Map<String, Object> backupPreview) {
        TextInput dirInput = TextInput.builder()
                .id("backup-target-directory")
                .name("directory")
                .placeholder("~/saseip-backups")
                .value("~/saseip-backups")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 240px; flex: 1 1 240px;"))
                .build();

        Button saveDirBtn = SaseipFluxUi.submitButton(SaseipMessages.get("backup.dir.btn"), "app-btn-primary");
        saveDirBtn.id("btn-save-backup-dir");

        Form saveDirForm = Form.of(
                SaseipFluxUi.field(SaseipMessages.get("backup.dir.label"),
                        Row.of(dirInput, saveDirBtn).modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.5rem;")))
        ).action("/backup/guardar-directorio").method("POST");
        saveDirForm.id("saseip-backup-dir-form");
        saveDirForm.modifier(new Modifier().attribute("onsubmit", "return saseipCreateBackupWithProgress(event)"));

        Button downloadBtn = Button.of(SaseipMessages.get("backup.btn.download"));
        downloadBtn.id("btn-download-backup");
        downloadBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "saseipDownloadJettrabackWithProgress()")
                .cssClass("app-btn-primary"));

        Widget refreshBtn = SaseipFluxUi.linkButton(
                "/backup",
                SaseipMessages.get("backup.btn.refresh"),
                "app-btn-secondary",
                false);

        Row exportActions = Row.of(downloadBtn, refreshBtn);
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.5rem; margin-bottom: 0.75rem;"));

        Widget backupProgress = buildProgressBar("backup-progress", "Preparando generación de archivo .jettraback...");

        Div backupFeedback = Div.of(Text.of(""));
        backupFeedback.id("backup-action-feedback");
        backupFeedback.modifier(new Modifier().style(
                "display: none; margin: 0.6rem 0; padding: 0.65rem 0.85rem; border-radius: 8px; "
                        + "border: 1px solid var(--border-subtle); font-size: 0.84rem; font-weight: 600;"));

        List<List<Widget>> bucketRows = new ArrayList<>();
        if (backupPreview != null && backupPreview.get("countsByBucket") instanceof Map<?, ?> counts) {
            for (Map.Entry<?, ?> entry : counts.entrySet()) {
                String bName = String.valueOf(entry.getKey());
                int cnt = entry.getValue() instanceof Number n ? n.intValue() : 0;
                bucketRows.add(List.of(
                        SaseipFluxUi.monoBold(bName),
                        SaseipFluxUi.pill(cnt + " registros", cnt > 0 ? "pill-success" : "pill-primary")
                ));
            }
        }

        Widget bucketsTable = SaseipFluxUi.datatable(
                "backup-buckets-table",
                List.of(SaseipMessages.get("backup.col.bucket"), SaseipMessages.get("backup.col.count")),
                bucketRows,
                SaseipMessages.get("backup.empty"));

        return SaseipFluxUi.cardWithStyle(
                "margin-bottom: 1rem;",
                SaseipFluxUi.sectionTitle(SaseipMessages.get("backup.export.title")),
                SaseipFluxUi.sectionSub(SaseipMessages.get("backup.export.sub")),
                saveDirForm,
                exportActions,
                backupProgress,
                backupFeedback,
                bucketsTable
        );
    }

    private static Widget buildRestoreCard(String formAction, boolean canRestore) {
        JettraFluxSelect modeSelect = SaseipFluxUi.select("restore-mode", "mode")
                .addOption("MERGE", SaseipMessages.get("backup.mode.merge"), true)
                .addOption("REPLACE", SaseipMessages.get("backup.mode.replace"), false);

        TextInput fileInput = TextInput.builder()
                .id("restore-file-input")
                .name("backupFile")
                .inputType("file")
                .attribute("accept", ".jettraback")
                .modifier(new Modifier().cssClass("app-input").attribute("onchange", "saseipLoadJettrabackFile(this)"))
                .build();

        Div fileStatus = Div.of(Span.of(SaseipMessages.get("backup.restore.file_hint")));
        fileStatus.id("restore-file-status");
        fileStatus.modifier(new Modifier().cssClass("muted-xs").style("margin-top: 0.25rem;"));

        InputHidden hiddenFileName = InputHidden.of("fileName", "");
        hiddenFileName.id("restore-file-name");
        InputHidden hiddenBase64 = InputHidden.of("backupBase64", "");
        hiddenBase64.id("restore-file-base64");

        Button openConfirmBtn = Button.of(SaseipMessages.get("backup.btn.restore"));
        openConfirmBtn.id("btn-open-restore-confirm");
        openConfirmBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "saseipOpenRestoreConfirm()")
                .cssClass(canRestore ? "app-btn-danger" : "app-btn-secondary"));
        if (!canRestore) {
            openConfirmBtn.modifier(new Modifier()
                    .attribute("type", "button")
                    .attribute("disabled", "disabled")
                    .cssClass("app-btn-secondary"));
        }

        Div restoreGrid = Div.of(
                SaseipFluxUi.field(SaseipMessages.get("backup.restore.file_label"), Column.of(fileInput, fileStatus)),
                SaseipFluxUi.field(SaseipMessages.get("backup.restore.mode_label"), modeSelect)
        );
        restoreGrid.modifier(new Modifier().cssClass("saseip-grid-2"));

        Widget restoreProgress = buildProgressBar("restore-progress", "Preparando migración desde .jettraback...");

        Div restoreFeedback = Div.of(Text.of(""));
        restoreFeedback.id("restore-action-feedback");
        restoreFeedback.modifier(new Modifier().style(
                "display: none; margin-top: 0.65rem; padding: 0.65rem 0.85rem; border-radius: 8px; "
                        + "border: 1px solid var(--border-subtle); font-size: 0.84rem; font-weight: 600;"));

        Form restoreForm = Form.of(
                hiddenFileName,
                hiddenBase64,
                restoreGrid,
                Row.of(openConfirmBtn).modifier(new Modifier().style("display: flex; justify-content: flex-end; margin-top: 0.5rem;"))
        ).action(formAction).method("POST");
        restoreForm.id("saseip-restore-form");

        return SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(SaseipMessages.get("backup.restore.title")),
                SaseipFluxUi.sectionSub(SaseipMessages.get("backup.restore.sub")),
                SaseipFluxUi.infoAlert(SaseipMessages.get("backup.restore.warning")),
                restoreForm,
                restoreProgress,
                restoreFeedback
        );
    }

    private static Widget buildProgressBar(String prefix, String initialLabel) {
        Span label = Span.of(initialLabel);
        label.id(prefix + "-label");
        label.modifier(new Modifier().style("font-size: 0.8rem; font-weight: 600; color: var(--text-main);"));

        Span pct = Span.of("0%");
        pct.id(prefix + "-pct");
        pct.modifier(new Modifier().cssClass("mono").style("font-size: 0.8rem; font-weight: 700; color: var(--primary);"));

        Div header = Div.of(label, pct);
        header.modifier(new Modifier().style("display: flex; align-items: center; justify-content: space-between; margin-bottom: 0.4rem; gap: 0.5rem;"));

        Div fill = Div.of();
        fill.id(prefix + "-bar");
        fill.modifier(new Modifier()
                .attribute("role", "progressbar")
                .attribute("aria-valuemin", "0")
                .attribute("aria-valuemax", "100")
                .attribute("aria-valuenow", "0")
                .style("width: 0%; height: 100%; border-radius: 999px; transition: width 0.25s ease; background: linear-gradient(90deg, #6366f1, #8b5cf6);"));

        Div track = Div.of(fill);
        track.modifier(new Modifier().style("width: 100%; height: 11px; border-radius: 999px; background: var(--border-subtle); overflow: hidden;"));

        Div box = Div.of(header, track);
        box.id(prefix + "-box");
        box.modifier(new Modifier().style(
                "display: none; margin: 0.7rem 0; padding: 0.65rem 0.85rem; border-radius: 10px; "
                        + "background: var(--bg-subtle); border: 1px solid var(--border-subtle);"));
        return box;
    }

    private static Widget buildConfirmModal() {
        String modalId = "confirm-restore-modal";
        Text summaryText = Text.of(SaseipMessages.get("backup.confirm.msg"));
        summaryText.id("restore-confirm-summary");

        Button btnCancel = Button.of(SaseipMessages.get("common.btn.cancel"));
        btnCancel.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "JettraFluxModal.close('" + modalId + "')")
                .cssClass("app-btn-secondary"));
        Button btnConfirm = Button.of(SaseipMessages.get("backup.confirm.yes"));
        btnConfirm.id("btn-confirm-restore-submit");
        btnConfirm.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "saseipExecuteMigrateWithProgress()")
                .cssClass("app-btn-danger"));

        return JettraFluxModal.of(modalId)
                .header(SaseipFluxUi.modalHeader("⚠️", modalId,
                        "restore-modal-title", "restore-modal-badge", "restore-modal-sub",
                        SaseipMessages.get("backup.confirm.title"),
                        "Confirmación",
                        SaseipMessages.get("backup.confirm.sub"),
                        true))
                .maxWidth("520px")
                .borderColor("rgba(239, 68, 68, 0.55)")
                .glowColor("rgba(239, 68, 68, 0.2)")
                .closeOnClickOutside(false)
                .closeOnEsc(false)
                .open(false)
                .addBody(Div.of(
                        Alert.of(summaryText).severity("danger").modifier(new Modifier().cssClass("alert-error")),
                        Row.of(btnCancel, btnConfirm).modifier(new Modifier().style("display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 1rem;"))
                ));
    }

    private static String buildClientScript(String migrateApiUrl) {
        return "function saseipSetProgress(prefix, pct, text, state) {\n"
                + "  var box = document.getElementById(prefix + '-box');\n"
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
                + "function saseipShowBkFeedback(elId, ok, msg) {\n"
                + "  var el = document.getElementById(elId);\n"
                + "  if (!el) return;\n"
                + "  el.textContent = msg;\n"
                + "  el.style.display = 'block';\n"
                + "  el.style.borderColor = ok ? 'rgba(16,185,129,0.55)' : 'rgba(239,68,68,0.55)';\n"
                + "  el.style.background = ok ? 'rgba(16,185,129,0.12)' : 'rgba(239,68,68,0.12)';\n"
                + "  el.style.color = ok ? 'var(--success)' : '#ef4444';\n"
                + "}\n"
                + "function saseipBytesToBase64(uint8) {\n"
                + "  var chunks = []; var step = 0x8000;\n"
                + "  for (var i = 0; i < uint8.length; i += step) {\n"
                + "    chunks.push(String.fromCharCode.apply(null, uint8.subarray(i, i + step)));\n"
                + "  }\n"
                + "  return btoa(chunks.join(''));\n"
                + "}\n"
                + "async function saseipCreateBackupWithProgress(ev) {\n"
                + "  if (ev) ev.preventDefault();\n"
                + "  var dirEl = document.getElementById('backup-target-directory');\n"
                + "  var dir = dirEl ? dirEl.value.trim() : '~/saseip-backups';\n"
                + "  saseipSetProgress('backup-progress', 20, 'Extrayendo colecciones de JettraStore...', 'active');\n"
                + "  var timer = setInterval(function(){\n"
                + "    var cur = parseInt((document.getElementById('backup-progress-bar')||{}).getAttribute('aria-valuenow')||'20', 10);\n"
                + "    if (cur < 85) saseipSetProgress('backup-progress', cur + 15, 'Compactando y comprimiendo respaldo .jettraback...', 'active');\n"
                + "  }, 180);\n"
                + "  try {\n"
                + "    var r = await fetch('/api/backup/guardar-directorio', {\n"
                + "      method: 'POST',\n"
                + "      headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },\n"
                + "      body: JSON.stringify({ directory: dir })\n"
                + "    });\n"
                + "    clearInterval(timer);\n"
                + "    var d = await r.json();\n"
                + "    if (!r.ok || d.error) {\n"
                + "      saseipSetProgress('backup-progress', 100, 'Error creando backup .jettraback', 'error');\n"
                + "      saseipShowBkFeedback('backup-action-feedback', false, '⚠️ ' + (d.error || ('HTTP ' + r.status)));\n"
                + "      return false;\n"
                + "    }\n"
                + "    saseipSetProgress('backup-progress', 100, 'Respaldo .jettraback creado (' + (d.spaceSavedPercent || 0) + '% espacio ahorrado)', 'done');\n"
                + "    saseipShowBkFeedback('backup-action-feedback', true, '✅ Respaldo .jettraback guardado: ' + d.fullPath + ' (' + d.totalRecords + ' registros, ' + d.sizeBytes + ' bytes vs ' + d.rawJsonBytes + ' bytes JSON — ahorro ' + d.spaceSavedPercent + '%).');\n"
                + "  } catch (e) {\n"
                + "    clearInterval(timer);\n"
                + "    saseipSetProgress('backup-progress', 100, 'Error de conexión', 'error');\n"
                + "    saseipShowBkFeedback('backup-action-feedback', false, '⚠️ Error creando backup: ' + e.message);\n"
                + "  }\n"
                + "  return false;\n"
                + "}\n"
                + "async function saseipDownloadJettrabackWithProgress() {\n"
                + "  saseipSetProgress('backup-progress', 25, 'Generando paquete compacto .jettraback...', 'active');\n"
                + "  try {\n"
                + "    var r = await fetch('/backup/descargar');\n"
                + "    if (!r.ok) {\n"
                + "      saseipSetProgress('backup-progress', 100, 'Error en descarga', 'error');\n"
                + "      saseipShowBkFeedback('backup-action-feedback', false, '⚠️ Error descargando backup: HTTP ' + r.status);\n"
                + "      return;\n"
                + "    }\n"
                + "    saseipSetProgress('backup-progress', 75, 'Descargando archivo .jettraback...', 'active');\n"
                + "    var blob = await r.blob();\n"
                + "    var cd = r.headers.get('Content-Disposition') || '';\n"
                + "    var m = cd.match(/filename=\"([^\"]+)\"/);\n"
                + "    var fn = (m && m[1]) ? m[1] : 'saseip_lsema_db.jettraback';\n"
                + "    var savedPct = r.headers.get('X-Jettraback-Saved-Percent') || '';\n"
                + "    var url = URL.createObjectURL(blob);\n"
                + "    var a = document.createElement('a'); a.href = url; a.download = fn; document.body.appendChild(a); a.click(); a.remove();\n"
                + "    URL.revokeObjectURL(url);\n"
                + "    saseipSetProgress('backup-progress', 100, 'Descarga .jettraback completada', 'done');\n"
                + "    saseipShowBkFeedback('backup-action-feedback', true, '⬇️ Backup descargado: ' + fn + ' (' + blob.size + ' bytes' + (savedPct ? ', ahorro ' + savedPct + '%' : '') + ').');\n"
                + "  } catch (e) {\n"
                + "    saseipSetProgress('backup-progress', 100, 'Error descargando', 'error');\n"
                + "    saseipShowBkFeedback('backup-action-feedback', false, '⚠️ Error descargando: ' + e.message);\n"
                + "  }\n"
                + "}\n"
                + "function saseipLoadJettrabackFile(input) {\n"
                + "  var statusEl = document.getElementById('restore-file-status');\n"
                + "  var fnEl = document.getElementById('restore-file-name');\n"
                + "  var b64El = document.getElementById('restore-file-base64');\n"
                + "  if (!input || !input.files || !input.files[0]) { if (fnEl) fnEl.value=''; if (b64El) b64El.value=''; return; }\n"
                + "  var file = input.files[0];\n"
                + "  if (!file.name.toLowerCase().endsWith('.jettraback')) {\n"
                + "    if (fnEl) fnEl.value=''; if (b64El) b64El.value='';\n"
                + "    saseipSetProgress('restore-progress', 100, 'Extensión inválida', 'error');\n"
                + "    if (statusEl) statusEl.textContent = '⚠️ Solo se permiten archivos con extensión .jettraback.';\n"
                + "    return;\n"
                + "  }\n"
                + "  saseipSetProgress('restore-progress', 15, 'Leyendo y verificando firma .jettraback (JTBK0001)...', 'active');\n"
                + "  var reader = new FileReader();\n"
                + "  reader.onload = function(e) {\n"
                + "    var bytes = new Uint8Array(e.target.result);\n"
                + "    var magic = bytes.length >= 8 ? String.fromCharCode.apply(null, bytes.subarray(0, 8)) : '';\n"
                + "    if (magic !== 'JTBK0001') {\n"
                + "      if (fnEl) fnEl.value=''; if (b64El) b64El.value='';\n"
                + "      saseipSetProgress('restore-progress', 100, 'Firma .jettraback inválida', 'error');\n"
                + "      if (statusEl) statusEl.textContent = '⚠️ El archivo no es un respaldo .jettraback válido (falta cabecera JTBK0001).';\n"
                + "      return;\n"
                + "    }\n"
                + "    if (fnEl) fnEl.value = file.name;\n"
                + "    if (b64El) b64El.value = saseipBytesToBase64(bytes);\n"
                + "    saseipSetProgress('restore-progress', 30, 'Archivo .jettraback verificado y listo para MIGRAR', 'active');\n"
                + "    if (statusEl) statusEl.textContent = '✅ Archivo .jettraback verificado: ' + file.name + ' (' + file.size + ' bytes, firma JTBK0001).';\n"
                + "  };\n"
                + "  reader.readAsArrayBuffer(file);\n"
                + "}\n"
                + "function saseipOpenRestoreConfirm() {\n"
                + "  var b64El = document.getElementById('restore-file-base64');\n"
                + "  var fnEl = document.getElementById('restore-file-name');\n"
                + "  var modeSel = document.getElementById('restore-mode');\n"
                + "  var sumEl = document.getElementById('restore-confirm-summary');\n"
                + "  if (!b64El || !b64El.value.trim()) {\n"
                + "    var statusEl = document.getElementById('restore-file-status');\n"
                + "    if (statusEl) statusEl.textContent = '⚠️ Seleccione un archivo .jettraback válido antes de presionar MIGRAR.';\n"
                + "    return;\n"
                + "  }\n"
                + "  var mode = modeSel ? modeSel.value : 'MERGE';\n"
                + "  var fn = fnEl ? fnEl.value : 'respaldo.jettraback';\n"
                + "  if (sumEl) sumEl.textContent = 'Se migrará el archivo ' + fn + ' en modo ' + mode + '. ¿Desea continuar?';\n"
                + "  if (window.JettraFluxModal) JettraFluxModal.open('confirm-restore-modal');\n"
                + "}\n"
                + "async function saseipExecuteMigrateWithProgress() {\n"
                + "  if (window.JettraFluxModal) JettraFluxModal.close('confirm-restore-modal');\n"
                + "  var fnEl = document.getElementById('restore-file-name');\n"
                + "  var b64El = document.getElementById('restore-file-base64');\n"
                + "  var modeSel = document.getElementById('restore-mode');\n"
                + "  var mode = modeSel ? modeSel.value : 'MERGE';\n"
                + "  var fn = fnEl ? fnEl.value : '';\n"
                + "  var b64 = b64El ? b64El.value : '';\n"
                + "  saseipSetProgress('restore-progress', 45, 'Subiendo archivo .jettraback al servidor...', 'active');\n"
                + "  var timer = setInterval(function(){\n"
                + "    var cur = parseInt((document.getElementById('restore-progress-bar')||{}).getAttribute('aria-valuenow')||'45', 10);\n"
                + "    if (cur < 90) saseipSetProgress('restore-progress', cur + 15, 'Descomprimiendo y migrando buckets en JettraStore...', 'active');\n"
                + "  }, 180);\n"
                + "  try {\n"
                + "    var r = await fetch('" + migrateApiUrl + "', {\n"
                + "      method: 'POST',\n"
                + "      headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },\n"
                + "      body: JSON.stringify({ mode: mode, fileName: fn, backupBase64: b64 })\n"
                + "    });\n"
                + "    clearInterval(timer);\n"
                + "    var d = await r.json();\n"
                + "    if (!r.ok || d.error) {\n"
                + "      saseipSetProgress('restore-progress', 100, 'Error en migración .jettraback', 'error');\n"
                + "      saseipShowBkFeedback('restore-action-feedback', false, '⚠️ ' + (d.error || ('HTTP ' + r.status)));\n"
                + "      return;\n"
                + "    }\n"
                + "    saseipSetProgress('restore-progress', 100, 'Migración completada (' + (d.restoredRecords || 0) + ' registros en ' + (d.restoredBuckets || 0) + ' buckets)', 'done');\n"
                + "    saseipShowBkFeedback('restore-action-feedback', true, '✅ Migración completada en modo ' + d.mode + ': ' + d.restoredRecords + ' registros restaurados en ' + d.restoredBuckets + ' buckets.');\n"
                + "  } catch (e) {\n"
                + "    clearInterval(timer);\n"
                + "    saseipSetProgress('restore-progress', 100, 'Error en migración', 'error');\n"
                + "    saseipShowBkFeedback('restore-action-feedback', false, '⚠️ Error ejecutando MIGRAR: ' + e.message);\n"
                + "  }\n"
                + "}\n";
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
