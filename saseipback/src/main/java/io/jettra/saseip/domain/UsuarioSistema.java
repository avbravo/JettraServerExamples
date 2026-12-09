package io.jettra.saseip.domain;

import java.time.Instant;
import java.util.Objects;

public record UsuarioSistema(
        String id,
        String sucursalId,
        String login,
        String passwordHash,
        String nombreCompleto,
        String correoElectronico,
        RolUsuario rol,
        boolean activo,
        Instant fechaCreacion
) {
    public UsuarioSistema {
        Objects.requireNonNull(id, "El ID de usuario es obligatorio");
        Objects.requireNonNull(login, "El login es obligatorio");
        Objects.requireNonNull(passwordHash, "El hash de contraseña es requerido");
        Objects.requireNonNull(rol, "El rol de usuario es obligatorio");
    }
}
