package io.jettra.saseip.web.client;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

import java.util.List;
import java.util.Map;

/**
 * Contrato Eclipse MicroProfile Rest Client 3.0 para consumir los microservicios de {@code SASEIPBACK}.
 */
@RegisterRestClient(configKey = "saseip-backend")
@Path("/api/v1")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public interface SaseipBackendRestClient extends AutoCloseable {

    @GET
    @Path("/system/info")
    Map<String, Object> getSystemInfo();

    // ---- RF-27: Backup y Restore de Base de Datos ----

    @GET
    @Path("/system/backup")
    Map<String, Object> exportBackup(@HeaderParam("Authorization") String auth);

    @POST
    @Path("/system/restore")
    Map<String, Object> restoreBackup(@HeaderParam("Authorization") String auth, Map<String, Object> payload);

    // ---- RF-25 / RF-26: Gestión Granular de Permisos por Rol ----

    @GET
    @Path("/permisos/catalogo")
    Map<String, Object> getPermissionsCatalog(@HeaderParam("Authorization") String auth);

    @GET
    @Path("/permisos/roles")
    List<Map<String, Object>> listRoleDefinitions(@HeaderParam("Authorization") String auth);

    @POST
    @Path("/permisos/roles")
    Map<String, Object> createRoleDefinition(@HeaderParam("Authorization") String auth, Map<String, Object> body);

    @GET
    @Path("/permisos/rol/{rolId}")
    Map<String, Object> getRolePermissions(@HeaderParam("Authorization") String auth, @PathParam("rolId") String rolId);

    @PUT
    @Path("/permisos/rol/{rolId}")
    Map<String, Object> saveRolePermissions(@HeaderParam("Authorization") String auth, @PathParam("rolId") String rolId, Map<String, Object> body);

    @POST
    @Path("/permisos")
    Map<String, Object> savePermissionsPost(@HeaderParam("Authorization") String auth, Map<String, Object> body);

    @DELETE
    @Path("/permisos/rol/{rolId}")
    Map<String, Object> deleteRolePermissions(@HeaderParam("Authorization") String auth, @PathParam("rolId") String rolId);

    @GET
    @Path("/permisos/efectivos")
    Map<String, Object> getEffectivePermissions(@HeaderParam("Authorization") String auth);

    // ---- RF-22: Institutions, Campuses, Departaments & Usuarios ----

    @GET
    @Path("/institutions")
    List<Map<String, Object>> listInstitutions(@HeaderParam("Authorization") String auth, @QueryParam("q") String query);

    @GET
    @Path("/institutions/{id}")
    Map<String, Object> getInstitution(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @POST
    @Path("/institutions")
    Map<String, Object> createInstitution(@HeaderParam("Authorization") String auth, Map<String, Object> body);

    @PUT
    @Path("/institutions/{id}")
    Map<String, Object> updateInstitution(@HeaderParam("Authorization") String auth, @PathParam("id") String id, Map<String, Object> body);

    @DELETE
    @Path("/institutions/{id}")
    Map<String, Object> deleteInstitution(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/campuses")
    List<Map<String, Object>> listCampuses(@HeaderParam("Authorization") String auth, @QueryParam("institutionId") String institutionId, @QueryParam("q") String query);

    @GET
    @Path("/campuses/{id}")
    Map<String, Object> getCampus(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @POST
    @Path("/campuses")
    Map<String, Object> createCampus(@HeaderParam("Authorization") String auth, Map<String, Object> body);

    @PUT
    @Path("/campuses/{id}")
    Map<String, Object> updateCampus(@HeaderParam("Authorization") String auth, @PathParam("id") String id, Map<String, Object> body);

    @DELETE
    @Path("/campuses/{id}")
    Map<String, Object> deleteCampus(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/departaments")
    List<Map<String, Object>> listDepartaments(@HeaderParam("Authorization") String auth, @QueryParam("institutionId") String institutionId, @QueryParam("campusId") String campusId, @QueryParam("q") String query);

    @GET
    @Path("/departaments/{id}")
    Map<String, Object> getDepartament(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @POST
    @Path("/departaments")
    Map<String, Object> createDepartament(@HeaderParam("Authorization") String auth, Map<String, Object> body);

    @PUT
    @Path("/departaments/{id}")
    Map<String, Object> updateDepartament(@HeaderParam("Authorization") String auth, @PathParam("id") String id, Map<String, Object> body);

    @DELETE
    @Path("/departaments/{id}")
    Map<String, Object> deleteDepartament(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/usuarios")
    List<Map<String, Object>> listUsuarios(@HeaderParam("Authorization") String auth, @QueryParam("departamentId") String departamentId, @QueryParam("q") String query);

    @GET
    @Path("/usuarios/{id}")
    Map<String, Object> getUsuario(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @POST
    @Path("/usuarios")
    Map<String, Object> createUsuario(@HeaderParam("Authorization") String auth, Map<String, Object> body);

    @PUT
    @Path("/usuarios/{id}")
    Map<String, Object> updateUsuario(@HeaderParam("Authorization") String auth, @PathParam("id") String id, Map<String, Object> body);

    @DELETE
    @Path("/usuarios/{id}")
    Map<String, Object> deleteUsuario(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/paises")
    List<Map<String, Object>> listPaises(@HeaderParam("Authorization") String auth, @QueryParam("q") String query);

    @GET
    @Path("/paises/{id}")
    Map<String, Object> getPais(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @POST
    @Path("/paises")
    Map<String, Object> createPais(@HeaderParam("Authorization") String auth, Map<String, Object> pais);

    @PUT
    @Path("/paises/{id}")
    Map<String, Object> updatePais(@HeaderParam("Authorization") String auth,
                                   @PathParam("id") String id, Map<String, Object> pais);

    @DELETE
    @Path("/paises/{id}")
    Map<String, Object> deletePais(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/provincias")
    List<Map<String, Object>> listProvincias(@HeaderParam("Authorization") String auth,
                                             @QueryParam("paisId") String paisId,
                                             @QueryParam("q") String query);

    @GET
    @Path("/provincias/{id}")
    Map<String, Object> getProvincia(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @POST
    @Path("/provincias")
    Map<String, Object> createProvincia(@HeaderParam("Authorization") String auth, Map<String, Object> provincia);

    @PUT
    @Path("/provincias/{id}")
    Map<String, Object> updateProvincia(@HeaderParam("Authorization") String auth,
                                        @PathParam("id") String id, Map<String, Object> provincia);

    @DELETE
    @Path("/provincias/{id}")
    Map<String, Object> deleteProvincia(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/distritos")
    List<Map<String, Object>> listDistritos(@HeaderParam("Authorization") String auth,
                                            @QueryParam("provinciaId") String provinciaId,
                                            @QueryParam("q") String query);

    @GET
    @Path("/distritos/{id}")
    Map<String, Object> getDistrito(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @POST
    @Path("/distritos")
    Map<String, Object> createDistrito(@HeaderParam("Authorization") String auth, Map<String, Object> distrito);

    @PUT
    @Path("/distritos/{id}")
    Map<String, Object> updateDistrito(@HeaderParam("Authorization") String auth,
                                       @PathParam("id") String id, Map<String, Object> distrito);

    @DELETE
    @Path("/distritos/{id}")
    Map<String, Object> deleteDistrito(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/corregimientos")
    List<Map<String, Object>> listCorregimientos(@HeaderParam("Authorization") String auth,
                                                 @QueryParam("distritoId") String distritoId,
                                                 @QueryParam("q") String query);

    @GET
    @Path("/corregimientos/{id}")
    Map<String, Object> getCorregimiento(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @POST
    @Path("/corregimientos")
    Map<String, Object> createCorregimiento(@HeaderParam("Authorization") String auth, Map<String, Object> corregimiento);

    @PUT
    @Path("/corregimientos/{id}")
    Map<String, Object> updateCorregimiento(@HeaderParam("Authorization") String auth,
                                            @PathParam("id") String id, Map<String, Object> corregimiento);

    @DELETE
    @Path("/corregimientos/{id}")
    Map<String, Object> deleteCorregimiento(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/empresas")
    List<Map<String, Object>> listEmpresas(@HeaderParam("Authorization") String auth, @QueryParam("q") String query);

    @GET
    @Path("/empresas/{id}")
    Map<String, Object> getEmpresa(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @POST
    @Path("/empresas")
    Map<String, Object> createEmpresa(@HeaderParam("Authorization") String auth, Map<String, Object> empresa);

    @PUT
    @Path("/empresas/{id}")
    Map<String, Object> updateEmpresa(@HeaderParam("Authorization") String auth,
                                      @PathParam("id") String id, Map<String, Object> empresa);

    @DELETE
    @Path("/empresas/{id}")
    Map<String, Object> deleteEmpresa(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/sucursales")
    List<Map<String, Object>> listSucursales(@HeaderParam("Authorization") String auth,
                                             @QueryParam("empresaId") String empresaId,
                                             @QueryParam("q") String query);

    @GET
    @Path("/sucursales/{id}")
    Map<String, Object> getSucursal(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @POST
    @Path("/sucursales")
    Map<String, Object> createSucursal(@HeaderParam("Authorization") String auth, Map<String, Object> sucursal);

    @PUT
    @Path("/sucursales/{id}")
    Map<String, Object> updateSucursal(@HeaderParam("Authorization") String auth,
                                       @PathParam("id") String id, Map<String, Object> sucursal);

    @DELETE
    @Path("/sucursales/{id}")
    Map<String, Object> deleteSucursal(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/clientes")
    List<Map<String, Object>> listClientes(@HeaderParam("Authorization") String auth, @QueryParam("q") String query);

    @GET
    @Path("/clientes/{id}")
    Map<String, Object> getCliente(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @POST
    @Path("/clientes")
    Map<String, Object> createCliente(@HeaderParam("Authorization") String auth, Map<String, Object> cliente);

    @PUT
    @Path("/clientes/{id}")
    Map<String, Object> updateCliente(@HeaderParam("Authorization") String auth,
                                      @PathParam("id") String id, Map<String, Object> cliente);

    @DELETE
    @Path("/clientes/{id}")
    Map<String, Object> deleteCliente(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @PUT
    @Path("/clientes/{id}/corregir-identificacion")
    Map<String, Object> corregirIdentificacion(@HeaderParam("Authorization") String auth,
                                               @PathParam("id") String id, Map<String, Object> body);

    @GET
    @Path("/acuerdos")
    List<Map<String, Object>> listAcuerdos(@HeaderParam("Authorization") String auth,
                                           @QueryParam("clienteId") String clienteId,
                                           @QueryParam("q") String query);

    @GET
    @Path("/acuerdos/{id}")
    Map<String, Object> getAcuerdo(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @POST
    @Path("/acuerdos")
    Map<String, Object> createAcuerdo(@HeaderParam("Authorization") String auth, Map<String, Object> acuerdo);

    @PUT
    @Path("/acuerdos/{id}")
    Map<String, Object> updateAcuerdo(@HeaderParam("Authorization") String auth,
                                      @PathParam("id") String id, Map<String, Object> acuerdo);

    @DELETE
    @Path("/acuerdos/{id}")
    Map<String, Object> deleteAcuerdo(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/proyectos")
    List<Map<String, Object>> listProyectos(@HeaderParam("Authorization") String auth, @QueryParam("clienteId") String clienteId);

    @POST
    @Path("/proyectos")
    Map<String, Object> createProyecto(@HeaderParam("Authorization") String auth, Map<String, Object> proyecto);

    @PUT
    @Path("/proyectos/{id}")
    Map<String, Object> updateProyecto(@HeaderParam("Authorization") String auth,
                                       @PathParam("id") String id, Map<String, Object> proyecto);

    @DELETE
    @Path("/proyectos/{id}")
    Map<String, Object> deleteProyecto(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/tecnicos")
    List<Map<String, Object>> listTecnicos();

    @POST
    @Path("/tecnicos")
    Map<String, Object> createTecnico(@HeaderParam("Authorization") String auth, Map<String, Object> tecnico);

    @PUT
    @Path("/tecnicos/{id}")
    Map<String, Object> updateTecnico(@HeaderParam("Authorization") String auth,
                                      @PathParam("id") String id, Map<String, Object> tecnico);

    @DELETE
    @Path("/tecnicos/{id}")
    Map<String, Object> deleteTecnico(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/categorias-ensayo")
    List<Map<String, Object>> listCategoriasEnsayo(@QueryParam("q") String query);

    @GET
    @Path("/categorias-ensayo/{id}")
    Map<String, Object> getCategoriaEnsayo(@PathParam("id") String id);

    @POST
    @Path("/categorias-ensayo")
    Map<String, Object> createCategoriaEnsayo(@HeaderParam("Authorization") String auth, Map<String, Object> categoria);

    @PUT
    @Path("/categorias-ensayo/{id}")
    Map<String, Object> updateCategoriaEnsayo(@HeaderParam("Authorization") String auth,
                                              @PathParam("id") String id, Map<String, Object> categoria);

    @DELETE
    @Path("/categorias-ensayo/{id}")
    Map<String, Object> deleteCategoriaEnsayo(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/normas")
    List<Map<String, Object>> listNormas(@QueryParam("categoria") String categoria);

    @GET
    @Path("/normas/{id}")
    Map<String, Object> getNorma(@PathParam("id") String id);

    @POST
    @Path("/normas")
    Map<String, Object> createNorma(@HeaderParam("Authorization") String auth, Map<String, Object> norma);

    @PUT
    @Path("/normas/{id}")
    Map<String, Object> updateNorma(@HeaderParam("Authorization") String auth,
                                    @PathParam("id") String id, Map<String, Object> norma);

    @DELETE
    @Path("/normas/{id}")
    Map<String, Object> deleteNorma(@HeaderParam("Authorization") String auth, @PathParam("id") String id);

    @GET
    @Path("/cotizaciones")
    List<Map<String, Object>> listCotizaciones(@HeaderParam("Authorization") String auth);

    @POST
    @Path("/cotizaciones")
    Map<String, Object> createCotizacion(@HeaderParam("Authorization") String auth, Map<String, Object> cotizacion);

    @GET
    @Path("/ordenes")
    List<Map<String, Object>> listOrdenes(@HeaderParam("Authorization") String auth, @QueryParam("departamento") String departamento);

    @POST
    @Path("/ordenes")
    Map<String, Object> createOrden(@HeaderParam("Authorization") String auth, Map<String, Object> orden);

    @GET
    @Path("/facturas")
    List<Map<String, Object>> listFacturas(@HeaderParam("Authorization") String auth);

    @POST
    @Path("/facturas")
    Map<String, Object> createFactura(@HeaderParam("Authorization") String auth, Map<String, Object> factura);

    @Override
    default void close() {
    }
}
