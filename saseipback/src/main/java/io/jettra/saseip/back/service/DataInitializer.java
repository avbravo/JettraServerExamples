package io.jettra.saseip.back.service;

import io.jettra.saseip.back.repository.SaseipJettraRepository;
import io.jettra.saseip.back.util.DomainMapper;
import io.jettra.saseip.domain.*;
import io.jettra.server.core.security.service.JettraSecurityService;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Bootstrap de datos semilla para SASEIP / LSEMA (UTP Azuero):
 * Institución, Sucursal, Usuarios en JettraSecurityDB, 8 Normas ASTM/AASHTO,
 * 10 Cláusulas DG-LSEMA-003, Técnicos, Clientes, Proyectos, Cotización y Orden inicial.
 */
public class DataInitializer {

    private final SaseipJettraRepository repo;
    private final SaseipService service;
    private final JettraSecurityService securityService;

    public DataInitializer(SaseipJettraRepository repo, SaseipService service, JettraSecurityService securityService) {
        this.repo = repo;
        this.service = service;
        this.securityService = securityService;
    }

    public void seedIfEmpty() {
        seedEstructuraInstitucional();
        seedSecurityUsers();
        seedGeografia();
        seedOrganizacion();
        seedCategoriasEnsayo();
        seedNormas();
        seedClausulas();
        seedTecnicos();
        seedOperacionesDemostracion();
    }

    private void seedEstructuraInstitucional() {
        if (repo.findAllInstitutions().isEmpty()) {
            repo.saveInstitution(new Institution(
                    DomainMapper.DEFAULT_INSTITUTION_ID,
                    "UTP",
                    "Universidad Tecnológica de Panamá",
                    "8-NT-1-12515",
                    "59",
                    "Campus Víctor Levi Sasso, Vía Centenario, Panamá",
                    true
            ));
        }
        if (repo.findAllCampuses().isEmpty()) {
            repo.saveCampus(new Campus(
                    DomainMapper.DEFAULT_CAMPUS_ID,
                    DomainMapper.DEFAULT_INSTITUTION_ID,
                    "AZUERO",
                    "Azuero",
                    "Los Santos",
                    "La Villa de Los Santos, Barriada La Heroica",
                    "926-0560 / 0561 / 0562",
                    true
            ));
            repo.saveCampus(new Campus(
                    "CAMP-VERAGUAS",
                    DomainMapper.DEFAULT_INSTITUTION_ID,
                    "VERAGUAS",
                    "Veraguas",
                    "Veraguas",
                    "Santiago de Veraguas, Vía Interamericana",
                    "998-3950",
                    true
            ));
        }
        if (repo.findAllDepartaments().isEmpty()) {
            repo.saveDepartament(DomainMapper.DEFAULT_DEPARTAMENT);
            repo.saveDepartament(new Departament(
                    "DEPT-AZUERO-TALLER",
                    DomainMapper.DEFAULT_INSTITUTION_ID,
                    DomainMapper.DEFAULT_CAMPUS_ID,
                    "TALLER_PROD",
                    "TALLER DE PRODUCCION",
                    "Taller de Producción del Centro Regional de Azuero",
                    true
            ));
            repo.saveDepartament(new Departament(
                    "DEPT-AZUERO-FATLAB",
                    DomainMapper.DEFAULT_INSTITUTION_ID,
                    DomainMapper.DEFAULT_CAMPUS_ID,
                    "FATLAB_AZ",
                    "FATLAB",
                    "Laboratorio de Fabricación Digital (FABLAB/FATLAB) - Azuero",
                    true
            ));
            repo.saveDepartament(new Departament(
                    "DEPT-VERAGUAS-FATLAB",
                    DomainMapper.DEFAULT_INSTITUTION_ID,
                    "CAMP-VERAGUAS",
                    "FATLAB_VER",
                    "FATLAB",
                    "Laboratorio de Fabricación Digital (FABLAB/FATLAB) - Veraguas",
                    true
            ));
        }
    }

