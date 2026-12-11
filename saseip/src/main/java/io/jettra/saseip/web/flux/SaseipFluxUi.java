package io.jettra.saseip.web.flux;

import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.Alert;
import io.jettra.flux.widgets.Badge;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Card;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Datatable;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Form;
import io.jettra.flux.widgets.Header;
import io.jettra.flux.widgets.InputHidden;
import io.jettra.flux.widgets.JettraConfirmDialog;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.Label;
import io.jettra.flux.widgets.Link;
import io.jettra.flux.widgets.Paragraph;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextArea;
import io.jettra.flux.widgets.TextInput;
import io.jettra.saseip.web.i18n.SaseipMessages;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fábrica de componentes reutilizables 100% en **JettraFlux** para el proyecto {@code saseip}.
 * Construye formularios, tarjetas, insignias, tablas {@link Datatable} y paginación
 * exclusivamente mediante árboles de {@link Widget}, sin {@code StringBuilder} ni HTML manual.
 */
public final class SaseipFluxUi {

    private static final String SELECT_BASE_STYLE =
            "background: var(--bg-input); border: 1px solid var(--border-subtle); color: var(--text-main); "
                    + "border-radius: 7px; padding: 0.48rem 0.65rem; font-size: 0.85rem; width: 100%; box-sizing: border-box;";

    private SaseipFluxUi() {
    }

    public static Widget card(Widget... children) {
        return Card.of(Div.of(children)).modifier(new Modifier().cssClass("ui-card"));
    }

    public static Widget cardWithStyle(String extraStyle, Widget... children) {
        return Card.of(Div.of(children)).modifier(new Modifier().cssClass("ui-card").style(extraStyle));
    }

    public static Widget sectionTitle(String title) {
        return Header.of(3, title).modifier(new Modifier().cssClass("section-title"));
    }

    public static Widget sectionTitleNoMargin(String title) {
        return Header.of(3, title).modifier(new Modifier().cssClass("section-title").style("margin: 0;"));
    }

    public static Widget sectionSub(String text) {
        return Paragraph.of(text).modifier(new Modifier().cssClass("section-sub"));
    }

    public static Widget sectionSubNoMargin(String text) {
        return Paragraph.of(text).modifier(new Modifier().cssClass("section-sub").style("margin-bottom: 0;"));
    }

    public static Widget field(String labelText, Widget control) {
        Label lbl = Label.of(labelText);
        lbl.modifier(new Modifier().cssClass("form-label"));
        return Div.of(lbl, control).modifier(new Modifier().cssClass("form-group"));
    }

    public static Widget formGroup(Widget... children) {
        return Div.of(children).modifier(new Modifier().cssClass("form-group"));
    }

    public static TextInput textInput(String name, String placeholder, String value, boolean required) {
        TextInput.Builder b = TextInput.builder()
                .name(name)
                .placeholder(placeholder != null ? placeholder : "")
                .value(value != null ? value : "")
                .required(required)
                .modifier(new Modifier().cssClass("app-input"));
        return b.build();
    }

    public static TextInput textInputWithId(String id, String name, String placeholder, String value, boolean required) {
        TextInput.Builder b = TextInput.builder()
                .id(id)
                .name(name)
                .placeholder(placeholder != null ? placeholder : "")
                .value(value != null ? value : "")
                .required(required)
                .modifier(new Modifier().cssClass("app-input"));
        return b.build();
    }

    public static TextInput emailInput(String name, String placeholder, String value, boolean required) {
        return emailInputWithId(null, name, placeholder, value, required);
    }

    public static TextInput emailInputWithId(String id, String name, String placeholder, String value, boolean required) {
        TextInput.Builder b = TextInput.builder()
                .name(name)
                .inputType("email")
                .placeholder(placeholder != null ? placeholder : "")
                .value(value != null ? value : "")
                .required(required)
                .modifier(new Modifier().cssClass("app-input"));
        if (id != null && !id.isBlank()) {
            b.id(id);
        }
        return b.build();
    }

    public static TextInput numberInput(String id, String name, String placeholder, String value,
                                        String min, String max, String step, boolean required, String extraCss) {
        TextInput.Builder b = TextInput.builder()
                .name(name)
                .inputType("number")
                .placeholder(placeholder != null ? placeholder : "")
                .value(value != null ? value : "")
                .required(required)
                .modifier(new Modifier().cssClass("app-input" + (extraCss != null && !extraCss.isBlank() ? " " + extraCss : "")));
        if (id != null && !id.isBlank()) b.id(id);
        if (min != null && !min.isBlank()) b.attribute("min", min);
        if (max != null && !max.isBlank()) b.attribute("max", max);
        if (step != null && !step.isBlank()) b.attribute("step", step);
        return b.build();
    }

