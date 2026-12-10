package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.Distrito;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link Distrito} (asociado a {@code Provincia}).
 */
public interface DistritoRepository {

    Distrito saveDistrito(Distrito distrito);

    Distrito findDistritoById(String id);

    List<Distrito> findAllDistritos();

    List<Distrito> findDistritosByProvincia(String provinciaId);

    boolean deleteDistrito(String id);
}
