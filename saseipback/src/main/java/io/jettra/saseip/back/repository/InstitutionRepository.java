package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.Institution;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link Institution}.
 */
public interface InstitutionRepository {

    Institution saveInstitution(Institution institution);

    Institution findInstitutionById(String id);

    List<Institution> findAllInstitutions();

    boolean deleteInstitution(String id);
}