    public static TextInput dateInputWithId(String id, String name, String value, boolean required) {
        TextInput.Builder b = TextInput.builder()
                .name(name)
                .inputType("date")
                .value(value != null ? value : "")
                .required(required)
                .modifier(new Modifier().cssClass("app-input"));
        if (id != null && !id.isBlank()) {
            b.id(id);
        }
        return b.build();
    }

    public static TextArea textArea(String name, int rows, String placeholder) {
        return textAreaWithId(null, name, rows, placeholder);
    }

    public static TextArea textAreaWithId(String id, String name, int rows, String placeholder) {
        TextArea ta = TextArea.of(name).rows(rows).placeholder(placeholder != null ? placeholder : "");
        if (id != null && !id.isBlank()) {
            ta.id(id);
        }
        ta.modifier(new Modifier().cssClass("app-textarea"));
        return ta;
    }

    public static JettraFluxSelect select(String id, String name) {
        JettraFluxSelect sel = (id != null && !id.isBlank())
                ? JettraFluxSelect.of(id, name)
                : JettraFluxSelect.of(name);
        sel.modifier(new Modifier().cssClass("app-select").style(SELECT_BASE_STYLE));
        return sel;
    }

    public static JettraFluxSelect selectCompact(String name, String extraStyle) {
        return selectCompactWithId(null, name, extraStyle);
    }

    public static JettraFluxSelect selectCompactWithId(String id, String name, String extraStyle) {
        JettraFluxSelect sel = (id != null && !id.isBlank())
                ? JettraFluxSelect.of(id, name)
                : JettraFluxSelect.of(name);
        sel.modifier(new Modifier().cssClass("app-select").style(SELECT_BASE_STYLE + " " + extraStyle));
        return sel;
    }

    public static Widget checkboxOption(String name, String value, String labelText) {
        return checkboxOption(name, value, labelText, false);
    }

    public static Widget checkboxOption(String name, String value, String labelText, boolean checked) {
        return checkboxOptionWithId(null, name, value, labelText, checked);
    }

    public static Widget checkboxOptionWithId(String id, String name, String value, String labelText, boolean checked) {
        TextInput.Builder cbBuilder = TextInput.builder()
                .name(name)
                .inputType("checkbox")
                .value(value)
                .modifier(new Modifier().style("width: 15px; height: 15px; margin: 0; accent-color: var(--primary); cursor: pointer;"));
        if (id != null && !id.isBlank()) {
            cbBuilder.id(id);
        }
        if (checked) {
            cbBuilder.attribute("checked", "checked");
        }
        TextInput cb = cbBuilder.build();
        Label lbl = Label.of(cb, Span.of(labelText));
        lbl.modifier(new Modifier().style("display: inline-flex; align-items: center; gap: 0.35rem; margin: 0; cursor: pointer; font-size: 0.82rem; font-weight: 600; color: var(--text-main);"));
        return lbl;
    }

    public static Alert modalEditingAlert(String alertId, String textId, boolean visible, String text) {
        Text txt = Text.of(text != null ? text : "");
        txt.id(textId);
        Alert alert = Alert.of(txt).severity("info");
        alert.id(alertId);
        alert.modifier(new Modifier()
                .cssClass("alert-info")
                .style(visible ? "display: flex;" : "display: none;"));
        return alert;
    }

    public static Div modalHeader(String iconEmoji, String modalId,
                                  String titleId, String badgeId, String subId,
                                  String title, String badge, String subtitle,
                                  boolean isEditing) {
        Header h = Header.of(3, title);
        h.id(titleId);
        h.modifier(new Modifier().style("margin: 0; font-size: 1rem; font-weight: 800; color: var(--text-main);"));

        Badge b = Badge.of(badge);
        b.id(badgeId);
        b.modifier(new Modifier().cssClass(isEditing ? "pill pill-warning" : "pill pill-primary"));

        Row titleRow = Row.of(Span.of(iconEmoji), h, b);
        titleRow.modifier(new Modifier().style("display: flex; align-items: center; gap: 0.5rem; flex-wrap: wrap;"));

        Paragraph sub = Paragraph.of(subtitle);
        sub.id(subId);
        sub.modifier(new Modifier().style("margin: 0.25rem 0 0 0; font-size: 0.78rem; color: var(--text-muted);"));

        Div left = Div.of(titleRow, sub);
        Button closeBtn = Button.of("✕");
        closeBtn.modifier(new Modifier()
                .attribute("type", "button")
                .attribute("onclick", "JettraFluxModal.close('" + modalId + "')")
                .attribute("aria-label", SaseipMessages.get("common.btn.cancel"))
                .cssClass("app-btn-secondary app-btn-sm")
                .style("padding: 0.25rem 0.55rem; font-weight: 800;"));

        Div header = Div.of(left, closeBtn);
        header.modifier(new Modifier().style(
                "padding: 1rem 1.25rem; border-bottom: 1px solid var(--border-subtle); "
                        + "background: var(--bg-subtle); display: flex; justify-content: space-between; align-items: flex-start; gap: 0.75rem;"));
        return header;
    }

