package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.Campus;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link Campus}.
 */
public interface CampusRepository {

    Campus saveCampus(Campus campus);

    Campus findCampusById(String id);

    List<Campus> findAllCampuses();

    List<Campus> findCampusesByInstitution(String institutionId);

    boolean deleteCampus(String id);
}
