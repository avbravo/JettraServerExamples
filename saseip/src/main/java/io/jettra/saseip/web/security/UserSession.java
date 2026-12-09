package io.jettra.saseip.web.security;

import java.time.Instant;
import java.util.List;

/**
 * Contexto de sesión inmutable por operador autenticado.
 * Garantiza concurrencia segura para múltiples operadores simultáneos sin estado compartido mutable.
 */
public record UserSession(
        String sessionId,
        String username,
        String sucursal,
        List<String> roles,
        String jwtToken,
        Instant loginAt
) {
    public UserSession {
        roles = (roles == null) ? List.of() : List.copyOf(roles);
    }

    public boolean isAdminOrLabChef() {
        for (String r : roles) {
            if ("ADMIN".equalsIgnoreCase(r)
                    || "ADMINISTRADOR".equalsIgnoreCase(r)
                    || "JEFE_LABORATORIO".equalsIgnoreCase(r)) {
                return true;
            }
        }
        return false;
    }

    public String primaryRole() {
        return roles.isEmpty() ? "OPERADOR" : roles.get(0);
    }
}
