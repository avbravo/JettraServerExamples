package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.NormaEnsayo;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link NormaEnsayo}.
 */
public interface NormaEnsayoRepository {

    NormaEnsayo saveNorma(NormaEnsayo norma);

    NormaEnsayo findNormaById(String id);

    List<NormaEnsayo> findAllNormas();

    boolean deleteNorma(String id);
}