    public static Row modalActions(String modalId, String submitId, String cancelId,
                                   boolean isEditing, String btnCreateLabel, String btnCreateCss, String btnSaveLabel) {
        Button submitBtn = Button.of(isEditing ? btnSaveLabel : btnCreateLabel);
        submitBtn.id(submitId);
        submitBtn.modifier(new Modifier()
                .attribute("type", "submit")
                .cssClass(isEditing ? "app-btn-warning" : btnCreateCss));

        Button cancelBtn = actionButton(
                SaseipMessages.get("common.btn.cancel"),
                "JettraFluxModal.close('" + modalId + "')",
                "app-btn-secondary");
        cancelBtn.id(cancelId);

        Row row = Row.of(cancelBtn, submitBtn);
        row.modifier(new Modifier()
                .cssClass("input-row")
                .style("justify-content: flex-end; flex-wrap: wrap; gap: 0.55rem; margin-top: 0.9rem; "
                        + "padding-top: 0.85rem; border-top: 1px solid var(--border-subtle);"));
        return row;
    }

    /**
     * Diálogo modal de confirmación de eliminación construido 100% con el componente JettraFlux {@link JettraConfirmDialog}
     * (sin usar {@code window.confirm()} de JavaScript).
     */
    public static Widget confirmDeleteDialog(String dialogId,
                                             String title,
                                             String warningMessage,
                                             String targetLabel,
                                             String formAction,
                                             String targetParamName) {
        return JettraConfirmDialog.builder(dialogId)
                .title(title)
                .headerBadgeText(SaseipMessages.get("common.confirm.badge"))
                .warningMessage(warningMessage)
                .targetItemLabel(targetLabel)
                .confirmText(SaseipMessages.get("common.confirm.yes_delete"))
                .cancelText(SaseipMessages.get("common.confirm.cancel"))
                .confirmButtonColor("#dc2626")
                .formAction(formAction)
                .actionName("delete")
                .targetParamName(targetParamName);
    }

    /**
     * Botón JettraFlux que abre el {@link JettraConfirmDialog} correspondiente sin usar {@code window.confirm()}.
     */
    public static Button confirmDeleteButton(String dialogId, String targetId, String targetDisplay) {
        String safeId = escapeJsSingleQuote(targetId != null ? targetId : "");
        String safeLabel = escapeJsSingleQuote(targetDisplay != null ? targetDisplay : "");
        String onclick = "JettraConfirmDialog.open('" + escapeJsSingleQuote(dialogId) + "','" + safeId + "','" + safeLabel + "')";
        return actionButton(SaseipMessages.get("common.btn.delete"), onclick, "app-btn-danger app-btn-sm");
    }

