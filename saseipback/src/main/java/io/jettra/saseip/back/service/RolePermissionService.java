package io.jettra.saseip.back.service;

import io.jettra.saseip.back.repository.RolePermissionRepository;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.*;

import java.time.Instant;
import java.util.*;

/**
 * Servicio de gestión granular de permisos por rol (RF-26).
 * <p>
 * Política de jerarquía ({@code STRICT_CASCADE}):
 * <ol>
 *   <li>Si un menú principal está denegado ({@code menuAccess == false}), todos sus submenús y
 *       formularios quedan efectivamente denegados en navegación y acceso directo.</li>
 *   <li>Si un submenú está denegado ({@code submenuAccess == false}), el formulario asociado queda
 *       efectivamente denegado.</li>
 *   <li>Sin permiso de lectura ({@code canRead == false}), las acciones {@code canCreate},
 *       {@code canEdit} y {@code canDelete} se fuerzan a {@code false}.</li>
 * </ol>
 */
public class RolePermissionService {

    public static final String HIERARCHY_POLICY = "STRICT_CASCADE";

    public static final String MENU_ORGANIZACION = "MENU_ORGANIZACION";
    public static final String MENU_OPERACION_LSEMA = "MENU_OPERACION_LSEMA";
    public static final String MENU_GEOGRAFIA = "MENU_GEOGRAFIA";
    public static final String MENU_CENTRO_EI = "MENU_CENTRO_EI";
    public static final String MENU_INFORMES = "MENU_INFORMES";
    public static final String MENU_BACKEND = "MENU_BACKEND";

    private final RolePermissionRepository repository;
    private final List<MenuResource> menuCatalog;
    private final List<FormResource> formCatalog;
    private final Map<String, FormResource> formByCode;
    private final Map<String, SubmenuResource> submenuByCode;

    public RolePermissionService(RolePermissionRepository repository) {
        this.repository = Objects.requireNonNull(repository, "RolePermissionRepository es obligatorio");
        this.menuCatalog = buildMenuCatalog();
        this.formCatalog = buildFormCatalog();
        Map<String, FormResource> fMap = new LinkedHashMap<>();
        for (FormResource f : formCatalog) {
            fMap.put(f.formCode(), f);
        }
        this.formByCode = Collections.unmodifiableMap(fMap);
        Map<String, SubmenuResource> sMap = new LinkedHashMap<>();
        for (MenuResource m : menuCatalog) {
            for (SubmenuResource s : m.submenus()) {
                sMap.put(s.submenuCode(), s);
            }
        }
        this.submenuByCode = Collections.unmodifiableMap(sMap);
    }

    public List<MenuResource> getMenuCatalog() {
        return menuCatalog;
    }

    public List<FormResource> getFormCatalog() {
        return formCatalog;
    }

    public List<RoleDefinition> listRoles() {
        return repository.findAllRoleDefinitions();
    }

    public List<RolRecord> listRolRecords() {
        return listRoles().stream().map(RolRecord::fromDefinition).toList();
    }

    public List<MenuPermisoRecord> getCatalogoMenusSubmenus() {
        List<MenuPermisoRecord> list = new ArrayList<>();
        int orden = 1;
        Map<String, String> menuLabels = new LinkedHashMap<>();
        for (MenuResource m : menuCatalog) {
            menuLabels.put(m.menuCode(), m.label());
        }
        for (FormResource f : formCatalog) {
            list.add(new MenuPermisoRecord(
                    f.formCode(),
                    f.menuCode(),
                    menuLabels.getOrDefault(f.menuCode(), f.menuCode()),
                    f.submenuCode(),
                    f.label(),
                    f.route(),
                    orden++,
                    f.supportsCrud()
            ));
        }
        return list;
    }

    public RoleDefinition createOrUpdateRole(Map<?, ?> payload) {
        if (payload == null) {
            throw new IllegalArgumentException("Los datos del rol son obligatorios");
        }
        String rawCode = DomainMapper.str(payload, "codigo", DomainMapper.str(payload, "id", DomainMapper.str(payload, "name", "")));
        String norm = normalizeRole(rawCode);
        if (norm.isBlank()) {
            throw new IllegalArgumentException("El código del rol es obligatorio");
        }
        String desc = DomainMapper.str(payload, "descripcion", DomainMapper.str(payload, "description", "Rol personalizado " + norm));
        boolean active = DomainMapper.bool(payload, "activo", DomainMapper.bool(payload, "active", true));
        RoleDefinition existing = repository.findRoleDefinitionById(norm);
        boolean systemRole = existing != null && existing.systemRole();
        RoleDefinition saved = repository.saveRoleDefinition(new RoleDefinition(norm, norm, desc, systemRole, active));
        if (repository.findRolePermissionMatrixByRoleId(norm) == null) {
            repository.saveRolePermissionMatrix(alignMatrixWithCatalog(
                    new RolePermissionMatrix(norm, norm, norm, List.of(), List.of(), List.of(), "system", Instant.now().toString())));
        }
        return saved;
    }

