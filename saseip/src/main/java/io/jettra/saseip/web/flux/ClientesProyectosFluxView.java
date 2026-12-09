package io.jettra.saseip.web.flux;

import io.jettra.flux.core.Modifier;
import io.jettra.flux.core.Widget;
import io.jettra.flux.widgets.Button;
import io.jettra.flux.widgets.Column;
import io.jettra.flux.widgets.Div;
import io.jettra.flux.widgets.Form;
import io.jettra.flux.widgets.InputHidden;
import io.jettra.flux.widgets.JettraFluxSelect;
import io.jettra.flux.widgets.RadioButton;
import io.jettra.flux.widgets.Row;
import io.jettra.flux.widgets.Span;
import io.jettra.flux.widgets.Text;
import io.jettra.flux.widgets.TextInput;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Vistas 100% JettraFlux para Clientes (DG-LSEMA-013) — con {@code Datatable} paginado en
 * Directorio y Corrección de Cédula/RUC — y Proyectos de Obra.
 */
public final class ClientesProyectosFluxView {

    private ClientesProyectosFluxView() {
    }

    public static Widget buildClientes(List<Map<String, Object>> clientes, String searchQuery, int page, int pageSize) {
        // ---- Tarjeta Izquierda: Registro de Cliente DG-LSEMA-013 ----
        RadioButton radioNatural = RadioButton.create()
                .id("cli-tipo-natural")
                .name("tipoCliente")
                .value("NATURAL")
                .checked(true)
                .label("Persona Natural");

        RadioButton radioJuridico = RadioButton.create()
                .id("cli-tipo-juridico")
                .name("tipoCliente")
                .value("JURIDICO")
                .label("Entidad Jurídica");

        Div radioBar = Div.of(Span.of("Tipo:"), radioNatural, radioJuridico);
        radioBar.modifier(new Modifier().cssClass("radio-bar"));

        TextInput identInput = SaseipFluxUi.textInputWithId("cli-ident", "identificacion", "77012345", "", true);
        Button btnFormat = SaseipFluxUi.actionButton("Formatear", "formatCedulaInput('cli-ident')", "app-btn-secondary app-btn-sm");
        Div identRow = Div.of(identInput, btnFormat);
        identRow.modifier(new Modifier().cssClass("input-row"));

        Div rowIdent = Div.of(
                SaseipFluxUi.field("Cédula o RUC *", identRow),
                SaseipFluxUi.field("Dígito Verificador (DV)", SaseipFluxUi.textInput("digitoVerificador", "0", "0", false))
        );
        rowIdent.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowNombres = Div.of(
                SaseipFluxUi.field("Nombre o Razón Social *", SaseipFluxUi.textInput("nombreORazonSocial", "", "", true)),
                SaseipFluxUi.field("Apellido (si Natural)", SaseipFluxUi.textInput("apellido", "", "", false))
        );
        rowNombres.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowCorreoSede = Div.of(
                SaseipFluxUi.field("Correo Electrónico * (Cotizaciones)", SaseipFluxUi.emailInput("correoElectronico", "cliente@empresa.pa", "", true)),
                SaseipFluxUi.field("Sede UTP / Regional", SaseipFluxUi.textInput("sedeInstitucional", "", "Centro Regional de Azuero", false))
        );
        rowCorreoSede.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div rowTelFax = Div.of(
                SaseipFluxUi.field("Teléfono Principal", SaseipFluxUi.textInput("telefono", "6600-0000", "", false)),
                SaseipFluxUi.field("Fax", SaseipFluxUi.textInput("fax", "", "", false))
        );
        rowTelFax.modifier(new Modifier().cssClass("saseip-grid-2"));

        Form createForm = Form.of(
                SaseipFluxUi.formGroup(radioBar),
                rowIdent,
                rowNombres,
                rowCorreoSede,
                SaseipFluxUi.field("Dirección Completa", SaseipFluxUi.textInput("direccionCompleta", "Provincia, Distrito, Corregimiento...", "", false)),
                rowTelFax,
                SaseipFluxUi.field("Observaciones Generales", SaseipFluxUi.textArea("observacion", 2, "")),
                SaseipFluxUi.submitButton("💾 Registrar Cliente", "app-btn-primary btn-full")
        ).action("/clientes").method("POST");

        Widget registerCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle("Registro de Cliente — DG-LSEMA-013 (Rev. 01)"),
                SaseipFluxUi.sectionSub("Soporta Persona Natural y Entidad Jurídica. Correo electrónico obligatorio para cotizaciones."),
                createForm
        );

        // ---- Tarjeta Derecha: Directorio y Corrección de Cédula/RUC con Datatable Paginado ----
        TextInput searchInput = TextInput.builder()
                .name("q")
                .placeholder("Buscar Cédula, RUC o Nombre...")
                .value(searchQuery != null ? searchQuery : "")
                .modifier(new Modifier().cssClass("app-input").style("min-width: 190px;"))
                .build();

