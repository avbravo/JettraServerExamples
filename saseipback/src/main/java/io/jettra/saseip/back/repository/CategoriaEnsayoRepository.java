package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.CategoriaEnsayo;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link CategoriaEnsayo}.
 */
public interface CategoriaEnsayoRepository {

    CategoriaEnsayo saveCategoriaEnsayo(CategoriaEnsayo categoria);

    CategoriaEnsayo findCategoriaEnsayoById(String id);

    CategoriaEnsayo findCategoriaEnsayoByCodigo(String codigo);

    List<CategoriaEnsayo> findAllCategoriasEnsayo();

    boolean deleteCategoriaEnsayo(String id);
}