    private void seedSecurityUsers() {
        if (securityService == null) return;
        // Asegurar roles oficiales de SASEIP en el usuario maestro admin y registrar operadores concurrentes
        try {
            securityService.addRoleToUser("admin", "ADMINISTRADOR");
            securityService.addRoleToUser("admin", "JEFE_LABORATORIO");
        } catch (Exception ignored) {}

        registerIfMissing("saseip.admin", "pass123", "auditor@utp.ac.pa", "926-0560",
                Set.of("ADMIN", "ADMINISTRADOR"));
        registerIfMissing("lsema.recepcion", "lsema2025", "cindy.santamaria@utp.ac.pa", "926-0561",
                Set.of("USER", "SECRETARIA_RECEPCION"));
        registerIfMissing("ing.lab", "lab2025", "jefe.lsema@utp.ac.pa", "926-0562",
                Set.of("MANAGER", "JEFE_LABORATORIO"));
        registerIfMissing("operador2", "op2025", "operador2.lsema@utp.ac.pa", "926-0563",
                Set.of("USER", "SECRETARIA_RECEPCION", "TECNICO_ANALISTA"));
        registerIfMissing("visitante", "visita2025", "visitante.lsema@utp.ac.pa", "926-0564",
                Set.of("VISITANTE"));

        seedUsuarioPerfil("USR-ADMIN", "admin", "Administrador del Sistema", "admin@utp.ac.pa", RolUsuario.ADMINISTRADOR);
        seedUsuarioPerfil("USR-SASEIP-ADMIN", "saseip.admin", "Administrador SASEIP", "auditor@utp.ac.pa", RolUsuario.ADMINISTRADOR);
        seedUsuarioPerfil("USR-RECEPCION", "lsema.recepcion", "Cindy Santamaría", "cindy.santamaria@utp.ac.pa", RolUsuario.SECRETARIA_RECEPCION);
        seedUsuarioPerfil("USR-JEFE-LAB", "ing.lab", "Ing. Jefe de Laboratorio LSEMA", "jefe.lsema@utp.ac.pa", RolUsuario.JEFE_LABORATORIO);
        seedUsuarioPerfil("USR-OPERADOR2", "operador2", "Roger Rodríguez", "operador2.lsema@utp.ac.pa", RolUsuario.TECNICO_ANALISTA);
        seedUsuarioPerfil("USR-VISITANTE", "visitante", "Visitante Externo LSEMA", "visitante.lsema@utp.ac.pa", RolUsuario.VISITANTE);

        String utp = DomainMapper.DEFAULT_INSTITUTION_ID;
        String azuero = DomainMapper.DEFAULT_CAMPUS_ID;
        String veraguas = "CAMP-VERAGUAS";
        String lsema = DomainMapper.DEFAULT_DEPARTAMENT_ID;

        // RF-29: Cada asignación sigue la estructura Institución + Sede + Departamento + Rol (1 rol por departamento)
        seedUserAccount("UACC-ADMIN", "admin", "Administrador del Sistema", "admin@utp.ac.pa", "926-0560",
                List.of(
                        new UserRoleAssignment(utp, azuero, lsema, "ADMINISTRADOR"),
                        new UserRoleAssignment(utp, veraguas, "DEPT-VERAGUAS-FATLAB", "JEFE_LABORATORIO")
                ));
        seedUserAccount("UACC-SASEIP-ADMIN", "saseip.admin", "Administrador SASEIP", "auditor@utp.ac.pa", "926-0560",
                List.of(
                        new UserRoleAssignment(utp, azuero, lsema, "ADMINISTRADOR")
                ));
        seedUserAccount("UACC-RECEPCION", "lsema.recepcion", "Cindy Santamaría", "cindy.santamaria@utp.ac.pa", "926-0561",
                List.of(
                        new UserRoleAssignment(utp, azuero, lsema, "SECRETARIA_RECEPCION")
                ));
        seedUserAccount("UACC-JEFE-LAB", "ing.lab", "Ing. Jefe de Laboratorio LSEMA", "jefe.lsema@utp.ac.pa", "926-0562",
                List.of(
                        new UserRoleAssignment(utp, azuero, lsema, "JEFE_LABORATORIO")
                ));
        seedUserAccount("UACC-OPERADOR2", "operador2", "Roger Rodríguez", "operador2.lsema@utp.ac.pa", "926-0563",
                List.of(
                        new UserRoleAssignment(utp, azuero, lsema, "SECRETARIA_RECEPCION"),
                        new UserRoleAssignment(utp, azuero, "DEPT-AZUERO-TALLER", "TECNICO_ANALISTA")
                ));
        seedUserAccount("UACC-VISITANTE", "visitante", "Visitante Externo LSEMA", "visitante.lsema@utp.ac.pa", "926-0564",
                List.of(
                        new UserRoleAssignment(utp, azuero, lsema, "VISITANTE")
                ));
    }