    public boolean deletePermissionsByRolId(String roleId) {
        String norm = normalizeRole(roleId);
        if (norm.isBlank()) {
            throw new IllegalArgumentException("El identificador del rol es obligatorio");
        }
        RoleDefinition def = repository.findRoleDefinitionById(norm);
        if (def == null) {
            throw new NoSuchElementException("Rol no encontrado: " + norm);
        }
        if ("ADMINISTRADOR".equals(norm) || "ADMIN".equals(norm)) {
            throw new IllegalArgumentException("No se pueden eliminar los permisos del rol maestro ADMINISTRADOR");
        }
        boolean deleted = repository.deleteRolePermissionMatrixByRoleId(norm);
        if (!def.systemRole()) {
            repository.deleteRoleDefinition(norm);
        }
        return deleted || !def.systemRole();
    }

    public MatrizPermisosResponse getMatrizPermisosResponse(String roleId) {
        RolePermissionMatrix matrix = getRoleMatrix(roleId);
        return toMatrizPermisosResponse(matrix);
    }

    public MatrizPermisosResponse toMatrizPermisosResponse(RolePermissionMatrix matrix) {
        List<MenuPermisoRecord> catalogo = getCatalogoMenusSubmenus();
        List<PermisoRolRecord> permisos = matrix.forms().stream()
                .map(fp -> new PermisoRolRecord(
                        matrix.roleId() + ":" + fp.formCode(),
                        matrix.roleId(),
                        fp.formCode(),
                        fp.menuCode(),
                        fp.submenuCode(),
                        fp.canRead(),
                        fp.canCreate(),
                        fp.canEdit(),
                        fp.canDelete()
                ))
                .toList();
        return new MatrizPermisosResponse(
                matrix.roleId(),
                matrix.roleName(),
                HIERARCHY_POLICY,
                catalogo,
                permisos,
                matrix
        );
    }

    public void seedDefaultsIfEmpty() {
        seedRole(new RoleDefinition("ADMINISTRADOR", "ADMINISTRADOR",
                "Acceso total a todos los menús, submenús, formularios y acciones CRUD.", true, true));
        seedRole(new RoleDefinition("VISITANTE", "VISITANTE",
                "Rol de consulta restringido: MENU OPERACION LSEMA denegado y solo lectura en vistas habilitadas.", true, true));
        seedRole(new RoleDefinition("JEFE_LABORATORIO", "JEFE_LABORATORIO",
                "Gestión operativa y técnica completa del laboratorio LSEMA, normas y ajustes.", true, true));
        seedRole(new RoleDefinition("SECRETARIA_RECEPCION", "SECRETARIA_RECEPCION",
                "Operación diaria de recepción, clientes, proyectos, cotizaciones, órdenes y facturación.", true, true));
        seedRole(new RoleDefinition("TECNICO_ANALISTA", "TECNICO_ANALISTA",
                "Consulta técnica y soporte de laboratorio y órdenes de trabajo.", true, true));

        RolePermissionMatrix existingAdmin = repository.findRolePermissionMatrixByRoleId("ADMINISTRADOR");
        if (existingAdmin == null) {
            repository.saveRolePermissionMatrix(buildDefaultAdminMatrix("ADMINISTRADOR"));
        } else {
            boolean hasBackupSub = existingAdmin.submenus().stream().anyMatch(s -> "SUBMENU_BACKUP".equals(s.submenuCode()));
            boolean hasRestoreSub = existingAdmin.submenus().stream().anyMatch(s -> "SUBMENU_RESTORE".equals(s.submenuCode()));
            if (!hasBackupSub || !hasRestoreSub) {
                repository.saveRolePermissionMatrix(alignMatrixWithCatalog(existingAdmin));
            }
        }
        if (repository.findRolePermissionMatrixByRoleId("VISITANTE") == null) {
            repository.saveRolePermissionMatrix(buildDefaultVisitanteMatrix());
        }
        if (repository.findRolePermissionMatrixByRoleId("JEFE_LABORATORIO") == null) {
            repository.saveRolePermissionMatrix(buildDefaultJefeLabMatrix());
        }
        if (repository.findRolePermissionMatrixByRoleId("SECRETARIA_RECEPCION") == null) {
            repository.saveRolePermissionMatrix(buildDefaultSecretariaMatrix());
        }
        if (repository.findRolePermissionMatrixByRoleId("TECNICO_ANALISTA") == null) {
            repository.saveRolePermissionMatrix(buildDefaultTecnicoMatrix());
        }
    }

