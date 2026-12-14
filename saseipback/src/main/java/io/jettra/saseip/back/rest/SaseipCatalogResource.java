package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.DatabaseBackupService;
import io.jettra.saseip.back.service.JettrabackCodec;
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
    private final DatabaseBackupService backupService;
    private final String database;
    private final int clusterNodes;

    public SaseipCatalogResource(SaseipService service, String database, int clusterNodes) {
        this(service, new DatabaseBackupService(service.getRepository(), database), database, clusterNodes);
    }

    public SaseipCatalogResource(SaseipService service, DatabaseBackupService backupService, String database, int clusterNodes) {
        this.service = service;
        this.backupService = backupService;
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
    @Path("/usuario/actual")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA", "VISITANTE"})
    @Operation(summary = "Obtener perfil y nombre completo del usuario autenticado")
    public void currentUserProfile(HttpRequest req, HttpResponse res) {
        Object attr = req.getAttribute("currentUser");
        if (attr instanceof io.jettra.server.core.security.entity.JUser u) {
            Set<String> mergedRoles = new LinkedHashSet<>();
            if (u.jRoles() != null) {
                u.jRoles().stream().filter(Objects::nonNull).map(r -> r.name()).forEach(mergedRoles::add);
            }
            UserAccount ua = service.getRepository().findUserAccountByUsername(u.username());
            if (ua != null && ua.roles() != null) {
                mergedRoles.addAll(ua.roles());
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("username", u.username());
            body.put("nombreCompleto", service.resolverNombreUsuario(u));
            body.put("email", u.email() != null ? u.email() : "");
            body.put("roles", List.copyOf(mergedRoles));
            body.put("institutionIds", ua != null ? ua.institutionIds() : List.of());
            body.put("campusIds", ua != null ? ua.campusIds() : List.of());
            body.put("departamentIds", ua != null ? ua.departamentIds() : List.of());
            List<Map<String, Object>> enrichedAssignments = new ArrayList<>();
            var repo = service.getRepository();
            List<UserRoleAssignment> effectiveAssignments = new ArrayList<>();
            if (ua != null) {
                if (ua.roleAssignments() != null && !ua.roleAssignments().isEmpty()) {
                    effectiveAssignments.addAll(ua.roleAssignments());
                } else if (!ua.departamentIds().isEmpty()) {
                    // Fallback para cuentas heredadas sin roleAssignments explícitos
                    String fallbackRole = ua.roles().stream()
                            .filter(r -> !"USER".equalsIgnoreCase(r) && !"ADMIN".equalsIgnoreCase(r)
                                    && !"MANAGER".equalsIgnoreCase(r) && !"DEMO".equalsIgnoreCase(r))
                            .findFirst()
                            .orElse(ua.roles().isEmpty() ? "SECRETARIA_RECEPCION" : ua.roles().get(0));
                    for (String depId : ua.departamentIds()) {
                        Departament dep = repo.findDepartamentById(depId);
                        effectiveAssignments.add(new UserRoleAssignment(
                                dep != null ? dep.institutionId() : DomainMapper.DEFAULT_INSTITUTION_ID,
                                dep != null ? dep.campusId() : DomainMapper.DEFAULT_CAMPUS_ID,
                                depId,
                                fallbackRole));
                    }
                }
            }
            if (effectiveAssignments.isEmpty()) {
                // Fallback para usuarios autenticados en JettraSecurityDB sin UserAccount persistido todavía
                List<String> businessRoles = mergedRoles.stream()
                        .filter(r -> r != null && !r.isBlank())
                        .map(r -> r.trim().toUpperCase(Locale.ROOT))
                        .filter(r -> !"USER".equals(r) && !"MANAGER".equals(r) && !"DEMO".equals(r))
                        .distinct()
                        .toList();
                String primary = businessRoles.stream().filter(r -> !"ADMIN".equals(r)).findFirst()
                        .orElse(businessRoles.contains("ADMIN") ? "ADMINISTRADOR" : "SECRETARIA_RECEPCION");
                effectiveAssignments.add(new UserRoleAssignment(
                        DomainMapper.DEFAULT_INSTITUTION_ID,
                        DomainMapper.DEFAULT_CAMPUS_ID,
                        DomainMapper.DEFAULT_DEPARTAMENT_ID,
                        primary));
            }
            for (UserRoleAssignment a : effectiveAssignments) {
                Institution inst = repo.findInstitutionById(a.institutionId());
                Campus camp = repo.findCampusById(a.campusId());
                Departament dep = repo.findDepartamentById(a.departamentId());
                String instCode = inst != null && !inst.code().isBlank() ? inst.code() : a.institutionId();
                String instName = inst != null && !inst.name().isBlank() ? inst.name() : instCode;
                String campName = camp != null && !camp.name().isBlank() ? camp.name() : a.campusId();
                String deptCode = dep != null && !dep.code().isBlank() ? dep.code() : a.departamentId();
                String deptName = dep != null && !dep.name().isBlank() ? dep.name() : deptCode;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("institutionId", a.institutionId());
                item.put("institutionCode", instCode);
                item.put("institutionName", instName);
                item.put("campusId", a.campusId());
                item.put("campusName", campName);
                item.put("departamentId", a.departamentId());
                item.put("departamentCode", deptCode);
                item.put("departamentName", deptName);
                item.put("role", a.role());
                item.put("label", instCode + " — " + campName + " — " + deptName + " — " + a.role());
                enrichedAssignments.add(item);
            }
            body.put("roleAssignments", enrichedAssignments);
            res.json(body);
        } else {
            res.status(401).json(Map.of("error", "Usuario no autenticado"));
        }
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
        body.put("acuerdosCount", repo.findAllAcuerdos().size());
        body.put("paisesCount", repo.findAllPaises().size());
        body.put("provinciasCount", repo.findAllProvincias().size());
        body.put("distritosCount", repo.findAllDistritos().size());
        body.put("corregimientosCount", repo.findAllCorregimientos().size());
        body.put("empresasCount", repo.findAllEmpresas().size());
        body.put("sucursalesCount", repo.findAllSucursales().size());
        body.put("institutionsCount", repo.findAllInstitutions().size());
        body.put("campusesCount", repo.findAllCampuses().size());
        body.put("departamentsCount", repo.findAllDepartaments().size());
        body.put("usuariosCount", repo.findAllUserAccounts().size());
        body.put("proyectosCount", repo.findAllProyectos().size());
        body.put("tecnicosCount", repo.count());
        body.put("normasCount", repo.findAllNormas().size());
        body.put("cotizacionesCount", repo.findAllCotizaciones().size());
        body.put("ordenesCount", repo.findAllOrdenes().size());
        body.put("facturasCount", repo.findAllFacturas().size());
        body.put("sucursales", repo.findAllSucursales().stream().map(DomainMapper::toMap).toList());
        res.json(body);
    }

    @GET
    @Path("/system/backup")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Exportar respaldo completo JSON de todos los buckets de la base de datos JettraStore (RF-27)")
    public void exportBackup(HttpRequest req, HttpResponse res) {
        Object attr = req.getAttribute("currentUser");
        String exportedBy = (attr instanceof io.jettra.server.core.security.entity.JUser u && u.username() != null)
                ? service.resolverNombreUsuario(u)
                : "Administrador";
        Map<String, Object> backup = service.getRepository().exportDatabaseBackup(exportedBy);
        if ("jettraback".equalsIgnoreCase(req.getQueryParam("format"))) {
            downloadJettraback(req, res);
            return;
        }
        if ("true".equalsIgnoreCase(req.getQueryParam("download"))) {
            String fileName = backupService.buildBackupFileName();
            res.header("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
        }
        res.json(backup);
    }

    @GET
    @Path("/system/backup/download")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Descargar respaldo compacto binario en formato .jettraback (<base-de-dato><yyyyMMddHHmmss>.jettraback)")
    public void downloadJettraback(HttpRequest req, HttpResponse res) {
        try {
            Object attr = req.getAttribute("currentUser");
            String exportedBy = (attr instanceof io.jettra.server.core.security.entity.JUser u && u.username() != null)
                    ? service.resolverNombreUsuario(u)
                    : "Administrador";
            JettrabackCodec.EncodedBackup encoded = backupService.exportJettraback(exportedBy);
            String fileName = backupService.buildBackupFileName();
            res.header("Content-Type", JettrabackCodec.CONTENT_TYPE)
                    .header("Content-Disposition", "attachment; filename=\"" + fileName + "\"")
                    .header("X-Jettraback-Filename", fileName)
                    .header("X-Jettraback-Raw-Bytes", String.valueOf(encoded.rawJsonBytes()))
                    .header("X-Jettraback-Saved-Percent", String.valueOf(encoded.spaceSavedPercent()))
                    .body(encoded.bytes());
        } catch (Exception e) {
            res.status(500).json(Map.of("error", e.getMessage() != null ? e.getMessage() : "Error generando .jettraback", "status", 500));
        }
    }

    @POST
    @Path("/system/backup/save")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Crear backup compacto .jettraback y guardarlo en el directorio seleccionado (<base-de-dato><fecha-hora-minutos-segundos>.jettraback)")
    public void createBackupOnDisk(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            String directory = DomainMapper.str(payload, "directory", req.getQueryParam("directory"));
            Object attr = req.getAttribute("currentUser");
            String exportedBy = (attr instanceof io.jettra.server.core.security.entity.JUser u && u.username() != null)
                    ? service.resolverNombreUsuario(u)
                    : "Administrador";
            Map<String, Object> result = backupService.createBackupInDirectory(directory, exportedBy);
            res.status(201).json(result);
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage() != null ? e.getMessage() : "Error generando backup .jettraback", "status", 400));
        }
    }

    @GET
    @Path("/system/backup/files")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Listar los archivos .jettraback existentes en un directorio del disco")
    public void listBackupFiles(HttpRequest req, HttpResponse res) {
        try {
            String directory = req.getQueryParam("directory");
            res.json(backupService.listBackupsInDirectory(directory));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage() != null ? e.getMessage() : "Error listando respaldos .jettraback", "status", 400));
        }
    }

    @POST
    @Path("/system/backup/migrate")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Subir respaldo .jettraback desde disco y migrar/restaurar la base de datos (botón MIGRAR)")
    public void migrateBackup(HttpRequest req, HttpResponse res) {
        try {
            Object attr = req.getAttribute("currentUser");
            String restoredBy = (attr instanceof io.jettra.server.core.security.entity.JUser u && u.username() != null)
                    ? service.resolverNombreUsuario(u)
                    : "Administrador";
            String ct = req.getHeader("Content-Type");
            Map<String, Object> result;
            if (ct != null && (ct.toLowerCase(Locale.ROOT).contains("application/x-jettraback")
                    || ct.toLowerCase(Locale.ROOT).contains("application/octet-stream"))) {
                String mode = req.getQueryParam("mode");
                String fileName = req.getQueryParam("fileName");
                result = backupService.migrateFromBytes(req.getBody(), fileName, mode, restoredBy);
            } else {
                Map<?, ?> payload = req.getBodyAsJson(Map.class);
                String mode = DomainMapper.str(payload, "mode", req.getQueryParam("mode"));
                result = backupService.migrateFromPayload(payload, mode, restoredBy);
            }
            res.json(result);
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage() != null ? e.getMessage() : "Error migrando respaldo .jettraback", "status", 400));
        }
    }

    @POST
    @Path("/system/restore")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR"})
    @Operation(summary = "Restaurar respaldo JSON de la base de datos JettraStore en modo MERGE o REPLACE (RF-27)")
    public void restoreBackup(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            String mode = DomainMapper.str(payload, "mode", req.getQueryParam("mode"));
            Object attr = req.getAttribute("currentUser");
            String restoredBy = (attr instanceof io.jettra.server.core.security.entity.JUser u && u.username() != null)
                    ? service.resolverNombreUsuario(u)
                    : "Administrador";
            Map<String, Object> result = service.getRepository().restoreDatabaseBackup(payload, mode, restoredBy);
            res.json(result);
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage(), "status", 400));
        }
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
    @Operation(summary = "Listar proyectos (opcionalmente filtrados por clienteId y/o departamentId)")
    public void listProyectos(HttpRequest req, HttpResponse res) {
        String clienteId = req.getQueryParam("clienteId");
        String departamentId = req.getQueryParam("departamentId");
        List<Proyecto> list = service.buscarProyectos(clienteId, departamentId);
        res.json(list.stream().map(DomainMapper::toMap).toList());
    }

    @GET
    @Path("/proyectos/siguiente-numero")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    @Operation(summary = "Asignar siguiente número secuencial de proyecto para el departamento indicado")
    public void nextProyectoNumero(HttpRequest req, HttpResponse res) {
        String departamentId = req.getQueryParam("departamentId");
        Departament dep = service.resolverDepartament(
                departamentId != null ? Map.of("departamentId", departamentId) : Map.of(), null);
        long num = service.getRepository().nextNumeroProyecto(dep.id());
        String codigo = DomainMapper.DEFAULT_DEPARTAMENT_ID.equalsIgnoreCase(dep.id())
                ? String.format("PRY-%04d", num)
                : String.format("%s-PRY-%04d", dep.code(), num);
        res.json(Map.of(
                "numeroSecuencial", num,
                "codigoProyecto", codigo,
                "departamentId", dep.id(),
                "departamentCode", dep.code()));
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

    // ================= CLAUSULAS =================

    @GET
    @Path("/clausulas")
    @PermitAll
    @Operation(summary = "Listar cláusulas estándar DG-LSEMA-003 (generales 1-6, 9-10 y específicas)")
    public void listClausulas(HttpRequest req, HttpResponse res) {
        res.json(service.getRepository().findAllClausulas().stream().map(DomainMapper::toMap).toList());
    }
}
