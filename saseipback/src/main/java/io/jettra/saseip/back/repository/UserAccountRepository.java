package io.jettra.saseip.back.repository;

import io.jettra.saseip.domain.UserAccount;

import java.util.List;

/**
 * Contrato de repositorio para la entidad {@link UserAccount} (usuarios, roles y asignación multi-campus / multi-departamento).
 */
public interface UserAccountRepository {

    UserAccount saveUserAccount(UserAccount user);

    UserAccount findUserAccountById(String id);

    UserAccount findUserAccountByUsername(String username);

    List<UserAccount> findAllUserAccounts();

    boolean deleteUserAccount(String id);
}
