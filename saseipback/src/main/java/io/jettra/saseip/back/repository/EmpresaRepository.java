package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.EmpresaInstitucion;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link EmpresaInstitucion}.
 */
public interface EmpresaRepository {

    EmpresaInstitucion saveEmpresa(EmpresaInstitucion empresa);

    EmpresaInstitucion findEmpresaById(String id);

    List<EmpresaInstitucion> findAllEmpresas();

    boolean deleteEmpresa(String id);
}
