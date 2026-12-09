package io.jettra.saseip.back.repository;

import io.jettra.rest.annotations.PermitAll;
import io.jettra.rest.annotations.Repository;
import io.jettra.rest.annotations.RestRepository;
import io.jettra.rest.annotations.accreditation.RolesAllowed;
import io.jettra.saseip.domain.Tecnico;

import java.util.List;

/**
 * Repositorio declarativo de Técnicos anotado con {@code @RestRepository}.
 * En tiempo de compilación {@code RestRepositoryProcessor} genera {@code TecnicoRestRepository}
 * exponiendo los endpoints bajo {@code /api/v1/tecnicos} con sus restricciones de rol.
 */
@Repository
@RestRepository(
        path = "/api/v1/tecnicos",
        resourceName = "TecnicoRestRepository",
        secured = true,
        rolesAllowed = {"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"},
        declareRoles = {"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"}
)
public interface TecnicoRepository {

    Tecnico findById(String id);

    @PermitAll
    List<Tecnico> findAll();

    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    Tecnico save(Tecnico tecnico);

    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO", "SECRETARIA_RECEPCION"})
    Tecnico update(String id, Tecnico tecnico);

    @RolesAllowed({"ADMIN", "ADMINISTRADOR", "JEFE_LABORATORIO"})
    boolean deleteById(String id);

    List<Tecnico> findByCargo(String cargo);

    long count();
}