    private void seedRole(RoleDefinition role) {
        if (repository.findRoleDefinitionById(role.id()) == null) {
            repository.saveRoleDefinition(role);
        }
    }

    public RolePermissionMatrix getRoleMatrix(String roleId) {
        String norm = normalizeRole(roleId);
        if (norm.isBlank()) {
            throw new IllegalArgumentException("El identificador del rol es obligatorio");
        }
        RoleDefinition def = repository.findRoleDefinitionById(norm);
        if (def == null && !"ADMIN".equals(norm)) {
            throw new NoSuchElementException("Rol no encontrado: " + norm);
        }
        RolePermissionMatrix stored = repository.findRolePermissionMatrixByRoleId(norm);
        if (stored == null) {
            if ("ADMIN".equals(norm) || "ADMINISTRADOR".equals(norm)) {
                return buildDefaultAdminMatrix(norm);
            }
            if ("VISITANTE".equals(norm)) {
                return buildDefaultVisitanteMatrix();
            }
            return alignMatrixWithCatalog(new RolePermissionMatrix(norm, norm, norm, List.of(), List.of(), List.of(), "system", ""));
        }
        return alignMatrixWithCatalog(stored);
    }

    public RolePermissionMatrix saveRoleMatrix(String roleId, Map<?, ?> payload, String updatedBy) {
        String norm = normalizeRole(roleId);
        if (norm.isBlank()) {
            throw new IllegalArgumentException("El identificador del rol es obligatorio");
        }
        if (payload == null) {
            throw new IllegalArgumentException("El cuerpo de permisos es obligatorio");
        }
        // RF-25: Validar que el rolId exista antes de persistir cambios
        RoleDefinition existingDef = repository.findRoleDefinitionById(norm);
        if (existingDef == null && !"ADMIN".equals(norm)) {
            throw new NoSuchElementException("El rol especificado no existe: " + norm);
        }

        Map<String, Boolean> reqMenus = new LinkedHashMap<>();
        for (Object item : DomainMapper.asList(payload.get("menus"))) {
            Map<?, ?> mm = DomainMapper.asMap(item);
            String mc = DomainMapper.str(mm, "menuCode", "").trim();
            if (!mc.isBlank()) {
                reqMenus.put(mc, DomainMapper.bool(mm, "menuAccess", false));
            }
        }

        Map<String, Boolean> reqSubmenus = new LinkedHashMap<>();
        for (Object item : DomainMapper.asList(payload.get("submenus"))) {
            Map<?, ?> sm = DomainMapper.asMap(item);
            String sc = DomainMapper.str(sm, "submenuCode", "").trim();
            if (!sc.isBlank()) {
                reqSubmenus.put(sc, DomainMapper.bool(sm, "submenuAccess", false));
            }
        }

        Map<String, FormPermission> reqForms = new LinkedHashMap<>();
        for (Object item : DomainMapper.asList(payload.get("forms"))) {
            Map<?, ?> fm = DomainMapper.asMap(item);
            String fc = DomainMapper.str(fm, "formCode", "").trim();
            FormResource meta = formByCode.get(fc);
            if (meta != null) {
                boolean canRead = DomainMapper.bool(fm, "canRead", false);
                boolean canCreate = canRead && meta.supportsCrud() && DomainMapper.bool(fm, "canCreate", false);
                boolean canEdit = canRead && meta.supportsCrud() && DomainMapper.bool(fm, "canEdit", false);
                boolean canDelete = canRead && meta.supportsCrud() && DomainMapper.bool(fm, "canDelete", false);
                reqForms.put(fc, new FormPermission(
                        meta.formCode(), meta.menuCode(), meta.submenuCode(),
                        canRead, canCreate, canEdit, canDelete));
            }
        }

        // RF-25: Soportar también payload GuardarPermisosRequest { rolId, permisos: [{ recursoId, leer, crear, editar, eliminar }] }
        List<?> rf25Permisos = DomainMapper.asList(payload.get("permisos"));
        if (!rf25Permisos.isEmpty() && reqForms.isEmpty()) {
            for (Object item : rf25Permisos) {
                Map<?, ?> pm = DomainMapper.asMap(item);
                String recursoId = DomainMapper.str(pm, "recursoId", DomainMapper.str(pm, "formCode", "")).trim();
                FormResource meta = formByCode.get(recursoId);
                if (meta != null) {
                    boolean leer = DomainMapper.bool(pm, "leer", DomainMapper.bool(pm, "canRead", false));
                    boolean crear = leer && meta.supportsCrud() && DomainMapper.bool(pm, "crear", DomainMapper.bool(pm, "canCreate", false));
                    boolean editar = leer && meta.supportsCrud() && DomainMapper.bool(pm, "editar", DomainMapper.bool(pm, "canEdit", false));
                    boolean eliminar = leer && meta.supportsCrud() && DomainMapper.bool(pm, "eliminar", DomainMapper.bool(pm, "canDelete", false));
                    reqForms.put(meta.formCode(), new FormPermission(
                            meta.formCode(), meta.menuCode(), meta.submenuCode(),
                            leer, crear, editar, eliminar));
                    if (leer) {
                        reqMenus.put(meta.menuCode(), true);
                        reqSubmenus.put(meta.submenuCode(), true);
                    }
                }
            }
        }

        List<MenuPermission> menus = new ArrayList<>();
        List<SubmenuPermission> submenus = new ArrayList<>();
        for (MenuResource m : menuCatalog) {
            boolean mAccess = reqMenus.getOrDefault(m.menuCode(), false);
            menus.add(new MenuPermission(m.menuCode(), mAccess));
            for (SubmenuResource s : m.submenus()) {
                boolean sAccess = reqSubmenus.getOrDefault(s.submenuCode(), false);
                submenus.add(new SubmenuPermission(s.submenuCode(), m.menuCode(), sAccess));
            }
        }

        List<FormPermission> forms = new ArrayList<>();
        for (FormResource f : formCatalog) {
            FormPermission fp = reqForms.getOrDefault(f.formCode(),
                    FormPermission.denied(f.formCode(), f.menuCode(), f.submenuCode()));
            forms.add(fp);
        }

        RolePermissionMatrix matrix = new RolePermissionMatrix(
                norm,
                norm,
                norm,
                menus,
                submenus,
                forms,
                (updatedBy != null && !updatedBy.isBlank()) ? updatedBy.trim() : "system",
                Instant.now().toString()
        );
        return repository.saveRolePermissionMatrix(matrix);
    }

