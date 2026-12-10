package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.Provincia;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link Provincia} (asociada a {@code Pais}).
 */
public interface ProvinciaRepository {

    Provincia saveProvincia(Provincia provincia);

    Provincia findProvinciaById(String id);

    List<Provincia> findAllProvincias();

    List<Provincia> findProvinciasByPais(String paisId);

    boolean deleteProvincia(String id);
}
