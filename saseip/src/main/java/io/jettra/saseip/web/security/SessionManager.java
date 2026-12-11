package io.jettra.saseip.web.security;

import io.jettra.server.core.http.HttpRequest;
import io.jettra.server.core.http.HttpResponse;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gestor concurrente de sesiones activas en memoria para SASEIP.
 * Permite sesiones simultáneas aisladas (mínimo 2+ operadores concurrentes) vía cookie {@code SASEIP_SESSION}.
 */
public class SessionManager {

    public static final String COOKIE_NAME = "SASEIP_SESSION";

    private final Map<String, UserSession> sessions = new ConcurrentHashMap<>();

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