    /**
     * Resuelve los permisos efectivos del usuario aplicando:
     * <ul>
     *   <li>Jerarquía estricta por rol: {@code menuAccess -> submenuAccess -> form.canRead -> CRUD}</li>
     *   <li>Unión lógica (OR) entre múltiples roles asignados al usuario</li>
     * </ul>
     */
    public EffectivePermissionsResponse resolveEffectivePermissions(String username, Collection<String> roles) {
        List<String> normalizedRoles = roles == null ? List.of() : roles.stream()
                .filter(Objects::nonNull)
                .map(RolePermissionService::normalizeRole)
                .filter(r -> !r.isBlank())
                .distinct()
                .toList();

        boolean isSuperAdmin = normalizedRoles.stream().anyMatch(r -> "ADMIN".equals(r) || "ADMINISTRADOR".equals(r));

        Map<String, Boolean> effMenus = new LinkedHashMap<>();
        Map<String, Boolean> effSubmenus = new LinkedHashMap<>();
        Map<String, FormPermission> effForms = new LinkedHashMap<>();

        for (MenuResource m : menuCatalog) {
            effMenus.put(m.menuCode(), isSuperAdmin);
            for (SubmenuResource s : m.submenus()) {
                effSubmenus.put(s.submenuCode(), isSuperAdmin);
            }
        }
        for (FormResource f : formCatalog) {
            effForms.put(f.formCode(), isSuperAdmin
                    ? new FormPermission(f.formCode(), f.menuCode(), f.submenuCode(), true, f.supportsCrud(), f.supportsCrud(), f.supportsCrud())
                    : FormPermission.denied(f.formCode(), f.menuCode(), f.submenuCode()));
        }

        if (isSuperAdmin) {
            // Si ADMINISTRADOR tiene una matriz persistida, igualmente aplicar la matriz guardada si existe;
            // pero mantener acceso a /permisos garantizado para evitar auto-bloqueo administrativo.
            RolePermissionMatrix adminStored = repository.findRolePermissionMatrixByRoleId("ADMINISTRADOR");
            if (adminStored != null) {
                effMenus.replaceAll((k, v) -> false);
                effSubmenus.replaceAll((k, v) -> false);
                effForms.replaceAll((k, v) -> FormPermission.denied(v.formCode(), v.menuCode(), v.submenuCode()));
                mergeRoleMatrix(alignMatrixWithCatalog(adminStored), effMenus, effSubmenus, effForms);
                // Salvaguarda anti-lockout: ADMINISTRADOR siempre conserva acceso al módulo de permisos
                effMenus.put(MENU_ORGANIZACION, true);
                effSubmenus.put("SUBMENU_PERMISOS", true);
                effForms.put("permisos", FormPermission.full("permisos", MENU_ORGANIZACION, "SUBMENU_PERMISOS"));
            }
            return new EffectivePermissionsResponse(username, normalizedRoles, true, HIERARCHY_POLICY, effMenus, effSubmenus, effForms);
        }

        for (String role : normalizedRoles) {
            RolePermissionMatrix stored = repository.findRolePermissionMatrixByRoleId(role);
            if (stored == null) {
                continue;
            }
            mergeRoleMatrix(alignMatrixWithCatalog(stored), effMenus, effSubmenus, effForms);
        }

        return new EffectivePermissionsResponse(username, normalizedRoles, false, HIERARCHY_POLICY, effMenus, effSubmenus, effForms);
    }