    private static String escapeJsSingleQuote(String value) {
        return value.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\"", "&quot;")
                .replace("\r", " ")
                .replace("\n", " ");
    }

    private static final DateTimeFormatter XLS_DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    /**
     * Genera un archivo Excel compatible (.xls en formato SpreadsheetML UTF-8) con el listado completo o filtrado.
     */
    public static byte[] exportToXlsBytes(String sheetName,
                                          String title,
                                          String filterSummary,
                                          List<String> headers,
                                          List<List<String>> rows) {
        return exportToXlsBytes(sheetName, title, filterSummary, null, headers, rows);
    }

    /**
     * Genera un archivo Excel compatible (.xls en formato SpreadsheetML UTF-8) incluyendo opcionalmente
     * la fecha y hora de emisión del reporte.
     */
    public static byte[] exportToXlsBytes(String sheetName,
                                          String title,
                                          String filterSummary,
                                          String emittedAt,
                                          List<String> headers,
                                          List<List<String>> rows) {
        String safeSheet = (sheetName == null || sheetName.isBlank()) ? "Listado" : sheetName.replaceAll("[\\\\/?*\\[\\]:]", "_");
        if (safeSheet.length() > 31) safeSheet = safeSheet.substring(0, 31);
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<?mso-application progid=\"Excel.Sheet\"?>\n");
        sb.append("<Workbook xmlns=\"urn:schemas-microsoft-com:office:spreadsheet\"\n");
        sb.append(" xmlns:ss=\"urn:schemas-microsoft-com:office:spreadsheet\">\n");
        sb.append(" <Styles>\n");
        sb.append("  <Style ss:ID=\"Title\"><Font ss:Bold=\"1\" ss:Size=\"13\" ss:Color=\"#0F172A\"/></Style>\n");
        sb.append("  <Style ss:ID=\"Sub\"><Font ss:Italic=\"1\" ss:Size=\"10\" ss:Color=\"#475569\"/></Style>\n");
        sb.append("  <Style ss:ID=\"Header\"><Font ss:Bold=\"1\" ss:Color=\"#FFFFFF\"/><Interior ss:Color=\"#1E3A8A\" ss:Pattern=\"Solid\"/></Style>\n");
        sb.append(" </Styles>\n");
        sb.append(" <Worksheet ss:Name=\"").append(xmlEsc(safeSheet)).append("\">\n");
        sb.append("  <Table>\n");
        sb.append("   <Row><Cell ss:StyleID=\"Title\"><Data ss:Type=\"String\">").append(xmlEsc(title)).append("</Data></Cell></Row>\n");
        if (filterSummary != null && !filterSummary.isBlank()) {
            sb.append("   <Row><Cell ss:StyleID=\"Sub\"><Data ss:Type=\"String\">").append(xmlEsc(filterSummary)).append("</Data></Cell></Row>\n");
        }
        if (emittedAt != null && !emittedAt.isBlank()) {
            sb.append("   <Row><Cell ss:StyleID=\"Sub\"><Data ss:Type=\"String\">").append(xmlEsc(emittedAt)).append("</Data></Cell></Row>\n");
        }
        sb.append("   <Row></Row>\n");
        sb.append("   <Row>");
        for (String h : headers) {
            sb.append("<Cell ss:StyleID=\"Header\"><Data ss:Type=\"String\">").append(xmlEsc(h)).append("</Data></Cell>");
        }
        sb.append("</Row>\n");
        for (List<String> row : rows) {
            sb.append("   <Row>");
            for (String cell : row) {
                sb.append("<Cell><Data ss:Type=\"String\">").append(xmlEsc(cell != null ? cell : "")).append("</Data></Cell>");
            }
            sb.append("</Row>\n");
        }
        sb.append("  </Table>\n");
        sb.append(" </Worksheet>\n");
        sb.append("</Workbook>\n");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String xmlEsc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    public static Button submitButton(String label, String cssClass) {
        Button btn = Button.of(label);
        btn.modifier(new Modifier().attribute("type", "submit").cssClass(cssClass));
        return btn;
    }

    public static Button actionButton(String label, String onclick, String cssClass) {
        Button btn = Button.of(label);
        btn.modifier(new Modifier().attribute("type", "button").attribute("onclick", onclick).cssClass(cssClass));
        return btn;
    }

    public static Link linkButton(String href, String label, String cssClass, boolean newTab) {
        Link link = Link.of(href, label);
        if (newTab) {
            link.target("_blank");
        }
        link.modifier(new Modifier().cssClass(cssClass).style("text-decoration: none;"));
        return link;
    }

    public static Widget pill(String text, String pillCssClass) {
        Span span = Span.of(text);
        span.modifier(new Modifier().cssClass("pill " + pillCssClass));
        return span;
    }

    public static Widget muted(String text) {
        return Div.of(Text.of(text)).modifier(new Modifier().cssClass("muted-xs"));
    }

    public static Widget mutedInline(String text) {
        return Span.of(text).modifier(new Modifier().cssClass("muted-xs"));
    }

    public static Widget bold(String text) {
        return Span.of(text).modifier(new Modifier().style("font-weight: 700; color: var(--text-main);"));
    }

    public static Widget monoBold(String text) {
        return Span.of(text).modifier(new Modifier().cssClass("mono").style("font-weight: 700;"));
    }

    public static Widget monoColored(String text, String color) {
        return Span.of(text).modifier(new Modifier().cssClass("mono").style("font-weight: 800; color: " + color + ";"));
    }

    public static Widget infoAlert(String text) {
        return Alert.of(Text.of(text)).severity("info").modifier(new Modifier().cssClass("alert-info"));
    }

    public static Widget datatable(String tableId, List<String> headers, List<List<Widget>> rows, String emptyMessage) {
        List<Widget> headerWidgets = new ArrayList<>();
        for (String h : headers) {
            headerWidgets.add(Text.of(h));
        }
        Datatable table = Datatable.ofWidgets(headerWidgets, rows);
        if (tableId != null && !tableId.isBlank()) {
            table.id(tableId);
        }
        table.modifier(new Modifier().cssClass("app-table").style("width: 100%;"));

        Div wrap = Div.of(table);
        wrap.modifier(new Modifier().cssClass("table-responsive"));

        if (rows.isEmpty() && emptyMessage != null && !emptyMessage.isBlank()) {
            Paragraph empty = Paragraph.of(emptyMessage);
            empty.modifier(new Modifier().cssClass("muted-xs").style("text-align: center; padding: 0.9rem; margin: 0;"));
            return Column.of(wrap, empty).modifier(new Modifier().style("width: 100%;"));
        }
        return wrap;
    }

    /**
     * Construye un componente JettraFlux {@link Datatable} con paginación completa del lado del servidor
     * (selector de tamaño de página, indicador de rango, botones Primera/Anterior/Páginas/Siguiente/Última)
     * preservando parámetros de búsqueda como {@code q}.
     */
    public static Widget paginatedDatatable(String tableId,
                                            List<String> headers,
                                            List<List<Widget>> allRows,
                                            int requestedPage,
                                            int requestedPageSize,
                                            String baseUrl,
                                            Map<String, String> preservedParams,
                                            String itemLabel) {
        int totalItems = allRows != null ? allRows.size() : 0;
        int pageSize = normalizePageSize(requestedPageSize);
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / pageSize));
        int currentPage = Math.max(1, Math.min(requestedPage, totalPages));

        int fromIdx = totalItems == 0 ? 0 : (currentPage - 1) * pageSize;
        int toIdx = Math.min(fromIdx + pageSize, totalItems);
        List<List<Widget>> pageRows = totalItems == 0 ? List.of() : allRows.subList(fromIdx, toIdx);

        Widget tableWidget = datatable(
                tableId,
                headers,
                pageRows,
                SaseipMessages.format("common.pagination.empty", itemLabel));

        int displayFrom = totalItems == 0 ? 0 : fromIdx + 1;
        int displayTo = toIdx;

        // Información izquierda: rango e insignia de página
        Span rangeText = Span.of(SaseipMessages.format("common.pagination.showing", displayFrom, displayTo, totalItems, itemLabel));
        rangeText.modifier(new Modifier().cssClass("muted-xs").style("font-weight: 600;"));

        Badge pageBadge = Badge.of(SaseipMessages.format("common.pagination.page_of", currentPage, totalPages), "info");
        pageBadge.modifier(new Modifier().cssClass("pill pill-primary"));

        Row infoGroup = Row.of(rangeText, pageBadge);
        infoGroup.modifier(new Modifier().style("display: flex; align-items: center; gap: 0.5rem; flex-wrap: wrap;"));

        // Selector de tamaño de página (5, 10, 20, 50)
        List<Widget> sizeFormChildren = new ArrayList<>();
        if (preservedParams != null) {
            for (Map.Entry<String, String> e : preservedParams.entrySet()) {
                if (e.getValue() != null && !e.getValue().isBlank()) {
                    sizeFormChildren.add(InputHidden.of(e.getKey(), e.getValue()));
                }
            }
        }
        sizeFormChildren.add(InputHidden.of("page", "1"));
        Label sizeLbl = Label.of(SaseipMessages.get("common.pagination.rows"));
        sizeLbl.modifier(new Modifier().cssClass("muted-xs").style("margin: 0; font-weight: 700;"));
        sizeFormChildren.add(sizeLbl);

        JettraFluxSelect sizeSelect = selectCompact("size", "width: auto; min-width: 72px; padding: 0.3rem 0.5rem; font-size: 0.78rem;");
        for (int opt : new int[]{5, 10, 20, 50}) {
            sizeSelect.addOption(String.valueOf(opt), String.valueOf(opt), opt == pageSize);
        }
        sizeSelect.onChange("this.form.submit()");
        sizeFormChildren.add(sizeSelect);

        Form sizeForm = Form.of(sizeFormChildren.toArray(new Widget[0])).action(baseUrl).method("GET");
        sizeForm.modifier(new Modifier().style("display: inline-flex; align-items: center; gap: 0.4rem; margin: 0;"));

        // Controles de navegación (Primera, Anterior, números, Siguiente, Última)
        List<Widget> navButtons = new ArrayList<>();
        navButtons.add(pageNavControl(SaseipMessages.get("common.pagination.first"), 1, currentPage > 1, false, baseUrl, pageSize, preservedParams));
        navButtons.add(pageNavControl(SaseipMessages.get("common.pagination.prev"), currentPage - 1, currentPage > 1, false, baseUrl, pageSize, preservedParams));

        int startPage = Math.max(1, currentPage - 2);
        int endPage = Math.min(totalPages, startPage + 4);
        startPage = Math.max(1, endPage - 4);
        for (int p = startPage; p <= endPage; p++) {
            navButtons.add(pageNavControl(String.valueOf(p), p, p != currentPage, p == currentPage, baseUrl, pageSize, preservedParams));
        }

        navButtons.add(pageNavControl(SaseipMessages.get("common.pagination.next"), currentPage + 1, currentPage < totalPages, false, baseUrl, pageSize, preservedParams));
        navButtons.add(pageNavControl(SaseipMessages.get("common.pagination.last"), totalPages, currentPage < totalPages, false, baseUrl, pageSize, preservedParams));

        Row navRow = Row.of(navButtons.toArray(new Widget[0]));
        navRow.modifier(new Modifier().style("display: flex; align-items: center; gap: 0.35rem; flex-wrap: wrap;"));

        Row rightGroup = Row.of(sizeForm, navRow);
        rightGroup.modifier(new Modifier().style("display: flex; align-items: center; gap: 0.75rem; flex-wrap: wrap;"));

        Div paginationBar = Div.of(infoGroup, rightGroup);
        paginationBar.id(tableId + "-pagination");
        paginationBar.modifier(new Modifier()
                .cssClass("datatable-pagination")
                .attribute("data-page", String.valueOf(currentPage))
                .attribute("data-size", String.valueOf(pageSize))
                .attribute("data-total-pages", String.valueOf(totalPages))
                .attribute("data-total-items", String.valueOf(totalItems))
                .style("display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 0.65rem; "
                        + "margin-top: 0.85rem; padding-top: 0.75rem; border-top: 1px solid var(--border-subtle);"));

        return Column.of(tableWidget, paginationBar).modifier(new Modifier().style("width: 100%;"));
    }

    private static Widget pageNavControl(String label, int targetPage, boolean enabled, boolean active,
                                         String baseUrl, int pageSize, Map<String, String> preservedParams) {
        if (active) {
            Button currentBtn = Button.of(label);
            currentBtn.modifier(new Modifier()
                    .attribute("type", "button")
                    .attribute("aria-current", "page")
                    .cssClass("app-btn-primary app-btn-sm")
                    .style("cursor: default;"));
            return currentBtn;
        }
        if (!enabled) {
            Button disabledBtn = Button.of(label);
            disabledBtn.modifier(new Modifier()
                    .attribute("type", "button")
                    .attribute("disabled", "disabled")
                    .cssClass("app-btn-secondary app-btn-sm")
                    .style("opacity: 0.45; cursor: not-allowed;"));
            return disabledBtn;
        }
        String url = buildPageUrl(baseUrl, targetPage, pageSize, preservedParams);
        return linkButton(url, label, "app-btn-secondary app-btn-sm", false);
    }

    private static String buildPageUrl(String baseUrl, int page, int size, Map<String, String> preservedParams) {
        Map<String, String> params = new LinkedHashMap<>();
        if (preservedParams != null) {
            for (Map.Entry<String, String> e : preservedParams.entrySet()) {
                if (e.getValue() != null && !e.getValue().isBlank()) {
                    params.put(e.getKey(), e.getValue());
                }
            }
        }
        params.put("page", String.valueOf(page));
        params.put("size", String.valueOf(size));

        List<String> pairs = new ArrayList<>();
        for (Map.Entry<String, String> e : params.entrySet()) {
            pairs.add(URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8)
                    + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8));
        }
        return baseUrl + (baseUrl.contains("?") ? "&" : "?") + String.join("&", pairs);
    }

    public static int normalizePageSize(int requested) {
        if (requested <= 0) return 10;
        return Math.min(requested, 100);
    }
}