    private void seedUserAccount(String id, String username, String fullName, String email, String phone,
                                 List<UserRoleAssignment> assignments) {
        UserAccount existing = repo.findUserAccountByUsername(username);
        if (existing == null) {
            repo.saveUserAccount(new UserAccount(
                    id, username, fullName, email, phone,
                    List.of(), List.of(), List.of(), List.of(), true, assignments));
        } else if (existing.roleAssignments().isEmpty() && assignments != null && !assignments.isEmpty()) {
            // Migración automática RF-29 para cuentas semilla persistidas antes de roleAssignments
            repo.saveUserAccount(new UserAccount(
                    existing.id(), existing.username(), existing.fullName(), existing.email(), existing.phone(),
                    existing.roles(), existing.institutionIds(), existing.campusIds(), existing.departamentIds(),
                    existing.active(), assignments));
        }
    }

    private void seedUsuarioPerfil(String id, String login, String nombreCompleto, String email, RolUsuario rol) {
        if (repo.findUsuarioByLogin(login) == null) {
            repo.saveUsuarioSistema(new UsuarioSistema(
                    id, DomainMapper.DEFAULT_SUCURSAL, login, "managed-by-jwt",
                    nombreCompleto, email, rol, true, Instant.now()));
        }
    }

    private void registerIfMissing(String user, String pass, String email, String phone, Set<String> roles) {
        if (securityService.findUser(user).isEmpty()) {
            securityService.registerUser(user, pass, email, phone, roles);
        }
    }

    private void seedGeografia() {
        if (repo.findAllPaises().isEmpty()) {
            repo.savePais(new Pais("PAIS-PA", "PA", "Panamá", "+507", true));
        }
        if (repo.findAllProvincias().isEmpty()) {
            repo.saveProvincia(new Provincia("PROV-LS", "PAIS-PA", "07", "Los Santos", true));
            repo.saveProvincia(new Provincia("PROV-HE", "PAIS-PA", "06", "Herrera", true));
            repo.saveProvincia(new Provincia("PROV-PA", "PAIS-PA", "08", "Panamá", true));
        }
        if (repo.findAllDistritos().isEmpty()) {
            repo.saveDistrito(new Distrito("DIST-LT", "PROV-LS", "0702", "Las Tablas", true));
            repo.saveDistrito(new Distrito("DIST-LS", "PROV-LS", "0703", "Los Santos", true));
            repo.saveDistrito(new Distrito("DIST-CH", "PROV-HE", "0601", "Chitré", true));
            repo.saveDistrito(new Distrito("DIST-PA", "PROV-PA", "0808", "Panamá", true));
        }
        if (repo.findAllCorregimientos().isEmpty()) {
            repo.saveCorregimiento(new Corregimiento("CORR-LTC", "DIST-LT", "070201", "Las Tablas Cabecera", true));
            repo.saveCorregimiento(new Corregimiento("CORR-LV", "DIST-LS", "070301", "La Villa de Los Santos", true));
            repo.saveCorregimiento(new Corregimiento("CORR-CHC", "DIST-CH", "060101", "Chitré Cabecera", true));
            repo.saveCorregimiento(new Corregimiento("CORR-BEL", "DIST-PA", "080802", "Bella Vista", true));
        }
    }

    private void seedOrganizacion() {
        if (repo.findAllEmpresas().isEmpty()) {
            repo.saveEmpresa(new EmpresaInstitucion(
                    "UTP-PA",
                    "Universidad Tecnológica de Panamá",
                    "UTP",
                    "8-NT-1-12515",
                    "59",
                    "Campus Víctor Levi Sasso, Vía Centenario, Panamá"
            ));
        }
        if (repo.findAllSucursales().isEmpty()) {
            repo.saveSucursal(new Sucursal(
                    DomainMapper.DEFAULT_SUCURSAL,
                    "UTP-PA",
                    "Centro Regional de Azuero",
                    "CRA-LSEMA",
                    "Los Santos",
                    "La Villa de Los Santos, Barriada La Heroica",
                    "926-0560 / 0561 / 0562"
            ));
        }
    }

