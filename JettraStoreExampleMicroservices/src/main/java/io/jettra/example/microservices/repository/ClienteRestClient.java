package io.jettra.example.microservices.repository;

import io.jettra.example.microservices.model.Cliente;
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
 * Contrato Eclipse MicroProfile Rest Client para el recurso de Clientes ({@code /api/v1/clientes}).
 */
@RegisterRestClient(configKey = "cliente-rest-client")
@Path("/api/v1/clientes")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public interface ClienteRestClient extends AutoCloseable {

    @GET
    @Path("/{id}")
    Cliente findById(@PathParam("id") String id);

    @GET
    List<Cliente> findAll();

    @POST
    Cliente save(Cliente cliente);

    @PUT
    @Path("/{id}")
    Cliente update(@PathParam("id") String id, Cliente cliente);

    @DELETE
    @Path("/{id}")
    boolean deleteById(@PathParam("id") String id);

    @GET
    @Path("/find-by-categoria")
    List<Cliente> findByCategoria(@QueryParam("categoria") String categoria);

    @GET
    @Path("/count")
    long count();

    @Override
    default void close() {
    }
}
