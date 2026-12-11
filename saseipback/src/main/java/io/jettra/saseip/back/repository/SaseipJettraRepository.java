package io.jettra.saseip.back.repository;

import io.jettra.driver.JettraClient;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.*;
import io.jettra.store.core.JettraBucketSchema;
import io.jettra.store.core.JettraId;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Repositorio persistente central de SASEIP / LSEMA respaldado por {@link JettraClient}
 * (JettraStoreDriver) sobre la base de datos {@code saseip_lsema_db}.
 * Implementa además {@link TecnicoRepository} para respaldar {@code TecnicoRestRepository}.
 */
public class SaseipJettraRepository implements TecnicoRepository, EmpresaRepository, SucursalRepository,
        PaisRepository, ProvinciaRepository, DistritoRepository, CorregimientoRepository,
        CategoriaEnsayoRepository, NormaEnsayoRepository, AcuerdoRepository {

    public static final String ENGINE = "DOCUMENT";

    public static final String BUCKET_USUARIOS = "Usuarios";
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

    private final JettraClient client;
    private final String database;

    private final AtomicLong seqProyecto = new AtomicLong(0);
    private final AtomicLong seqCotizacion = new AtomicLong(1970);
    private final AtomicLong seqOrden = new AtomicLong(9980);
    private final AtomicLong seqFactura = new AtomicLong(11050);
    private final AtomicLong seqInformeCei = new AtomicLong(0);

    public SaseipJettraRepository(JettraClient client, String database) {
        this.client = client;
        this.database = database;
    }

    public void initBucketsAndIndexes() {
        createDynamicBucket(BUCKET_USUARIOS);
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

        ensureIndex("idx_usuarios_login", BUCKET_USUARIOS, "login", false);
        ensureIndex("idx_provincias_pais", BUCKET_PROVINCIAS, "paisId", false);
        ensureIndex("idx_distritos_provincia", BUCKET_DISTRITOS, "provinciaId", false);
        ensureIndex("idx_corregimientos_distrito", BUCKET_CORREGIMIENTOS, "distritoId", false);
        ensureIndex("idx_clientes_identificacion", BUCKET_CLIENTES, "identificacion", false);
        ensureIndex("idx_acuerdos_codigo", BUCKET_ACUERDOS, "acuerdo", false);
        ensureIndex("idx_acuerdos_cliente", BUCKET_ACUERDOS, "clienteId", false);
        ensureIndex("idx_proyectos_cliente", BUCKET_PROYECTOS, "clienteId", false);
        ensureIndex("idx_categorias_ensayo_codigo", BUCKET_CATEGORIAS_ENSAYO, "codigo", false);
        ensureIndex("idx_normas_codigo", BUCKET_NORMAS, "codigoNorma", false);
        ensureIndex("idx_cotizaciones_numero", BUCKET_COTIZACIONES, "numeroCotizacion", false);
        ensureIndex("idx_ordenes_numero", BUCKET_ORDENES, "numeroOrden", false);
        ensureIndex("idx_facturas_numero", BUCKET_FACTURAS, "numeroFacturaFiscal", false);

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

    private void syncSequencesFromPersistedData() {
        findAllProyectos().forEach(p -> seqProyecto.accumulateAndGet(p.numeroSecuencial(), Math::max));
        findAllCotizaciones().forEach(c -> seqCotizacion.accumulateAndGet(c.numeroCotizacion(), Math::max));
        findAllOrdenes().forEach(o -> {
            seqOrden.accumulateAndGet(o.numeroOrden(), Math::max);
            seqInformeCei.accumulateAndGet(extractInformeNumber(o.codigoInformeCEI()), Math::max);
        });
        findAllFacturas().forEach(f -> seqFactura.accumulateAndGet(f.numeroFacturaFiscal(), Math::max));
    }

    private static long extractInformeNumber(String code) {
        if (code == null || !code.startsWith("LSEMA-")) return 0;
        String[] parts = code.split("-");
        if (parts.length >= 2) {
            try { return Long.parseLong(parts[1]); } catch (Exception ignored) {}
        }
        return 0;
    }

    public String nextId(String bucket) {
        return JettraId.generate(database, bucket).toHexString();
    }

    public long nextNumeroProyecto() { return seqProyecto.incrementAndGet(); }
    public long nextNumeroCotizacion() { return seqCotizacion.incrementAndGet(); }
    public long nextNumeroOrden() { return seqOrden.incrementAndGet(); }
    public long nextNumeroFactura() { return seqFactura.incrementAndGet(); }
    public long nextNumeroInformeCei() { return seqInformeCei.incrementAndGet(); }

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
        long num = p.numeroSecuencial() > 0 ? p.numeroSecuencial() : nextNumeroProyecto();
        String codigo = (p.codigoProyecto() != null && !p.codigoProyecto().isBlank())
                ? p.codigoProyecto() : String.format("PRY-%04d", num);
        Proyecto saved = new Proyecto(
                id, p.clienteId(), p.sucursalId(), num, codigo, p.nombreProyecto(),
                p.direccionUbicacion(), p.telefono(), p.email(), p.representante());
        client.upsertBucketRecord(database, ENGINE, BUCKET_PROYECTOS, id, DomainMapper.toMap(saved));
        seqProyecto.accumulateAndGet(num, Math::max);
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

    public boolean deleteProyecto(String id) {
        return id != null && !id.isBlank() && client.deleteBucketRecord(database, ENGINE, BUCKET_PROYECTOS, id.trim());
    }

    // ================= COTIZACIONES =================

    public Cotizacion saveCotizacion(Cotizacion c) {
        String id = (c.id() != null && !c.id().isBlank()) ? c.id().trim() : nextId(BUCKET_COTIZACIONES);
        Cotizacion saved = new Cotizacion(
                id, c.sucursalId(), c.numeroCotizacion(), c.codigoCotizacion(), c.fechaEmision(),
                c.laboratorio(), c.categoriaEnsayo(), c.lugarEnsayo(), c.clienteId(), c.proyectoId(),
                c.items(), c.costoTotal(), c.diasHabilesEntrega(), c.observacion(), c.clausulasIds(),
                c.estado(), c.usuarioEmisorId(), c.timestampCreacion());
        client.upsertBucketRecord(database, ENGINE, BUCKET_COTIZACIONES, id, DomainMapper.toMap(saved));
        seqCotizacion.accumulateAndGet(saved.numeroCotizacion(), Math::max);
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

    // ================= ORDENES DE TRABAJO =================

    public OrdenTrabajo saveOrden(OrdenTrabajo o) {
        String id = (o.id() != null && !o.id().isBlank()) ? o.id().trim() : nextId(BUCKET_ORDENES);
        OrdenTrabajo saved = new OrdenTrabajo(
                id, o.sucursalId(), o.numeroOrden(), o.codigoOrden(), o.cotizacionId(), o.fechaRegistro(),
                o.laboratorio(), o.departamento(), o.categoriaEnsayo(), o.clienteId(), o.proyectoId(),
                o.tecnicosAsignadosIds(), o.conductorAyudanteId(), o.tipoServicio(), o.numeroConvenio(),
                o.notaSolicitud(), o.modalidadPago(), o.items(), o.granTotal(), o.abonoSugerido(),
                o.abonoRegistrado(), o.saldoPendiente(), o.tipoMuestra(), o.descripcionMuestra(),
                o.diasConservacionMuestra(), o.especificacionesMuestra(), o.codigoInformeCEI(),
                o.historialAjustes(), o.estado(), o.motivoAnulacion(), o.usuarioRegistroId(), o.timestampCreacion());
        client.upsertBucketRecord(database, ENGINE, BUCKET_ORDENES, id, DomainMapper.toMap(saved));
        seqOrden.accumulateAndGet(saved.numeroOrden(), Math::max);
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

    // ================= FACTURAS =================

    public Factura saveFactura(Factura f) {
        String id = (f.id() != null && !f.id().isBlank()) ? f.id().trim() : nextId(BUCKET_FACTURAS);
        Factura saved = new Factura(
                id, f.sucursalId(), f.ordenTrabajoId(), f.numeroFacturaFiscal(), f.fechaFactura(),
                f.subtotalServicios(), f.cargoTransporte(), f.cargoHonorariosTecnicos(), f.descuento(),
                f.totalAPagar(), f.estado(), f.usuarioFacturadorId());
        client.upsertBucketRecord(database, ENGINE, BUCKET_FACTURAS, id, DomainMapper.toMap(saved));
        seqFactura.accumulateAndGet(saved.numeroFacturaFiscal(), Math::max);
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
}