    private void mergeRoleMatrix(RolePermissionMatrix mx,
                                 Map<String, Boolean> effMenus,
                                 Map<String, Boolean> effSubmenus,
                                 Map<String, FormPermission> effForms) {
        Map<String, Boolean> roleMenus = new HashMap<>();
        for (MenuPermission mp : mx.menus()) {
            roleMenus.put(mp.menuCode(), mp.menuAccess());
            if (mp.menuAccess()) {
                effMenus.put(mp.menuCode(), true);
            }
        }

        Map<String, Boolean> roleSubmenus = new HashMap<>();
        for (SubmenuPermission sp : mx.submenus()) {
            boolean parentAllowed = Boolean.TRUE.equals(roleMenus.get(sp.menuCode()));
            boolean effectiveSub = parentAllowed && sp.submenuAccess();
            roleSubmenus.put(sp.submenuCode(), effectiveSub);
            if (effectiveSub) {
                effSubmenus.put(sp.submenuCode(), true);
            }
        }

        for (FormPermission fp : mx.forms()) {
            boolean parentMenuAllowed = Boolean.TRUE.equals(roleMenus.get(fp.menuCode()));
            boolean parentSubAllowed = Boolean.TRUE.equals(roleSubmenus.get(fp.submenuCode()));
            if (!parentMenuAllowed || !parentSubAllowed || !fp.canRead()) {
                continue;
            }
            FormPermission current = effForms.getOrDefault(fp.formCode(),
                    FormPermission.denied(fp.formCode(), fp.menuCode(), fp.submenuCode()));
            effForms.put(fp.formCode(), new FormPermission(
                    fp.formCode(),
                    fp.menuCode(),
                    fp.submenuCode(),
                    current.canRead() || fp.canRead(),
                    current.canCreate() || fp.canCreate(),
                    current.canEdit() || fp.canEdit(),
                    current.canDelete() || fp.canDelete()
            ));
        }
    }

