package io.jettra.saseip.back.service;

import io.jettra.saseip.back.repository.SaseipJettraRepository;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Servicio central de reglas de negocio de SASEIP / LSEMA.
 * Aplica integridad referencial, cálculos en Balboas (B/.), secuencias atómicas,
 * custodia de muestras, auditoría inmutable de ajustes y trazabilidad por operador autenticado.
 */
public class SaseipService {

    private final SaseipJettraRepository repo;

    public SaseipService(SaseipJettraRepository repo) {
        this.repo = repo;
    }

    public SaseipJettraRepository getRepository() {
        return repo;
    }

    public String resolverNombreUsuario(io.jettra.server.core.security.entity.JUser user) {
        if (user == null) {
            return "Operador LSEMA";
        }
        UserAccount ua = repo.findUserAccountByUsername(user.username());
        if (ua != null && ua.fullName() != null && !ua.fullName().isBlank()) {
            return ua.fullName().trim();
        }
        UsuarioSistema perfil = repo.findUsuarioByLogin(user.username());
        if (perfil != null && perfil.nombreCompleto() != null && !perfil.nombreCompleto().isBlank()) {
            return perfil.nombreCompleto().trim();
        }
        String fn = user.firstName() != null ? user.firstName().trim() : "";
        String ln = user.lastName() != null ? user.lastName().trim() : "";
        if ("*".equals(ln)) {
            ln = "";
        }
        if (!fn.isBlank() && !fn.equalsIgnoreCase(user.username())) {
            String joined = (fn + " " + ln).trim();
            if (!joined.isBlank()) {
                return joined;
            }
        }
        return resolverNombrePorLogin(user.username());
    }

    public String resolverNombrePorLogin(String login) {
        if (login == null || login.isBlank()) {
            return "Operador LSEMA";
        }
        String clean = login.trim();
        UserAccount ua = repo.findUserAccountByUsername(clean);
        if (ua != null && ua.fullName() != null && !ua.fullName().isBlank()) {
            return ua.fullName().trim();
        }
        UsuarioSistema perfil = repo.findUsuarioByLogin(clean);
        if (perfil != null && perfil.nombreCompleto() != null && !perfil.nombreCompleto().isBlank()) {
            return perfil.nombreCompleto().trim();
        }
        String[] tokens = clean.split("[._\\-\\s]+");
        StringBuilder sb = new StringBuilder();
        for (String t : tokens) {
            if (t.isBlank()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(t.charAt(0)));
            if (t.length() > 1) sb.append(t.substring(1).toLowerCase(Locale.ROOT));
        }
        return sb.isEmpty() ? clean : sb.toString();
    }

    // ================= INSTITUTION, CAMPUS, DEPARTAMENT & USUARIOS (RF-22) =================

    public List<Institution> buscarInstitutions(String query) {
        List<Institution> all = repo.findAllInstitutions();
        if (query == null || query.isBlank()) return all;
        String q = query.trim().toLowerCase(Locale.ROOT);
        return all.stream().filter(i ->
                i.name().toLowerCase(Locale.ROOT).contains(q)
                        || i.code().toLowerCase(Locale.ROOT).contains(q)
                        || (i.ruc() != null && i.ruc().toLowerCase(Locale.ROOT).contains(q))
        ).toList();
    }

