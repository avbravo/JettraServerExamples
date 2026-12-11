package io.jettra.saseip.back.rest;

import io.jettra.rest.annotations.*;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.back.service.SaseipService;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.NormaEnsayo;
import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;
import io.jettra.server.openapi.annotations.Operation;
import io.jettra.server.openapi.annotations.Tag;

import java.util.Map;

/**
 * Recurso REST dedicado para la administración del catálogo de {@link NormaEnsayo} y sus tarifas.
 */
@Path("/api/v1/normas")
@Tag(name = "Normas de Ensayo", description = "Administración del catálogo de Normas ASTM/AASHTO y Tarifas")
public class NormaEnsayoResource {

    private final SaseipService service;

    public NormaEnsayoResource(SaseipService service) {
        this.service = service;
    }

    @GET
    @Path("")
    @PermitAll
    @Operation(summary = "Listar normas ASTM/AASHTO y tarifas (filtrables por categoría)")
    public void list(HttpRequest req, HttpResponse res) {
        String cat = req.getQueryParam("categoria");
        Map<String, String> catDescs = service.mapaDescripcionesCategoriasEnsayo();
        res.json(service.listarNormas(cat).stream()
                .map(n -> DomainMapper.toMap(n, catDescs))
                .toList());
    }

    @GET
    @Path("/{id}")
    @PermitAll
    @Operation(summary = "Obtener norma de ensayo por ID")
    public void getById(HttpRequest req, HttpResponse res) {
        NormaEnsayo n = service.getRepository().findNormaById(req.getPathParam("id"));
        if (n != null) {
            res.json(DomainMapper.toMap(n, service.mapaDescripcionesCategoriasEnsayo()));
        } else {
            res.status(404).json(Map.of("error", "Norma no encontrada"));
        }
    }

    @POST
    @Path("")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Crear nueva norma de ensayo y tarifa (requiere rol administrativo)")
    public void create(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            NormaEnsayo saved = service.guardarNorma(payload, null);
            res.status(201).json(DomainMapper.toMap(saved, service.mapaDescripcionesCategoriasEnsayo()));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @PUT
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Actualizar norma de ensayo o tarifa existente")
    public void update(HttpRequest req, HttpResponse res) {
        try {
            Map<?, ?> payload = req.getBodyAsJson(Map.class);
            NormaEnsayo saved = service.guardarNorma(payload, req.getPathParam("id"));
            res.json(DomainMapper.toMap(saved, service.mapaDescripcionesCategoriasEnsayo()));
        } catch (Exception e) {
            res.status(400).json(Map.of("error", e.getMessage()));
        }
    }

    @DELETE
    @Path("/{id}")
    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    @Operation(summary = "Eliminar norma de ensayo del catálogo")
    public void delete(HttpRequest req, HttpResponse res) {
        String id = req.getPathParam("id");
        boolean ok = service.getRepository().deleteNorma(id);
        if (ok) res.json(Map.of("deleted", true, "id", id));
        else res.status(404).json(Map.of("error", "Norma no encontrada: " + id));
    }
}
