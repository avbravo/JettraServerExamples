package io.jettra.saseip.web.flux;

import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Form;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;
import io.jettra.saseip.web.security.UserSession;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Vistas 100% JettraFlux para Técnicos (simplificado) y Normas ASTM / Tarifas.
 */
public final class TecnicosNormasFluxView {

    private static final String[][] CATEGORIAS = {
            {"CAPACIDAD_SOPORTE_SUELO", "Capacidad de Soporte de Suelo"},
            {"COMPRESION_BLOQUES_CILINDROS_VIGUETAS", "Compresión a bloques, cilindros y viguetas"},
            {"SUELO_SUBRASANTES_SUB_BASE_BASE", "Suelo, subrasantes, sub_base y base"},
            {"PERCOLACION", "Percolación"},
            {"CONCRETO", "Concreto"},
            {"MATERIALES", "Materiales"},
            {"AGRIMENSURA", "Agrimensura"},
            {"OTROS", "Otros"}
    };

    private TecnicosNormasFluxView() {
    }

    public static Widget buildTecnicos(List<Map<String, Object>> tecnicos) {
        TextInput cedInput = SaseipFluxUi.textInputWithId("tec-ced", "cedula", "77012345", "", true);
        Button btnFormat = SaseipFluxUi.actionButton("Formatear", "formatCedulaInput('tec-ced')", "app-btn-secondary app-btn-sm");
        Div cedRow = Div.of(cedInput, btnFormat);
        cedRow.modifier(new Modifier().cssClass("input-row"));

        Div rolesBar = Div.of(
                SaseipFluxUi.checkboxOption("esConductor", "true", "Rol Conductor"),
                SaseipFluxUi.checkboxOption("esAyudante", "true", "Rol Ayudante")
        );
        rolesBar.modifier(new Modifier().cssClass("radio-bar"));

        Form form = Form.of(
                SaseipFluxUi.field("Cédula *", cedRow),
                SaseipFluxUi.field("Nombre Completo *",
                        SaseipFluxUi.textInput("nombreCompleto", "Nombre y Apellido consolidado", "", true)),
                SaseipFluxUi.field("Cargo Operativo *",
                        SaseipFluxUi.textInput("cargo", "Ej. Analista de Suelos / Técnico Senior", "", true)),
                SaseipFluxUi.formGroup(rolesBar),
                SaseipFluxUi.submitButton("💾 Guardar Técnico", "app-btn-primary btn-full")
        ).action("/tecnicos").method("POST");

        Widget formCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle("Registro Simplificado de Técnicos"),
                SaseipFluxUi.sectionSub("Depurado según requerimiento LSEMA (eliminados Salario, Rata x Hora, Supervisar y Resumen)."),
                form
        );

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> t : tecnicos) {
            boolean cond = Boolean.TRUE.equals(t.get("esConductor"));
            boolean ayu = Boolean.TRUE.equals(t.get("esAyudante"));
            List<Widget> roleBadges = new ArrayList<>();
            if (cond) roleBadges.add(SaseipFluxUi.pill("🚗 Conductor", "pill-primary"));
            if (ayu) roleBadges.add(SaseipFluxUi.pill("🧰 Ayudante", "pill-success"));
            if (roleBadges.isEmpty()) roleBadges.add(SaseipFluxUi.mutedInline("Especialista Lab."));

            Widget badgesRow = Row.of(roleBadges.toArray(new Widget[0]))
                    .modifier(new Modifier().style("display: flex; gap: 0.35rem; flex-wrap: wrap; align-items: center;"));

            rows.add(List.of(
                    SaseipFluxUi.monoBold(str(t.get("cedula"))),
                    SaseipFluxUi.bold(str(t.get("nombreCompleto"))),
                    Text.of(str(t.get("cargo"))),
                    badgesRow
            ));
        }

        Widget tableCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle("Personal Técnico y Logística Activo (@RestRepository)"),
                SaseipFluxUi.datatable(
                        "tecnicos-datatable",
                        List.of("Cédula", "Nombre Completo", "Cargo Operativo", "Rol Logístico"),
                        rows,
                        "No hay técnicos registrados.")
        );

        return Div.of(formCard, tableCard).modifier(new Modifier().cssClass("saseip-split"));
    }

    public static Widget buildNormas(List<Map<String, Object>> normas,
                                     List<Map<String, Object>> clausulas,
                                     UserSession session) {
        Widget formOrNotice;
        if (session.isAdminOrLabChef()) {
            JettraFluxSelect catSelect = SaseipFluxUi.select("norma-cat", "categoria");
            for (String[] c : CATEGORIAS) {
                catSelect.addOption(c[0], c[1]);
            }

            Div rowCodPrecio = Div.of(
                    SaseipFluxUi.field("Código Norma ASTM/AASHTO *",
                            SaseipFluxUi.textInput("codigoNorma", "ASTM D1586", "", true)),
                    SaseipFluxUi.field("Precio Unitario (B/.) *",
                            SaseipFluxUi.numberInput(null, "precioUnitario", "50.00", "50.00", "0", null, "0.01", true, "mono"))
            );
            rowCodPrecio.modifier(new Modifier().cssClass("saseip-grid-2"));

            formOrNotice = Form.of(
                    SaseipFluxUi.field("Categoría de Ensayo (8 Normadas)", catSelect),
                    rowCodPrecio,
                    SaseipFluxUi.field("Descripción del Ensayo *",
                            SaseipFluxUi.textInput("descripcion", "", "", true)),
                    SaseipFluxUi.submitButton("💾 Guardar Norma / Tarifa", "app-btn-primary btn-full")
            ).action("/normas").method("POST");
        } else {
            formOrNotice = SaseipFluxUi.infoAlert(
                    "🔒 El mantenimiento de Normas y Tarifas está restringido a ADMINISTRADOR o JEFE_LABORATORIO.");
        }

        Widget maintCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle("Mantenimiento de Normas y Tarifas"),
                formOrNotice
        );

        List<Widget> clauseItems = new ArrayList<>();
        for (Map<String, Object> cl : clausulas) {
            boolean gen = Boolean.TRUE.equals(cl.get("esGeneral"));
            Widget badge = gen
                    ? SaseipFluxUi.pill("General", "pill-success")
                    : SaseipFluxUi.pill("Específica: " + str(cl.get("categoriaAsociada")), "pill-warning");

            Div item = Div.of(
                    Span.of("#" + str(cl.get("orden")) + " ").modifier(new Modifier().style("color: var(--primary); font-weight: 800;")),
                    badge,
                    Span.of(" " + str(cl.get("texto")))
            );
            item.modifier(new Modifier().style(
                    "font-size: 0.78rem; padding: 0.45rem 0; border-bottom: 1px solid var(--border-subtle); line-height: 1.45;"));
            clauseItems.add(item);
        }

        Div clausesBox = Div.of(clauseItems.toArray(new Widget[0]));
        clausesBox.modifier(new Modifier().style("max-height: 290px; overflow-y: auto; display: flex; flex-direction: column;"));

        Widget clausesCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle("Cláusulas DG-LSEMA-003 Precargadas"),
                clausesBox
        );

        Widget leftCol = Column.of(maintCard, clausesCard)
                .modifier(new Modifier().style("display: flex; flex-direction: column; gap: 1rem;"));

        List<List<Widget>> normaRows = new ArrayList<>();
        for (Map<String, Object> n : normas) {
            normaRows.add(List.of(
                    SaseipFluxUi.monoBold(str(n.get("codigoNorma"))),
                    SaseipFluxUi.pill(str(n.getOrDefault("categoriaDescripcion", n.get("categoria"))), "pill-primary"),
                    Text.of(str(n.get("descripcion"))),
                    Div.of(SaseipFluxUi.monoColored(SaseipLayoutView.money(n.get("precioUnitario")), "var(--success)"))
                            .modifier(new Modifier().cssClass("text-right"))
            ));
        }

        Widget catalogCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle("Catálogo Vigente de Normas ASTM / AASHTO"),
                SaseipFluxUi.datatable(
                        "normas-datatable",
                        List.of("Norma", "Categoría", "Descripción del Ensayo", "Tarifa (B/.)"),
                        normaRows,
                        "No hay normas registradas.")
        );

        return Div.of(leftCol, catalogCard).modifier(new Modifier().cssClass("saseip-split"));
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
