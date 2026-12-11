package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.InformeExcelService;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.*;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.core.security.entity.JUser;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * Recurso REST de Operaciones e Informes de SASEIP / LSEMA:
 * Cotizaciones (RC-LSEMA-001 / DG-LSEMA-003), Órdenes de Trabajo (RC-LSEMA-002 / RA-LSEMA-018),
 * Facturación Externa, Reimpresión Universal, Matriz Anual RA-LSEMA-0002 y Exportación Excel (.xlsx).
 */
@Path("/api/v1")
@Tag(name = "Operaciones e Informes LSEMA", description = "Cotizaciones, Órdenes de Trabajo, Facturas, Reimpresión, Matriz RA-LSEMA-0002 y Excel")
public class SaseipOperacionesResource {

    private final SaseipService service;
    private final InformeExcelService informeService;

    public SaseipOperacionesResource(SaseipService service, InformeExcelService informeService) {
        this.service = service;
        this.informeService = informeService;
    }

    private static JUser currentUser(HttpRequest req) {
        Object attr = req.getAttribute("currentUser");
        return (attr instanceof JUser u) ? u : null;
    }

    private static String currentUsername(HttpRequest req) {
        JUser u = currentUser(req);
        if (u != null && u.username() != null && !u.username().isBlank()) {
            return u.username();
        }
        return "operador";
    }

    private String currentDisplayName(HttpRequest req) {
        JUser u = currentUser(req);
        return u != null ? service.resolverNombreUsuario(u) : "Operador LSEMA";
    }

    // ================= COTIZACIONES =================

    @GET
    @Path("/cotizaciones")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Listar cotizaciones emitidas (filtrables por departamentId)")
    public void listCotizaciones(HttpRequest req, HttpResponse res) {
        String departamentId = req.getQueryParam("departamentId");
        List<Cotizacion> base = (departamentId != null && !departamentId.isBlank())
                ? service.getRepository().findCotizacionesByDepartament(departamentId)
                : service.getRepository().findAllCotizaciones();
        List<Map<String, Object>> list = base.stream()
                .map(service::enriquecerCotizacion).toList();
        res.json(list);
    }

    @GET
    @Path("/cotizaciones/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Obtener cotización enriquecida con cliente, proyecto y cláusulas DG-LSEMA-003")
    public void getCotizacion(HttpRequest req, HttpResponse res) {
        Cotizacion c = service.getRepository().findCotizacionById(req.getPathParam("id"));
        if (c != null) res.json(service.enriquecerCotizacion(c));
        else res.status(404).json(Map.of("error", "Cotización no encontrada"));
    }

