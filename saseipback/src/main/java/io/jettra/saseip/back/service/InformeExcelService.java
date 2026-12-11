package io.jettra.saseip.back.service;

import io.jettra.saseip.back.repository.SaseipJettraRepository;
import io.jettra.saseip.domain.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Motor de Informes Administrativos (RA-LSEMA-0002) y generación de planillas Excel (.xlsx)
 * con firma estricta del usuario autenticado (sin firmas en código duro).
 */
public class InformeExcelService {

    private static final String[] MESES = {
            "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
            "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    };

    private final SaseipJettraRepository repo;

    public InformeExcelService(SaseipJettraRepository repo) {
        this.repo = repo;
    }

    /**
     * Genera la matriz anual RA-LSEMA-0002 (12 meses x 8 categorías de ensayo).
     *
     * @param anio         año fiscal
     * @param departamento PRODUCCION, CENTRO_EXPERIMENTAL, AGRIMENSURA o null (todos)
     * @param metrica      INGRESOS o CANTIDAD
     * @param segmentacion GLOBAL, INTERNA, EXTERNA, CONVENIO_ACUERDO, APOYO, ANULADAS
     */
    public List<FilaInformeMensualMatriz> generarMatrizAnual(
            int anio, Departamento departamento, String metrica, String segmentacion) {

        boolean porCantidad = "CANTIDAD".equalsIgnoreCase(metrica);
        String seg = (segmentacion == null || segmentacion.isBlank()) ? "GLOBAL" : segmentacion.trim().toUpperCase(Locale.ROOT);

        List<OrdenTrabajo> filtradas = repo.findAllOrdenes().stream()
                .filter(o -> o.fechaRegistro() != null && o.fechaRegistro().getYear() == anio)
                .filter(o -> departamento == null || o.departamento() == departamento)
                .filter(o -> coincideSegmentacion(o, seg))
                .toList();

        List<String> categoriasBase = List.of(
                CategoriaEnsayo.CAPACIDAD_SOPORTE_SUELO,
                CategoriaEnsayo.COMPRESION_BLOQUES_CILINDROS_VIGUETAS,
                CategoriaEnsayo.SUELO_SUBRASANTES_SUB_BASE_BASE,
                CategoriaEnsayo.OTROS,
                CategoriaEnsayo.PERCOLACION,
                CategoriaEnsayo.CONCRETO,
                CategoriaEnsayo.MATERIALES,
                CategoriaEnsayo.AGRIMENSURA
        );

        List<FilaInformeMensualMatriz> filas = new ArrayList<>(12);
        for (int mes = 1; mes <= 12; mes++) {
            final int m = mes;
            Map<String, BigDecimal> acum = new LinkedHashMap<>();
            for (String cat : categoriasBase) {
                acum.put(cat, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            }
            for (OrdenTrabajo o : filtradas) {
                if (o.fechaRegistro().getMonthValue() == m) {
                    String cat = CategoriaEnsayo.normalizeCodigo(o.categoriaEnsayo());
                    if (!acum.containsKey(cat)) {
                        cat = CategoriaEnsayo.OTROS;
                    }
                    BigDecimal delta = porCantidad ? BigDecimal.ONE : o.granTotal();
                    acum.put(cat, acum.get(cat).add(delta).setScale(2, RoundingMode.HALF_UP));
                }
            }
            BigDecimal totalMes = acum.values().stream()
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);

            filas.add(new FilaInformeMensualMatriz(
                    MESES[mes - 1],
                    mes,
                    acum.get(CategoriaEnsayo.CAPACIDAD_SOPORTE_SUELO),
                    acum.get(CategoriaEnsayo.COMPRESION_BLOQUES_CILINDROS_VIGUETAS),
                    acum.get(CategoriaEnsayo.SUELO_SUBRASANTES_SUB_BASE_BASE),
                    acum.get(CategoriaEnsayo.OTROS),
                    acum.get(CategoriaEnsayo.PERCOLACION),
                    acum.get(CategoriaEnsayo.CONCRETO),
                    acum.get(CategoriaEnsayo.MATERIALES),
                    acum.get(CategoriaEnsayo.AGRIMENSURA),
                    totalMes
            ));
        }
        return filas;
    }

    private static boolean coincideSegmentacion(OrdenTrabajo o, String seg) {
        if ("ANULADAS".equals(seg)) {
            return o.estado() == EstadoDocumento.ANULADO;
        }
        if (o.estado() == EstadoDocumento.ANULADO) {
            return false;
        }
        return switch (seg) {
            case "INTERNA" -> o.tipoServicio() == TipoServicioOrden.INTERNA;
            case "EXTERNA" -> o.tipoServicio() == TipoServicioOrden.EXTERNA;
            case "CONVENIO_ACUERDO" -> o.tipoServicio() == TipoServicioOrden.CONVENIO_ACUERDO;
            case "APOYO" -> o.tipoServicio() == TipoServicioOrden.APOYO;
            default -> true; // GLOBAL
        };
    }

    public List<FilaReporteCotizacionOrdenExcel> generarReporteMensual(int anio, int mes, String tipoDocumento) {
        boolean esOrden = "ORDEN".equalsIgnoreCase(tipoDocumento);
        List<FilaReporteCotizacionOrdenExcel> filas = new ArrayList<>();

        if (esOrden) {
            for (OrdenTrabajo o : repo.findAllOrdenes()) {
                if (o.fechaRegistro() != null && o.fechaRegistro().getYear() == anio
                        && (mes <= 0 || o.fechaRegistro().getMonthValue() == mes)) {
                    Cliente c = repo.findClienteById(o.clienteId());
                    Proyecto p = repo.findProyectoById(o.proyectoId());
                    String nombreCli = c != null ? c.nombreORazonSocial() : o.clienteId();
                    String detalle = o.items().stream().map(i -> i.codigoNorma() + " - " + i.descripcion())
                            .reduce((a, b) -> a + "; " + b).orElse(o.descripcionMuestra());
                    String resp = (p != null && p.representante() != null)
                            ? p.representante().nombreCompleto() : o.usuarioRegistroId();
                    filas.add(new FilaReporteCotizacionOrdenExcel(
                            o.numeroOrden(), o.fechaRegistro(), nombreCli, detalle,
                            o.granTotal(), resp, o.usuarioRegistroId()));
                }
            }
        } else {
            for (Cotizacion cot : repo.findAllCotizaciones()) {
                if (cot.fechaEmision() != null && cot.fechaEmision().getYear() == anio
                        && (mes <= 0 || cot.fechaEmision().getMonthValue() == mes)) {
                    Cliente c = repo.findClienteById(cot.clienteId());
                    Proyecto p = repo.findProyectoById(cot.proyectoId());
                    String nombreCli = c != null ? c.nombreORazonSocial() : cot.clienteId();
                    String detalle = cot.items().stream().map(i -> i.codigoNorma() + " - " + i.descripcion())
                            .reduce((a, b) -> a + "; " + b).orElse(cot.observacion());
                    String resp = (p != null && p.representante() != null)
                            ? p.representante().nombreCompleto() : cot.usuarioEmisorId();
                    filas.add(new FilaReporteCotizacionOrdenExcel(
                            cot.numeroCotizacion(), cot.fechaEmision(), nombreCli, detalle,
                            cot.costoTotal(), resp, cot.usuarioEmisorId()));
                }
            }
        }
        filas.sort(Comparator.comparingLong(FilaReporteCotizacionOrdenExcel::secuencial));
        return filas;
    }

    /**
     * Genera un archivo Excel (.xlsx / OOXML SpreadsheetML) válido en memoria en Java puro
     * sin dependencias externas pesadas.
     */
    public byte[] exportarReporteMensualXlsx(int anio, int mes, String tipoDocumento, String operadorAutenticado) {
        List<FilaReporteCotizacionOrdenExcel> filas = generarReporteMensual(anio, mes, tipoDocumento);
        String titulo = ("ORDEN".equalsIgnoreCase(tipoDocumento) ? "Órdenes de Trabajo" : "Cotizaciones")
                + " - " + (mes >= 1 && mes <= 12 ? MESES[mes - 1] : "Anual") + " " + anio;

        StringBuilder sheet = new StringBuilder();
        sheet.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sheet.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        sheet.append("<sheetData>");

        int rowNum = 1;
        sheet.append(xmlRow(rowNum++, List.of("Universidad Tecnológica de Panamá - Centro Regional de Azuero (LSEMA)")));
        sheet.append(xmlRow(rowNum++, List.of("Reporte Operativo de " + titulo + " | Emitido por: " + operadorAutenticado)));
        sheet.append(xmlRow(rowNum++, List.of(
                "No", "Fecha", "Nombre Cliente", "Detalle del Servicio",
                "Costo (B/.)", "Nombre del Responsable", "Realizado por")));

        BigDecimal granTotal = BigDecimal.ZERO;
        for (FilaReporteCotizacionOrdenExcel f : filas) {
            granTotal = granTotal.add(f.costoBalboas());
            sheet.append(xmlRow(rowNum++, List.of(
                    String.valueOf(f.secuencial()),
                    f.fecha() != null ? f.fecha().toString() : "",
                    f.nombreCliente(),
                    f.detalleCotizacion(),
                    f.costoBalboas().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                    f.responsableTecnico(),
                    f.emitidoPorUsuario()
            )));
        }
        sheet.append(xmlRow(rowNum, List.of(
                "", "", "TOTAL GENERAL (B/.)", "",
                granTotal.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                "Operador: " + operadorAutenticado, "")));

        sheet.append("</sheetData></worksheet>");

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {

            addZipEntry(zos, "[Content_Types].xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                      <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                      <Default Extension="xml" ContentType="application/xml"/>
                      <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                      <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                    </Types>
                    """);

            addZipEntry(zos, "_rels/.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                    </Relationships>
                    """);

            addZipEntry(zos, "xl/workbook.xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets>
                        <sheet name="Reporte_LSEMA" sheetId="1" r:id="rId1"/>
                      </sheets>
                    </workbook>
                    """);

            addZipEntry(zos, "xl/_rels/workbook.xml.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                    </Relationships>
                    """);

            addZipEntry(zos, "xl/worksheets/sheet1.xml", sheet.toString());
            zos.finish();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Error generando archivo Excel .xlsx: " + e.getMessage(), e);
        }
    }

    private static void addZipEntry(ZipOutputStream zos, String name, String content) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    private static String xmlRow(int rowIndex, List<String> cells) {
        StringBuilder sb = new StringBuilder();
        sb.append("<row r=\"").append(rowIndex).append("\">");
        for (int i = 0; i < cells.size(); i++) {
            char col = (char) ('A' + i);
            String val = escapeXml(cells.get(i));
            sb.append("<c r=\"").append(col).append(rowIndex).append("\" t=\"inlineStr\"><is><t>")
                    .append(val).append("</t></is></c>");
        }
        sb.append("</row>");
        return sb.toString();
    }

    private static String escapeXml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
