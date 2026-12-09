package io.jettra.example.microservices.repository;

import io.jettra.example.microservices.model.Cliente;
import io.jettra.rest.annotations.PermitAll;
import io.jettra.rest.annotations.Repository;
import io.jettra.rest.annotations.accreditation.RolesAllowed;

import java.util.List;

/**
 * Repositorio de Clientes sobre {@code example_factura_db}.
 * Expuesto mediante la clase {@link ClienteRest} (Eclipse MicroProfile Rest Client).
 */
@Repository
public interface ClienteRepository {

    Cliente findById(String id);

    @PermitAll
    List<Cliente> findAll();

    @RolesAllowed({"ADMIN", "MANAGER"})
    Cliente save(Cliente cliente);

    @RolesAllowed({"ADMIN", "MANAGER"})
    Cliente update(String id, Cliente cliente);

    @RolesAllowed({"ADMIN"})
    boolean deleteById(String id);

    List<Cliente> findByCategoria(String categoria);

    long count();
}