    private void seedCategoriasEnsayo() {
        if (!repo.findAllCategoriasEnsayo().isEmpty()) return;
        repo.saveCategoriaEnsayo(new CategoriaEnsayo("CAT-01", CategoriaEnsayo.CAPACIDAD_SOPORTE_SUELO,
                "Capacidad de Soporte de Suelo", true));
        repo.saveCategoriaEnsayo(new CategoriaEnsayo("CAT-02", CategoriaEnsayo.COMPRESION_BLOQUES_CILINDROS_VIGUETAS,
                "Compresión a bloques, cilindros y viguetas", true));
        repo.saveCategoriaEnsayo(new CategoriaEnsayo("CAT-03", CategoriaEnsayo.SUELO_SUBRASANTES_SUB_BASE_BASE,
                "Suelo, subrasantes, sub_base y base", true));
        repo.saveCategoriaEnsayo(new CategoriaEnsayo("CAT-04", CategoriaEnsayo.PERCOLACION,
                "Percolación", true));
        repo.saveCategoriaEnsayo(new CategoriaEnsayo("CAT-05", CategoriaEnsayo.CONCRETO,
                "Concreto", true));
        repo.saveCategoriaEnsayo(new CategoriaEnsayo("CAT-06", CategoriaEnsayo.MATERIALES,
                "Materiales", true));
        repo.saveCategoriaEnsayo(new CategoriaEnsayo("CAT-07", CategoriaEnsayo.AGRIMENSURA,
                "Agrimensura", true));
        repo.saveCategoriaEnsayo(new CategoriaEnsayo("CAT-08", CategoriaEnsayo.OTROS,
                "Otros", true));
    }

    private void seedNormas() {
        if (!repo.findAllNormas().isEmpty()) return;
        String suc = DomainMapper.DEFAULT_SUCURSAL;
        repo.saveNorma(new NormaEnsayo("NRM-D1586", suc, CategoriaEnsayo.CAPACIDAD_SOPORTE_SUELO,
                "ASTM D1586", "Penetración Estándar (SPT) y Muestreo con Caña Partida", new BigDecimal("180.00"), true));
        repo.saveNorma(new NormaEnsayo("NRM-C39", suc, CategoriaEnsayo.COMPRESION_BLOQUES_CILINDROS_VIGUETAS,
                "ASTM C39", "Resistencia a la Compresión de Especímenes Cilíndricos de Concreto", new BigDecimal("12.00"), true));
        repo.saveNorma(new NormaEnsayo("NRM-C42", suc, CategoriaEnsayo.CONCRETO,
                "ASTM C42 / C39", "Extracción y compresión de núcleos de concreto", new BigDecimal("175.00"), true));
        repo.saveNorma(new NormaEnsayo("NRM-D4318", suc, CategoriaEnsayo.SUELO_SUBRASANTES_SUB_BASE_BASE,
                "ASTM D4318", "Límites de Atterberg (Límite Líquido, Plástico e Índice)", new BigDecimal("45.00"), true));
        repo.saveNorma(new NormaEnsayo("NRM-D2434", suc, CategoriaEnsayo.SUELO_SUBRASANTES_SUB_BASE_BASE,
                "ASTM D2434", "Permeabilidad de Suelos Granulares", new BigDecimal("95.00"), true));
        repo.saveNorma(new NormaEnsayo("NRM-C136", suc, CategoriaEnsayo.MATERIALES,
                "ASTM C136", "Análisis Granulométrico de Agregados Gruesos y Finos", new BigDecimal("40.00"), true));
        repo.saveNorma(new NormaEnsayo("NRM-C143", suc, CategoriaEnsayo.CONCRETO,
                "ASTM C143", "Revenimiento del Concreto de Cemento Hidráulico", new BigDecimal("15.00"), true));
        repo.saveNorma(new NormaEnsayo("NRM-PERC", suc, CategoriaEnsayo.PERCOLACION,
                "Test Percolación", "Ensayo de Percolación en Sitio para Tanques Sépticos", new BigDecimal("150.00"), true));
        repo.saveNorma(new NormaEnsayo("NRM-TOPO", suc, CategoriaEnsayo.AGRIMENSURA,
                "Topografía Base", "Levantamiento Altimétrico y Planimétrico por Jornada", new BigDecimal("250.00"), true));
        repo.saveNorma(new NormaEnsayo("NRM-CEI", suc, CategoriaEnsayo.OTROS,
                "LAB-CEI-01", "Servicios del LAB-C.E.I. (Inspección y logística)", new BigDecimal("95.00"), true));
    }

