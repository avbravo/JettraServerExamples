package io.jettra.example.microservices.repository;

import io.jettra.example.microservices.model.Factura;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

import java.util.List;

/**
 * Contrato Eclipse MicroProfile Rest Client para el recurso de Facturas ({@code /api/v1/facturas-auto}).
 */
@RegisterRestClient(configKey = "factura-rest-client")
@Path("/api/v1/facturas-auto")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public interface FacturaRestClient extends AutoCloseable {

    @GET
    @Path("/{id}")
    Factura findById(@PathParam("id") String id);

    @GET
    List<Factura> findAll();

    @GET
    @Path("/find-by-cliente-id")
    List<Factura> findByClienteId(@QueryParam("clienteId") String clienteId);

    @GET
    @Path("/find-by-estado")
    List<Factura> findByEstado(@QueryParam("estado") String estado);

    @POST
    Factura save(Factura factura);

    @PUT
    @Path("/{id}")
    Factura update(@PathParam("id") String id, Factura factura);

    @DELETE
    @Path("/{id}")
    boolean deleteById(@PathParam("id") String id);

    @GET
    @Path("/count")
    long count();

    @Override
    default void close() {
    }
}
