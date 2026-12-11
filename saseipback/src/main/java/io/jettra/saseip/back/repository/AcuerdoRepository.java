package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.Acuerdo;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link Acuerdo}.
 */
public interface AcuerdoRepository {

    Acuerdo saveAcuerdo(Acuerdo acuerdo);

    Acuerdo findAcuerdoById(String id);

    List<Acuerdo> findAllAcuerdos();

    List<Acuerdo> findAcuerdosByCliente(String clienteId);

    boolean deleteAcuerdo(String id);
}
