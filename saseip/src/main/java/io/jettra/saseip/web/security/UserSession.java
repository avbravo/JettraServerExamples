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
        String institutionId,
        String institutionName,
        String campusId,
        String campusName,
        String departamentId,
        String departamentCode,
        String departamentName,
        List<String> allowedDepartamentIds,
        List<String> roles,
        String jwtToken,
        Instant loginAt
) {
    public static final String DEFAULT_INSTITUTION_ID = "INST-UTP";
    public static final String DEFAULT_INSTITUTION_NAME = "UTP";
    public static final String DEFAULT_CAMPUS_ID = "CAMP-AZUERO";
    public static final String DEFAULT_CAMPUS_NAME = "Azuero";
    public static final String DEFAULT_DEPARTAMENT_ID = "DEPT-AZUERO-LSEMA";
    public static final String DEFAULT_DEPARTAMENT_CODE = "LSEMA";
    public static final String DEFAULT_DEPARTAMENT_NAME = "LSEMA";

    private static final Map<String, String> DEFAULT_DISPLAY_NAMES = Map.of(
            "admin", "Administrador del Sistema",
            "saseip.admin", "Administrador SASEIP",
            "lsema.recepcion", "Cindy Santamaría",
            "ing.lab", "Ing. Jefe de Laboratorio LSEMA",
            "operador2", "Roger Rodríguez"
    );

    public UserSession {
        roles = (roles == null) ? List.of() : List.copyOf(roles);
        allowedDepartamentIds = (allowedDepartamentIds == null) ? List.of() : List.copyOf(allowedDepartamentIds);
        fullName = resolveDisplayName(username, fullName);
        institutionId = (institutionId == null || institutionId.isBlank()) ? DEFAULT_INSTITUTION_ID : institutionId.trim();
        institutionName = (institutionName == null || institutionName.isBlank()) ? DEFAULT_INSTITUTION_NAME : institutionName.trim();
        campusId = (campusId == null || campusId.isBlank()) ? DEFAULT_CAMPUS_ID : campusId.trim();
        campusName = (campusName == null || campusName.isBlank()) ? DEFAULT_CAMPUS_NAME : campusName.trim();
        departamentId = (departamentId == null || departamentId.isBlank()) ? DEFAULT_DEPARTAMENT_ID : departamentId.trim();
        departamentCode = (departamentCode == null || departamentCode.isBlank()) ? DEFAULT_DEPARTAMENT_CODE : departamentCode.trim();
        departamentName = (departamentName == null || departamentName.isBlank()) ? DEFAULT_DEPARTAMENT_NAME : departamentName.trim();
        if (sucursal == null || sucursal.isBlank()) {
            sucursal = institutionName + " • " + campusName + " • " + departamentName;
        }
    }

    public UserSession(String sessionId, String username, String fullName, String sucursal, List<String> roles, String jwtToken, Instant loginAt) {
        this(sessionId, username, fullName, sucursal,
                DEFAULT_INSTITUTION_ID, DEFAULT_INSTITUTION_NAME,
                DEFAULT_CAMPUS_ID, DEFAULT_CAMPUS_NAME,
                DEFAULT_DEPARTAMENT_ID, DEFAULT_DEPARTAMENT_CODE, DEFAULT_DEPARTAMENT_NAME,
                List.of(), roles, jwtToken, loginAt);
    }

    public UserSession(String sessionId, String username, String sucursal, List<String> roles, String jwtToken, Instant loginAt) {
        this(sessionId, username, resolveDisplayName(username, null), sucursal, roles, jwtToken, loginAt);
    }

    public String departamentContext() {
        return institutionName + " • " + campusName + " • " + departamentName;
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
