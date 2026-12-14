package io.jettra.saseip.web.security;

import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gestor concurrente de sesiones activas en memoria para SASEIP.
 * Permite sesiones simultáneas aisladas (mínimo 2+ operadores concurrentes) vía cookie {@code SASEIP_SESSION}
 * y mantiene contextos temporales de login en dos pasos para usuarios con múltiples roles (RF-27).
 */
public class SessionManager {

    public static final String COOKIE_NAME = "SASEIP_SESSION";

    public record PendingLogin(
            String pendingId,
            String username,
            String fullName,
            String jwtToken,
            List<String> assignableRoles,
            List<String> institutionIds,
            List<String> campusIds,
            List<String> departamentIds,
            List<Map<String, Object>> roleAssignments,
            Instant createdAt
    ) {
        public PendingLogin {
            assignableRoles = assignableRoles == null ? List.of() : List.copyOf(assignableRoles);
            institutionIds = institutionIds == null ? List.of() : List.copyOf(institutionIds);
            campusIds = campusIds == null ? List.of() : List.copyOf(campusIds);
            departamentIds = departamentIds == null ? List.of() : List.copyOf(departamentIds);
            roleAssignments = roleAssignments == null ? List.of() : List.copyOf(roleAssignments);
        }
    }

    private final Map<String, UserSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, PendingLogin> pendingLogins = new ConcurrentHashMap<>();

    /**
     * Normaliza y filtra los roles de negocio seleccionables por el usuario en SASEIP,
     * descartando roles técnicos base de JettraSecurityDB ({@code USER}, {@code DEMO})
     * y deduplicando {@code ADMIN} cuando {@code ADMINISTRADOR} ya está presente.
     */
    public static List<String> resolveSelectableRoles(List<String> rawRoles) {
        if (rawRoles == null || rawRoles.isEmpty()) {
            return List.of("OPERADOR");
        }
        Set<String> cleaned = new LinkedHashSet<>();
        boolean hasAdminWord = false;
        for (String r : rawRoles) {
            if (r == null || r.isBlank()) continue;
            String norm = r.trim().toUpperCase(Locale.ROOT);
            if ("USER".equals(norm) || "DEMO".equals(norm) || "MANAGER".equals(norm)) continue;
            if ("ADMINISTRADOR".equals(norm)) {
                hasAdminWord = true;
            }
            cleaned.add(norm);
        }
        if (hasAdminWord) {
            cleaned.remove("ADMIN");
        } else if (cleaned.contains("ADMIN")) {
            List<String> replaced = new ArrayList<>();
            for (String c : cleaned) {
                replaced.add("ADMIN".equals(c) ? "ADMINISTRADOR" : c);
            }
            cleaned = new LinkedHashSet<>(replaced);
        }
        if (cleaned.isEmpty()) {
            for (String r : rawRoles) {
                if (r != null && !r.isBlank()) cleaned.add(r.trim().toUpperCase(Locale.ROOT));
            }
        }
        return cleaned.isEmpty() ? List.of("OPERADOR") : List.copyOf(cleaned);
    }

    public PendingLogin createPendingLogin(String username, String fullName, String jwtToken,
                                           List<String> assignableRoles,
                                           List<String> institutionIds,
                                           List<String> campusIds,
                                           List<String> departamentIds) {
        return createPendingLogin(username, fullName, jwtToken, assignableRoles,
                institutionIds, campusIds, departamentIds, List.of());
    }

    public PendingLogin createPendingLogin(String username, String fullName, String jwtToken,
                                           List<String> assignableRoles,
                                           List<String> institutionIds,
                                           List<String> campusIds,
                                           List<String> departamentIds,
                                           List<Map<String, Object>> roleAssignments) {
        Instant now = Instant.now();
        pendingLogins.entrySet().removeIf(e -> e.getValue().createdAt().plusSeconds(600).isBefore(now));
        String id = UUID.randomUUID().toString();
        PendingLogin pending = new PendingLogin(
                id, username, fullName, jwtToken, assignableRoles,
                institutionIds, campusIds, departamentIds, roleAssignments, now);
        pendingLogins.put(id, pending);
        return pending;
    }

    public PendingLogin getPendingLogin(String pendingId) {
        if (pendingId == null || pendingId.isBlank()) return null;
        PendingLogin p = pendingLogins.get(pendingId.trim());
        if (p != null && p.createdAt().plusSeconds(600).isBefore(Instant.now())) {
            pendingLogins.remove(pendingId.trim());
            return null;
        }
        return p;
    }

    public PendingLogin consumePendingLogin(String pendingId) {
        if (pendingId == null || pendingId.isBlank()) return null;
        PendingLogin p = pendingLogins.remove(pendingId.trim());
        if (p != null && p.createdAt().plusSeconds(600).isBefore(Instant.now())) {
            return null;
        }
        return p;
    }

    public UserSession createSession(String username, String sucursal, List<String> roles, String jwtToken) {
        return createSession(username, null, sucursal, roles, jwtToken);
    }

    public UserSession createSession(String username, String fullName, String sucursal, List<String> roles, String jwtToken) {
        String id = UUID.randomUUID().toString();
        UserSession session = new UserSession(id, username, fullName, sucursal, roles, jwtToken, Instant.now());
        sessions.put(id, session);
        return session;
    }

    public UserSession createSession(String username, String fullName,
                                     String institutionId, String institutionName,
                                     String campusId, String campusName,
                                     String departamentId, String departamentCode, String departamentName,
                                     List<String> allowedDepartamentIds,
                                     List<String> roles, String jwtToken) {
        String id = UUID.randomUUID().toString();
        String sucursalLabel = institutionName + " • " + campusName + " • " + departamentName;
        UserSession session = new UserSession(
                id, username, fullName, sucursalLabel,
                institutionId, institutionName,
                campusId, campusName,
                departamentId, departamentCode, departamentName,
                allowedDepartamentIds, roles, jwtToken, Instant.now());
        sessions.put(id, session);
        return session;
    }

    public UserSession resolve(HttpRequest req) {
        String cookieHeader = req.getHeader("Cookie");
        if (cookieHeader == null || cookieHeader.isBlank()) {
            return null;
        }
        for (String part : cookieHeader.split(";")) {
            String trimmed = part.trim();
            if (trimmed.startsWith(COOKIE_NAME + "=")) {
                String sid = trimmed.substring((COOKIE_NAME + "=").length()).trim();
                return sessions.get(sid);
            }
        }
        return null;
    }

    public void attachCookie(HttpResponse res, UserSession session) {
        res.header("Set-Cookie", COOKIE_NAME + "=" + session.sessionId() + "; Path=/; HttpOnly; SameSite=Lax");
    }

    public void invalidate(HttpRequest req, HttpResponse res) {
        UserSession current = resolve(req);
        if (current != null) {
            sessions.remove(current.sessionId());
        }
        res.header("Set-Cookie", COOKIE_NAME + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax");
    }

    public int activeSessionCount() {
        return sessions.size();
    }
}