    private void seedClausulas() {
        if (!repo.findAllClausulas().isEmpty()) return;
        repo.saveClausula(new ClausulaCotizacion("CL-01", 1,
                "Presentar esta cotización al momento de la apertura de la orden de trabajo.", true, null));
        repo.saveClausula(new ClausulaCotizacion("CL-02", 2,
                "Para que se proceda a efectuar el trabajo solicitado deberá abonar como mínimo el 50% del costo total y el resto a la entrega del informe total.", true, null));
        repo.saveClausula(new ClausulaCotizacion("CL-03", 3,
                "Condiciones de pago: Efectivo o cheque certificado a nombre de Universidad Tecnológica de Panamá.", true, null));
        repo.saveClausula(new ClausulaCotizacion("CL-04", 4,
                "Tiempo de entrega del informe: 15 días laborables a partir de la fecha de realización del ensayo.", true, null));
        repo.saveClausula(new ClausulaCotizacion("CL-05", 5,
                "Si la dirección del proyecto es complicada y pudiera dificultar su ubicación por el personal del laboratorio, el cliente deberá presentar un croquis.", true, null));
        repo.saveClausula(new ClausulaCotizacion("CL-06", 6,
                "Esta cotización es válida por 30 días.", true, null));
        repo.saveClausula(new ClausulaCotizacion("CL-07", 7,
                "Este costo de la prueba de percolación solo incluye el cálculo del tiempo de percolación, no incluye diseño sanitario.", false, CategoriaEnsayo.PERCOLACION));
        repo.saveClausula(new ClausulaCotizacion("CL-08", 8,
                "El costo de la prueba de soporte de suelos (SPT) es hasta 4m o rechazo (ASTM D1586); a mayores profundidades tienen un costo adicional. No incluye análisis de plasticidad ni clasificación de suelo.", false, CategoriaEnsayo.CAPACIDAD_SOPORTE_SUELO));
        repo.saveClausula(new ClausulaCotizacion("CL-09", 9,
                "Los resultados de las pruebas se entregarán en Caja.", true, null));
        repo.saveClausula(new ClausulaCotizacion("CL-10", 10,
                "Si el cliente no cumple con las fechas programadas para la realización de los ensayos, o no lo notifica con antelación para evitar el traslado del técnico al lugar, deberá pagar un monto adicional al facturado por el cambio de fecha sin notificación.", true, null));
    }

    private void seedTecnicos() {
        if (repo.count() > 0) return;
        String suc = DomainMapper.DEFAULT_SUCURSAL;
        repo.save(new Tecnico("TEC-01", suc, "7-701-1122", "Roger Rodríguez", "Técnico de Laboratorio Senior", false, false, true));
        repo.save(new Tecnico("TEC-02", suc, "7-705-3344", "Cindy Santamaría", "Analista de Suelos y Materiales", false, false, true));
        repo.save(new Tecnico("TEC-03", suc, "7-710-5566", "Donado Calderón", "Logística de Campo", true, true, true));
        repo.save(new Tecnico("TEC-04", suc, "6-712-8899", "Emilio Atencio", "Técnico de Concreto y Ensayos", false, true, true));
    }

