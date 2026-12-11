package io.jettra.saseip.web.security;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Contexto de sesión inmutable por operador autenticado.
 * Garantiza concurrencia segura para múltiples operadores simultáneos sin estado compartido mutable.
 */
public record UserSession(
        String sessionId,
        String username,
        String fullName,
        String sucursal,
        List<String> roles,
        String jwtToken,
        Instant loginAt
) {
    private static final Map<String, String> DEFAULT_DISPLAY_NAMES = Map.of(
            "admin", "Administrador del Sistema",
            "saseip.admin", "Administrador SASEIP",
            "lsema.recepcion", "Cindy Santamaría",
            "ing.lab", "Ing. Jefe de Laboratorio LSEMA",
            "operador2", "Roger Rodríguez"
    );

    public UserSession {
        roles = (roles == null) ? List.of() : List.copyOf(roles);
        fullName = resolveDisplayName(username, fullName);
    }

    public UserSession(String sessionId, String username, String sucursal, List<String> roles, String jwtToken, Instant loginAt) {
        this(sessionId, username, resolveDisplayName(username, null), sucursal, roles, jwtToken, loginAt);
    }

    /**
     * Nombre completo legible del usuario autenticado para firmas y encabezados de reportes.
     */
    public String displayName() {
        return resolveDisplayName(username, fullName);
    }

    public static String resolveDisplayName(String username, String providedFullName) {
        if (providedFullName != null && !providedFullName.isBlank()) {
            return providedFullName.trim();
        }
        if (username == null || username.isBlank()) {
            return "Operador LSEMA";
        }
        String clean = username.trim();
        String mapped = DEFAULT_DISPLAY_NAMES.get(clean.toLowerCase(Locale.ROOT));
        if (mapped != null) {
            return mapped;
        }
        if (clean.contains(" ")) {
            return clean;
        }
        String[] tokens = clean.split("[._\\-]+");
        StringBuilder sb = new StringBuilder();
        for (String t : tokens) {
            if (t.isBlank()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(t.charAt(0)));
            if (t.length() > 1) {
                sb.append(t.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.isEmpty() ? clean : sb.toString();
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
