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
import io.jettra.flux.widgets.JettraFluxModal;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.Paragraph;
import io.jettra.flux.widgets.RawScript;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextArea;
import io.jettra.flux.widgets.TextInput;
import io.jettra.saseip.web.i18n.SaseipMessages;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Vista 100% JettraFlux para Backup (exportación JSON completa) y Restore
 * (restauración en modo MERGE o REPLACE) de la base de datos JettraStore ({@code saseip_lsema_db}) — RF-27.
 */
@JettraPageSincronized(SyncType.ALL)
public final class BackupRestoreFluxView {

    private BackupRestoreFluxView() {
    }

    @SuppressWarnings("unchecked")
    public static Widget buildBackupRestore(Map<String, Object> backupPreview, boolean canRestore) {
        String dbName = backupPreview != null && backupPreview.get("database") != null
                ? String.valueOf(backupPreview.get("database")) : "saseip_lsema_db";
        Object bucketCountObj = backupPreview != null ? backupPreview.getOrDefault("bucketCount", 0) : 0;
        Object totalRecordsObj = backupPreview != null ? backupPreview.getOrDefault("totalRecords", 0) : 0;
        String exportedAt = backupPreview != null && backupPreview.get("exportedAt") != null
                ? String.valueOf(backupPreview.get("exportedAt")) : "—";

        // ---- KPIs de la base de datos ----
        Widget kpiGrid = Div.of(
                kpiCard(SaseipMessages.get("backup.kpi.db"), dbName, SaseipMessages.get("backup.kpi.db.sub"), "var(--primary)"),
                kpiCard(SaseipMessages.get("backup.kpi.buckets"), String.valueOf(bucketCountObj), SaseipMessages.get("backup.kpi.buckets.sub"), "var(--text-main)"),
                kpiCard(SaseipMessages.get("backup.kpi.records"), String.valueOf(totalRecordsObj), SaseipMessages.format("backup.kpi.records.sub", exportedAt), "var(--success)")
        ).modifier(new Modifier().cssClass("kpi-grid"));

        // ---- Tarjeta 1: Exportar / Guardar Backup en Directorio y Descargar ----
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

        Widget downloadBtn = SaseipFluxUi.linkButton(
                "/backup/descargar",
                SaseipMessages.get("backup.btn.download"),
                "app-btn-primary",
                false);
        downloadBtn.modifier(new Modifier().attribute("id", "btn-download-backup"));

        Widget refreshBtn = SaseipFluxUi.linkButton(
                "/backup",
                SaseipMessages.get("backup.btn.refresh"),
                "app-btn-secondary",
                false);

        Row exportActions = Row.of(downloadBtn, refreshBtn);
        exportActions.modifier(new Modifier().cssClass("input-row").style("flex-wrap: wrap; gap: 0.5rem; margin-bottom: 0.85rem;"));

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

        Widget exportCard = SaseipFluxUi.cardWithStyle(
                "margin-bottom: 1rem;",
                SaseipFluxUi.sectionTitle(SaseipMessages.get("backup.export.title")),
                SaseipFluxUi.sectionSub(SaseipMessages.get("backup.export.sub")),
                saveDirForm,
                exportActions,
                bucketsTable
        );

        // ---- Tarjeta 2: Restaurar Base de Datos (Restore) ----
        JettraFluxSelect modeSelect = SaseipFluxUi.select("restore-mode", "mode")
                .addOption("MERGE", SaseipMessages.get("backup.mode.merge"), true)
                .addOption("REPLACE", SaseipMessages.get("backup.mode.replace"), false);

        TextInput fileInput = TextInput.builder()
                .id("restore-file-input")
                .name("backupFile")
                .inputType("file")
                .attribute("accept", ".json,application/json")
                .modifier(new Modifier().cssClass("app-input").attribute("onchange", "saseipLoadBackupFile(this)"))
                .build();

        Div fileStatus = Div.of(Span.of(SaseipMessages.get("backup.restore.file_hint")));
        fileStatus.id("restore-file-status");
        fileStatus.modifier(new Modifier().cssClass("muted-xs").style("margin-top: 0.25rem;"));

        TextArea jsonArea = TextArea.of("backupJson")
                .rows(8)
                .placeholder(SaseipMessages.get("backup.restore.json_placeholder"));
        jsonArea.id("restore-json-payload");
        jsonArea.modifier(new Modifier().cssClass("app-input mono").style("width: 100%; font-size: 0.78rem;"));

        Button openConfirmBtn = Button.of(SaseipMessages.get("backup.btn.restore"));
        openConfirmBtn.id("btn-open-restore-confirm");
        openConfirmBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "saseipOpenRestoreConfirm()")
                .cssClass("app-btn-danger"));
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

        Form restoreForm = Form.of(
                restoreGrid,
                SaseipFluxUi.field(SaseipMessages.get("backup.restore.json_label"), jsonArea),
                Row.of(openConfirmBtn).modifier(new Modifier().style("display: flex; justify-content: flex-end; margin-top: 0.5rem;"))
        ).action("/backup/restaurar").method("POST");
        restoreForm.id("saseip-restore-form");

        Widget restoreCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(SaseipMessages.get("backup.restore.title")),
                SaseipFluxUi.sectionSub(SaseipMessages.get("backup.restore.sub")),
                SaseipFluxUi.infoAlert(SaseipMessages.get("backup.restore.warning")),
                restoreForm
        );

        // ---- Diálogo Modal Estricto JettraFlux de Confirmación de Restore ----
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
                .attribute("onclick", "saseipSubmitRestoreForm()")
                .cssClass("app-btn-danger"));

        JettraFluxModal confirmModal = JettraFluxModal.of(modalId)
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

        RawScript script = RawScript.of("""
                function saseipLoadBackupFile(input) {
                  var statusEl = document.getElementById('restore-file-status');
                  var area = document.getElementById('restore-json-payload');
                  if (!input || !input.files || !input.files[0]) return;
                  var file = input.files[0];
                  var reader = new FileReader();
                  reader.onload = function(e) {
                    var txt = String(e.target.result || '');
                    if (area) area.value = txt;
                    try {
                      var parsed = JSON.parse(txt);
                      var bCount = parsed && parsed.buckets ? Object.keys(parsed.buckets).length : 0;
                      var total = parsed && typeof parsed.totalRecords === 'number' ? parsed.totalRecords : '?';
                      if (statusEl) statusEl.textContent = '✅ Archivo cargado: ' + file.name + ' (' + bCount + ' buckets, ' + total + ' registros)';
                    } catch (err) {
                      if (statusEl) statusEl.textContent = '⚠️ El archivo seleccionado no es un JSON válido.';
                    }
                  };
                  reader.readAsText(file, 'UTF-8');
                }
                function saseipOpenRestoreConfirm() {
                  var area = document.getElementById('restore-json-payload');
                  var modeSel = document.getElementById('restore-mode');
                  var sumEl = document.getElementById('restore-confirm-summary');
                  var raw = area ? area.value.trim() : '';
                  if (!raw) {
                    var statusEl = document.getElementById('restore-file-status');
                    if (statusEl) statusEl.textContent = '⚠️ Seleccione un archivo .json o pegue el contenido del respaldo antes de restaurar.';
                    return;
                  }
                  var mode = modeSel ? modeSel.value : 'MERGE';
                  try {
                    var parsed = JSON.parse(raw);
                    var bCount = parsed && parsed.buckets ? Object.keys(parsed.buckets).length : 0;
                    if (sumEl) sumEl.textContent = 'Se restaurarán ' + bCount + ' bucket(s) en modo ' + mode + '. ¿Desea continuar?';
                  } catch (err) {
                    if (sumEl) sumEl.textContent = 'El texto ingresado no parece un JSON válido. Verifique el archivo antes de continuar.';
                  }
                  if (window.JettraFluxModal) JettraFluxModal.open('confirm-restore-modal');
                }
                function saseipSubmitRestoreForm() {
                  if (window.JettraFluxModal) JettraFluxModal.close('confirm-restore-modal');
                  var f = document.getElementById('saseip-restore-form');
                  if (f) f.submit();
                }
                """);

        return Column.of(kpiGrid, exportCard, restoreCard, confirmModal, script)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column; gap: 0.75rem;"));
    }

    /**
     * Vista dedicada para {@code /restore} (RF-32 ACCION-0): buscar respaldo del disco,
     * subirlo y ejecutar la migración con el botón {@code MIGRAR} bajo control de permisos del rol seleccionado.
     */
    public static Widget buildRestoreView(Map<String, Object> backupPreview, boolean canRestore) {
        String dbName = backupPreview != null && backupPreview.get("database") != null
                ? String.valueOf(backupPreview.get("database")) : "saseip_lsema_db";
        Object bucketCountObj = backupPreview != null ? backupPreview.getOrDefault("bucketCount", 0) : 0;
        Object totalRecordsObj = backupPreview != null ? backupPreview.getOrDefault("totalRecords", 0) : 0;
        String exportedAt = backupPreview != null && backupPreview.get("exportedAt") != null
                ? String.valueOf(backupPreview.get("exportedAt")) : "—";

        Widget kpiGrid = Div.of(
                kpiCard(SaseipMessages.get("backup.kpi.db"), dbName, SaseipMessages.get("backup.kpi.db.sub"), "var(--primary)"),
                kpiCard(SaseipMessages.get("backup.kpi.buckets"), String.valueOf(bucketCountObj), SaseipMessages.get("backup.kpi.buckets.sub"), "var(--text-main)"),
                kpiCard(SaseipMessages.get("backup.kpi.records"), String.valueOf(totalRecordsObj), SaseipMessages.format("backup.kpi.records.sub", exportedAt), "var(--success)")
        ).modifier(new Modifier().cssClass("kpi-grid"));

        JettraFluxSelect modeSelect = SaseipFluxUi.select("restore-mode", "mode")
                .addOption("MERGE", SaseipMessages.get("backup.mode.merge"), true)
                .addOption("REPLACE", SaseipMessages.get("backup.mode.replace"), false);

        TextInput fileInput = TextInput.builder()
                .id("restore-file-input")
                .name("backupFile")
                .inputType("file")
                .attribute("accept", ".json,application/json")
                .modifier(new Modifier().cssClass("app-input").attribute("onchange", "saseipLoadBackupFile(this)"))
                .build();

        Div fileStatus = Div.of(Span.of(SaseipMessages.get("backup.restore.file_hint")));
        fileStatus.id("restore-file-status");
        fileStatus.modifier(new Modifier().cssClass("muted-xs").style("margin-top: 0.25rem;"));

        TextArea jsonArea = TextArea.of("backupJson")
                .rows(8)
                .placeholder(SaseipMessages.get("backup.restore.json_placeholder"));
        jsonArea.id("restore-json-payload");
        jsonArea.modifier(new Modifier().cssClass("app-input mono").style("width: 100%; font-size: 0.78rem;"));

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

        Form restoreForm = Form.of(
                restoreGrid,
                SaseipFluxUi.field(SaseipMessages.get("backup.restore.json_label"), jsonArea),
                Row.of(openConfirmBtn).modifier(new Modifier().style("display: flex; justify-content: flex-end; margin-top: 0.5rem;"))
        ).action("/restore/migrar").method("POST");
        restoreForm.id("saseip-restore-form");

        Widget restoreCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle(SaseipMessages.get("backup.restore.title")),
                SaseipFluxUi.sectionSub(SaseipMessages.get("backup.restore.sub")),
                SaseipFluxUi.infoAlert(SaseipMessages.get("backup.restore.warning")),
                restoreForm
        );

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
                .attribute("onclick", "saseipSubmitRestoreForm()")
                .cssClass("app-btn-danger"));

        JettraFluxModal confirmModal = JettraFluxModal.of(modalId)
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

        RawScript script = RawScript.of("""
                function saseipLoadBackupFile(input) {
                  var statusEl = document.getElementById('restore-file-status');
                  var area = document.getElementById('restore-json-payload');
                  if (!input || !input.files || !input.files[0]) return;
                  var file = input.files[0];
                  var reader = new FileReader();
                  reader.onload = function(e) {
                    var txt = String(e.target.result || '');
                    if (area) area.value = txt;
                    try {
                      var parsed = JSON.parse(txt);
                      var bCount = parsed && parsed.buckets ? Object.keys(parsed.buckets).length : 0;
                      var total = parsed && typeof parsed.totalRecords === 'number' ? parsed.totalRecords : '?';
                      if (statusEl) statusEl.textContent = '✅ Archivo cargado: ' + file.name + ' (' + bCount + ' buckets, ' + total + ' registros)';
                    } catch (err) {
                      if (statusEl) statusEl.textContent = '⚠️ El archivo seleccionado no es un JSON válido.';
                    }
                  };
                  reader.readAsText(file, 'UTF-8');
                }
                function saseipOpenRestoreConfirm() {
                  var area = document.getElementById('restore-json-payload');
                  var modeSel = document.getElementById('restore-mode');
                  var sumEl = document.getElementById('restore-confirm-summary');
                  var raw = area ? area.value.trim() : '';
                  if (!raw) {
                    var statusEl = document.getElementById('restore-file-status');
                    if (statusEl) statusEl.textContent = '⚠️ Seleccione un archivo .json del disco antes de presionar MIGRAR.';
                    return;
                  }
                  var mode = modeSel ? modeSel.value : 'MERGE';
                  try {
                    var parsed = JSON.parse(raw);
                    var bCount = parsed && parsed.buckets ? Object.keys(parsed.buckets).length : 0;
                    if (sumEl) sumEl.textContent = 'Se migrarán ' + bCount + ' bucket(s) en modo ' + mode + '. ¿Desea continuar?';
                  } catch (err) {
                    if (sumEl) sumEl.textContent = 'El texto ingresado no parece un JSON válido. Verifique el archivo antes de continuar.';
                  }
                  if (window.JettraFluxModal) JettraFluxModal.open('confirm-restore-modal');
                }
                function saseipSubmitRestoreForm() {
                  if (window.JettraFluxModal) JettraFluxModal.close('confirm-restore-modal');
                  var f = document.getElementById('saseip-restore-form');
                  if (f) f.submit();
                }
                """);

        return Column.of(kpiGrid, restoreCard, confirmModal, script)
                .modifier(new Modifier().style("width: 100%; display: flex; flex-direction: column; gap: 0.75rem;"));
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