    @POST
    @Path("/cotizaciones")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Emitir cotización dinámica de N renglones con recálculo por Virtual Threads")
    public void createCotizacion(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Cotizacion saved = service.crearCotizacion(payload, currentUsername(req));
            res.status(201).json(service.enriquecerCotizacion(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    // ================= ÓRDENES DE TRABAJO =================

    @GET
    @Path("/ordenes")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Listar órdenes de trabajo (filtrables por departamento operativo y/o departamentId)")
    public void listOrdenes(HttpRequest req, HttpResponse res) {
        String deptoFilter = req.getQueryParam("departamento");
        String departamentId = req.getQueryParam("departamentId");
        List<OrdenTrabajo> all = (departamentId != null && !departamentId.isBlank())
                ? service.getRepository().findOrdenesByDepartament(departamentId)
                : service.getRepository().findAllOrdenes();
        if (deptoFilter != null && !deptoFilter.isBlank()) {
            Departamento d = DomainMapper.parseEnum(Departamento.class, deptoFilter, null);
            if (d != null) {
                all = all.stream().filter(o -> o.departamento() == d).toList();
            }
        }
        res.json(all.stream().map(service::enriquecerOrden).toList());
    }

    @GET
    @Path("/ordenes/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Obtener orden de trabajo enriquecida con técnicos, muestra e historial de ajustes")
    public void getOrden(HttpRequest req, HttpResponse res) {
        OrdenTrabajo o = service.getRepository().findOrdenById(req.getPathParam("id"));
        if (o != null) res.json(service.enriquecerOrden(o));
        else res.status(404).json(Map.of("error", "Orden de Trabajo no encontrada"));
    }

    @POST
    @Path("/ordenes")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Crear Orden de Trabajo desde Cotización o de forma autónoma")
    public void createOrden(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            OrdenTrabajo saved = service.crearOrdenTrabajo(payload, currentUsername(req));
            res.status(201).json(service.enriquecerOrden(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @POST
    @Path("/ordenes/{id}/ajuste")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Registrar ajuste auditable en Orden de Trabajo (solo roles autorizados)")
    public void ajustarOrden(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            BigDecimal nuevoCosto = DomainMapper.bd(payload, "costoNuevo", null);
            String motivo = DomainMapper.str(payload, "motivo");
            OrdenTrabajo updated = service.ajustarOrden(req.getPathParam("id"), nuevoCosto, motivo, currentUsername(req));
            res.json(service.enriquecerOrden(updated));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @POST
    @Path("/ordenes/{id}/anular")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Anular Orden de Trabajo con motivo obligatorio (sin borrado destructivo)")
    public void anularOrden(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            String motivo = DomainMapper.str(payload, "motivo");
            OrdenTrabajo anulada = service.anularOrden(req.getPathParam("id"), motivo, currentUsername(req));
            res.json(service.enriquecerOrden(anulada));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    // ================= FACTURACIÓN EXTERNA =================

    @GET
    @Path("/facturas")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Listar facturas emitidas (filtrables por departamentId)")
    public void listFacturas(HttpRequest req, HttpResponse res) {
        String departamentId = req.getQueryParam("departamentId");
        List<Factura> base = (departamentId != null && !departamentId.isBlank())
                ? service.getRepository().findFacturasByDepartament(departamentId)
                : service.getRepository().findAllFacturas();
        res.json(base.stream().map(service::enriquecerFactura).toList());
    }

    @GET
    @Path("/facturas/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Obtener factura enriquecida")
    public void getFactura(HttpRequest req, HttpResponse res) {
        Factura f = service.getRepository().findFacturaById(req.getPathParam("id"));
        if (f != null) res.json(service.enriquecerFactura(f));
        else res.status(404).json(Map.of("error", "Factura no encontrada"));
    }

    @POST
    @Path("/facturas")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Emitir factura externa desglosando servicios, transporte, honorarios y descuento")
    public void createFactura(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Factura saved = service.emitirFactura(payload, currentUsername(req));
            res.status(201).json(service.enriquecerFactura(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    // ================= REIMPRESIÓN UNIVERSAL =================

    @GET
    @Path("/reimprimir/{tipo}/{numero}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Buscar documento por tipo (COTIZACION, ORDEN, FACTURA) y número para reimpresión")
    public void reimprimir(HttpRequest req, HttpResponse res) {
        try {
            String tipo = req.getPathParam("tipo");
            long numero = Long.parseLong(req.getPathParam("numero").trim());
            String departamentId = req.getQueryParam("departamentId");
            Map<String, Object> doc = service.buscarParaReimpresion(tipo, numero, departamentId);
            if (doc != null) {
                doc.put("reimpresoPor", currentUsername(req));
                res.json(doc);
            } else {
                res.status(404).json(Map.of("error", "Documento no encontrado: " + tipo + " #" + numero));
            }
        } catch (NumberFormatException e) {
            res.status(400).json(Map.of("error", "El número de documento debe ser numérico"));
        }
    }

    // ================= INFORMES RA-LSEMA-0002 & EXCEL (.xlsx) =================

    @GET
    @Path("/informes/matriz-anual")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Matriz anual RA-LSEMA-0002 (12 meses x 8 categorías) firmada por el operador autenticado")
    public void matrizAnual(HttpRequest req, HttpResponse res) {
        int anio = parseIntOr(req.getQueryParam("anio"), LocalDate.now().getYear());
        Departamento depto = DomainMapper.parseEnum(Departamento.class, req.getQueryParam("departamento"), null);
        String metrica = req.getQueryParam("metrica") != null ? req.getQueryParam("metrica") : "INGRESOS";
        String seg = req.getQueryParam("segmentacion") != null ? req.getQueryParam("segmentacion") : "GLOBAL";

        List<FilaInformeMensualMatriz> filas = informeService.generarMatrizAnual(anio, depto, metrica, seg);
        BigDecimal totalAnual = filas.stream().map(FilaInformeMensualMatriz::totalMes)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("codigoFormulario", "RA-LSEMA-0002");
        resp.put("anio", anio);
        resp.put("departamento", depto != null ? depto.name() : "TODOS");
        resp.put("metrica", metrica.toUpperCase(Locale.ROOT));
        resp.put("segmentacion", seg.toUpperCase(Locale.ROOT));
        resp.put("emitidoPor", currentUsername(req));
        resp.put("emitidoPorNombre", currentDisplayName(req));
        resp.put("totalAnual", totalAnual.doubleValue());
        resp.put("filas", filas.stream().map(DomainMapper::toMap).toList());
        res.json(resp);
    }

    @GET
    @Path("/informes/mensual")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Reporte mensual normalizado de Cotizaciones u Órdenes de Trabajo")
    public void reporteMensual(HttpRequest req, HttpResponse res) {
        int anio = parseIntOr(req.getQueryParam("anio"), LocalDate.now().getYear());
        int mes = parseIntOr(req.getQueryParam("mes"), LocalDate.now().getMonthValue());
        String tipo = req.getQueryParam("tipo") != null ? req.getQueryParam("tipo") : "COTIZACION";
        List<FilaReporteCotizacionOrdenExcel> filas = informeService.generarReporteMensual(anio, mes, tipo);
        res.json(Map.of(
                "anio", anio,
                "mes", mes,
                "tipo", tipo.toUpperCase(Locale.ROOT),
                "emitidoPor", currentUsername(req),
                "emitidoPorNombre", currentDisplayName(req),
                "filas", filas.stream().map(DomainMapper::toMap).toList()
        ));
    }

    @GET
    @Path("/informes/exportar-xlsx")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Descargar reporte mensual en formato Microsoft Excel (.xlsx)")
    public void exportarXlsx(HttpRequest req, HttpResponse res) {
        int anio = parseIntOr(req.getQueryParam("anio"), LocalDate.now().getYear());
        int mes = parseIntOr(req.getQueryParam("mes"), LocalDate.now().getMonthValue());
        String tipo = req.getQueryParam("tipo") != null ? req.getQueryParam("tipo") : "COTIZACION";
        String operador = currentDisplayName(req);

        byte[] xlsx = informeService.exportarReporteMensualXlsx(anio, mes, tipo, operador);
        String filename = String.format("SASEIP_%s_%d_%02d.xlsx", tipo.toUpperCase(Locale.ROOT), anio, Math.max(0, mes));
        res.contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .header("Content-Disposition", "attachment; filename=\"" + filename + "\"")
                .body(xlsx);
    }

    private static int parseIntOr(String s, int def) {
        if (s == null || s.isBlank()) return def;
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }
}