    public Institution crearOActualizarInstitution(Map<?, ?> payload, String idOverride) {
        boolean isCreate = (idOverride == null || idOverride.isBlank());
        String id = !isCreate
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_INSTITUTIONS));
        if (isCreate && repo.findInstitutionById(id) != null) {
            throw new IllegalArgumentException("Ya existe una institución registrada con el ID: " + id);
        }
        String code = DomainMapper.strOr(payload, "code", "").trim().toUpperCase(Locale.ROOT);
        String name = DomainMapper.strOr(payload, "name", "").trim();
        if (code.isBlank()) throw new IllegalArgumentException("El código de la institución es obligatorio.");
        if (name.isBlank()) throw new IllegalArgumentException("El nombre de la institución es obligatorio.");
        for (Institution otra : repo.findAllInstitutions()) {
            if (!otra.id().equalsIgnoreCase(id) && code.equalsIgnoreCase(otra.code().trim())) {
                throw new IllegalArgumentException("Ya existe una institución registrada con el código: " + code);
            }
        }
        String ruc = DomainMapper.strOr(payload, "ruc", "").trim();
        String dv = DomainMapper.strOr(payload, "dv", "0").trim();
        String address = DomainMapper.strOr(payload, "address", "").trim();
        boolean active = DomainMapper.bool(payload, "active", true);
        return repo.saveInstitution(new Institution(id, code, name, ruc, dv, address, active));
    }

    public boolean eliminarInstitution(String id) {
        if (id == null || id.isBlank()) return false;
        List<Campus> campuses = repo.findCampusesByInstitution(id);
        if (!campuses.isEmpty()) {
            throw new IllegalArgumentException("No se puede eliminar la institución porque tiene "
                    + campuses.size() + " campus asociado(s).");
        }
        return repo.deleteInstitution(id);
    }

    public List<Campus> buscarCampuses(String institutionId, String query) {
        List<Campus> base = (institutionId != null && !institutionId.isBlank())
                ? repo.findCampusesByInstitution(institutionId)
                : repo.findAllCampuses();
        if (query == null || query.isBlank()) return base;
        String q = query.trim().toLowerCase(Locale.ROOT);
        return base.stream().filter(c ->
                c.name().toLowerCase(Locale.ROOT).contains(q)
                        || c.code().toLowerCase(Locale.ROOT).contains(q)
                        || (c.province() != null && c.province().toLowerCase(Locale.ROOT).contains(q))
        ).toList();
    }

    public Campus crearOActualizarCampus(Map<?, ?> payload, String idOverride) {
        String institutionId = DomainMapper.strOr(payload, "institutionId", "").trim();
        if (institutionId.isBlank() || repo.findInstitutionById(institutionId) == null) {
            throw new IllegalArgumentException("Restricción de integridad: la institución asociada debe existir previamente.");
        }
        boolean isCreate = (idOverride == null || idOverride.isBlank());
        String id = !isCreate
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_CAMPUSES));
        if (isCreate && repo.findCampusById(id) != null) {
            throw new IllegalArgumentException("Ya existe un campus registrado con el ID: " + id);
        }
        String code = DomainMapper.strOr(payload, "code", "").trim().toUpperCase(Locale.ROOT);
        String name = DomainMapper.strOr(payload, "name", "").trim();
        if (code.isBlank()) throw new IllegalArgumentException("El código del campus es obligatorio.");
        if (name.isBlank()) throw new IllegalArgumentException("El nombre del campus es obligatorio.");
        for (Campus otro : repo.findCampusesByInstitution(institutionId)) {
            if (!otro.id().equalsIgnoreCase(id) && code.equalsIgnoreCase(otro.code().trim())) {
                throw new IllegalArgumentException("Ya existe un campus con el código " + code + " en esa institución.");
            }
        }
        String province = DomainMapper.strOr(payload, "province", "").trim();
        String address = DomainMapper.strOr(payload, "address", "").trim();
        String phone = DomainMapper.strOr(payload, "phone", "").trim();
        boolean active = DomainMapper.bool(payload, "active", true);
        return repo.saveCampus(new Campus(id, institutionId, code, name, province, address, phone, active));
    }

    public boolean eliminarCampus(String id) {
        if (id == null || id.isBlank()) return false;
        List<Departament> deps = repo.findDepartamentsByCampus(id);
        if (!deps.isEmpty()) {
            throw new IllegalArgumentException("No se puede eliminar el campus porque tiene "
                    + deps.size() + " departamento(s) asociado(s).");
        }
        return repo.deleteCampus(id);
    }

    public List<Departament> buscarDepartaments(String institutionId, String campusId, String query) {
        List<Departament> base;
        if (campusId != null && !campusId.isBlank()) {
            base = repo.findDepartamentsByCampus(campusId);
        } else if (institutionId != null && !institutionId.isBlank()) {
            base = repo.findDepartamentsByInstitution(institutionId);
        } else {
            base = repo.findAllDepartaments();
        }
        if (query == null || query.isBlank()) return base;
        String q = query.trim().toLowerCase(Locale.ROOT);
        return base.stream().filter(d ->
                d.name().toLowerCase(Locale.ROOT).contains(q)
                        || d.code().toLowerCase(Locale.ROOT).contains(q)
                        || (d.description() != null && d.description().toLowerCase(Locale.ROOT).contains(q))
        ).toList();
    }

    public Departament crearOActualizarDepartament(Map<?, ?> payload, String idOverride) {
        String campusId = DomainMapper.strOr(payload, "campusId", "").trim();
        Campus campus = !campusId.isBlank() ? repo.findCampusById(campusId) : null;
        if (campus == null) {
            throw new IllegalArgumentException("Restricción de integridad: el campus asociado debe existir previamente.");
        }
        String institutionId = DomainMapper.strOr(payload, "institutionId", campus.institutionId()).trim();
        if (institutionId.isBlank()) institutionId = campus.institutionId();
        if (repo.findInstitutionById(institutionId) == null) {
            throw new IllegalArgumentException("Restricción de integridad: la institución asociada debe existir previamente.");
        }
        boolean isCreate = (idOverride == null || idOverride.isBlank());
        String id = !isCreate
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_DEPARTAMENTS));
        if (isCreate && repo.findDepartamentById(id) != null) {
            throw new IllegalArgumentException("Ya existe un departamento registrado con el ID: " + id);
        }
        String code = DomainMapper.strOr(payload, "code", "").trim().toUpperCase(Locale.ROOT);
        String name = DomainMapper.strOr(payload, "name", "").trim();
        if (code.isBlank()) throw new IllegalArgumentException("El código del departamento es obligatorio.");
        if (name.isBlank()) throw new IllegalArgumentException("El nombre del departamento es obligatorio.");
        for (Departament otro : repo.findDepartamentsByCampus(campusId)) {
            if (!otro.id().equalsIgnoreCase(id) && code.equalsIgnoreCase(otro.code().trim())) {
                throw new IllegalArgumentException("Ya existe un departamento con el código " + code + " en este campus.");
            }
        }
        String description = DomainMapper.strOr(payload, "description", "").trim();
        boolean active = DomainMapper.bool(payload, "active", true);
        return repo.saveDepartament(new Departament(id, institutionId, campusId, code, name, description, active));
    }

    public boolean eliminarDepartament(String id) {
        if (id == null || id.isBlank()) return false;
        return repo.deleteDepartament(id);
    }

    public Departament resolverDepartament(Map<?, ?> payload, Departament fallback) {
        if (payload != null) {
            String depId = DomainMapper.strOr(payload, "departamentId", "").trim();
            if (depId.isBlank()) {
                Map<?, ?> depMap = DomainMapper.asMap(payload.get("departament"));
                if (depMap != null) {
                    depId = DomainMapper.strOr(depMap, "id", "").trim();
                }
            }
            if (!depId.isBlank()) {
                Departament found = repo.findDepartamentById(depId);
                if (found != null) return found;
                Map<?, ?> depMap = DomainMapper.asMap(payload.get("departament"));
                if (depMap != null && !depMap.isEmpty()) {
                    return DomainMapper.toDepartament(depMap);
                }
            }
        }
        if (fallback != null) {
            Departament persisted = repo.findDepartamentById(fallback.id());
            return persisted != null ? persisted : fallback;
        }
        Departament defPersisted = repo.findDepartamentById(DomainMapper.DEFAULT_DEPARTAMENT_ID);
        return defPersisted != null ? defPersisted : DomainMapper.DEFAULT_DEPARTAMENT;
    }

    public List<UserAccount> buscarUserAccounts(String departamentId, String query) {
        List<UserAccount> base = repo.findAllUserAccounts();
        if (departamentId != null && !departamentId.isBlank()) {
            String target = departamentId.trim();
            base = base.stream().filter(u -> u.hasDepartamentAccess(target)).toList();
        }
        if (query == null || query.isBlank()) return base;
        String q = query.trim().toLowerCase(Locale.ROOT);
        return base.stream().filter(u ->
                u.username().toLowerCase(Locale.ROOT).contains(q)
                        || u.fullName().toLowerCase(Locale.ROOT).contains(q)
                        || (u.email() != null && u.email().toLowerCase(Locale.ROOT).contains(q))
        ).toList();
    }

    public UserAccount crearOActualizarUserAccount(Map<?, ?> payload, String idOverride,
                                                   io.jettra.server.core.security.service.JettraSecurityService securityService) {
        boolean isCreate = (idOverride == null || idOverride.isBlank());
        String id = !isCreate
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_USER_ACCOUNTS));
        String username = DomainMapper.strOr(payload, "username", "").trim();
        if (username.isBlank()) {
            throw new IllegalArgumentException("El nombre de usuario (username) es obligatorio.");
        }
        for (UserAccount otro : repo.findAllUserAccounts()) {
            if (!otro.id().equalsIgnoreCase(id) && username.equalsIgnoreCase(otro.username().trim())) {
                throw new IllegalArgumentException("Ya existe un usuario registrado con el username: " + username);
            }
        }
        String fullName = DomainMapper.strOr(payload, "fullName", DomainMapper.strOr(payload, "nombreCompleto", username)).trim();
        String email = DomainMapper.strOr(payload, "email", "").trim();
        String phone = DomainMapper.strOr(payload, "phone", "").trim();

        // RF-29: Asignaciones estructuradas Institución + Sede (Campus) + Departamento + Rol (1 rol por departamento)
        List<?> rawAssignments = payload != null ? DomainMapper.asList(payload.get("roleAssignments")) : List.of();
        List<UserRoleAssignment> resolvedAssignments = new ArrayList<>();
        List<String> roles;
        List<String> departamentIds;
        List<String> campusIds;
        List<String> institutionIds;

        if (!rawAssignments.isEmpty()) {
            Set<String> seenDepts = new LinkedHashSet<>();
            Set<String> roleSet = new LinkedHashSet<>();
            Set<String> instSet = new LinkedHashSet<>();
            Set<String> campSet = new LinkedHashSet<>();
            Set<String> deptSet = new LinkedHashSet<>();

            for (Object item : rawAssignments) {
                Map<?, ?> am = DomainMapper.asMap(item);
                if (am == null || am.isEmpty()) continue;
                String depId = DomainMapper.strOr(am, "departamentId", "").trim();
                String role = DomainMapper.strOr(am, "role", "").trim().toUpperCase(Locale.ROOT);
                if (depId.isBlank()) {
                    throw new IllegalArgumentException("Cada asignación de rol debe incluir un departamento válido.");
                }
                if (role.isBlank()) {
                    throw new IllegalArgumentException("Cada asignación de rol debe incluir un rol válido.");
                }
                String depKey = depId.toUpperCase(Locale.ROOT);
                if (!seenDepts.add(depKey)) {
                    throw new IllegalArgumentException(
                            "Solo se permite asignar un rol por departamento. El departamento '" + depId + "' está repetido.");
                }

                String instId = DomainMapper.strOr(am, "institutionId", "").trim();
                String campId = DomainMapper.strOr(am, "campusId", "").trim();
                Departament dep = repo.findDepartamentById(depId);
                if (dep != null) {
                    if (!instId.isBlank() && !instId.equalsIgnoreCase(dep.institutionId())) {
                        throw new IllegalArgumentException("El departamento '" + dep.name() + "' no pertenece a la institución indicada.");
                    }
                    if (!campId.isBlank() && !campId.equalsIgnoreCase(dep.campusId())) {
                        throw new IllegalArgumentException("El departamento '" + dep.name() + "' no pertenece a la sede/campus indicada.");
                    }
                    instId = dep.institutionId();
                    campId = dep.campusId();
                } else {
                    if (instId.isBlank()) instId = DomainMapper.DEFAULT_INSTITUTION_ID;
                    if (campId.isBlank()) campId = DomainMapper.DEFAULT_CAMPUS_ID;
                }

                resolvedAssignments.add(new UserRoleAssignment(instId, campId, depId, role));
                roleSet.add(role);
                instSet.add(instId);
                campSet.add(campId);
                deptSet.add(depId);
            }
            if (resolvedAssignments.isEmpty()) {
                throw new IllegalArgumentException("Debe asignar al menos un rol por departamento (Institución + Sede + Departamento + Rol).");
            }
            roles = new ArrayList<>(roleSet);
            institutionIds = new ArrayList<>(instSet);
            campusIds = new ArrayList<>(campSet);
            departamentIds = new ArrayList<>(deptSet);
        } else {
            // Compatibilidad con payloads legacy (roles + departamentIds)
            roles = DomainMapper.parseStringList(payload != null ? payload.get("roles") : null);
            if (roles.isEmpty()) roles = List.of("SECRETARIA_RECEPCION");
            departamentIds = DomainMapper.parseStringList(payload != null ? payload.get("departamentIds") : null);
            campusIds = new ArrayList<>(DomainMapper.parseStringList(payload != null ? payload.get("campusIds") : null));
            institutionIds = new ArrayList<>(DomainMapper.parseStringList(payload != null ? payload.get("institutionIds") : null));

            String primaryRoleForLegacy = roles.stream()
                    .filter(r -> !"USER".equalsIgnoreCase(r) && !"ADMIN".equalsIgnoreCase(r) && !"MANAGER".equalsIgnoreCase(r))
                    .findFirst()
                    .orElse(roles.get(0));
            Set<String> seenDepts = new LinkedHashSet<>();
            for (String depId : departamentIds) {
                if (depId == null || depId.isBlank()) continue;
                String depKey = depId.trim().toUpperCase(Locale.ROOT);
                if (!seenDepts.add(depKey)) continue;
                Departament dep = repo.findDepartamentById(depId);
                String iId = dep != null ? dep.institutionId() : DomainMapper.DEFAULT_INSTITUTION_ID;
                String cId = dep != null ? dep.campusId() : DomainMapper.DEFAULT_CAMPUS_ID;
                if (!campusIds.contains(cId)) campusIds.add(cId);
                if (!institutionIds.contains(iId)) institutionIds.add(iId);
                resolvedAssignments.add(new UserRoleAssignment(iId, cId, depId.trim(), primaryRoleForLegacy));
            }
            for (String cId : new ArrayList<>(campusIds)) {
                Campus camp = repo.findCampusById(cId);
                if (camp != null && !institutionIds.contains(camp.institutionId())) {
                    institutionIds.add(camp.institutionId());
                }
            }
        }

        boolean active = DomainMapper.bool(payload, "active", true);
        UserAccount saved = repo.saveUserAccount(new UserAccount(
                id, username, fullName, email, phone, roles, institutionIds, campusIds, departamentIds, active, resolvedAssignments));

        // Sincronizar en JettraSecurityService si está disponible
        if (securityService != null) {
            String password = DomainMapper.strOr(payload, "password", "").trim();
            Set<String> roleSet = new LinkedHashSet<>(roles);
            if (roleSet.contains("ADMINISTRADOR")) {
                roleSet.add("ADMIN");
            }
            if (securityService.findUser(username).isEmpty()) {
                String pwd = password.isBlank() ? "saseip2026" : password;
                try {
                    securityService.registerUser(username, pwd, email.isBlank() ? username + "@utp.ac.pa" : email, phone, roleSet);
                } catch (Exception ignored) {}
            } else {
                for (String role : roleSet) {
                    try {
                        securityService.addRoleToUser(username, role);
                    } catch (Exception ignored) {}
                }
            }
        }

        // Mantener sincronizado el perfil legado UsuarioSistema para reportes
        RolUsuario primaryRol = RolUsuario.SECRETARIA_RECEPCION;
        for (String r : roles) {
            try {
                primaryRol = RolUsuario.valueOf(r.trim().toUpperCase(Locale.ROOT));
                break;
            } catch (Exception ignored) {}
        }
        UsuarioSistema existingPerfil = repo.findUsuarioByLogin(username);
        repo.saveUsuarioSistema(new UsuarioSistema(
                existingPerfil != null ? existingPerfil.id() : "USR-" + username.toUpperCase(Locale.ROOT),
                DomainMapper.DEFAULT_SUCURSAL,
                username,
                "managed-by-jwt",
                fullName,
                email,
                primaryRol,
                active,
                existingPerfil != null ? existingPerfil.fechaCreacion() : Instant.now()
        ));

        return saved;
    }

    public boolean eliminarUserAccount(String id) {
        if (id == null || id.isBlank()) return false;
        return repo.deleteUserAccount(id);
    }

    // ================= CLIENTES (DG-LSEMA-013) =================

    public Cliente crearOActualizarCliente(Map<?, ?> payload, String idOverride) {
        String id = (idOverride != null && !idOverride.isBlank())
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_CLIENTES));
        Cliente existente = repo.findClienteById(id);
        Map<String, Object> enriched = new LinkedHashMap<>();
        if (payload != null) {
            payload.forEach((k, v) -> enriched.put(String.valueOf(k), v));
        }
        if (existente != null) {
            if (!enriched.containsKey("fechaRegistro") || enriched.get("fechaRegistro") == null
                    || String.valueOf(enriched.get("fechaRegistro")).isBlank()) {
                enriched.put("fechaRegistro", existente.fechaRegistro());
            }
            if (!enriched.containsKey("sucursalId") || enriched.get("sucursalId") == null
                    || String.valueOf(enriched.get("sucursalId")).isBlank()) {
                enriched.put("sucursalId", existente.sucursalId());
            }
            if (!enriched.containsKey("empresaId")) {
                enriched.put("empresaId", existente.empresaId());
            }
        }
        Cliente c = DomainMapper.toCliente(enriched, id);
        if (c.tipoCliente() == TipoCliente.JURIDICO && !c.empresaId().isBlank() && repo.findEmpresaById(c.empresaId()) == null) {
            throw new IllegalArgumentException("La empresa seleccionada no existe: " + c.empresaId());
        }
        if (c.tipoCliente() == TipoCliente.JURIDICO && !c.sucursalId().isBlank()
                && !DomainMapper.DEFAULT_SUCURSAL.equals(c.sucursalId())
                && repo.findSucursalById(c.sucursalId()) == null) {
            throw new IllegalArgumentException("La sucursal seleccionada no existe: " + c.sucursalId());
        }
        if (c.identificacion().isBlank()) {
            throw new IllegalArgumentException("La Cédula o RUC es obligatoria.");
        }
        if (c.nombreORazonSocial().isBlank()) {
            throw new IllegalArgumentException("El nombre o razón social es obligatorio.");
        }
        if (c.correoElectronico().isBlank() || !c.correoElectronico().contains("@")) {
            throw new IllegalArgumentException("El correo electrónico válido es obligatorio para envío de cotizaciones.");
        }
        String normIdent = normalizeIdentKey(c.identificacion());
        for (Cliente otro : repo.findAllClientes()) {
            if (!otro.id().equalsIgnoreCase(id) && normIdent.equals(normalizeIdentKey(otro.identificacion()))) {
                throw new IllegalArgumentException("Ya existe un cliente registrado con la Cédula/RUC: " + c.identificacion());
            }
        }
        return repo.saveCliente(c);
    }

    public List<Cliente> buscarClientes(String query) {
        List<Cliente> all = repo.findAllClientes();
        if (query == null || query.isBlank()) return all;
        String q = query.trim().toLowerCase(Locale.ROOT);
        return all.stream().filter(c ->
                c.identificacion().toLowerCase(Locale.ROOT).contains(q)
                        || c.nombreORazonSocial().toLowerCase(Locale.ROOT).contains(q)
                        || (c.apellido() != null && c.apellido().toLowerCase(Locale.ROOT).contains(q))
                        || (c.correoElectronico() != null && c.correoElectronico().toLowerCase(Locale.ROOT).contains(q))
        ).toList();
    }

    /**
     * Sustitución controlada de Cédula/RUC histórico erróneo sin perder relación con proyectos ni órdenes.
     */
    public Cliente corregirIdentificacionCliente(String id, String nuevaIdentificacion, String nuevoDv) {
        Cliente actual = repo.findClienteById(id);
        if (actual == null) {
            throw new IllegalArgumentException("Cliente no encontrado: " + id);
        }
        if (nuevaIdentificacion == null || nuevaIdentificacion.isBlank()) {
            throw new IllegalArgumentException("Debe indicar la Cédula o RUC correcto.");
        }
        String formateada = DomainMapper.formatearIdentificacion(nuevaIdentificacion, actual.tipoCliente());
        String normIdent = normalizeIdentKey(formateada);
        for (Cliente otro : repo.findAllClientes()) {
            if (!otro.id().equalsIgnoreCase(actual.id()) && normIdent.equals(normalizeIdentKey(otro.identificacion()))) {
                throw new IllegalArgumentException("Ya existe un cliente registrado con la Cédula/RUC: " + formateada);
            }
        }
        String dv = (nuevoDv == null || nuevoDv.isBlank()) ? actual.digitoVerificador() : nuevoDv.trim();
        Cliente corregido = new Cliente(
                actual.id(), actual.empresaId(), actual.sucursalId(), actual.tipoCliente(), formateada, dv,
                actual.nombreORazonSocial(), actual.apellido(),
                actual.direccionCompleta(), actual.telefono(),
                actual.correoElectronico(), actual.observacion(), actual.fechaRegistro());
        return repo.saveCliente(corregido);
    }

    // ================= EMPRESAS Y SUCURSALES =================

    public List<EmpresaInstitucion> buscarEmpresas(String query) {
        List<EmpresaInstitucion> all = repo.findAllEmpresas();
        if (query == null || query.isBlank()) return all;
        String q = query.trim().toLowerCase(Locale.ROOT);
        return all.stream().filter(e ->
                e.nombre().toLowerCase(Locale.ROOT).contains(q)
                        || (e.siglas() != null && e.siglas().toLowerCase(Locale.ROOT).contains(q))
                        || (e.ruc() != null && e.ruc().toLowerCase(Locale.ROOT).contains(q))
        ).toList();
    }

    public EmpresaInstitucion crearOActualizarEmpresa(Map<?, ?> payload, String idOverride) {
        String id = (idOverride != null && !idOverride.isBlank())
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_EMPRESAS));
        String nombre = DomainMapper.strOr(payload, "nombre", "").trim();
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre de la empresa/institución es obligatorio.");
        }
        String siglas = DomainMapper.strOr(payload, "siglas", "").trim();
        String ruc = DomainMapper.strOr(payload, "ruc", "").trim();
        if (!ruc.isBlank()) {
            String normRuc = normalizeIdentKey(ruc);
            for (EmpresaInstitucion otra : repo.findAllEmpresas()) {
                if (!otra.id().equalsIgnoreCase(id)
                        && otra.ruc() != null && !otra.ruc().isBlank()
                        && normRuc.equals(normalizeIdentKey(otra.ruc()))) {
                    throw new IllegalArgumentException("Ya existe una empresa registrada con el RUC: " + ruc);
                }
            }
        }
        String dv = DomainMapper.strOr(payload, "dv", "0").trim();
        String direccion = DomainMapper.strOr(payload, "direccionSedeCentral", "").trim();
        EmpresaInstitucion empresa = new EmpresaInstitucion(id, nombre, siglas, ruc, dv, direccion);
        return repo.saveEmpresa(empresa);
    }

    public boolean eliminarEmpresa(String id) {
        if (id == null || id.isBlank()) return false;
        List<Sucursal> asociadas = repo.findSucursalesByEmpresa(id);
        if (!asociadas.isEmpty()) {
            throw new IllegalArgumentException(
                    "No se puede eliminar la empresa porque tiene " + asociadas.size()
                            + " sucursal(es) asociada(s). Elimine o reasigne primero sus sucursales.");
        }
        return repo.deleteEmpresa(id);
    }

    public List<Sucursal> buscarSucursales(String empresaId, String query) {
        List<Sucursal> base = (empresaId != null && !empresaId.isBlank())
                ? repo.findSucursalesByEmpresa(empresaId)
                : repo.findAllSucursales();
        if (query == null || query.isBlank()) return base;
        String q = query.trim().toLowerCase(Locale.ROOT);
        return base.stream().filter(s ->
                s.nombreSede().toLowerCase(Locale.ROOT).contains(q)
                        || (s.codigoCentro() != null && s.codigoCentro().toLowerCase(Locale.ROOT).contains(q))
                        || (s.provincia() != null && s.provincia().toLowerCase(Locale.ROOT).contains(q))
                        || (s.direccion() != null && s.direccion().toLowerCase(Locale.ROOT).contains(q))
        ).toList();
    }

    public Sucursal crearOActualizarSucursal(Map<?, ?> payload, String idOverride) {
        String empresaId = DomainMapper.strOr(payload, "empresaId", "").trim();
        if (empresaId.isBlank() || repo.findEmpresaById(empresaId) == null) {
            throw new IllegalArgumentException("Restricción de integridad: la empresa asociada debe existir previamente.");
        }
        String id = (idOverride != null && !idOverride.isBlank())
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_SUCURSALES));
        String nombreSede = DomainMapper.strOr(payload, "nombreSede", "").trim();
        if (nombreSede.isBlank()) {
            throw new IllegalArgumentException("El nombre de la sucursal / sede es obligatorio.");
        }
        String codigoCentro = DomainMapper.strOr(payload, "codigoCentro", "").trim();
        if (!codigoCentro.isBlank()) {
            for (Sucursal otra : repo.findAllSucursales()) {
                if (!otra.id().equalsIgnoreCase(id)
                        && otra.codigoCentro() != null && !otra.codigoCentro().isBlank()
                        && codigoCentro.equalsIgnoreCase(otra.codigoCentro().trim())) {
                    throw new IllegalArgumentException("Ya existe una sucursal registrada con el código: " + codigoCentro);
                }
            }
        }
        String provincia = DomainMapper.strOr(payload, "provincia", "").trim();
        String direccion = DomainMapper.strOr(payload, "direccion", "").trim();
        String telefono = DomainMapper.strOr(payload, "telefono", "").trim();
        Sucursal sucursal = new Sucursal(id, empresaId, nombreSede, codigoCentro, provincia, direccion, telefono);
        return repo.saveSucursal(sucursal);
    }

    // ================= PAIS, PROVINCIA, DISTRITO, CORREGIMIENTO =================

    public List<Pais> buscarPaises(String query) {
        List<Pais> all = repo.findAllPaises();
        if (query == null || query.isBlank()) return all;
        String q = query.trim().toLowerCase(Locale.ROOT);
        return all.stream().filter(p ->
                p.nombre().toLowerCase(Locale.ROOT).contains(q)
                        || (p.codigoIso() != null && p.codigoIso().toLowerCase(Locale.ROOT).contains(q))
                        || (p.codigoTelefonico() != null && p.codigoTelefonico().toLowerCase(Locale.ROOT).contains(q))
        ).toList();
    }

    public Pais crearOActualizarPais(Map<?, ?> payload, String idOverride) {
        boolean isCreate = (idOverride == null || idOverride.isBlank());
        String id = !isCreate
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_PAISES));
        if (isCreate && repo.findPaisById(id) != null) {
            throw new IllegalArgumentException("Ya existe un país registrado con el ID: " + id);
        }
        String nombre = DomainMapper.strOr(payload, "nombre", "").trim();
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del país es obligatorio.");
        }
        String codigoIso = DomainMapper.strOr(payload, "codigoIso", "").trim().toUpperCase(Locale.ROOT);
        if (!codigoIso.isBlank()) {
            for (Pais otro : repo.findAllPaises()) {
                if (!otro.id().equalsIgnoreCase(id)
                        && otro.codigoIso() != null && codigoIso.equalsIgnoreCase(otro.codigoIso().trim())) {
                    throw new IllegalArgumentException("Ya existe un país registrado con el código ISO: " + codigoIso);
                }
            }
        }
        String codigoTel = DomainMapper.strOr(payload, "codigoTelefonico", "").trim();
        boolean activo = DomainMapper.bool(payload, "activo", true);
        return repo.savePais(new Pais(id, codigoIso, nombre, codigoTel, activo));
    }

    public boolean eliminarPais(String id) {
        if (id == null || id.isBlank()) return false;
        List<Provincia> asociadas = repo.findProvinciasByPais(id);
        if (!asociadas.isEmpty()) {
            throw new IllegalArgumentException(
                    "No se puede eliminar el país porque tiene " + asociadas.size()
                            + " provincia(s) asociada(s). Elimine o reasigne primero sus provincias.");
        }
        return repo.deletePais(id);
    }

    public List<Provincia> buscarProvincias(String paisId, String query) {
        List<Provincia> base = (paisId != null && !paisId.isBlank())
                ? repo.findProvinciasByPais(paisId)
                : repo.findAllProvincias();
        if (query == null || query.isBlank()) return base;
        String q = query.trim().toLowerCase(Locale.ROOT);
        return base.stream().filter(p ->
                p.nombre().toLowerCase(Locale.ROOT).contains(q)
                        || (p.codigo() != null && p.codigo().toLowerCase(Locale.ROOT).contains(q))
        ).toList();
    }

    public Provincia crearOActualizarProvincia(Map<?, ?> payload, String idOverride) {
        String paisId = DomainMapper.strOr(payload, "paisId", "").trim();
        if (paisId.isBlank() || repo.findPaisById(paisId) == null) {
            throw new IllegalArgumentException("Restricción de integridad: el país asociado debe existir previamente.");
        }
        boolean isCreate = (idOverride == null || idOverride.isBlank());
        String id = !isCreate
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_PROVINCIAS));
        if (isCreate && repo.findProvinciaById(id) != null) {
            throw new IllegalArgumentException("Ya existe una provincia registrada con el ID: " + id);
        }
        String nombre = DomainMapper.strOr(payload, "nombre", "").trim();
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre de la provincia es obligatorio.");
        }
        String codigo = DomainMapper.strOr(payload, "codigo", "").trim().toUpperCase(Locale.ROOT);
        if (!codigo.isBlank()) {
            for (Provincia otra : repo.findProvinciasByPais(paisId)) {
                if (!otra.id().equalsIgnoreCase(id)
                        && otra.codigo() != null && codigo.equalsIgnoreCase(otra.codigo().trim())) {
                    throw new IllegalArgumentException("Ya existe una provincia registrada con el código: " + codigo);
                }
            }
        }
        boolean activo = DomainMapper.bool(payload, "activo", true);
        return repo.saveProvincia(new Provincia(id, paisId, codigo, nombre, activo));
    }

    public boolean eliminarProvincia(String id) {
        if (id == null || id.isBlank()) return false;
        List<Distrito> asociados = repo.findDistritosByProvincia(id);
        if (!asociados.isEmpty()) {
            throw new IllegalArgumentException(
                    "No se puede eliminar la provincia porque tiene " + asociados.size()
                            + " distrito(s) asociado(s). Elimine o reasigne primero sus distritos.");
        }
        return repo.deleteProvincia(id);
    }

    public List<Distrito> buscarDistritos(String provinciaId, String query) {
        List<Distrito> base = (provinciaId != null && !provinciaId.isBlank())
                ? repo.findDistritosByProvincia(provinciaId)
                : repo.findAllDistritos();
        if (query == null || query.isBlank()) return base;
        String q = query.trim().toLowerCase(Locale.ROOT);
        return base.stream().filter(d ->
                d.nombre().toLowerCase(Locale.ROOT).contains(q)
                        || (d.codigo() != null && d.codigo().toLowerCase(Locale.ROOT).contains(q))
        ).toList();
    }

    public Distrito crearOActualizarDistrito(Map<?, ?> payload, String idOverride) {
        String provinciaId = DomainMapper.strOr(payload, "provinciaId", "").trim();
        if (provinciaId.isBlank() || repo.findProvinciaById(provinciaId) == null) {
            throw new IllegalArgumentException("Restricción de integridad: la provincia asociada debe existir previamente.");
        }
        boolean isCreate = (idOverride == null || idOverride.isBlank());
        String id = !isCreate
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_DISTRITOS));
        if (isCreate && repo.findDistritoById(id) != null) {
            throw new IllegalArgumentException("Ya existe un distrito registrado con el ID: " + id);
        }
        String nombre = DomainMapper.strOr(payload, "nombre", "").trim();
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del distrito es obligatorio.");
        }
        String codigo = DomainMapper.strOr(payload, "codigo", "").trim().toUpperCase(Locale.ROOT);
        if (!codigo.isBlank()) {
            for (Distrito otro : repo.findDistritosByProvincia(provinciaId)) {
                if (!otro.id().equalsIgnoreCase(id)
                        && otro.codigo() != null && codigo.equalsIgnoreCase(otro.codigo().trim())) {
                    throw new IllegalArgumentException("Ya existe un distrito registrado con el código: " + codigo);
                }
            }
        }
        boolean activo = DomainMapper.bool(payload, "activo", true);
        return repo.saveDistrito(new Distrito(id, provinciaId, codigo, nombre, activo));
    }

    public boolean eliminarDistrito(String id) {
        if (id == null || id.isBlank()) return false;
        List<Corregimiento> asociados = repo.findCorregimientosByDistrito(id);
        if (!asociados.isEmpty()) {
            throw new IllegalArgumentException(
                    "No se puede eliminar el distrito porque tiene " + asociados.size()
                            + " corregimiento(s) asociado(s). Elimine o reasigne primero sus corregimientos.");
        }
        return repo.deleteDistrito(id);
    }

    public List<Corregimiento> buscarCorregimientos(String distritoId, String query) {
        List<Corregimiento> base = (distritoId != null && !distritoId.isBlank())
                ? repo.findCorregimientosByDistrito(distritoId)
                : repo.findAllCorregimientos();
        if (query == null || query.isBlank()) return base;
        String q = query.trim().toLowerCase(Locale.ROOT);
        return base.stream().filter(c ->
                c.nombre().toLowerCase(Locale.ROOT).contains(q)
                        || (c.codigo() != null && c.codigo().toLowerCase(Locale.ROOT).contains(q))
        ).toList();
    }

    public Corregimiento crearOActualizarCorregimiento(Map<?, ?> payload, String idOverride) {
        String distritoId = DomainMapper.strOr(payload, "distritoId", "").trim();
        if (distritoId.isBlank() || repo.findDistritoById(distritoId) == null) {
            throw new IllegalArgumentException("Restricción de integridad: el distrito asociado debe existir previamente.");
        }
        boolean isCreate = (idOverride == null || idOverride.isBlank());
        String id = !isCreate
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_CORREGIMIENTOS));
        if (isCreate && repo.findCorregimientoById(id) != null) {
            throw new IllegalArgumentException("Ya existe un corregimiento registrado con el ID: " + id);
        }
        String nombre = DomainMapper.strOr(payload, "nombre", "").trim();
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del corregimiento es obligatorio.");
        }
        String codigo = DomainMapper.strOr(payload, "codigo", "").trim().toUpperCase(Locale.ROOT);
        if (!codigo.isBlank()) {
            for (Corregimiento otro : repo.findCorregimientosByDistrito(distritoId)) {
                if (!otro.id().equalsIgnoreCase(id)
                        && otro.codigo() != null && codigo.equalsIgnoreCase(otro.codigo().trim())) {
                    throw new IllegalArgumentException("Ya existe un corregimiento registrado con el código: " + codigo);
                }
            }
        }
        boolean activo = DomainMapper.bool(payload, "activo", true);
        return repo.saveCorregimiento(new Corregimiento(id, distritoId, codigo, nombre, activo));
    }

    private static String normalizeIdentKey(String value) {
        if (value == null) return "";
        return value.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s\\-]+", "");
    }

    public boolean eliminarCorregimiento(String id) {
        if (id == null || id.isBlank()) return false;
        return repo.deleteCorregimiento(id);
    }

    // ================= ACUERDOS =================

    public Acuerdo crearOActualizarAcuerdo(Map<?, ?> payload, String idOverride) {
        String id = (idOverride != null && !idOverride.isBlank())
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_ACUERDOS));
        String codigoAcuerdo = DomainMapper.strOr(payload, "acuerdo", "").trim();
        if (codigoAcuerdo.isBlank()) {
            throw new IllegalArgumentException("El número o código del acuerdo es obligatorio.");
        }
        for (Acuerdo otro : repo.findAllAcuerdos()) {
            if (!otro.id().equalsIgnoreCase(id)
                    && otro.acuerdo() != null && codigoAcuerdo.equalsIgnoreCase(otro.acuerdo().trim())) {
                throw new IllegalArgumentException("Ya existe un acuerdo registrado con el código: " + codigoAcuerdo);
            }
        }

        // Resolver Cliente embebido desde clienteId o desde objeto cliente en el payload
        String clienteId = DomainMapper.strOr(payload, "clienteId", "").trim();
        Map<?, ?> clienteMap = DomainMapper.asMap(payload != null ? payload.get("cliente") : null);
        if (clienteId.isBlank() && clienteMap != null) {
            clienteId = DomainMapper.strOr(clienteMap, "id", "").trim();
        }
        Cliente cliente = !clienteId.isBlank() ? repo.findClienteById(clienteId) : null;
        if (cliente == null && clienteMap != null && !clienteMap.isEmpty()) {
            String cid = !clienteId.isBlank() ? clienteId : repo.nextId(SaseipJettraRepository.BUCKET_CLIENTES);
            cliente = DomainMapper.toCliente(clienteMap, cid);
        }
        if (cliente == null) {
            throw new IllegalArgumentException("Debe seleccionar un cliente válido para el acuerdo.");
        }

        String descripcion = DomainMapper.strOr(payload, "descripcion", "").trim();
        if (descripcion.isBlank()) {
            throw new IllegalArgumentException("La descripción del acuerdo es obligatoria.");
        }
        BigDecimal monto = DomainMapper.bd(payload, "monto", BigDecimal.ZERO);
        if (monto.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El monto del acuerdo no puede ser negativo.");
        }

        String fiRaw = DomainMapper.str(payload, "fechainicio");
        if (fiRaw == null || fiRaw.isBlank()) fiRaw = DomainMapper.str(payload, "fechaInicio");
        String ffRaw = DomainMapper.str(payload, "fechafin");
        if (ffRaw == null || ffRaw.isBlank()) ffRaw = DomainMapper.str(payload, "fechaFin");
        if (fiRaw == null || fiRaw.isBlank() || ffRaw == null || ffRaw.isBlank()) {
            throw new IllegalArgumentException("Las fechas de inicio y fin del acuerdo son obligatorias.");
        }
        LocalDate fechainicio = DomainMapper.parseLocalDate(fiRaw);
        LocalDate fechafin = DomainMapper.parseLocalDate(ffRaw);
        if (fechafin.isBefore(fechainicio)) {
            throw new IllegalArgumentException("La fecha de fin no puede ser anterior a la fecha de inicio del acuerdo.");
        }

        Acuerdo acuerdo = new Acuerdo(id, codigoAcuerdo, cliente, descripcion, monto, fechainicio, fechafin);
        return repo.saveAcuerdo(acuerdo);
    }

    public List<Acuerdo> buscarAcuerdos(String clienteId, String query) {
        List<Acuerdo> base = (clienteId != null && !clienteId.isBlank())
                ? repo.findAcuerdosByCliente(clienteId)
                : repo.findAllAcuerdos();
        if (query == null || query.isBlank()) {
            return base;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        return base.stream().filter(a -> {
            String cliName = a.cliente() != null
                    ? (a.cliente().nombreORazonSocial() + " " + (a.cliente().apellido() != null ? a.cliente().apellido() : "")
                            + " " + a.cliente().identificacion()).toLowerCase(Locale.ROOT)
                    : "";
            return a.acuerdo().toLowerCase(Locale.ROOT).contains(q)
                    || a.descripcion().toLowerCase(Locale.ROOT).contains(q)
                    || cliName.contains(q);
        }).toList();
    }

    public boolean eliminarAcuerdo(String id) {
        return repo.deleteAcuerdo(id);
    }

    // ================= PROYECTOS =================

    public List<Proyecto> buscarProyectos(String clienteId, String departamentId) {
        List<Proyecto> base = (departamentId != null && !departamentId.isBlank())
                ? repo.findProyectosByDepartament(departamentId)
                : repo.findAllProyectos();
        if (clienteId != null && !clienteId.isBlank()) {
            String cid = clienteId.trim();
            base = base.stream().filter(p -> cid.equals(p.clienteId())).toList();
        }
        return base;
    }

    public Proyecto crearOActualizarProyecto(Map<?, ?> payload, String idOverride) {
        String clienteId = DomainMapper.strOr(payload, "clienteId", "");
        if (clienteId.isBlank() || repo.findClienteById(clienteId) == null) {
            throw new IllegalArgumentException("Restricción de integridad: el cliente asociado debe existir previamente en el sistema.");
        }
        String id = (idOverride != null && !idOverride.isBlank())
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_PROYECTOS));
        Proyecto existente = repo.findProyectoById(id);
        Departament departament = resolverDepartament(payload, existente != null ? existente.departament() : null);
        long num = DomainMapper.longVal(payload, "numeroSecuencial", existente != null ? existente.numeroSecuencial() : 0L);
        if (num <= 0) {
            num = repo.nextNumeroProyecto(departament.id());
        }
        String defaultCode = DomainMapper.DEFAULT_DEPARTAMENT_ID.equalsIgnoreCase(departament.id())
                ? String.format("PRY-%04d", num)
                : String.format("%s-PRY-%04d", departament.code(), num);
        String codigo = DomainMapper.strOr(payload, "codigoProyecto", defaultCode);
        Map<String, Object> enriched = new LinkedHashMap<>();
        payload.forEach((k, v) -> enriched.put(String.valueOf(k), v));
        enriched.put("id", id);
        enriched.put("departament", DomainMapper.toMap(departament));
        enriched.put("departamentId", departament.id());
        enriched.put("numeroSecuencial", num);
        enriched.put("codigoProyecto", codigo);
        Proyecto p = DomainMapper.toProyecto(enriched, id);
        if (p.nombreProyecto().isBlank()) {
            throw new IllegalArgumentException("El nombre del proyecto es obligatorio.");
        }
        return repo.saveProyecto(p);
    }

    // ================= CATEGORIAS DE ENSAYO =================

    public CategoriaEnsayo crearOActualizarCategoriaEnsayo(Map<?, ?> payload, String idOverride) {
        String id = (idOverride != null && !idOverride.isBlank())
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_CATEGORIAS_ENSAYO));
        String codigoRaw = DomainMapper.strOr(payload, "codigo", "");
        String descripcion = DomainMapper.strOr(payload, "descripcion", "");
        if (descripcion.isBlank()) {
            throw new IllegalArgumentException("La descripción de la categoría de ensayo es obligatoria.");
        }
        String codigo = codigoRaw.isBlank()
                ? CategoriaEnsayo.normalizeCodigo(descripcion)
                : CategoriaEnsayo.normalizeCodigo(codigoRaw);
        boolean activo = DomainMapper.bool(payload, "activo", true);

        CategoriaEnsayo existente = repo.findCategoriaEnsayoByCodigo(codigo);
        if (existente != null && !existente.id().equalsIgnoreCase(id)) {
            throw new IllegalArgumentException("Ya existe otra categoría de ensayo con el código: " + codigo);
        }

        CategoriaEnsayo cat = new CategoriaEnsayo(id, codigo, descripcion, activo);
        return repo.saveCategoriaEnsayo(cat);
    }

    public List<CategoriaEnsayo> buscarCategoriasEnsayo(String query) {
        List<CategoriaEnsayo> all = repo.findAllCategoriasEnsayo();
        if (query == null || query.isBlank()) {
            return all;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        return all.stream()
                .filter(c -> c.codigo().toLowerCase(Locale.ROOT).contains(q)
                        || c.descripcion().toLowerCase(Locale.ROOT).contains(q))
                .toList();
    }

    public boolean eliminarCategoriaEnsayo(String id) {
        CategoriaEnsayo cat = repo.findCategoriaEnsayoById(id);
        if (cat == null) return false;
        boolean inUse = repo.findAllNormas().stream()
                .anyMatch(n -> cat.codigo().equalsIgnoreCase(n.categoria()));
        if (inUse) {
            throw new IllegalStateException(
                    "No se puede eliminar la categoría '" + cat.descripcion() + "' porque tiene normas de ensayo asociadas.");
        }
        return repo.deleteCategoriaEnsayo(cat.id());
    }

    public Map<String, String> mapaDescripcionesCategoriasEnsayo() {
        Map<String, String> map = new LinkedHashMap<>();
        for (CategoriaEnsayo c : repo.findAllCategoriasEnsayo()) {
            map.put(c.codigo(), c.descripcion());
        }
        return map;
    }

    // ================= NORMAS Y CLAUSULAS =================

    public NormaEnsayo guardarNorma(Map<?, ?> payload, String idOverride) {
        String id = (idOverride != null && !idOverride.isBlank())
                ? idOverride.trim()
                : DomainMapper.strOr(payload, "id", repo.nextId(SaseipJettraRepository.BUCKET_NORMAS));
        NormaEnsayo n = DomainMapper.toNormaEnsayo(payload, id);
        if (n.codigoNorma().isBlank()) {
            throw new IllegalArgumentException("El código de norma ASTM/AASHTO es obligatorio.");
        }
        if (n.descripcion().isBlank()) {
            throw new IllegalArgumentException("La descripción del ensayo es obligatoria.");
        }
        return repo.saveNorma(n);
    }

    public List<NormaEnsayo> listarNormas(String categoriaFilter) {
        List<NormaEnsayo> all = repo.findAllNormas();
        if (categoriaFilter == null || categoriaFilter.isBlank()) return all;
        Set<String> allowed = new HashSet<>();
        for (String part : categoriaFilter.split(",")) {
            if (!part.isBlank()) allowed.add(CategoriaEnsayo.normalizeCodigo(part));
        }
        return all.stream()
                .filter(n -> allowed.contains(CategoriaEnsayo.normalizeCodigo(n.categoria())))
                .toList();
    }

    // ================= COTIZACIONES (RC-LSEMA-001 / DG-LSEMA-003) =================

    public Cotizacion crearCotizacion(Map<?, ?> payload, String usuarioAutenticado) {
        String clienteId = DomainMapper.strOr(payload, "clienteId", "");
        String proyectoId = DomainMapper.strOr(payload, "proyectoId", "");
        if (repo.findClienteById(clienteId) == null) {
            throw new IllegalArgumentException("Debe seleccionar un cliente válido.");
        }
        Proyecto proyecto = repo.findProyectoById(proyectoId);
        if (proyecto == null || !clienteId.equals(proyecto.clienteId())) {
            throw new IllegalArgumentException("Debe seleccionar un proyecto perteneciente al cliente elegido.");
        }

        List<DetalleItemServicio> rawItems = DomainMapper.parseItems(payload.get("items"));
        if (rawItems.isEmpty()) {
            throw new IllegalArgumentException("La cotización debe incluir al menos un renglón de ensayo.");
        }

        // Recálculo paralelo sin límite de renglones usando Virtual Threads (Java 25)
        List<DetalleItemServicio> calculatedItems = recalcularItemsConVirtualThreads(rawItems);
        BigDecimal total = calculatedItems.stream()
                .map(DetalleItemServicio::totalRenglon)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        String categoria = CategoriaEnsayo.normalizeCodigo(DomainMapper.str(payload, "categoriaEnsayo"));

        // Adjuntar cláusulas obligatorias (1..6, 9..10) + cláusulas específicas de la categoría (ej. Percolación / SPT)
        List<String> clausulasIds = resolverClausulasAplicables(categoria, calculatedItems);

        Departament departament = resolverDepartament(payload, proyecto.departament());
        long numero = repo.nextNumeroCotizacion(departament.id());
        LocalDate fecha = DomainMapper.parseLocalDate(DomainMapper.str(payload, "fechaEmision"));
        String codigo = DomainMapper.DEFAULT_DEPARTAMENT_ID.equalsIgnoreCase(departament.id())
                ? numero + "-" + fecha.getYear()
                : departament.code() + "-" + numero + "-" + fecha.getYear();
        int diasEntrega = Math.max(1, DomainMapper.intVal(payload, "diasHabilesEntrega", 15));

        Cotizacion cot = new Cotizacion(
                repo.nextId(SaseipJettraRepository.BUCKET_COTIZACIONES),
                departament,
                numero,
                codigo,
                fecha,
                DomainMapper.strOr(payload, "laboratorio", departament.name()),
                categoria,
                DomainMapper.strOr(payload, "lugarEnsayo", proyecto.direccionUbicacion()),
                clienteId,
                proyectoId,
                calculatedItems,
                total,
                diasEntrega,
                DomainMapper.strOr(payload, "observacion", ""),
                clausulasIds,
                EstadoDocumento.EMITIDO,
                usuarioAutenticado,
                Instant.now()
        );
        return repo.saveCotizacion(cot);
    }

    private List<DetalleItemServicio> recalcularItemsConVirtualThreads(List<DetalleItemServicio> items) {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<DetalleItemServicio>> futures = new ArrayList<>(items.size());
            int seq = 1;
            for (DetalleItemServicio it : items) {
                final int idx = seq++;
                futures.add(executor.submit(() -> {
                    NormaEnsayo norma = (it.normaEnsayoId() != null && !it.normaEnsayoId().isBlank())
                            ? repo.findNormaById(it.normaEnsayoId())
                            : null;
                    String cod = (it.codigoNorma() != null && !it.codigoNorma().isBlank())
                            ? it.codigoNorma() : (norma != null ? norma.codigoNorma() : "LAB-CEI");
                    String desc = (it.descripcion() != null && !it.descripcion().isBlank())
                            ? it.descripcion() : (norma != null ? norma.descripcion() : "Ensayo de laboratorio");
                    BigDecimal precio = (it.precioUnitario() != null && it.precioUnitario().compareTo(BigDecimal.ZERO) > 0)
                            ? it.precioUnitario()
                            : (norma != null ? norma.precioUnitario() : BigDecimal.ZERO);
                    return DetalleItemServicio.calcular("ITEM-" + idx, it.normaEnsayoId(), cod, desc, it.cantidad(), precio);
                }));
            }
            List<DetalleItemServicio> out = new ArrayList<>(items.size());
            for (Future<DetalleItemServicio> f : futures) {
                out.add(f.get());
            }
            return out;
        } catch (Exception e) {
            throw new RuntimeException("Error recalculando renglones en hilos virtuales: " + e.getMessage(), e);
        }
    }

    public List<String> resolverClausulasAplicables(String categoria, List<DetalleItemServicio> items) {
        String catNorm = CategoriaEnsayo.normalizeCodigo(categoria);
        boolean hasPercolacion = CategoriaEnsayo.PERCOLACION.equals(catNorm) || items.stream().anyMatch(i ->
                (i.codigoNorma() + " " + i.descripcion()).toLowerCase(Locale.ROOT).contains("percolac"));
        boolean hasSpt = CategoriaEnsayo.CAPACIDAD_SOPORTE_SUELO.equals(catNorm) || items.stream().anyMatch(i ->
                (i.codigoNorma() + " " + i.descripcion()).toLowerCase(Locale.ROOT).contains("d1586")
                        || (i.codigoNorma() + " " + i.descripcion()).toLowerCase(Locale.ROOT).contains("spt"));

        List<String> ids = new ArrayList<>();
        for (ClausulaCotizacion cl : repo.findAllClausulas()) {
            if (cl.esGeneral()) {
                ids.add(cl.id());
            } else if (CategoriaEnsayo.PERCOLACION.equals(cl.categoriaAsociada()) && hasPercolacion) {
                ids.add(cl.id());
            } else if (CategoriaEnsayo.CAPACIDAD_SOPORTE_SUELO.equals(cl.categoriaAsociada()) && hasSpt) {
                ids.add(cl.id());
            } else if (cl.categoriaAsociada() != null && cl.categoriaAsociada().equalsIgnoreCase(catNorm)) {
                ids.add(cl.id());
            }
        }
        return ids;
    }

    // ================= ÓRDENES DE TRABAJO (RC-LSEMA-002 / RA-LSEMA-018) =================

    public OrdenTrabajo crearOrdenTrabajo(Map<?, ?> payload, String usuarioAutenticado) {
        String cotizacionId = DomainMapper.strOr(payload, "cotizacionId", "");
        Cotizacion cot = cotizacionId.isBlank() ? null : repo.findCotizacionById(cotizacionId);

        String clienteId = DomainMapper.strOr(payload, "clienteId", cot != null ? cot.clienteId() : "");
        String proyectoId = DomainMapper.strOr(payload, "proyectoId", cot != null ? cot.proyectoId() : "");
        if (clienteId.isBlank() || repo.findClienteById(clienteId) == null) {
            throw new IllegalArgumentException("La Orden de Trabajo requiere un cliente válido.");
        }

        List<DetalleItemServicio> items = DomainMapper.parseItems(payload.get("items"));
        if (items.isEmpty() && cot != null) {
            items = cot.items();
        }
        if (items.isEmpty()) {
            throw new IllegalArgumentException("La Orden de Trabajo debe contener al menos un ensayo.");
        }
        items = recalcularItemsConVirtualThreads(items);

        TipoServicioOrden tipoServicio = DomainMapper.parseEnum(
                TipoServicioOrden.class, DomainMapper.str(payload, "tipoServicio"), TipoServicioOrden.EXTERNA);
        String numeroConvenio = DomainMapper.strOr(payload, "numeroConvenio", "");
        String notaSolicitud = DomainMapper.strOr(payload, "notaSolicitud", "");
        if (tipoServicio == TipoServicioOrden.CONVENIO_ACUERDO && (numeroConvenio.isBlank() || notaSolicitud.isBlank())) {
            throw new IllegalArgumentException("Para CONVENIO_ACUERDO son obligatorios Número de Convenio y Oficio/Nota de Solicitud.");
        }

        ModalidadPago modalidadPago = DomainMapper.parseEnum(
                ModalidadPago.class, DomainMapper.str(payload, "modalidadPago"), ModalidadPago.CONTADO);

        BigDecimal granTotal = items.stream()
                .map(DetalleItemServicio::totalRenglon)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        // Apoyo / Exoneración -> costo 0.00 y sin factura fiscal
        if (modalidadPago == ModalidadPago.APOYO_EXONERACION || tipoServicio == TipoServicioOrden.APOYO) {
            granTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal abonoSugerido = granTotal.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal abonoRegistrado = payload.get("abonoRegistrado") != null
                ? DomainMapper.bd(payload, "abonoRegistrado", abonoSugerido)
                : abonoSugerido;
        if (abonoRegistrado.compareTo(granTotal) > 0) {
            abonoRegistrado = granTotal;
        }
        BigDecimal saldoPendiente = granTotal.subtract(abonoRegistrado).setScale(2, RoundingMode.HALF_UP);

        TipoMuestra tipoMuestra = DomainMapper.parseEnum(
                TipoMuestra.class, DomainMapper.str(payload, "tipoMuestra"), TipoMuestra.CONCRETO);
        int defaultDiasCustodia = (tipoMuestra == TipoMuestra.ALCANTARILLAS_SISTEMAS_ALTERNATIVOS) ? 0 : 60;
        int diasConservacion = payload.get("diasConservacionMuestra") != null
                ? DomainMapper.intVal(payload, "diasConservacionMuestra", defaultDiasCustodia)
                : defaultDiasCustodia;

        Proyecto pryFallback = !proyectoId.isBlank() ? repo.findProyectoById(proyectoId) : null;
        Departament departament = resolverDepartament(
                payload,
                cot != null ? cot.departament() : (pryFallback != null ? pryFallback.departament() : null));

        long numeroOrden = repo.nextNumeroOrden(departament.id());
        LocalDate fecha = DomainMapper.parseLocalDate(DomainMapper.str(payload, "fechaRegistro"));
        String codigoOrden = DomainMapper.DEFAULT_DEPARTAMENT_ID.equalsIgnoreCase(departament.id())
                ? "OT-" + numeroOrden + "-" + fecha.getYear()
                : "OT-" + departament.code() + "-" + numeroOrden + "-" + fecha.getYear();
        long numInforme = repo.nextNumeroInformeCei(departament.id());
        String codigoInforme = DomainMapper.strOr(payload, "codigoInformeCEI",
                String.format("%s-%03d-%d", departament.code(), numInforme, fecha.getYear()));

        Departamento depto = DomainMapper.parseEnum(
                Departamento.class, DomainMapper.str(payload, "departamento"), Departamento.CENTRO_EXPERIMENTAL);
        String catRaw = DomainMapper.str(payload, "categoriaEnsayo");
        String cat = (catRaw != null && !catRaw.isBlank())
                ? CategoriaEnsayo.normalizeCodigo(catRaw)
                : (cot != null ? cot.categoriaEnsayo() : CategoriaEnsayo.OTROS);

        OrdenTrabajo orden = new OrdenTrabajo(
                repo.nextId(SaseipJettraRepository.BUCKET_ORDENES),
                departament,
                numeroOrden,
                codigoOrden,
                cotizacionId,
                fecha,
                DomainMapper.strOr(payload, "laboratorio", departament.name()),
                depto,
                cat,
                clienteId,
                proyectoId,
                DomainMapper.parseStringList(payload.get("tecnicosAsignadosIds")),
                DomainMapper.strOr(payload, "conductorAyudanteId", ""),
                tipoServicio,
                numeroConvenio,
                notaSolicitud,
                modalidadPago,
                items,
                granTotal,
                abonoSugerido,
                abonoRegistrado,
                saldoPendiente,
                tipoMuestra,
                DomainMapper.strOr(payload, "descripcionMuestra", tipoMuestra.name()),
                diasConservacion,
                DomainMapper.strOr(payload, "especificacionesMuestra", "Informe a los 28 días"),
                codigoInforme,
                List.of(),
                EstadoDocumento.EN_PROCESO,
                "",
                usuarioAutenticado,
                Instant.now()
        );

        OrdenTrabajo guardada = repo.saveOrden(orden);

        // Marcar cotización origen como APROBADO de forma atómica
        if (cot != null && cot.estado() != EstadoDocumento.APROBADO) {
            repo.saveCotizacion(new Cotizacion(
                    cot.id(), cot.departament(), cot.numeroCotizacion(), cot.codigoCotizacion(),
                    cot.fechaEmision(), cot.laboratorio(), cot.categoriaEnsayo(), cot.lugarEnsayo(),
                    cot.clienteId(), cot.proyectoId(), cot.items(), cot.costoTotal(),
                    cot.diasHabilesEntrega(), cot.observacion(), cot.clausulasIds(),
                    EstadoDocumento.APROBADO, cot.usuarioEmisorId(), cot.timestampCreacion()));
        }
        return guardada;
    }

    /**
     * Registra un ajuste inmutable en la Orden de Trabajo sin borrado destructivo.
     */
    public OrdenTrabajo ajustarOrden(String ordenId, BigDecimal costoNuevo, String motivo, String usuarioAjustador) {
        OrdenTrabajo actual = repo.findOrdenById(ordenId);
        if (actual == null) {
            throw new IllegalArgumentException("Orden de Trabajo no encontrada: " + ordenId);
        }
        if (actual.estado() == EstadoDocumento.ANULADO) {
            throw new IllegalArgumentException("No se puede ajustar una orden anulada.");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new IllegalArgumentException("El motivo de ajuste es obligatorio.");
        }
        BigDecimal nuevoTotal = Objects.requireNonNullElse(costoNuevo, actual.granTotal()).setScale(2, RoundingMode.HALF_UP);
        AjusteOrden ajuste = new AjusteOrden(
                UUID.randomUUID().toString(),
                Instant.now(),
                motivo.trim(),
                actual.granTotal(),
                nuevoTotal,
                usuarioAjustador
        );
        List<AjusteOrden> historial = new ArrayList<>(actual.historialAjustes());
        historial.add(ajuste);

        BigDecimal nuevoAbonoSug = nuevoTotal.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal nuevoSaldo = nuevoTotal.subtract(actual.abonoRegistrado()).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        OrdenTrabajo ajustada = new OrdenTrabajo(
                actual.id(), actual.departament(), actual.numeroOrden(), actual.codigoOrden(),
                actual.cotizacionId(), actual.fechaRegistro(), actual.laboratorio(), actual.departamento(),
                actual.categoriaEnsayo(), actual.clienteId(), actual.proyectoId(), actual.tecnicosAsignadosIds(),
                actual.conductorAyudanteId(), actual.tipoServicio(), actual.numeroConvenio(),
                actual.notaSolicitud(), actual.modalidadPago(), actual.items(),
                nuevoTotal, nuevoAbonoSug, actual.abonoRegistrado(), nuevoSaldo,
                actual.tipoMuestra(), actual.descripcionMuestra(), actual.diasConservacionMuestra(),
                actual.especificacionesMuestra(), actual.codigoInformeCEI(), historial,
                EstadoDocumento.AJUSTADO, actual.motivoAnulacion(), actual.usuarioRegistroId(), actual.timestampCreacion());
        return repo.saveOrden(ajustada);
    }

    public OrdenTrabajo anularOrden(String ordenId, String motivo, String usuario) {
        OrdenTrabajo actual = repo.findOrdenById(ordenId);
        if (actual == null) {
            throw new IllegalArgumentException("Orden de Trabajo no encontrada: " + ordenId);
        }
        if (motivo == null || motivo.isBlank()) {
            throw new IllegalArgumentException("Debe indicar el motivo de anulación.");
        }
        AjusteOrden traza = new AjusteOrden(
                UUID.randomUUID().toString(),
                Instant.now(),
                "ANULACIÓN: " + motivo.trim(),
                actual.granTotal(),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                usuario
        );
        List<AjusteOrden> historial = new ArrayList<>(actual.historialAjustes());
        historial.add(traza);

        OrdenTrabajo anulada = new OrdenTrabajo(
                actual.id(), actual.departament(), actual.numeroOrden(), actual.codigoOrden(),
                actual.cotizacionId(), actual.fechaRegistro(), actual.laboratorio(), actual.departamento(),
                actual.categoriaEnsayo(), actual.clienteId(), actual.proyectoId(), actual.tecnicosAsignadosIds(),
                actual.conductorAyudanteId(), actual.tipoServicio(), actual.numeroConvenio(),
                actual.notaSolicitud(), actual.modalidadPago(), actual.items(),
                actual.granTotal(), actual.abonoSugerido(), actual.abonoRegistrado(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                actual.tipoMuestra(), actual.descripcionMuestra(), actual.diasConservacionMuestra(),
                actual.especificacionesMuestra(), actual.codigoInformeCEI(), historial,
                EstadoDocumento.ANULADO, motivo.trim(), actual.usuarioRegistroId(), actual.timestampCreacion());
        return repo.saveOrden(anulada);
    }

    // ================= FACTURACIÓN EXTERNA =================

    public Factura emitirFactura(Map<?, ?> payload, String usuarioFacturador) {
        String ordenId = DomainMapper.strOr(payload, "ordenTrabajoId", "");
        OrdenTrabajo orden = repo.findOrdenById(ordenId);
        if (orden == null) {
            throw new IllegalArgumentException("Orden de Trabajo no encontrada: " + ordenId);
        }
        if (orden.estado() == EstadoDocumento.ANULADO) {
            throw new IllegalArgumentException("No se puede facturar una orden anulada.");
        }
        if (orden.modalidadPago() == ModalidadPago.APOYO_EXONERACION || orden.tipoServicio() == TipoServicioOrden.APOYO) {
            throw new IllegalArgumentException("Las órdenes de Apoyo/Exoneración tienen costo B/. 0.00 y omiten factura fiscal.");
        }

        BigDecimal subtotal = orden.granTotal().setScale(2, RoundingMode.HALF_UP);
        BigDecimal transporte = DomainMapper.bd(payload, "cargoTransporte", BigDecimal.ZERO);
        BigDecimal honorarios = DomainMapper.bd(payload, "cargoHonorariosTecnicos", BigDecimal.ZERO);
        BigDecimal descuento = DomainMapper.bd(payload, "descuento", BigDecimal.ZERO);
        BigDecimal totalAPagar = subtotal.add(transporte).add(honorarios).subtract(descuento)
                .max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        Departament departament = resolverDepartament(payload, orden.departament());
        long numeroFactura = repo.nextNumeroFactura(departament.id());
        Factura factura = new Factura(
                repo.nextId(SaseipJettraRepository.BUCKET_FACTURAS),
                departament,
                orden.id(),
                numeroFactura,
                LocalDate.now(),
                subtotal,
                transporte,
                honorarios,
                descuento,
                totalAPagar,
                EstadoDocumento.EMITIDO,
                usuarioFacturador
        );
        return repo.saveFactura(factura);
    }

    // ================= REIMPRESIÓN UNIVERSAL =================

    public Map<String, Object> buscarParaReimpresion(String tipo, long numero) {
        return buscarParaReimpresion(tipo, numero, null);
    }

    public Map<String, Object> buscarParaReimpresion(String tipo, long numero, String departamentId) {
        String norm = tipo != null ? tipo.trim().toUpperCase(Locale.ROOT) : "";
        return switch (norm) {
            case "COTIZACION" -> ((departamentId != null && !departamentId.isBlank())
                    ? repo.findCotizacionesByDepartament(departamentId) : repo.findAllCotizaciones()).stream()
                    .filter(c -> c.numeroCotizacion() == numero)
                    .findFirst()
                    .map(c -> enriquecerCotizacion(c))
                    .orElse(null);
            case "ORDEN" -> ((departamentId != null && !departamentId.isBlank())
                    ? repo.findOrdenesByDepartament(departamentId) : repo.findAllOrdenes()).stream()
                    .filter(o -> o.numeroOrden() == numero)
                    .findFirst()
                    .map(o -> enriquecerOrden(o))
                    .orElse(null);
            case "FACTURA" -> ((departamentId != null && !departamentId.isBlank())
                    ? repo.findFacturasByDepartament(departamentId) : repo.findAllFacturas()).stream()
                    .filter(f -> f.numeroFacturaFiscal() == numero)
                    .findFirst()
                    .map(f -> enriquecerFactura(f))
                    .orElse(null);
            default -> null;
        };
    }

    public Map<String, Object> enriquecerCotizacion(Cotizacion c) {
        Map<String, Object> map = DomainMapper.toMap(c);
        Cliente cli = repo.findClienteById(c.clienteId());
        Proyecto pry = repo.findProyectoById(c.proyectoId());
        if (cli != null) map.put("cliente", DomainMapper.toMap(cli));
        if (pry != null) map.put("proyecto", DomainMapper.toMap(pry));
        Map<String, ClausulaCotizacion> byId = new LinkedHashMap<>();
        repo.findAllClausulas().forEach(cl -> byId.put(cl.id(), cl));
        List<Map<String, Object>> clausulas = c.clausulasIds().stream()
                .map(byId::get).filter(Objects::nonNull)
                .sorted(Comparator.comparingInt(ClausulaCotizacion::orden))
                .map(DomainMapper::toMap).toList();
        map.put("clausulas", clausulas);
        return map;
    }

    public Map<String, Object> enriquecerOrden(OrdenTrabajo o) {
        Map<String, Object> map = DomainMapper.toMap(o);
        Cliente cli = repo.findClienteById(o.clienteId());
        Proyecto pry = repo.findProyectoById(o.proyectoId());
        if (cli != null) map.put("cliente", DomainMapper.toMap(cli));
        if (pry != null) map.put("proyecto", DomainMapper.toMap(pry));
        List<String> nombresTecnicos = o.tecnicosAsignadosIds().stream()
                .map(repo::findById).filter(Objects::nonNull).map(Tecnico::nombreCompleto).toList();
        map.put("tecnicosNombres", nombresTecnicos);
        if (o.conductorAyudanteId() != null && !o.conductorAyudanteId().isBlank()) {
            Tecnico cond = repo.findById(o.conductorAyudanteId());
            map.put("conductorNombre", cond != null ? cond.nombreCompleto() : "");
        }
        return map;
    }

    public Map<String, Object> enriquecerFactura(Factura f) {
        Map<String, Object> map = DomainMapper.toMap(f);
        OrdenTrabajo orden = repo.findOrdenById(f.ordenTrabajoId());
        if (orden != null) {
            map.put("orden", enriquecerOrden(orden));
        }
        return map;
    }
}
