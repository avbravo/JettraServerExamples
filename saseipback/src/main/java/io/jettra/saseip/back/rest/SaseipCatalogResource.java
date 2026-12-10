package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.*;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Recurso REST de Catálogos Maestros SASEIP / LSEMA:
 * Clientes (DG-LSEMA-013), Proyectos, Normas ASTM/AASHTO, Cláusulas DG-LSEMA-003 y Telemetría.
 */
@Path("/api/v1")
@Tag(name = "Catálogos SASEIP / LSEMA", description = "Clientes DG-LSEMA-013, Proyectos, Normas ASTM, Cláusulas y Sistema")
public class SaseipCatalogResource {

    private final SaseipService service;
    private final String database;
    private final int clusterNodes;

    public SaseipCatalogResource(SaseipService service, String database, int clusterNodes) {
        this.service = service;
        this.database = database;
        this.clusterNodes = clusterNodes;
    }

    // ================= SISTEMA / TELEMETRÍA =================

    @GET
    @Path("/system/ping")
    @PermitAll
    @Operation(summary = "Ping de disponibilidad y reloj UTC-5 del servidor SASEIP")
    public void ping(HttpRequest req, HttpResponse res) {
        ZonedDateTime panamaNow = ZonedDateTime.now(ZoneOffset.ofHours(-5));
        res.json(Map.of(
                "status", "UP",
                "service", "SASEIPBACK",
                "database", database,
                "clusterNodes", clusterNodes,
                "serverTimeUtc5", panamaNow.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC-5'")),
                "timestamp", Instant.now().toString()
        ));
    }

    @GET
    @Path("/system/info")
    @PermitAll
    @Operation(summary = "Resumen institucional y contadores de SASEIP / LSEMA")
    public void info(HttpRequest req, HttpResponse res) {
        var repo = service.getRepository();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", "SASEIPBACK");
        body.put("institucion", "Universidad Tecnológica de Panamá - Centro Regional de Azuero");
        body.put("laboratorio", "Laboratorio de Suelos y Ensayo de Materiales (LSEMA)");
        body.put("database", database);
        body.put("javaVersion", System.getProperty("java.version"));
        body.put("clientesCount", repo.findAllClientes().size());
        body.put("paisesCount", repo.findAllPaises().size());
        body.put("provinciasCount", repo.findAllProvincias().size());
        body.put("distritosCount", repo.findAllDistritos().size());
        body.put("corregimientosCount", repo.findAllCorregimientos().size());
        body.put("empresasCount", repo.findAllEmpresas().size());
        body.put("sucursalesCount", repo.findAllSucursales().size());
        body.put("proyectosCount", repo.findAllProyectos().size());
        body.put("tecnicosCount", repo.count());
        body.put("normasCount", repo.findAllNormas().size());
        body.put("cotizacionesCount", repo.findAllCotizaciones().size());
        body.put("ordenesCount", repo.findAllOrdenes().size());
        body.put("facturasCount", repo.findAllFacturas().size());
        body.put("sucursales", repo.findAllSucursales().stream().map(DomainMapper::toMap).toList());
        res.json(body);
    }

    // ================= EMPRESAS E INSTITUCIONES =================

