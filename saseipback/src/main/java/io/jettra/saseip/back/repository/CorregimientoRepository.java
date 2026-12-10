package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.Corregimiento;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link Corregimiento} (asociado a {@code Distrito}).
 */
public interface CorregimientoRepository {

    Corregimiento saveCorregimiento(Corregimiento corregimiento);

    Corregimiento findCorregimientoById(String id);

    List<Corregimiento> findAllCorregimientos();

    List<Corregimiento> findCorregimientosByDistrito(String distritoId);

    boolean deleteCorregimiento(String id);
}