    private void seedOperacionesDemostracion() {
        if (!repo.findAllClientes().isEmpty()) return;

        Cliente c1 = repo.saveCliente(new Cliente(
                "CLI-01", "UTP-PA", DomainMapper.DEFAULT_SUCURSAL, TipoCliente.JURIDICO,
                "155650059-2-2017", "25", "Instel Ing S.A.", "",
                "Prov. Los Santos, Las Tablas Cabecera",
                "926-4502", "proyectos@insteling.pa", "Cliente corporativo de obras eléctricas", Instant.now()));
        Cliente c2 = repo.saveCliente(new Cliente(
                "CLI-02", "UTP-PA", DomainMapper.DEFAULT_SUCURSAL, TipoCliente.JURIDICO,
                "1264843-1-596415", "80", "Grupo Industrial Canal", "",
                "Urbanización Industrial San Lorenzo, Las Cumbres",
                "846-2010", "calidad@grupocanal.pa", "Ensayos de resistencia de concreto", Instant.now()));

        Departament lsemaDept = repo.findDepartamentById(DomainMapper.DEFAULT_DEPARTAMENT_ID);
        if (lsemaDept == null) lsemaDept = DomainMapper.DEFAULT_DEPARTAMENT;

        Proyecto p1 = repo.saveProyecto(new Proyecto(
                "PRY-01", c1.id(), lsemaDept, 1, "PRY-0001",
                "Ampliación Sub Estación Las Tablas", "Prov. Los Santos, Las Tablas Cabecera",
                "6677-8375", "obras.lastablas@insteling.pa", new RepresentanteProyecto("7-711-2348", "0", "Ing. Sheila Vargas", "6677-8375")));
        Proyecto p2 = repo.saveProyecto(new Proyecto(
                "PRY-02", c2.id(), lsemaDept, 2, "PRY-0002",
                "Ensayos de Resistencia Prefabricados", "Vía Pesé - Prefabricado de Concretos",
                "6618-8146", "calidad.pese@grupocanal.pa", new RepresentanteProyecto("6-701-4455", "0", "Ing. Randolph Mitre", "6430-1983")));

        Cotizacion cot = service.crearCotizacion(Map.of(
                "clienteId", c1.id(),
                "proyectoId", p1.id(),
                "categoriaEnsayo", CategoriaEnsayo.CONCRETO,
                "lugarEnsayo", "Las Tablas, Los Santos",
                "diasHabilesEntrega", 15,
                "observacion", "Extracción programada con equipo núcleo",
                "items", List.of(
                        Map.of("normaEnsayoId", "NRM-C42", "codigoNorma", "ASTM C42 / C39",
                                "descripcion", "Extracción y compresión de núcleos de concreto", "cantidad", 4, "precioUnitario", 175.00),
                        Map.of("normaEnsayoId", "NRM-CEI", "codigoNorma", "LAB-CEI-01",
                                "descripcion", "Servicios del LAB-C.E.I.", "cantidad", 1, "precioUnitario", 95.00)
                )
        ), "lsema.recepcion");

        OrdenTrabajo ord = service.crearOrdenTrabajo(Map.ofEntries(
                Map.entry("cotizacionId", cot.id()),
                Map.entry("clienteId", c1.id()),
                Map.entry("proyectoId", p1.id()),
                Map.entry("departamento", Departamento.CENTRO_EXPERIMENTAL.name()),
                Map.entry("categoriaEnsayo", CategoriaEnsayo.CONCRETO),
                Map.entry("tecnicosAsignadosIds", List.of("TEC-01", "TEC-02")),
                Map.entry("conductorAyudanteId", "TEC-03"),
                Map.entry("tipoServicio", TipoServicioOrden.EXTERNA.name()),
                Map.entry("modalidadPago", ModalidadPago.CREDITO.name()),
                Map.entry("tipoMuestra", TipoMuestra.CONCRETO.name()),
                Map.entry("descripcionMuestra", "Núcleos cilíndricos de concreto"),
                Map.entry("especificacionesMuestra", "Informe a los 28 días"),
                Map.entry("fechaRegistro", LocalDate.now().toString())
        ), "lsema.recepcion");

        service.emitirFactura(Map.of(
                "ordenTrabajoId", ord.id(),
                "cargoTransporte", 40.00,
                "cargoHonorariosTecnicos", 0.00,
                "descuento", 0.00
        ), "lsema.recepcion");
    }
}
