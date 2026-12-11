package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.Departament;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link Departament}.
 */
public interface DepartamentRepository {

    Departament saveDepartament(Departament departament);

    Departament findDepartamentById(String id);

    List<Departament> findAllDepartaments();

    List<Departament> findDepartamentsByCampus(String campusId);

    List<Departament> findDepartamentsByInstitution(String institutionId);

    boolean deleteDepartament(String id);
}