    private RolePermissionMatrix alignMatrixWithCatalog(RolePermissionMatrix raw) {
        boolean isAdminRole = "ADMINISTRADOR".equalsIgnoreCase(raw.roleId()) || "ADMIN".equalsIgnoreCase(raw.roleId());
        Map<String, Boolean> mMap = new HashMap<>();
        for (MenuPermission mp : raw.menus()) mMap.put(mp.menuCode(), mp.menuAccess());
        Map<String, Boolean> sMap = new HashMap<>();
        for (SubmenuPermission sp : raw.submenus()) sMap.put(sp.submenuCode(), sp.submenuAccess());
        Map<String, FormPermission> fMap = new HashMap<>();
        for (FormPermission fp : raw.forms()) fMap.put(fp.formCode(), fp);

        List<MenuPermission> menus = new ArrayList<>();
        List<SubmenuPermission> submenus = new ArrayList<>();
        for (MenuResource m : menuCatalog) {
            boolean menuAllowed = mMap.containsKey(m.menuCode())
                    ? Boolean.TRUE.equals(mMap.get(m.menuCode()))
                    : isAdminRole;
            menus.add(new MenuPermission(m.menuCode(), menuAllowed));
            for (SubmenuResource s : m.submenus()) {
                boolean subAllowed = sMap.containsKey(s.submenuCode())
                        ? Boolean.TRUE.equals(sMap.get(s.submenuCode()))
                        : isAdminRole;
                submenus.add(new SubmenuPermission(s.submenuCode(), m.menuCode(), subAllowed));
            }
        }

        List<FormPermission> forms = new ArrayList<>();
        for (FormResource f : formCatalog) {
            FormPermission existing = fMap.get(f.formCode());
            if (existing != null) {
                forms.add(new FormPermission(
                        f.formCode(), f.menuCode(), f.submenuCode(),
                        existing.canRead(),
                        f.supportsCrud() && existing.canCreate(),
                        f.supportsCrud() && existing.canEdit(),
                        f.supportsCrud() && existing.canDelete()));
            } else if (isAdminRole) {
                forms.add(new FormPermission(
                        f.formCode(), f.menuCode(), f.submenuCode(),
                        true, f.supportsCrud(), f.supportsCrud(), f.supportsCrud()));
            } else {
                forms.add(FormPermission.denied(f.formCode(), f.menuCode(), f.submenuCode()));
            }
        }
        return new RolePermissionMatrix(raw.id(), raw.roleId(), raw.roleName(), menus, submenus, forms, raw.updatedBy(), raw.updatedAt());
    }

    private RolePermissionMatrix buildDefaultAdminMatrix(String roleId) {
        List<MenuPermission> menus = menuCatalog.stream()
                .map(m -> new MenuPermission(m.menuCode(), true)).toList();
        List<SubmenuPermission> subs = menuCatalog.stream()
                .flatMap(m -> m.submenus().stream().map(s -> new SubmenuPermission(s.submenuCode(), m.menuCode(), true)))
                .toList();
        List<FormPermission> forms = formCatalog.stream()
                .map(f -> new FormPermission(f.formCode(), f.menuCode(), f.submenuCode(),
                        true, f.supportsCrud(), f.supportsCrud(), f.supportsCrud()))
                .toList();
        return new RolePermissionMatrix(roleId, roleId, roleId, menus, subs, forms, "system", Instant.now().toString());
    }

    private RolePermissionMatrix buildDefaultVisitanteMatrix() {
        Set<String> allowedMenus = Set.of(MENU_GEOGRAFIA, MENU_CENTRO_EI, MENU_INFORMES);
        List<MenuPermission> menus = menuCatalog.stream()
                .map(m -> new MenuPermission(m.menuCode(), allowedMenus.contains(m.menuCode()))).toList();
        List<SubmenuPermission> subs = menuCatalog.stream()
                .flatMap(m -> m.submenus().stream().map(s ->
                        new SubmenuPermission(s.submenuCode(), m.menuCode(), allowedMenus.contains(m.menuCode()))))
                .toList();
        List<FormPermission> forms = formCatalog.stream()
                .map(f -> allowedMenus.contains(f.menuCode())
                        ? FormPermission.readOnly(f.formCode(), f.menuCode(), f.submenuCode())
                        : FormPermission.denied(f.formCode(), f.menuCode(), f.submenuCode()))
                .toList();
        return new RolePermissionMatrix("VISITANTE", "VISITANTE", "VISITANTE", menus, subs, forms, "system", Instant.now().toString());
    }

    private RolePermissionMatrix buildDefaultJefeLabMatrix() {
        List<MenuPermission> menus = menuCatalog.stream()
                .map(m -> new MenuPermission(m.menuCode(), true)).toList();
        List<SubmenuPermission> subs = menuCatalog.stream()
                .flatMap(m -> m.submenus().stream().map(s ->
                        new SubmenuPermission(s.submenuCode(), m.menuCode(),
                                !"SUBMENU_PERMISOS".equals(s.submenuCode())
                                        && !"SUBMENU_BACKUP".equals(s.submenuCode())
                                        && !"SUBMENU_RESTORE".equals(s.submenuCode()))))
                .toList();
        List<FormPermission> forms = formCatalog.stream()
                .map(f -> ("permisos".equals(f.formCode()) || "backup".equals(f.formCode()) || "restore".equals(f.formCode()))
                        ? FormPermission.denied(f.formCode(), f.menuCode(), f.submenuCode())
                        : new FormPermission(f.formCode(), f.menuCode(), f.submenuCode(),
                        true, f.supportsCrud(), f.supportsCrud(), f.supportsCrud()))
                .toList();
        return new RolePermissionMatrix("JEFE_LABORATORIO", "JEFE_LABORATORIO", "JEFE_LABORATORIO", menus, subs, forms, "system", Instant.now().toString());
    }

