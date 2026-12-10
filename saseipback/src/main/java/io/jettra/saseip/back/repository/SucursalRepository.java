package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.Sucursal;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link Sucursal} (asociada a {@code EmpresaInstitucion}).
 */
public interface SucursalRepository {

    Sucursal saveSucursal(Sucursal sucursal);

    Sucursal findSucursalById(String id);

    List<Sucursal> findAllSucursales();

    List<Sucursal> findSucursalesByEmpresa(String empresaId);

    boolean deleteSucursal(String id);
}