    @GET
    @Path("/empresas")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Listar o buscar empresas/instituciones por nombre, siglas o RUC")
    public void listEmpresas(HttpRequest req, HttpResponse res) {
        String q = req.getQueryParam("q");
        res.json(service.buscarEmpresas(q).stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/empresas/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Obtener empresa/institución por ID")
    public void getEmpresa(HttpRequest req, HttpResponse res) {
        EmpresaInstitucion e = service.getRepository().findEmpresaById(req.getPathParam("id"));
        if (e != null) res.json(DomainMapper.toMap(e));
        else res.status(404).json(Map.of("error", "Empresa no encontrada"));
    }

    @POST
    @Path("/empresas")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Registrar nueva empresa/institución")
    public void createEmpresa(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            EmpresaInstitucion saved = service.crearOActualizarEmpresa(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/empresas/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Actualizar empresa/institución existente")
    public void updateEmpresa(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            EmpresaInstitucion saved = service.crearOActualizarEmpresa(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/empresas/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Eliminar empresa/institución por ID")
    public void deleteEmpresa(HttpRequest req, HttpResponse res) {
        try {
            String id = req.getPathParam("id");
            boolean deleted = service.eliminarEmpresa(id);
            if (deleted) res.json(Map.of("deleted", true, "id", id));
            else res.status(404).json(Map.of("error", "Empresa no encontrada: " + id));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    // ================= SUCURSALES (ASOCIADAS A EMPRESAS) =================

    @GET
    @Path("/sucursales")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Listar sucursales (filtrables por empresaId y búsqueda q)")
    public void listSucursales(HttpRequest req, HttpResponse res) {
        String empresaId = req.getQueryParam("empresaId");
        String q = req.getQueryParam("q");
        res.json(service.buscarSucursales(empresaId, q).stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/sucursales/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Obtener sucursal por ID")
    public void getSucursal(HttpRequest req, HttpResponse res) {
        Sucursal s = service.getRepository().findSucursalById(req.getPathParam("id"));
        if (s != null) res.json(DomainMapper.toMap(s));
        else res.status(404).json(Map.of("error", "Sucursal no encontrada"));
    }

    @POST
    @Path("/sucursales")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Registrar nueva sucursal asociada a una empresa")
    public void createSucursal(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Sucursal saved = service.crearOActualizarSucursal(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/sucursales/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Actualizar sucursal existente")
    public void updateSucursal(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Sucursal saved = service.crearOActualizarSucursal(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/sucursales/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Eliminar sucursal por ID")
    public void deleteSucursal(HttpRequest req, HttpResponse res) {
        String id = req.getPathParam("id");
        boolean deleted = service.getRepository().deleteSucursal(id);
        if (deleted) res.json(Map.of("deleted", true, "id", id));
        else res.status(404).json(Map.of("error", "Sucursal no encontrada: " + id));
    }

    // ================= CLIENTES (DG-LSEMA-013) =================

    private Map<String, Object> toClienteResponse(Cliente c) {
        Map<String, Object> map = new LinkedHashMap<>(DomainMapper.toMap(c));
        map.put("_version", service.getRepository().findClienteVersion(c.id()));
        return map;
    }

    @GET
    @Path("/clientes")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Listar o buscar clientes por Cédula, RUC, Nombre o Correo")
    public void listClientes(HttpRequest req, HttpResponse res) {
        String q = req.getQueryParam("q");
        List<Map<String, Object>> list = service.buscarClientes(q).stream().map(this::toClienteResponse).toList();
        res.json(list);
    }

    @GET
    @Path("/clientes/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Obtener cliente por ID")
    public void getCliente(HttpRequest req, HttpResponse res) {
        Cliente c = service.getRepository().findClienteById(req.getPathParam("id"));
        if (c != null) res.json(toClienteResponse(c));
        else res.status(404).json(Map.of("error", "Cliente no encontrado"));
    }

    @POST
    @Path("/clientes")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Registrar nuevo cliente (Formulario DG-LSEMA-013)")
    public void createCliente(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Cliente saved = service.crearOActualizarCliente(payload, null);
            res.status(201).json(toClienteResponse(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/clientes/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Actualizar datos del cliente")
    public void updateCliente(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Cliente saved = service.crearOActualizarCliente(payload, req.getPathParam("id"));
            res.json(toClienteResponse(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/clientes/{id}/corregir-identificacion")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Corregir Cédula/RUC histórico erróneo conservando integridad referencial")
    public void corregirIdentificacion(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            String nuevaId = DomainMapper.str(payload, "identificacionCorrecta");
            String nuevoDv = DomainMapper.str(payload, "digitoVerificador");
            Cliente updated = service.corregirIdentificacionCliente(req.getPathParam("id"), nuevaId, nuevoDv);
            res.json(toClienteResponse(updated));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/clientes/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Eliminar cliente por ID")
    public void deleteCliente(HttpRequest req, HttpResponse res) {
        String id = req.getPathParam("id");
        boolean deleted = service.getRepository().deleteCliente(id);
        if (deleted) {
            res.json(Map.of("deleted", true, "id", id));
        } else {
            res.status(404).json(Map.of("error", "Cliente no encontrado: " + id));
        }
    }

    // ================= PROYECTOS =================

    @GET
    @Path("/proyectos")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"})
    @Operation(summary = "Listar proyectos (opcionalmente filtrados por clienteId)")
    public void listProyectos(HttpRequest req, HttpResponse res) {
        String clienteId = req.getQueryParam("clienteId");
        List<Proyecto> list = (clienteId != null && !clienteId.isBlank())
                ? service.getRepository().findProyectosByCliente(clienteId)
                : service.getRepository().findAllProyectos();
        res.json(list.stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/proyectos/siguiente-numero")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Asignar siguiente número secuencial de proyecto")
    public void nextProyectoNumero(HttpRequest req, HttpResponse res) {
        long num = service.getRepository().nextNumeroProyecto();
        res.json(Map.of("numeroSecuencial", num, "codigoProyecto", String.format("PRY-%04d", num)));
    }

    @POST
    @Path("/proyectos")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Registrar proyecto vinculado a cliente con representante en obra")
    public void createProyecto(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Proyecto saved = service.crearOActualizarProyecto(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/proyectos/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Actualizar proyecto existente")
    public void updateProyecto(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            Proyecto saved = service.crearOActualizarProyecto(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/proyectos/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Eliminar proyecto por ID")
    public void deleteProyecto(HttpRequest req, HttpResponse res) {
        String id = req.getPathParam("id");
        boolean deleted = service.getRepository().deleteProyecto(id);
        if (deleted) {
            res.json(Map.of("deleted", true, "id", id));
        } else {
            res.status(404).json(Map.of("error", "Proyecto no encontrado: " + id));
        }
    }

    // ================= NORMAS Y CLAUSULAS =================

    @GET
    @Path("/normas")
    @PermitAll
    @Operation(summary = "Listar normas ASTM/AASHTO y tarifas (filtrables por categoría)")
    public void listNormas(HttpRequest req, HttpResponse res) {
        String cat = req.getQueryParam("categoria");
        res.json(service.listarNormas(cat).stream().map(DomainMapper::toMap).toList());
    }

    @POST
    @Path("/normas")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Crear o actualizar norma de ensayo y tarifa (requiere rol administrativo)")
    public void saveNorma(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            NormaEnsayo saved = service.guardarNorma(payload, null);
            res.status(201).json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/normas/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Actualizar tarifa o descripción de norma existente")
    public void updateNorma(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            NormaEnsayo saved = service.guardarNorma(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/normas/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Eliminar norma del catálogo")
    public void deleteNorma(HttpRequest req, HttpResponse res) {
        boolean ok = service.getRepository().deleteNorma(req.getPathParam("id"));
        if (ok) res.json(Map.of("deleted", true, "id", req.getPathParam("id")));
        else res.status(404).json(Map.of("error", "Norma no encontrada"));
    }

    @GET
    @Path("/clausulas")
    @PermitAll
    @Operation(summary = "Listar cláusulas estándar DG-LSEMA-003 (generales 1-6, 9-10 y específicas)")
    public void listClausulas(HttpRequest req, HttpResponse res) {
        res.json(service.getRepository().findAllClausulas().stream().map(DomainMapper::toMap).toList());
    }
}