    private RolePermissionMatrix buildDefaultSecretariaMatrix() {
        List<MenuPermission> menus = menuCatalog.stream()
                .map(m -> new MenuPermission(m.menuCode(), true)).toList();
        List<SubmenuPermission> subs = menuCatalog.stream()
                .flatMap(m -> m.submenus().stream().map(s ->
                        new SubmenuPermission(s.submenuCode(), m.menuCode(),
                                !"SUBMENU_PERMISOS".equals(s.submenuCode())
                                        && !"SUBMENU_BACKUP".equals(s.submenuCode())
                                        && !"SUBMENU_RESTORE".equals(s.submenuCode()))))
                .toList();
        List<FormPermission> forms = formCatalog.stream()
                .map(f -> ("permisos".equals(f.formCode()) || "backup".equals(f.formCode()) || "restore".equals(f.formCode()))
                        ? FormPermission.denied(f.formCode(), f.menuCode(), f.submenuCode())
                        : new FormPermission(f.formCode(), f.menuCode(), f.submenuCode(),
                        true, f.supportsCrud(), f.supportsCrud(), f.supportsCrud()))
                .toList();
        return new RolePermissionMatrix("SECRETARIA_RECEPCION", "SECRETARIA_RECEPCION", "SECRETARIA_RECEPCION", menus, subs, forms, "system", Instant.now().toString());
    }

    private RolePermissionMatrix buildDefaultTecnicoMatrix() {
        Set<String> allowedMenus = Set.of(MENU_OPERACION_LSEMA, MENU_CENTRO_EI, MENU_INFORMES, MENU_BACKEND);
        List<MenuPermission> menus = menuCatalog.stream()
                .map(m -> new MenuPermission(m.menuCode(), allowedMenus.contains(m.menuCode()))).toList();
        List<SubmenuPermission> subs = menuCatalog.stream()
                .flatMap(m -> m.submenus().stream().map(s ->
                        new SubmenuPermission(s.submenuCode(), m.menuCode(), allowedMenus.contains(m.menuCode()))))
                .toList();
        List<FormPermission> forms = formCatalog.stream()
                .map(f -> allowedMenus.contains(f.menuCode())
                        ? FormPermission.readOnly(f.formCode(), f.menuCode(), f.submenuCode())
                        : FormPermission.denied(f.formCode(), f.menuCode(), f.submenuCode()))
                .toList();
        return new RolePermissionMatrix("TECNICO_ANALISTA", "TECNICO_ANALISTA", "TECNICO_ANALISTA", menus, subs, forms, "system", Instant.now().toString());
    }

