package io.jettra.saseip.back.repository;

import io.jettra.driver.JettraClient;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.*;
import io.jettra.store.core.JettraBucketSchema;
import io.jettra.store.core.JettraId;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Repositorio persistente central de SASEIP / LSEMA respaldado por {@link JettraClient}
 * (JettraStoreDriver) sobre la base de datos {@code saseip_lsema_db}.
 * Implementa además {@link TecnicoRepository} para respaldar {@code TecnicoRestRepository}.
 */
public class SaseipJettraRepository implements TecnicoRepository, EmpresaRepository, SucursalRepository,
        PaisRepository, ProvinciaRepository, DistritoRepository, CorregimientoRepository,
        CategoriaEnsayoRepository, NormaEnsayoRepository, AcuerdoRepository,
        InstitutionRepository, CampusRepository, DepartamentRepository, UserAccountRepository,
        RolePermissionRepository {

    public static final String ENGINE = "DOCUMENT";

    public static final String BUCKET_USUARIOS = "Usuarios";
    public static final String BUCKET_USER_ACCOUNTS = "UserAccounts";
    public static final String BUCKET_INSTITUTIONS = "Institutions";
    public static final String BUCKET_CAMPUSES = "Campuses";
    public static final String BUCKET_DEPARTAMENTS = "Departaments";
    public static final String BUCKET_PAISES = "Paises";
    public static final String BUCKET_PROVINCIAS = "Provincias";
    public static final String BUCKET_DISTRITOS = "Distritos";
    public static final String BUCKET_CORREGIMIENTOS = "Corregimientos";
    public static final String BUCKET_EMPRESAS = "Empresas";
    public static final String BUCKET_SUCURSALES = "Sucursales";
    public static final String BUCKET_TECNICOS = "Tecnicos";
    public static final String BUCKET_CATEGORIAS_ENSAYO = "CategoriasEnsayo";
    public static final String BUCKET_NORMAS = "NormasEnsayo";
    public static final String BUCKET_CLAUSULAS = "Clausulas";
    public static final String BUCKET_CLIENTES = "Clientes";
    public static final String BUCKET_ACUERDOS = "Acuerdos";
    public static final String BUCKET_PROYECTOS = "Proyectos";
    public static final String BUCKET_COTIZACIONES = "Cotizaciones";
    public static final String BUCKET_ORDENES = "OrdenesTrabajo";
    public static final String BUCKET_FACTURAS = "Facturas";
    public static final String BUCKET_ROLE_DEFINITIONS = "RoleDefinitions";
    public static final String BUCKET_ROLE_PERMISSIONS = "RolePermissions";

    public static final List<String> ALL_BUCKETS = List.of(
            BUCKET_USUARIOS,
            BUCKET_USER_ACCOUNTS,
            BUCKET_INSTITUTIONS,
            BUCKET_CAMPUSES,
            BUCKET_DEPARTAMENTS,
            BUCKET_PAISES,
            BUCKET_PROVINCIAS,
            BUCKET_DISTRITOS,
            BUCKET_CORREGIMIENTOS,
            BUCKET_EMPRESAS,
            BUCKET_SUCURSALES,
            BUCKET_TECNICOS,
            BUCKET_CATEGORIAS_ENSAYO,
            BUCKET_NORMAS,
            BUCKET_CLAUSULAS,
            BUCKET_CLIENTES,
            BUCKET_ACUERDOS,
            BUCKET_PROYECTOS,
            BUCKET_COTIZACIONES,
            BUCKET_ORDENES,
            BUCKET_FACTURAS,
            BUCKET_ROLE_DEFINITIONS,
            BUCKET_ROLE_PERMISSIONS
    );

    private final JettraClient client;
    private final String database;

    private final Map<String, AtomicLong> seqProyectoByDept = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> seqCotizacionByDept = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> seqOrdenByDept = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> seqFacturaByDept = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> seqInformeCeiByDept = new ConcurrentHashMap<>();

    public SaseipJettraRepository(JettraClient client, String database) {
        this.client = client;
        this.database = database;
    }

    public void initBucketsAndIndexes() {
        createDynamicBucket(BUCKET_USUARIOS);
        createDynamicBucket(BUCKET_USER_ACCOUNTS);
        createDynamicBucket(BUCKET_INSTITUTIONS);
        createDynamicBucket(BUCKET_CAMPUSES);
        createDynamicBucket(BUCKET_DEPARTAMENTS);
        createDynamicBucket(BUCKET_PAISES);
        createDynamicBucket(BUCKET_PROVINCIAS);
        createDynamicBucket(BUCKET_DISTRITOS);
        createDynamicBucket(BUCKET_CORREGIMIENTOS);
        createDynamicBucket(BUCKET_EMPRESAS);
        createDynamicBucket(BUCKET_SUCURSALES);
        createDynamicBucket(BUCKET_TECNICOS);
        createDynamicBucket(BUCKET_CATEGORIAS_ENSAYO);
        createDynamicBucket(BUCKET_NORMAS);
        createDynamicBucket(BUCKET_CLAUSULAS);
        createDynamicBucket(BUCKET_CLIENTES);
        createDynamicBucket(BUCKET_ACUERDOS);
        createDynamicBucket(BUCKET_PROYECTOS);
        createDynamicBucket(BUCKET_COTIZACIONES);
        createDynamicBucket(BUCKET_ORDENES);
        createDynamicBucket(BUCKET_FACTURAS);
        createDynamicBucket(BUCKET_ROLE_DEFINITIONS);
        createDynamicBucket(BUCKET_ROLE_PERMISSIONS);

        ensureIndex("idx_usuarios_login", BUCKET_USUARIOS, "login", false);
        ensureIndex("idx_user_accounts_username", BUCKET_USER_ACCOUNTS, "username", false);
        ensureIndex("idx_institutions_code", BUCKET_INSTITUTIONS, "code", false);
        ensureIndex("idx_campuses_institution", BUCKET_CAMPUSES, "institutionId", false);
        ensureIndex("idx_departaments_campus", BUCKET_DEPARTAMENTS, "campusId", false);
        ensureIndex("idx_departaments_institution", BUCKET_DEPARTAMENTS, "institutionId", false);
        ensureIndex("idx_provincias_pais", BUCKET_PROVINCIAS, "paisId", false);
        ensureIndex("idx_distritos_provincia", BUCKET_DISTRITOS, "provinciaId", false);
        ensureIndex("idx_corregimientos_distrito", BUCKET_CORREGIMIENTOS, "distritoId", false);
        ensureIndex("idx_clientes_identificacion", BUCKET_CLIENTES, "identificacion", false);
        ensureIndex("idx_acuerdos_codigo", BUCKET_ACUERDOS, "acuerdo", false);
        ensureIndex("idx_acuerdos_cliente", BUCKET_ACUERDOS, "clienteId", false);
        ensureIndex("idx_proyectos_cliente", BUCKET_PROYECTOS, "clienteId", false);
        ensureIndex("idx_proyectos_departament", BUCKET_PROYECTOS, "departamentId", false);
        ensureIndex("idx_categorias_ensayo_codigo", BUCKET_CATEGORIAS_ENSAYO, "codigo", false);
        ensureIndex("idx_normas_codigo", BUCKET_NORMAS, "codigoNorma", false);
        ensureIndex("idx_cotizaciones_numero", BUCKET_COTIZACIONES, "numeroCotizacion", false);
        ensureIndex("idx_cotizaciones_departament", BUCKET_COTIZACIONES, "departamentId", false);
        ensureIndex("idx_ordenes_numero", BUCKET_ORDENES, "numeroOrden", false);
        ensureIndex("idx_ordenes_departament", BUCKET_ORDENES, "departamentId", false);
        ensureIndex("idx_facturas_numero", BUCKET_FACTURAS, "numeroFacturaFiscal", false);
        ensureIndex("idx_facturas_departament", BUCKET_FACTURAS, "departamentId", false);
        ensureIndex("idx_role_permissions_role", BUCKET_ROLE_PERMISSIONS, "roleId", false);

        syncSequencesFromPersistedData();
    }

    private void createDynamicBucket(String bucket) {
        client.createBucket(database, ENGINE, bucket, JettraBucketSchema.StructureType.NONE, List.of());
    }

    private void ensureIndex(String indexName, String bucket, String field, boolean unique) {
        if (client.getBucketIndex(database, indexName) == null) {
            client.createBucketIndex(database, bucket, indexName, field, "BTREE", unique);
        }
    }

    private static String deptKey(String departamentId) {
        if (departamentId == null || departamentId.isBlank()) {
            return DomainMapper.DEFAULT_DEPARTAMENT_ID.toUpperCase(Locale.ROOT);
        }
        return departamentId.trim().toUpperCase(Locale.ROOT);
    }

    private static String deptKey(Departament dep) {
        return dep != null ? deptKey(dep.id()) : deptKey(DomainMapper.DEFAULT_DEPARTAMENT_ID);
    }

    private AtomicLong counter(Map<String, AtomicLong> map, String departamentId) {
        return map.computeIfAbsent(deptKey(departamentId), k -> new AtomicLong(0L));
    }

    private void syncSequencesFromPersistedData() {
        findAllProyectos().forEach(p ->
                counter(seqProyectoByDept, deptKey(p.departament())).accumulateAndGet(p.numeroSecuencial(), Math::max));
        findAllCotizaciones().forEach(c ->
                counter(seqCotizacionByDept, deptKey(c.departament())).accumulateAndGet(c.numeroCotizacion(), Math::max));
        findAllOrdenes().forEach(o -> {
            String dk = deptKey(o.departament());
            counter(seqOrdenByDept, dk).accumulateAndGet(o.numeroOrden(), Math::max);
            counter(seqInformeCeiByDept, dk).accumulateAndGet(extractInformeNumber(o.codigoInformeCEI()), Math::max);
        });
        findAllFacturas().forEach(f ->
                counter(seqFacturaByDept, deptKey(f.departament())).accumulateAndGet(f.numeroFacturaFiscal(), Math::max));
    }

    private static long extractInformeNumber(String code) {
        if (code == null || code.isBlank() || !code.contains("-")) return 0;
        String[] parts = code.split("-");
        if (parts.length >= 2) {
            try { return Long.parseLong(parts[1]); } catch (Exception ignored) {}
        }
        return 0;
    }

    public String nextId(String bucket) {
        return JettraId.generate(database, bucket).toHexString();
    }

    public long nextNumeroProyecto() { return nextNumeroProyecto(DomainMapper.DEFAULT_DEPARTAMENT_ID); }
    public long nextNumeroCotizacion() { return nextNumeroCotizacion(DomainMapper.DEFAULT_DEPARTAMENT_ID); }
    public long nextNumeroOrden() { return nextNumeroOrden(DomainMapper.DEFAULT_DEPARTAMENT_ID); }
    public long nextNumeroFactura() { return nextNumeroFactura(DomainMapper.DEFAULT_DEPARTAMENT_ID); }
    public long nextNumeroInformeCei() { return nextNumeroInformeCei(DomainMapper.DEFAULT_DEPARTAMENT_ID); }

    public long nextNumeroProyecto(String departamentId) { return counter(seqProyectoByDept, departamentId).incrementAndGet(); }
    public long nextNumeroCotizacion(String departamentId) { return counter(seqCotizacionByDept, departamentId).incrementAndGet(); }
    public long nextNumeroOrden(String departamentId) { return counter(seqOrdenByDept, departamentId).incrementAndGet(); }
    public long nextNumeroFactura(String departamentId) { return counter(seqFacturaByDept, departamentId).incrementAndGet(); }
    public long nextNumeroInformeCei(String departamentId) { return counter(seqInformeCeiByDept, departamentId).incrementAndGet(); }

    // ================= INSTITUTION, CAMPUS, DEPARTAMENT & USER ACCOUNTS =================

    @Override
    public Institution saveInstitution(Institution i) {
        String id = (i.id() != null && !i.id().isBlank()) ? i.id().trim() : nextId(BUCKET_INSTITUTIONS);
        Institution saved = new Institution(id, i.code(), i.name(), i.ruc(), i.dv(), i.address(), i.active());
        upsertByIdOrLogicalId(BUCKET_INSTITUTIONS, id, DomainMapper.toMap(saved));
        return saved;
    }

    @Override
    public Institution findInstitutionById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_INSTITUTIONS, id);
        return doc != null ? DomainMapper.toInstitution(doc) : null;
    }

    @Override
    public List<Institution> findAllInstitutions() {
        return client.findAllBucketRecords(database, BUCKET_INSTITUTIONS).stream()
                .filter(Objects::nonNull)
                .map(DomainMapper::toInstitution)
                .sorted(Comparator.comparing(Institution::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public boolean deleteInstitution(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_INSTITUTIONS, id);
    }

    @Override
    public Campus saveCampus(Campus c) {
        String id = (c.id() != null && !c.id().isBlank()) ? c.id().trim() : nextId(BUCKET_CAMPUSES);
        Campus saved = new Campus(id, c.institutionId(), c.code(), c.name(), c.province(), c.address(), c.phone(), c.active());
        upsertByIdOrLogicalId(BUCKET_CAMPUSES, id, DomainMapper.toMap(saved));
        return saved;
    }

    @Override
    public Campus findCampusById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_CAMPUSES, id);
        return doc != null ? DomainMapper.toCampus(doc) : null;
    }

    @Override
    public List<Campus> findAllCampuses() {
        return client.findAllBucketRecords(database, BUCKET_CAMPUSES).stream()
                .filter(Objects::nonNull)
                .map(DomainMapper::toCampus)
                .sorted(Comparator.comparing(Campus::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public List<Campus> findCampusesByInstitution(String institutionId) {
        if (institutionId == null || institutionId.isBlank()) return findAllCampuses();
        String target = institutionId.trim();
        return findAllCampuses().stream()
                .filter(c -> target.equalsIgnoreCase(c.institutionId()))
                .toList();
    }

    @Override
    public boolean deleteCampus(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_CAMPUSES, id);
    }

    @Override
    public Departament saveDepartament(Departament d) {
        String id = (d.id() != null && !d.id().isBlank()) ? d.id().trim() : nextId(BUCKET_DEPARTAMENTS);
        Departament saved = new Departament(id, d.institutionId(), d.campusId(), d.code(), d.name(), d.description(), d.active());
        upsertByIdOrLogicalId(BUCKET_DEPARTAMENTS, id, DomainMapper.toMap(saved));
        return saved;
    }

    @Override
    public Departament findDepartamentById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_DEPARTAMENTS, id);
        return doc != null ? DomainMapper.toDepartament(doc) : null;
    }

    @Override
    public List<Departament> findAllDepartaments() {
        return client.findAllBucketRecords(database, BUCKET_DEPARTAMENTS).stream()
                .filter(Objects::nonNull)
                .map(DomainMapper::toDepartament)
                .sorted(Comparator.comparing(Departament::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public List<Departament> findDepartamentsByCampus(String campusId) {
        if (campusId == null || campusId.isBlank()) return findAllDepartaments();
        String target = campusId.trim();
        return findAllDepartaments().stream()
                .filter(d -> target.equalsIgnoreCase(d.campusId()))
                .toList();
    }

    @Override
    public List<Departament> findDepartamentsByInstitution(String institutionId) {
        if (institutionId == null || institutionId.isBlank()) return findAllDepartaments();
        String target = institutionId.trim();
        return findAllDepartaments().stream()
                .filter(d -> target.equalsIgnoreCase(d.institutionId()))
                .toList();
    }

    @Override
    public boolean deleteDepartament(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_DEPARTAMENTS, id);
    }

    @Override
    public UserAccount saveUserAccount(UserAccount u) {
        String id = (u.id() != null && !u.id().isBlank()) ? u.id().trim() : nextId(BUCKET_USER_ACCOUNTS);
        UserAccount saved = new UserAccount(
                id, u.username(), u.fullName(), u.email(), u.phone(),
                u.roles(), u.institutionIds(), u.campusIds(), u.departamentIds(), u.active(),
                u.roleAssignments());
        upsertByIdOrLogicalId(BUCKET_USER_ACCOUNTS, id, DomainMapper.toMap(saved));
        return saved;
    }

    @Override
    public UserAccount findUserAccountById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_USER_ACCOUNTS, id);
        return doc != null ? DomainMapper.toUserAccount(doc, id) : null;
    }

    @Override
    public UserAccount findUserAccountByUsername(String username) {
        if (username == null || username.isBlank()) return null;
        String target = username.trim();
        return findAllUserAccounts().stream()
                .filter(u -> target.equalsIgnoreCase(u.username()))
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<UserAccount> findAllUserAccounts() {
        return client.findAllBucketRecords(database, BUCKET_USER_ACCOUNTS).stream()
                .filter(Objects::nonNull)
                .map(d -> DomainMapper.toUserAccount(d, ""))
                .sorted(Comparator.comparing(UserAccount::username, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public boolean deleteUserAccount(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_USER_ACCOUNTS, id);
    }

    // ================= USUARIOS DEL SISTEMA =================

    public UsuarioSistema saveUsuarioSistema(UsuarioSistema u) {
        String id = (u.id() != null && !u.id().isBlank()) ? u.id().trim() : nextId(BUCKET_USUARIOS);
        UsuarioSistema saved = new UsuarioSistema(
                id, u.sucursalId(), u.login(), u.passwordHash(), u.nombreCompleto(),
                u.correoElectronico(), u.rol(), u.activo(), u.fechaCreacion());
        upsertByIdOrLogicalId(BUCKET_USUARIOS, id, DomainMapper.toMap(saved));
        return saved;
    }

    public UsuarioSistema findUsuarioByLogin(String login) {
        if (login == null || login.isBlank()) return null;
        String clean = login.trim();
        return findAllUsuarios().stream()
                .filter(u -> clean.equalsIgnoreCase(u.login()))
                .findFirst()
                .orElse(null);
    }

    public List<UsuarioSistema> findAllUsuarios() {
        return client.findAllBucketRecords(database, BUCKET_USUARIOS).stream()
                .filter(Objects::nonNull)
                .map(d -> DomainMapper.toUsuarioSistema(d, ""))
                .toList();
    }

    // ================= EMPRESA & SUCURSAL =================

    public EmpresaInstitucion saveEmpresa(EmpresaInstitucion e) {
        client.upsertBucketRecord(database, ENGINE, BUCKET_EMPRESAS, e.id(), DomainMapper.toMap(e));
        return e;
    }

    private Map<String, Object> findDocByIdOrLogicalId(String bucket, String id) {
        if (id == null || id.isBlank()) return null;
        String clean = id.trim();
        Map<String, Object> direct = client.findBucketRecordById(database, bucket, clean);
        if (direct != null) return direct;
        for (Map<String, Object> doc : client.findAllBucketRecords(database, bucket)) {
            if (doc == null) continue;
            Object logicalId = doc.get("id");
            Object internalId = doc.get("_id");
            if ((logicalId != null && clean.equalsIgnoreCase(String.valueOf(logicalId).trim()))
                    || (internalId != null && clean.equalsIgnoreCase(String.valueOf(internalId).trim()))) {
                return doc;
            }
        }
        return null;
    }

    private boolean deleteDocByIdOrLogicalId(String bucket, String id) {
        if (id == null || id.isBlank()) return false;
        String clean = id.trim();
        if (client.deleteBucketRecord(database, ENGINE, bucket, clean)) {
            return true;
        }
        Map<String, Object> doc = findDocByIdOrLogicalId(bucket, clean);
        if (doc != null && doc.get("_id") != null) {
            return client.deleteBucketRecord(database, ENGINE, bucket, String.valueOf(doc.get("_id")));
        }
        return false;
    }

    private void upsertByIdOrLogicalId(String bucket, String logicalId, Map<String, Object> doc) {
        String targetId = logicalId;
        Map<String, Object> existing = findDocByIdOrLogicalId(bucket, logicalId);
        if (existing != null && existing.get("_id") != null) {
            String internalId = String.valueOf(existing.get("_id")).trim();
            if (!internalId.isBlank()) {
                targetId = internalId;
            }
        }
        client.upsertBucketRecord(database, ENGINE, bucket, targetId, doc);
    }

    public EmpresaInstitucion findEmpresaById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_EMPRESAS, id);
        return doc != null ? DomainMapper.toEmpresa(doc) : null;
    }

    public List<EmpresaInstitucion> findAllEmpresas() {
        return client.findAllBucketRecords(database, BUCKET_EMPRESAS).stream()
                .filter(Objects::nonNull)
                .map(DomainMapper::toEmpresa)
                .sorted(Comparator.comparing(EmpresaInstitucion::nombre, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public boolean deleteEmpresa(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_EMPRESAS, id);
    }

    public Sucursal saveSucursal(Sucursal s) {
        client.upsertBucketRecord(database, ENGINE, BUCKET_SUCURSALES, s.id(), DomainMapper.toMap(s));
        return s;
    }

    public Sucursal findSucursalById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_SUCURSALES, id);
        return doc != null ? DomainMapper.toSucursal(doc) : null;
    }

    public List<Sucursal> findAllSucursales() {
        return client.findAllBucketRecords(database, BUCKET_SUCURSALES).stream()
                .filter(Objects::nonNull)
                .map(DomainMapper::toSucursal)
                .sorted(Comparator.comparing(Sucursal::nombreSede, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<Sucursal> findSucursalesByEmpresa(String empresaId) {
        if (empresaId == null || empresaId.isBlank()) return findAllSucursales();
        String target = empresaId.trim();
        return findAllSucursales().stream()
                .filter(s -> target.equalsIgnoreCase(s.empresaId()))
                .toList();
    }

    public boolean deleteSucursal(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_SUCURSALES, id);
    }

    // ================= PAIS, PROVINCIA, DISTRITO, CORREGIMIENTO =================

    @Override
    public Pais savePais(Pais p) {
        client.upsertBucketRecord(database, ENGINE, BUCKET_PAISES, p.id(), DomainMapper.toMap(p));
        return p;
    }

    @Override
    public Pais findPaisById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_PAISES, id);
        return doc != null ? DomainMapper.toPais(doc) : null;
    }

    @Override
    public List<Pais> findAllPaises() {
        return client.findAllBucketRecords(database, BUCKET_PAISES).stream()
                .filter(Objects::nonNull)
                .map(DomainMapper::toPais)
                .sorted(Comparator.comparing(Pais::nombre, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public boolean deletePais(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_PAISES, id);
    }

    @Override
    public Provincia saveProvincia(Provincia p) {
        client.upsertBucketRecord(database, ENGINE, BUCKET_PROVINCIAS, p.id(), DomainMapper.toMap(p));
        return p;
    }

    @Override
    public Provincia findProvinciaById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_PROVINCIAS, id);
        return doc != null ? DomainMapper.toProvincia(doc) : null;
    }

    @Override
    public List<Provincia> findAllProvincias() {
        return client.findAllBucketRecords(database, BUCKET_PROVINCIAS).stream()
                .filter(Objects::nonNull)
                .map(DomainMapper::toProvincia)
                .sorted(Comparator.comparing(Provincia::nombre, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public List<Provincia> findProvinciasByPais(String paisId) {
        if (paisId == null || paisId.isBlank()) return findAllProvincias();
        String target = paisId.trim();
        return findAllProvincias().stream()
                .filter(p -> target.equalsIgnoreCase(p.paisId()))
                .toList();
    }

    @Override
    public boolean deleteProvincia(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_PROVINCIAS, id);
    }

    @Override
    public Distrito saveDistrito(Distrito d) {
        client.upsertBucketRecord(database, ENGINE, BUCKET_DISTRITOS, d.id(), DomainMapper.toMap(d));
        return d;
    }

    @Override
    public Distrito findDistritoById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_DISTRITOS, id);
        return doc != null ? DomainMapper.toDistrito(doc) : null;
    }

    @Override
    public List<Distrito> findAllDistritos() {
        return client.findAllBucketRecords(database, BUCKET_DISTRITOS).stream()
                .filter(Objects::nonNull)
                .map(DomainMapper::toDistrito)
                .sorted(Comparator.comparing(Distrito::nombre, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public List<Distrito> findDistritosByProvincia(String provinciaId) {
        if (provinciaId == null || provinciaId.isBlank()) return findAllDistritos();
        String target = provinciaId.trim();
        return findAllDistritos().stream()
                .filter(d -> target.equalsIgnoreCase(d.provinciaId()))
                .toList();
    }

    @Override
    public boolean deleteDistrito(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_DISTRITOS, id);
    }

    @Override
    public Corregimiento saveCorregimiento(Corregimiento c) {
        client.upsertBucketRecord(database, ENGINE, BUCKET_CORREGIMIENTOS, c.id(), DomainMapper.toMap(c));
        return c;
    }

    @Override
    public Corregimiento findCorregimientoById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_CORREGIMIENTOS, id);
        return doc != null ? DomainMapper.toCorregimiento(doc) : null;
    }

    @Override
    public List<Corregimiento> findAllCorregimientos() {
        return client.findAllBucketRecords(database, BUCKET_CORREGIMIENTOS).stream()
                .filter(Objects::nonNull)
                .map(DomainMapper::toCorregimiento)
                .sorted(Comparator.comparing(Corregimiento::nombre, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public List<Corregimiento> findCorregimientosByDistrito(String distritoId) {
        if (distritoId == null || distritoId.isBlank()) return findAllCorregimientos();
        String target = distritoId.trim();
        return findAllCorregimientos().stream()
                .filter(c -> target.equalsIgnoreCase(c.distritoId()))
                .toList();
    }

    @Override
    public boolean deleteCorregimiento(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_CORREGIMIENTOS, id);
    }

    // ================= TECNICOS (TecnicoRepository @RestRepository) =================

    @Override
    public Tecnico findById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_TECNICOS, id);
        return doc != null ? DomainMapper.toTecnico(doc) : null;
    }

    @Override
    public List<Tecnico> findAll() {
        return client.findAllBucketRecords(database, BUCKET_TECNICOS).stream()
                .filter(Objects::nonNull)
                .map(DomainMapper::toTecnico)
                .sorted(Comparator.comparing(Tecnico::nombreCompleto, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public Tecnico save(Tecnico tecnico) {
        if (tecnico == null) throw new IllegalArgumentException("El técnico no puede ser nulo");
        String id = (tecnico.id() != null && !tecnico.id().isBlank()) ? tecnico.id().trim() : nextId(BUCKET_TECNICOS);
        String sucursal = (tecnico.sucursalId() != null && !tecnico.sucursalId().isBlank())
                ? tecnico.sucursalId() : DomainMapper.DEFAULT_SUCURSAL;
        String cedula = DomainMapper.formatearIdentificacion(tecnico.cedula(), TipoCliente.NATURAL);
        validateUniqueTecnicoCedula(cedula, id);
        Tecnico normalized = new Tecnico(
                id, sucursal, cedula, tecnico.nombreCompleto().trim(),
                tecnico.cargo().trim(), tecnico.esConductor(), tecnico.esAyudante(), tecnico.activo());
        upsertByIdOrLogicalId(BUCKET_TECNICOS, id, DomainMapper.toMap(normalized));
        return normalized;
    }

    @Override
    public Tecnico update(String id, Tecnico tecnico) {
        if (id == null || id.isBlank() || tecnico == null) {
            throw new IllegalArgumentException("ID y datos del técnico son obligatorios");
        }
        String cedula = DomainMapper.formatearIdentificacion(tecnico.cedula(), TipoCliente.NATURAL);
        validateUniqueTecnicoCedula(cedula, id.trim());
        Tecnico updated = new Tecnico(
                id.trim(),
                (tecnico.sucursalId() != null && !tecnico.sucursalId().isBlank()) ? tecnico.sucursalId() : DomainMapper.DEFAULT_SUCURSAL,
                cedula,
                tecnico.nombreCompleto().trim(),
                tecnico.cargo().trim(),
                tecnico.esConductor(),
                tecnico.esAyudante(),
                tecnico.activo()
        );
        upsertByIdOrLogicalId(BUCKET_TECNICOS, updated.id(), DomainMapper.toMap(updated));
        return updated;
    }

    private void validateUniqueTecnicoCedula(String cedula, String excludeId) {
        if (cedula == null || cedula.isBlank()) return;
        String norm = cedula.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s\\-]+", "");
        for (Tecnico otro : findAll()) {
            if (otro.id() != null && excludeId != null && otro.id().equalsIgnoreCase(excludeId)) continue;
            if (otro.cedula() != null) {
                String otherNorm = otro.cedula().trim().toUpperCase(Locale.ROOT).replaceAll("[\\s\\-]+", "");
                if (norm.equals(otherNorm)) {
                    throw new IllegalArgumentException("Ya existe un técnico registrado con la cédula: " + cedula);
                }
            }
        }
    }

    @Override
    public boolean deleteById(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_TECNICOS, id);
    }

    @Override
    public List<Tecnico> findByCargo(String cargo) {
        if (cargo == null || cargo.isBlank()) return findAll();
        String needle = cargo.trim().toLowerCase(Locale.ROOT);
        return findAll().stream()
                .filter(t -> t.cargo() != null && t.cargo().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    @Override
    public long count() {
        return findAll().size();
    }

    // ================= CATEGORIAS DE ENSAYO =================

    @Override
    public CategoriaEnsayo saveCategoriaEnsayo(CategoriaEnsayo c) {
        String id = (c.id() != null && !c.id().isBlank()) ? c.id().trim() : nextId(BUCKET_CATEGORIAS_ENSAYO);
        CategoriaEnsayo saved = new CategoriaEnsayo(id, c.codigo(), c.descripcion(), c.activo());
        upsertByIdOrLogicalId(BUCKET_CATEGORIAS_ENSAYO, id, DomainMapper.toMap(saved));
        return saved;
    }

    @Override
    public CategoriaEnsayo findCategoriaEnsayoById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_CATEGORIAS_ENSAYO, id);
        return doc != null ? DomainMapper.toCategoriaEnsayo(doc, id) : null;
    }

    @Override
    public CategoriaEnsayo findCategoriaEnsayoByCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) return null;
        String norm = CategoriaEnsayo.normalizeCodigo(codigo);
        return findAllCategoriasEnsayo().stream()
                .filter(c -> norm.equalsIgnoreCase(c.codigo()))
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<CategoriaEnsayo> findAllCategoriasEnsayo() {
        return client.findAllBucketRecords(database, BUCKET_CATEGORIAS_ENSAYO).stream()
                .filter(Objects::nonNull)
                .map(d -> DomainMapper.toCategoriaEnsayo(d, ""))
                .sorted(Comparator.comparing(CategoriaEnsayo::descripcion, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public boolean deleteCategoriaEnsayo(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_CATEGORIAS_ENSAYO, id);
    }

    // ================= NORMAS DE ENSAYO =================

    @Override
    public NormaEnsayo saveNorma(NormaEnsayo n) {
        String id = (n.id() != null && !n.id().isBlank()) ? n.id().trim() : nextId(BUCKET_NORMAS);
        NormaEnsayo saved = new NormaEnsayo(id, n.sucursalId(), n.categoria(), n.codigoNorma(), n.descripcion(), n.precioUnitario(), n.activo());
        upsertByIdOrLogicalId(BUCKET_NORMAS, id, DomainMapper.toMap(saved));
        return saved;
    }

    @Override
    public NormaEnsayo findNormaById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_NORMAS, id);
        return doc != null ? DomainMapper.toNormaEnsayo(doc, id) : null;
    }

    @Override
    public List<NormaEnsayo> findAllNormas() {
        return client.findAllBucketRecords(database, BUCKET_NORMAS).stream()
                .filter(Objects::nonNull)
                .map(d -> DomainMapper.toNormaEnsayo(d, ""))
                .sorted(Comparator.comparing(NormaEnsayo::codigoNorma, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public boolean deleteNorma(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_NORMAS, id);
    }

    // ================= CLAUSULAS =================

    public ClausulaCotizacion saveClausula(ClausulaCotizacion c) {
        String id = (c.id() != null && !c.id().isBlank()) ? c.id().trim() : nextId(BUCKET_CLAUSULAS);
        ClausulaCotizacion saved = new ClausulaCotizacion(id, c.orden(), c.texto(), c.esGeneral(), c.categoriaAsociada());
        client.upsertBucketRecord(database, ENGINE, BUCKET_CLAUSULAS, id, DomainMapper.toMap(saved));
        return saved;
    }

    public List<ClausulaCotizacion> findAllClausulas() {
        return client.findAllBucketRecords(database, BUCKET_CLAUSULAS).stream()
                .filter(Objects::nonNull)
                .map(d -> DomainMapper.toClausula(d, ""))
                .sorted(Comparator.comparingInt(ClausulaCotizacion::orden))
                .toList();
    }

    // ================= CLIENTES =================

    public Cliente saveCliente(Cliente c) {
        String id = (c.id() != null && !c.id().isBlank()) ? c.id().trim() : nextId(BUCKET_CLIENTES);
        Cliente saved = new Cliente(
                id, c.empresaId(), c.sucursalId(), c.tipoCliente(), c.identificacion(), c.digitoVerificador(),
                c.nombreORazonSocial(), c.apellido(), c.direccionCompleta(),
                c.telefono(), c.correoElectronico(), c.observacion(), c.fechaRegistro());
        client.upsertBucketRecord(database, ENGINE, BUCKET_CLIENTES, id, DomainMapper.toMap(saved));
        return saved;
    }

    public Cliente findClienteById(String id) {
        if (id == null || id.isBlank()) return null;
        Map<String, Object> doc = client.findBucketRecordById(database, BUCKET_CLIENTES, id.trim());
        return doc != null ? DomainMapper.toCliente(doc, id) : null;
    }

    public List<Cliente> findAllClientes() {
        return client.findAllBucketRecords(database, BUCKET_CLIENTES).stream()
                .filter(Objects::nonNull)
                .map(d -> DomainMapper.toCliente(d, ""))
                .sorted(Comparator.comparing(Cliente::nombreORazonSocial, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public boolean deleteCliente(String id) {
        return id != null && !id.isBlank() && client.deleteBucketRecord(database, ENGINE, BUCKET_CLIENTES, id.trim());
    }

    /**
     * Retorna el número de versión persistido ({@code _version}) de un cliente en JettraStore.
     */
    public long findClienteVersion(String id) {
        if (id == null || id.isBlank()) return 1L;
        Map<String, Object> doc = client.findBucketRecordById(database, BUCKET_CLIENTES, id.trim());
        long docVer = io.jettra.store.core.JettraDatabase.extractDocumentVersion(doc);
        if (docVer > 0L) return docVer;
        return client.getLatestVersion(database, BUCKET_CLIENTES, id.trim())
                .map(io.jettra.driver.version.RecordVersion::versionNumber)
                .orElse(1L);
    }

    /**
     * Retorna el historial completo de versiones registradas en JettraStore para un cliente.
     */
    public List<io.jettra.driver.version.RecordVersion> findClienteVersionHistory(String id) {
        if (id == null || id.isBlank()) return List.of();
        return client.getVersionHistory(database, BUCKET_CLIENTES, id.trim());
    }

    // ================= ACUERDOS =================

    @Override
    public Acuerdo saveAcuerdo(Acuerdo a) {
        String id = (a.id() != null && !a.id().isBlank()) ? a.id().trim() : nextId(BUCKET_ACUERDOS);
        Acuerdo saved = new Acuerdo(id, a.acuerdo(), a.cliente(), a.descripcion(), a.monto(), a.fechainicio(), a.fechafin());
        upsertByIdOrLogicalId(BUCKET_ACUERDOS, id, DomainMapper.toMap(saved));
        return saved;
    }

    @Override
    public Acuerdo findAcuerdoById(String id) {
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_ACUERDOS, id);
        return doc != null ? DomainMapper.toAcuerdo(doc, id) : null;
    }

    @Override
    public List<Acuerdo> findAllAcuerdos() {
        return client.findAllBucketRecords(database, BUCKET_ACUERDOS).stream()
                .filter(Objects::nonNull)
                .map(d -> DomainMapper.toAcuerdo(d, ""))
                .sorted(Comparator.comparing(Acuerdo::acuerdo, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public List<Acuerdo> findAcuerdosByCliente(String clienteId) {
        if (clienteId == null || clienteId.isBlank()) return findAllAcuerdos();
        String target = clienteId.trim();
        return findAllAcuerdos().stream()
                .filter(a -> a.cliente() != null && target.equalsIgnoreCase(a.cliente().id()))
                .toList();
    }

    @Override
    public boolean deleteAcuerdo(String id) {
        return deleteDocByIdOrLogicalId(BUCKET_ACUERDOS, id);
    }

    // ================= PROYECTOS =================

    public Proyecto saveProyecto(Proyecto p) {
        String id = (p.id() != null && !p.id().isBlank()) ? p.id().trim() : nextId(BUCKET_PROYECTOS);
        Departament dep = p.departament() != null ? p.departament() : DomainMapper.DEFAULT_DEPARTAMENT;
        long num = p.numeroSecuencial() > 0 ? p.numeroSecuencial() : nextNumeroProyecto(dep.id());
        String codigo = (p.codigoProyecto() != null && !p.codigoProyecto().isBlank())
                ? p.codigoProyecto() : String.format("%s-PRY-%04d", dep.code(), num);
        Proyecto saved = new Proyecto(
                id, p.clienteId(), dep, num, codigo, p.nombreProyecto(),
                p.direccionUbicacion(), p.telefono(), p.email(), p.representante());
        client.upsertBucketRecord(database, ENGINE, BUCKET_PROYECTOS, id, DomainMapper.toMap(saved));
        counter(seqProyectoByDept, dep.id()).accumulateAndGet(num, Math::max);
        return saved;
    }

    public Proyecto findProyectoById(String id) {
        if (id == null || id.isBlank()) return null;
        Map<String, Object> doc = client.findBucketRecordById(database, BUCKET_PROYECTOS, id.trim());
        return doc != null ? DomainMapper.toProyecto(doc, id) : null;
    }

    public List<Proyecto> findAllProyectos() {
        return client.findAllBucketRecords(database, BUCKET_PROYECTOS).stream()
                .filter(Objects::nonNull)
                .map(d -> DomainMapper.toProyecto(d, ""))
                .sorted(Comparator.comparingLong(Proyecto::numeroSecuencial))
                .toList();
    }

    public List<Proyecto> findProyectosByCliente(String clienteId) {
        if (clienteId == null || clienteId.isBlank()) return List.of();
        return findAllProyectos().stream()
                .filter(p -> clienteId.trim().equals(p.clienteId()))
                .toList();
    }

    public List<Proyecto> findProyectosByDepartament(String departamentId) {
        if (departamentId == null || departamentId.isBlank()) return findAllProyectos();
        String target = departamentId.trim();
        return findAllProyectos().stream()
                .filter(p -> p.departament() != null && target.equalsIgnoreCase(p.departament().id()))
                .toList();
    }

    public boolean deleteProyecto(String id) {
        return id != null && !id.isBlank() && client.deleteBucketRecord(database, ENGINE, BUCKET_PROYECTOS, id.trim());
    }

    // ================= COTIZACIONES =================

    public Cotizacion saveCotizacion(Cotizacion c) {
        String id = (c.id() != null && !c.id().isBlank()) ? c.id().trim() : nextId(BUCKET_COTIZACIONES);
        Departament dep = c.departament() != null ? c.departament() : DomainMapper.DEFAULT_DEPARTAMENT;
        Cotizacion saved = new Cotizacion(
                id, dep, c.numeroCotizacion(), c.codigoCotizacion(), c.fechaEmision(),
                c.laboratorio(), c.categoriaEnsayo(), c.lugarEnsayo(), c.clienteId(), c.proyectoId(),
                c.items(), c.costoTotal(), c.diasHabilesEntrega(), c.observacion(), c.clausulasIds(),
                c.estado(), c.usuarioEmisorId(), c.timestampCreacion());
        client.upsertBucketRecord(database, ENGINE, BUCKET_COTIZACIONES, id, DomainMapper.toMap(saved));
        counter(seqCotizacionByDept, dep.id()).accumulateAndGet(saved.numeroCotizacion(), Math::max);
        return saved;
    }

    public Cotizacion findCotizacionById(String id) {
        if (id == null || id.isBlank()) return null;
        Map<String, Object> doc = client.findBucketRecordById(database, BUCKET_COTIZACIONES, id.trim());
        return doc != null ? DomainMapper.toCotizacion(doc, id) : null;
    }

    public List<Cotizacion> findAllCotizaciones() {
        return client.findAllBucketRecords(database, BUCKET_COTIZACIONES).stream()
                .filter(Objects::nonNull)
                .map(d -> DomainMapper.toCotizacion(d, ""))
                .sorted(Comparator.comparingLong(Cotizacion::numeroCotizacion).reversed())
                .toList();
    }

    public List<Cotizacion> findCotizacionesByDepartament(String departamentId) {
        if (departamentId == null || departamentId.isBlank()) return findAllCotizaciones();
        String target = departamentId.trim();
        return findAllCotizaciones().stream()
                .filter(c -> c.departament() != null && target.equalsIgnoreCase(c.departament().id()))
                .toList();
    }

    // ================= ORDENES DE TRABAJO =================

    public OrdenTrabajo saveOrden(OrdenTrabajo o) {
        String id = (o.id() != null && !o.id().isBlank()) ? o.id().trim() : nextId(BUCKET_ORDENES);
        Departament dep = o.departament() != null ? o.departament() : DomainMapper.DEFAULT_DEPARTAMENT;
        OrdenTrabajo saved = new OrdenTrabajo(
                id, dep, o.numeroOrden(), o.codigoOrden(), o.cotizacionId(), o.fechaRegistro(),
                o.laboratorio(), o.departamento(), o.categoriaEnsayo(), o.clienteId(), o.proyectoId(),
                o.tecnicosAsignadosIds(), o.conductorAyudanteId(), o.tipoServicio(), o.numeroConvenio(),
                o.notaSolicitud(), o.modalidadPago(), o.items(), o.granTotal(), o.abonoSugerido(),
                o.abonoRegistrado(), o.saldoPendiente(), o.tipoMuestra(), o.descripcionMuestra(),
                o.diasConservacionMuestra(), o.especificacionesMuestra(), o.codigoInformeCEI(),
                o.historialAjustes(), o.estado(), o.motivoAnulacion(), o.usuarioRegistroId(), o.timestampCreacion());
        client.upsertBucketRecord(database, ENGINE, BUCKET_ORDENES, id, DomainMapper.toMap(saved));
        counter(seqOrdenByDept, dep.id()).accumulateAndGet(saved.numeroOrden(), Math::max);
        return saved;
    }

    public OrdenTrabajo findOrdenById(String id) {
        if (id == null || id.isBlank()) return null;
        Map<String, Object> doc = client.findBucketRecordById(database, BUCKET_ORDENES, id.trim());
        return doc != null ? DomainMapper.toOrdenTrabajo(doc, id) : null;
    }

    public List<OrdenTrabajo> findAllOrdenes() {
        return client.findAllBucketRecords(database, BUCKET_ORDENES).stream()
                .filter(Objects::nonNull)
                .map(d -> DomainMapper.toOrdenTrabajo(d, ""))
                .sorted(Comparator.comparingLong(OrdenTrabajo::numeroOrden).reversed())
                .toList();
    }

    public List<OrdenTrabajo> findOrdenesByDepartament(String departamentId) {
        if (departamentId == null || departamentId.isBlank()) return findAllOrdenes();
        String target = departamentId.trim();
        return findAllOrdenes().stream()
                .filter(o -> o.departament() != null && target.equalsIgnoreCase(o.departament().id()))
                .toList();
    }

    // ================= FACTURAS =================

    public Factura saveFactura(Factura f) {
        String id = (f.id() != null && !f.id().isBlank()) ? f.id().trim() : nextId(BUCKET_FACTURAS);
        Departament dep = f.departament() != null ? f.departament() : DomainMapper.DEFAULT_DEPARTAMENT;
        Factura saved = new Factura(
                id, dep, f.ordenTrabajoId(), f.numeroFacturaFiscal(), f.fechaFactura(),
                f.subtotalServicios(), f.cargoTransporte(), f.cargoHonorariosTecnicos(), f.descuento(),
                f.totalAPagar(), f.estado(), f.usuarioFacturadorId());
        client.upsertBucketRecord(database, ENGINE, BUCKET_FACTURAS, id, DomainMapper.toMap(saved));
        counter(seqFacturaByDept, dep.id()).accumulateAndGet(saved.numeroFacturaFiscal(), Math::max);
        return saved;
    }

    public Factura findFacturaById(String id) {
        if (id == null || id.isBlank()) return null;
        Map<String, Object> doc = client.findBucketRecordById(database, BUCKET_FACTURAS, id.trim());
        return doc != null ? DomainMapper.toFactura(doc, id) : null;
    }

    public List<Factura> findAllFacturas() {
        return client.findAllBucketRecords(database, BUCKET_FACTURAS).stream()
                .filter(Objects::nonNull)
                .map(d -> DomainMapper.toFactura(d, ""))
                .sorted(Comparator.comparingLong(Factura::numeroFacturaFiscal).reversed())
                .toList();
    }

    public List<Factura> findFacturasByDepartament(String departamentId) {
        if (departamentId == null || departamentId.isBlank()) return findAllFacturas();
        String target = departamentId.trim();
        return findAllFacturas().stream()
                .filter(f -> f.departament() != null && target.equalsIgnoreCase(f.departament().id()))
                .toList();
    }

    // ================= PERMISOS GRANULARES POR ROL (RF-26) =================

    @Override
    public RoleDefinition saveRoleDefinition(RoleDefinition role) {
        RoleDefinition saved = new RoleDefinition(role.id(), role.name(), role.description(), role.systemRole(), role.active());
        upsertByIdOrLogicalId(BUCKET_ROLE_DEFINITIONS, saved.id(), DomainMapper.toMap(saved));
        return saved;
    }

    @Override
    public RoleDefinition findRoleDefinitionById(String roleId) {
        if (roleId == null || roleId.isBlank()) return null;
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_ROLE_DEFINITIONS, roleId.trim().toUpperCase(Locale.ROOT));
        return doc != null ? DomainMapper.toRoleDefinition(doc) : null;
    }

    @Override
    public List<RoleDefinition> findAllRoleDefinitions() {
        return client.findAllBucketRecords(database, BUCKET_ROLE_DEFINITIONS).stream()
                .filter(Objects::nonNull)
                .map(DomainMapper::toRoleDefinition)
                .sorted(Comparator.comparing(RoleDefinition::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public boolean deleteRoleDefinition(String roleId) {
        if (roleId == null || roleId.isBlank()) return false;
        return deleteDocByIdOrLogicalId(BUCKET_ROLE_DEFINITIONS, roleId.trim().toUpperCase(Locale.ROOT));
    }

    @Override
    public RolePermissionMatrix saveRolePermissionMatrix(RolePermissionMatrix matrix) {
        RolePermissionMatrix saved = new RolePermissionMatrix(
                matrix.roleId(), matrix.roleId(), matrix.roleName(),
                matrix.menus(), matrix.submenus(), matrix.forms(),
                matrix.updatedBy(), matrix.updatedAt());
        upsertByIdOrLogicalId(BUCKET_ROLE_PERMISSIONS, saved.roleId(), DomainMapper.toMap(saved));
        return saved;
    }

    @Override
    public RolePermissionMatrix findRolePermissionMatrixByRoleId(String roleId) {
        if (roleId == null || roleId.isBlank()) return null;
        Map<String, Object> doc = findDocByIdOrLogicalId(BUCKET_ROLE_PERMISSIONS, roleId.trim().toUpperCase(Locale.ROOT));
        return doc != null ? DomainMapper.toRolePermissionMatrix(doc) : null;
    }

    @Override
    public List<RolePermissionMatrix> findAllRolePermissionMatrices() {
        return client.findAllBucketRecords(database, BUCKET_ROLE_PERMISSIONS).stream()
                .filter(Objects::nonNull)
                .map(DomainMapper::toRolePermissionMatrix)
                .sorted(Comparator.comparing(RolePermissionMatrix::roleId, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public boolean deleteRolePermissionMatrixByRoleId(String roleId) {
        if (roleId == null || roleId.isBlank()) return false;
        return deleteDocByIdOrLogicalId(BUCKET_ROLE_PERMISSIONS, roleId.trim().toUpperCase(Locale.ROOT));
    }

    // ================= BACKUP Y RESTORE DE BASE DE DATOS (RF-27) =================

    public Map<String, Object> exportDatabaseBackup(String exportedBy) {
        Map<String, Object> bucketsData = new LinkedHashMap<>();
        Map<String, Integer> countsByBucket = new LinkedHashMap<>();
        int totalRecords = 0;

        for (String bucket : ALL_BUCKETS) {
            List<Map<String, Object>> rawRecords = client.findAllBucketRecords(database, bucket);
            List<Map<String, Object>> cleaned = new ArrayList<>();
            if (rawRecords != null) {
                for (Map<String, Object> rec : rawRecords) {
                    if (rec == null) continue;
                    Map<String, Object> copy = new LinkedHashMap<>(rec);
                    cleaned.add(copy);
                }
            }
            bucketsData.put(bucket, cleaned);
            countsByBucket.put(bucket, cleaned.size());
            totalRecords += cleaned.size();
        }

        Map<String, Object> backup = new LinkedHashMap<>();
        backup.put("format", "SASEIP_JETTRASTORE_BACKUP");
        backup.put("version", 1);
        backup.put("database", database);
        backup.put("exportedAt", java.time.Instant.now().toString());
        backup.put("exportedBy", (exportedBy != null && !exportedBy.isBlank()) ? exportedBy.trim() : "system");
        backup.put("bucketCount", ALL_BUCKETS.size());
        backup.put("totalRecords", totalRecords);
        backup.put("countsByBucket", countsByBucket);
        backup.put("buckets", bucketsData);
        return backup;
    }

    public Map<String, Object> restoreDatabaseBackup(Map<?, ?> backupPayload, String mode, String restoredBy) {
        if (backupPayload == null) {
            throw new IllegalArgumentException("El archivo o contenido JSON de respaldo es obligatorio.");
        }
        Map<?, ?> bucketsMap = DomainMapper.asMap(backupPayload.get("buckets"));
        if (bucketsMap == null || bucketsMap.isEmpty()) {
            throw new IllegalArgumentException("El respaldo JSON no contiene el nodo 'buckets' con datos válidos.");
        }

        String normalizedMode = (mode != null && "REPLACE".equalsIgnoreCase(mode.trim())) ? "REPLACE" : "MERGE";
        Set<String> allowedBuckets = new LinkedHashSet<>(ALL_BUCKETS);
        Map<String, Integer> countsByBucket = new LinkedHashMap<>();
        int restoredBuckets = 0;
        int totalRecordsRestored = 0;

        for (String bucket : ALL_BUCKETS) {
            if (!bucketsMap.containsKey(bucket)) {
                continue;
            }
            if (!allowedBuckets.contains(bucket)) {
                continue;
            }
            List<?> records = DomainMapper.asList(bucketsMap.get(bucket));

            if ("REPLACE".equals(normalizedMode)) {
                List<Map<String, Object>> existing = client.findAllBucketRecords(database, bucket);
                if (existing != null) {
                    for (Map<String, Object> doc : existing) {
                        if (doc == null) continue;
                        Object delId = doc.get("_id") != null ? doc.get("_id") : doc.get("id");
                        if (delId != null && !String.valueOf(delId).isBlank()) {
                            client.deleteBucketRecord(database, ENGINE, bucket, String.valueOf(delId).trim());
                        }
                    }
                }
            }

            int restoredInBucket = 0;
            for (Object item : records) {
                Map<?, ?> rawRec = DomainMapper.asMap(item);
                if (rawRec == null || rawRec.isEmpty()) continue;
                Map<String, Object> doc = new LinkedHashMap<>();
                rawRec.forEach((k, v) -> {
                    String key = String.valueOf(k);
                    if (!"_version".equals(key)) {
                        doc.put(key, unwrapBackupValue(v));
                    }
                });
                String logicalId = DomainMapper.str(doc, "id", "");
                if (logicalId.isBlank()) {
                    logicalId = DomainMapper.str(doc, "_id", "");
                }
                if (logicalId.isBlank()) {
                    logicalId = nextId(bucket);
                    doc.put("id", logicalId);
                }
                upsertByIdOrLogicalId(bucket, logicalId, doc);
                restoredInBucket++;
            }
            countsByBucket.put(bucket, restoredInBucket);
            restoredBuckets++;
            totalRecordsRestored += restoredInBucket;
        }

        if (restoredBuckets == 0) {
            throw new IllegalArgumentException("Ningún bucket reconocido de SASEIP fue encontrado en el respaldo.");
        }

        syncSequencesFromPersistedData();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("ok", true);
        summary.put("restored", true);
        summary.put("database", database);
        summary.put("mode", normalizedMode);
        summary.put("restoredAt", java.time.Instant.now().toString());
        summary.put("restoredBy", (restoredBy != null && !restoredBy.isBlank()) ? restoredBy.trim() : "system");
        summary.put("restoredBuckets", restoredBuckets);
        summary.put("restoredRecords", totalRecordsRestored);
        summary.put("totalRecordsRestored", totalRecordsRestored);
        summary.put("countsByBucket", countsByBucket);
        return summary;
    }

    private static Object unwrapBackupValue(Object value) {
        if (value == null) return null;
        if (value instanceof io.jettra.json.JsonObject jo) {
            Map<String, Object> out = new LinkedHashMap<>();
            jo.getMap().forEach((k, v) -> out.put(String.valueOf(k), unwrapBackupValue(v)));
            return out;
        }
        if (value instanceof io.jettra.json.JsonArray ja) {
            List<Object> out = new ArrayList<>();
            for (Object it : ja.getList()) {
                out.add(unwrapBackupValue(it));
            }
            return out;
        }
        if (value instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            m.forEach((k, v) -> out.put(String.valueOf(k), unwrapBackupValue(v)));
            return out;
        }
        if (value instanceof List<?> l) {
            List<Object> out = new ArrayList<>();
            for (Object it : l) {
                out.add(unwrapBackupValue(it));
            }
            return out;
        }
        return value;
    }
}
