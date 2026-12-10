package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.Pais;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link Pais}.
 */
public interface PaisRepository {

    Pais savePais(Pais pais);

    Pais findPaisById(String id);

    List<Pais> findAllPaises();

    boolean deletePais(String id);
}