    private static List<MenuResource> buildMenuCatalog() {
        return List.of(
                new MenuResource(MENU_ORGANIZACION, "organizacion", "MENU ORGANIZACION", List.of(
                        new SubmenuResource("SUBMENU_INSTITUTIONS", MENU_ORGANIZACION, "Instituciones", "/institutions", "institutions"),
                        new SubmenuResource("SUBMENU_CAMPUS", MENU_ORGANIZACION, "Campus / Sedes", "/campus", "campus"),
                        new SubmenuResource("SUBMENU_DEPARTAMENTS", MENU_ORGANIZACION, "Departamentos", "/departaments", "departaments"),
                        new SubmenuResource("SUBMENU_USUARIOS", MENU_ORGANIZACION, "Usuarios y Roles", "/usuarios", "usuarios"),
                        new SubmenuResource("SUBMENU_PERMISOS", MENU_ORGANIZACION, "Permisos por Rol", "/permisos", "permisos"),
                        new SubmenuResource("SUBMENU_BACKUP", MENU_ORGANIZACION, "Backup de Base de Datos", "/backup", "backup"),
                        new SubmenuResource("SUBMENU_RESTORE", MENU_ORGANIZACION, "Restore / Migrar BD", "/restore", "restore")
                )),
                new MenuResource(MENU_OPERACION_LSEMA, "general", "MENU OPERACION LSEMA", List.of(
                        new SubmenuResource("SUBMENU_DASHBOARD", MENU_OPERACION_LSEMA, "Inicio / Dashboard", "/dashboard", "dashboard"),
                        new SubmenuResource("SUBMENU_EMPRESAS", MENU_OPERACION_LSEMA, "Empresas / Instituciones", "/empresas", "empresas"),
                        new SubmenuResource("SUBMENU_SUCURSALES", MENU_OPERACION_LSEMA, "Sucursales por Empresa", "/sucursales", "sucursales"),
                        new SubmenuResource("SUBMENU_PRODUCCION", MENU_OPERACION_LSEMA, "Producción (Taller)", "/produccion", "produccion"),
                        new SubmenuResource("SUBMENU_CLIENTES", MENU_OPERACION_LSEMA, "Clientes (DG-LSEMA-013)", "/clientes", "clientes"),
                        new SubmenuResource("SUBMENU_PROYECTOS", MENU_OPERACION_LSEMA, "Proyectos de Obra", "/proyectos", "proyectos"),
                        new SubmenuResource("SUBMENU_ACUERDOS", MENU_OPERACION_LSEMA, "Acuerdos con Clientes", "/acuerdos", "acuerdos"),
                        new SubmenuResource("SUBMENU_TECNICOS", MENU_OPERACION_LSEMA, "Técnicos y Logística", "/tecnicos", "tecnicos")
                )),
                new MenuResource(MENU_GEOGRAFIA, "geografia", "MENU GEOGRAFIA", List.of(
                        new SubmenuResource("SUBMENU_PAISES", MENU_GEOGRAFIA, "Países", "/paises", "paises"),
                        new SubmenuResource("SUBMENU_PROVINCIAS", MENU_GEOGRAFIA, "Provincias", "/provincias", "provincias"),
                        new SubmenuResource("SUBMENU_DISTRITOS", MENU_GEOGRAFIA, "Distritos", "/distritos", "distritos"),
                        new SubmenuResource("SUBMENU_CORREGIMIENTOS", MENU_GEOGRAFIA, "Corregimientos", "/corregimientos", "corregimientos")
                )),
                new MenuResource(MENU_CENTRO_EI, "centro", "MENU CENTRO E. I. (LSEMA)", List.of(
                        new SubmenuResource("SUBMENU_COTIZACIONES", MENU_CENTRO_EI, "Cotización (RC-LSEMA-001)", "/centro-ei/cotizaciones", "cotizaciones"),
                        new SubmenuResource("SUBMENU_ORDENES", MENU_CENTRO_EI, "Orden de Trabajo (RA-018)", "/centro-ei/ordenes", "ordenes"),
                        new SubmenuResource("SUBMENU_CATEGORIAENSAYO", MENU_CENTRO_EI, "Categorías de Ensayo", "/categoriaensayo", "categoriaensayo"),
                        new SubmenuResource("SUBMENU_NORMAS", MENU_CENTRO_EI, "Normas ASTM y Tarifas", "/normas", "normas"),
                        new SubmenuResource("SUBMENU_FACTURAS", MENU_CENTRO_EI, "Facturación & Reimpresión", "/centro-ei/facturas", "facturas")
                )),
                new MenuResource(MENU_INFORMES, "reportes", "MENU INFORMES Y UNIDADES", List.of(
                        new SubmenuResource("SUBMENU_INFORMES", MENU_INFORMES, "Informes RA-0002 & Excel", "/informes", "informes"),
                        new SubmenuResource("SUBMENU_AGRIMENSURA", MENU_INFORMES, "Agrimensura", "/agrimensura", "agrimensura")
                )),
                new MenuResource(MENU_BACKEND, "backend", "MENU BACKEND JWT", List.of(
                        new SubmenuResource("SUBMENU_JWT_STATUS", MENU_BACKEND, "Estado Token JWT", "/jwt-status", "jwt-status")
                ))
        );
    }

    private List<FormResource> buildFormCatalog() {
        Set<String> readOnlyViews = Set.of("dashboard", "produccion", "informes", "agrimensura", "jwt-status");
        List<FormResource> forms = new ArrayList<>();
        for (MenuResource m : menuCatalog) {
            for (SubmenuResource s : m.submenus()) {
                forms.add(new FormResource(
                        s.formCode(),
                        m.menuCode(),
                        s.submenuCode(),
                        s.label(),
                        s.route(),
                        !readOnlyViews.contains(s.formCode())
                ));
            }
        }
        return Collections.unmodifiableList(forms);
    }

    public static String normalizeRole(String role) {
        return role == null ? "" : role.trim().toUpperCase(Locale.ROOT);
    }
}
