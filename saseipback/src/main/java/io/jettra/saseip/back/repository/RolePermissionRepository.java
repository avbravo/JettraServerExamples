package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.RoleDefinition;
import io.jettra.saseip.domain.RolePermissionMatrix;

import java.util.List;

/**
 * Contrato de persistencia para definiciones de roles y matrices de permisos granulares (RF-25 / RF-26).
 */
public interface RolePermissionRepository {

    RoleDefinition saveRoleDefinition(RoleDefinition role);

    RoleDefinition findRoleDefinitionById(String roleId);

    List<RoleDefinition> findAllRoleDefinitions();

    boolean deleteRoleDefinition(String roleId);

    RolePermissionMatrix saveRolePermissionMatrix(RolePermissionMatrix matrix);

    RolePermissionMatrix findRolePermissionMatrixByRoleId(String roleId);

    List<RolePermissionMatrix> findAllRolePermissionMatrices();

    boolean deleteRolePermissionMatrixByRoleId(String roleId);
}