        Form searchForm = Form.of(
                InputHidden.of("size", String.valueOf(SaseipFluxUi.normalizePageSize(pageSize))),
                searchInput,
                SaseipFluxUi.submitButton("🔍 Buscar", "app-btn-secondary")
        ).action("/clientes").method("GET");
        searchForm.modifier(new Modifier().cssClass("input-row"));

        Div dirHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin("Directorio y Corrección de Cédula/RUC"),
                searchForm
        );
        dirHeader.modifier(new Modifier().style(
                "display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 0.5rem; margin-bottom: 0.85rem;"));

        List<List<Widget>> tableRows = new ArrayList<>();
        for (Map<String, Object> c : clientes) {
            String id = str(c.get("id"));
            String tipo = str(c.get("tipoCliente"));
            String ident = str(c.get("identificacion"));
            String dv = str(c.get("digitoVerificador"));
            String apellido = str(c.get("apellido"));
            String nombre = str(c.get("nombreORazonSocial")) + (apellido.isBlank() ? "" : " " + apellido);
            String correo = str(c.get("correoElectronico"));
            String tel = str(c.get("telefono"));
            String dir = str(c.get("direccionCompleta"));

            Widget identCell = Row.of(
                    SaseipFluxUi.monoBold(ident),
                    SaseipFluxUi.mutedInline(" DV:" + dv)
            ).modifier(new Modifier().style("display: flex; align-items: baseline; gap: 0.25rem; flex-wrap: wrap;"));

            Widget contactCell = Column.of(
                    Text.of(tel),
                    SaseipFluxUi.muted(dir)
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            TextInput corrIdentInput = TextInput.builder()
                    .name("identificacionCorrecta")
                    .placeholder("Cédula/RUC correcto")
                    .required(true)
                    .modifier(new Modifier().cssClass("app-input").style("min-width: 125px; padding: 0.3rem 0.5rem; font-size: 0.76rem;"))
                    .build();

            TextInput corrDvInput = TextInput.builder()
                    .name("digitoVerificador")
                    .value(dv)
                    .modifier(new Modifier().cssClass("app-input").style("width: 46px; padding: 0.3rem 0.4rem; font-size: 0.76rem;"))
                    .build();

            Form fixForm = Form.of(
                    InputHidden.of("clienteId", id),
                    corrIdentInput,
                    corrDvInput,
                    SaseipFluxUi.submitButton("Corregir", "app-btn-warning app-btn-sm")
            ).action("/clientes/corregir-id").method("POST");
            fixForm.modifier(new Modifier().cssClass("input-row"));

            tableRows.add(List.of(
                    identCell,
                    SaseipFluxUi.pill(tipo, "pill-primary"),
                    SaseipFluxUi.bold(nombre),
                    Text.of(correo),
                    contactCell,
                    fixForm
            ));
        }

        Map<String, String> preserved = new LinkedHashMap<>();
        if (searchQuery != null && !searchQuery.isBlank()) {
            preserved.put("q", searchQuery);
        }

        Widget paginatedTable = SaseipFluxUi.paginatedDatatable(
                "clientes-datatable",
                List.of("Cédula / RUC", "Tipo", "Nombre / Razón Social", "Correo", "Contacto", "Corregir ID Histórico"),
                tableRows,
                page,
                pageSize,
                "/clientes",
                preserved,
                "clientes");

        Widget directoryCard = SaseipFluxUi.card(dirHeader, paginatedTable);

        return Div.of(registerCard, directoryCard).modifier(new Modifier().cssClass("saseip-split"));
    }

    public static Widget buildProyectos(List<Map<String, Object>> clientes,
                                        List<Map<String, Object>> proyectos,
                                        String selectedClienteId) {
        JettraFluxSelect createClientSelect = SaseipFluxUi.select("pry-cliente-create", "clienteId").required(true);
        JettraFluxSelect filterClientSelect = SaseipFluxUi.selectCompact("clienteId", "min-width: 190px; width: auto;");
        filterClientSelect.addOption("", "Todos los clientes", selectedClienteId == null || selectedClienteId.isBlank());

        for (Map<String, Object> c : clientes) {
            String cid = str(c.get("id"));
            String label = str(c.get("identificacion")) + " — " + str(c.get("nombreORazonSocial"));
            boolean selected = cid.equals(selectedClienteId);
            createClientSelect.addOption(cid, label, selected);
            filterClientSelect.addOption(cid, label, selected);
        }

        Div rowTelFax = Div.of(
                SaseipFluxUi.field("Teléfono en Obra", SaseipFluxUi.textInput("telefono", "", "", false)),
                SaseipFluxUi.field("Fax", SaseipFluxUi.textInput("fax", "", "", false))
        );
        rowTelFax.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div repRow1 = Div.of(
                SaseipFluxUi.field("Nombre Completo *", SaseipFluxUi.textInput("representanteNombre", "", "", true)),
                SaseipFluxUi.field("Cédula / RUC *", SaseipFluxUi.textInputWithId("rep-ident", "representanteIdentificacion", "", "", true))
        );
        repRow1.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div repRow2 = Div.of(
                SaseipFluxUi.field("DV", SaseipFluxUi.textInput("representanteDv", "0", "0", false)),
                SaseipFluxUi.field("Teléfono Directo", SaseipFluxUi.textInput("representanteTelefono", "", "", false))
        );
        repRow2.modifier(new Modifier().cssClass("saseip-grid-2"));

        Div repSection = Div.of(
                Div.of(Text.of("Representante Técnico en Obra (Ing. / Arq. Residente)"))
                        .modifier(new Modifier().style("font-size: 0.78rem; font-weight: 800; color: var(--primary); margin-bottom: 0.5rem;")),
                repRow1,
                repRow2
        );
        repSection.modifier(new Modifier().style("border-top: 1px solid var(--border-subtle); padding-top: 0.75rem; margin-top: 0.5rem;"));

        Form createForm = Form.of(
                SaseipFluxUi.field("Cliente Asociado *", createClientSelect),
                SaseipFluxUi.field("Denominación de la Obra / Proyecto *",
                        SaseipFluxUi.textInput("nombreProyecto", "Ej. Construcción Puente sobre Río La Villa", "", true)),
                SaseipFluxUi.field("Ubicación Física Detallada",
                        SaseipFluxUi.textInput("direccionUbicacion", "Prov. Los Santos, Distrito...", "", false)),
                rowTelFax,
                repSection,
                SaseipFluxUi.submitButton("➕ Asignar Número y Registrar Proyecto", "app-btn-success btn-full")
        ).action("/proyectos").method("POST");

        Widget createCard = SaseipFluxUi.card(
                SaseipFluxUi.sectionTitle("Registro de Proyecto por Cliente"),
                SaseipFluxUi.sectionSub("Requiere cliente registrado. El número secuencial se asigna automáticamente."),
                createForm
        );

        // Tabla de proyectos
        Form filterForm = Form.of(
                filterClientSelect,
                SaseipFluxUi.submitButton("Filtrar", "app-btn-secondary")
        ).action("/proyectos").method("GET");
        filterForm.modifier(new Modifier().cssClass("input-row"));

        Div listHeader = Div.of(
                SaseipFluxUi.sectionTitleNoMargin("Historial de Proyectos por Cliente"),
                filterForm
        );
        listHeader.modifier(new Modifier().style(
                "display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 0.5rem; margin-bottom: 0.85rem;"));

        List<List<Widget>> rows = new ArrayList<>();
        for (Map<String, Object> p : proyectos) {
            @SuppressWarnings("unchecked")
            Map<String, Object> rep = p.get("representante") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();

            Widget codeCell = Row.of(
                    SaseipFluxUi.monoColored(str(p.get("codigoProyecto")), "var(--success)"),
                    SaseipFluxUi.mutedInline(" (#" + str(p.get("numeroSecuencial")) + ")")
            ).modifier(new Modifier().style("display: flex; align-items: baseline; gap: 0.25rem;"));

            Widget locCell = Column.of(
                    Text.of(str(p.get("direccionUbicacion"))),
                    SaseipFluxUi.muted("Tel: " + str(p.get("telefono")))
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            Widget repCell = Column.of(
                    SaseipFluxUi.bold(str(rep.getOrDefault("nombreCompleto", "—"))),
                    SaseipFluxUi.muted("ID: " + str(rep.getOrDefault("identificacion", "—"))
                            + " | DV: " + str(rep.getOrDefault("digitoVerificador", "0"))
                            + " | Tel: " + str(rep.getOrDefault("telefono", "—")))
            ).modifier(new Modifier().style("display: flex; flex-direction: column;"));

            rows.add(List.of(
                    codeCell,
                    SaseipFluxUi.bold(str(p.get("nombreProyecto"))),
                    locCell,
                    repCell
            ));
        }

        Widget table = SaseipFluxUi.datatable(
                "proyectos-datatable",
                List.of("Código / No.", "Proyecto", "Ubicación / Contacto", "Residente de Obra"),
                rows,
                "No hay proyectos registrados para el filtro seleccionado.");

        Widget listCard = SaseipFluxUi.card(listHeader, table);

        return Div.of(createCard, listCard).modifier(new Modifier().cssClass("saseip-split"));
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
