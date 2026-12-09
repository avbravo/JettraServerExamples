/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package io.jettra.example.microservices.restrepository;

import io.jettra.example.microservices.model.Persona;
import io.jettra.rest.annotations.PermitAll;
import io.jettra.rest.annotations.Repository;
import io.jettra.rest.annotations.RestRepository;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import java.util.List;

/**
 *
 * @author avbravo
 */
@Repository
@RestRepository(
        path = "/api/v1/persona",
        resourceName = "PersonaRestRepository",
        secured = true,
        rolesAllowed = {"ADMIN", "MANAGER", "USER"},
        declareRoles = {"ADMIN", "MANAGER", "USER"}
)
public interface PersonaRepository {
    Persona findById(String id);

    @PermitAll
    List<Persona> findAll();

    @RolesAllowed({"ADMIN", "MANAGER"})
    Persona save(Persona cliente);

    @RolesAllowed({"ADMIN", "MANAGER"})
    Persona update(String id, Persona cliente);

    @RolesAllowed({"ADMIN"})
    boolean deleteById(String id);

    List<Persona> findByCategoria(String categoria);

    long count();
}
