package io.jettra.saseip.back.util;

import io.jettra.json.JsonArray;
import io.jettra.json.JsonObject;
import io.jettra.saseip.domain.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

/**
 * Conversor bidireccional entre los Records del dominio SASEIP y mapas JSON/JettraStore,
 * además de utilidades de formateo de Cédula/RUC panameño.
 */
public final class DomainMapper {

    public static final String DEFAULT_SUCURSAL = "UTP-AZUERO";
    public static final String DEFAULT_INSTITUTION_ID = "INST-UTP";
    public static final String DEFAULT_CAMPUS_ID = "CAMP-AZUERO";
    public static final String DEFAULT_DEPARTAMENT_ID = "DEPT-AZUERO-LSEMA";
    public static final Departament DEFAULT_DEPARTAMENT = new Departament(
            DEFAULT_DEPARTAMENT_ID,
            DEFAULT_INSTITUTION_ID,
            DEFAULT_CAMPUS_ID,
            "LSEMA",
            "LSEMA",
            "Laboratorio de Suelos y Ensayo de Materiales de Azuero",
            true
    );

    private DomainMapper() {
    }

    /**
     * Formatea una cédula panameña eliminando caracteres inválidos y aplicando máscara #-#-####.
     * Si ya posee prefijo provincial válido (ej. PE, E, N, NT) o guiones de RUC, normaliza espacios y mayúsculas.
     */
    public static String formatearIdentificacion(String raw, TipoCliente tipo) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String clean = raw.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
        if (tipo == TipoCliente.JURIDICO || clean.contains("NT") || clean.startsWith("PE-") || clean.startsWith("E-") || clean.startsWith("N-")) {
            return clean;
        }
        if (clean.contains("-")) {
            return clean;
        }
        String digits = clean.replaceAll("[^0-9]", "");
        if (digits.length() >= 6) {
            return digits.substring(0, 1) + "-" + digits.substring(1, 4) + "-" + digits.substring(4);
        }
        if (digits.length() >= 3) {
            return digits.substring(0, 1) + "-" + digits.substring(1);
        }
        return clean;
    }

    public static Map<String, Object> toMap(UsuarioSistema u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.id());
        m.put("sucursalId", u.sucursalId());
        m.put("login", u.login());
        m.put("passwordHash", u.passwordHash());
        m.put("nombreCompleto", u.nombreCompleto());
        m.put("correoElectronico", u.correoElectronico());
        m.put("rol", u.rol() != null ? u.rol().name() : RolUsuario.SECRETARIA_RECEPCION.name());
        m.put("activo", u.activo());
        m.put("fechaCreacion", u.fechaCreacion() != null ? u.fechaCreacion().toString() : Instant.now().toString());
        return m;
    }

    public static UsuarioSistema toUsuarioSistema(Map<?, ?> m, String fallbackId) {
        return new UsuarioSistema(
                strOr(m, "id", fallbackId),
                strOr(m, "sucursalId", DEFAULT_SUCURSAL),
                strOr(m, "login", ""),
                strOr(m, "passwordHash", "managed-by-jwt"),
                strOr(m, "nombreCompleto", strOr(m, "login", "")),
                strOr(m, "correoElectronico", ""),
                parseEnum(RolUsuario.class, str(m, "rol"), RolUsuario.SECRETARIA_RECEPCION),
                bool(m, "activo", true),
                parseInstant(str(m, "fechaCreacion"))
        );
    }

    public static Map<String, Object> toMap(EmpresaInstitucion e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.id());
        m.put("nombre", e.nombre());
        m.put("siglas", e.siglas());
        m.put("ruc", e.ruc());
        m.put("dv", e.dv());
        m.put("direccionSedeCentral", e.direccionSedeCentral());
        return m;
    }

    public static EmpresaInstitucion toEmpresa(Map<?, ?> m) {
        return new EmpresaInstitucion(
                str(m, "id"), str(m, "nombre"), str(m, "siglas"),
                str(m, "ruc"), str(m, "dv"), str(m, "direccionSedeCentral"));
    }

    public static Map<String, Object> toMap(Sucursal s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.id());
        m.put("empresaId", s.empresaId());
        m.put("nombreSede", s.nombreSede());
        m.put("codigoCentro", s.codigoCentro());
        m.put("provincia", s.provincia());
        m.put("direccion", s.direccion());
        m.put("telefono", s.telefono());
        return m;
    }

    public static Sucursal toSucursal(Map<?, ?> m) {
        return new Sucursal(
                str(m, "id"), str(m, "empresaId"), str(m, "nombreSede"),
                str(m, "codigoCentro"), str(m, "provincia"), str(m, "direccion"), str(m, "telefono"));
    }

    public static Map<String, Object> toMap(Institution i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.id());
        m.put("code", i.code());
        m.put("name", i.name());
        m.put("ruc", i.ruc());
        m.put("dv", i.dv());
        m.put("address", i.address());
        m.put("active", i.active());
        return m;
    }

    public static Institution toInstitution(Map<?, ?> m) {
        return new Institution(
                strOr(m, "id", ""),
                strOr(m, "code", ""),
                strOr(m, "name", ""),
                strOr(m, "ruc", ""),
                strOr(m, "dv", "0"),
                strOr(m, "address", ""),
                bool(m, "active", true)
        );
    }

    public static Map<String, Object> toMap(Campus c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.id());
        m.put("institutionId", c.institutionId());
        m.put("code", c.code());
        m.put("name", c.name());
        m.put("province", c.province());
        m.put("address", c.address());
        m.put("phone", c.phone());
        m.put("active", c.active());
        return m;
    }

    public static Campus toCampus(Map<?, ?> m) {
        return new Campus(
                strOr(m, "id", ""),
                strOr(m, "institutionId", DEFAULT_INSTITUTION_ID),
                strOr(m, "code", ""),
                strOr(m, "name", ""),
                strOr(m, "province", ""),
                strOr(m, "address", ""),
                strOr(m, "phone", ""),
                bool(m, "active", true)
        );
    }

    public static Map<String, Object> toMap(Departament d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.id());
        m.put("institutionId", d.institutionId());
        m.put("campusId", d.campusId());
        m.put("code", d.code());
        m.put("name", d.name());
        m.put("description", d.description());
        m.put("active", d.active());
        return m;
    }

    public static Departament toDepartament(Map<?, ?> m) {
        if (m == null || m.isEmpty()) return DEFAULT_DEPARTAMENT;
        String id = strOr(m, "id", "");
        String instId = strOr(m, "institutionId", DEFAULT_INSTITUTION_ID);
        String campId = strOr(m, "campusId", DEFAULT_CAMPUS_ID);
        String code = strOr(m, "code", "");
        String name = strOr(m, "name", "");
        if (id.isBlank() && code.isBlank() && name.isBlank()) {
            return DEFAULT_DEPARTAMENT;
        }
        return new Departament(
                id.isBlank() ? DEFAULT_DEPARTAMENT_ID : id,
                instId.isBlank() ? DEFAULT_INSTITUTION_ID : instId,
                campId.isBlank() ? DEFAULT_CAMPUS_ID : campId,
                code.isBlank() ? name : code,
                name.isBlank() ? code : name,
                strOr(m, "description", ""),
                bool(m, "active", true)
        );
    }

    public static Departament extractDepartament(Map<?, ?> m) {
        if (m == null) return DEFAULT_DEPARTAMENT;
        Map<?, ?> dm = asMap(m.get("departament"));
        if (dm != null && !dm.isEmpty()) {
            return toDepartament(dm);
        }
        String depId = strOr(m, "departamentId", "");
        if (!depId.isBlank() && !DEFAULT_DEPARTAMENT_ID.equalsIgnoreCase(depId)) {
            return new Departament(
                    depId,
                    strOr(m, "institutionId", DEFAULT_INSTITUTION_ID),
                    strOr(m, "campusId", DEFAULT_CAMPUS_ID),
                    strOr(m, "departamentCode", depId),
                    strOr(m, "departamentName", depId),
                    "",
                    true
            );
        }
        return DEFAULT_DEPARTAMENT;
    }

    public static Map<String, Object> toMap(UserRoleAssignment a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("institutionId", a.institutionId());
        m.put("campusId", a.campusId());
        m.put("departamentId", a.departamentId());
        m.put("role", a.role());
        return m;
    }

    public static UserRoleAssignment toUserRoleAssignment(Map<?, ?> m) {
        if (m == null || m.isEmpty()) return null;
        String depId = strOr(m, "departamentId", "").trim();
        String role = strOr(m, "role", "").trim();
        if (depId.isBlank() || role.isBlank()) return null;
        return new UserRoleAssignment(
                strOr(m, "institutionId", DEFAULT_INSTITUTION_ID),
                strOr(m, "campusId", DEFAULT_CAMPUS_ID),
                depId,
                role
        );
    }

    public static List<UserRoleAssignment> parseRoleAssignments(Object raw) {
        List<UserRoleAssignment> out = new ArrayList<>();
        for (Object item : asList(raw)) {
            Map<?, ?> m = asMap(item);
            if (m != null && !m.isEmpty()) {
                UserRoleAssignment a = toUserRoleAssignment(m);
                if (a != null) out.add(a);
            }
        }
        return out;
    }

    public static Map<String, Object> toMap(UserAccount u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.id());
        m.put("username", u.username());
        m.put("fullName", u.fullName());
        m.put("email", u.email());
        m.put("phone", u.phone());
        m.put("roles", u.roles());
        m.put("institutionIds", u.institutionIds());
        m.put("campusIds", u.campusIds());
        m.put("departamentIds", u.departamentIds());
        m.put("roleAssignments", u.roleAssignments().stream().map(DomainMapper::toMap).toList());
        m.put("active", u.active());
        return m;
    }

    public static UserAccount toUserAccount(Map<?, ?> m, String fallbackId) {
        List<UserRoleAssignment> assignments = parseRoleAssignments(m.get("roleAssignments"));
        return new UserAccount(
                strOr(m, "id", fallbackId),
                strOr(m, "username", ""),
                strOr(m, "fullName", strOr(m, "nombreCompleto", strOr(m, "username", ""))),
                strOr(m, "email", ""),
                strOr(m, "phone", ""),
                parseStringList(m.get("roles")),
                parseStringList(m.get("institutionIds")),
                parseStringList(m.get("campusIds")),
                parseStringList(m.get("departamentIds")),
                bool(m, "active", true),
                assignments
        );
    }

    public static Map<String, Object> toMap(Pais p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.id());
        m.put("codigoIso", p.codigoIso());
        m.put("nombre", p.nombre());
        m.put("codigoTelefonico", p.codigoTelefonico());
        m.put("activo", p.activo());
        return m;
    }

    public static Pais toPais(Map<?, ?> m) {
        return new Pais(
                str(m, "id"),
                str(m, "codigoIso"),
                str(m, "nombre"),
                str(m, "codigoTelefonico"),
                bool(m, "activo", true));
    }

    public static Map<String, Object> toMap(Provincia p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.id());
        m.put("paisId", p.paisId());
        m.put("codigo", p.codigo());
        m.put("nombre", p.nombre());
        m.put("activo", p.activo());
        return m;
    }

    public static Provincia toProvincia(Map<?, ?> m) {
        return new Provincia(
                str(m, "id"),
                str(m, "paisId"),
                str(m, "codigo"),
                str(m, "nombre"),
                bool(m, "activo", true));
    }

    public static Map<String, Object> toMap(Distrito d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.id());
        m.put("provinciaId", d.provinciaId());
        m.put("codigo", d.codigo());
        m.put("nombre", d.nombre());
        m.put("activo", d.activo());
        return m;
    }

    public static Distrito toDistrito(Map<?, ?> m) {
        return new Distrito(
                str(m, "id"),
                str(m, "provinciaId"),
                str(m, "codigo"),
                str(m, "nombre"),
                bool(m, "activo", true));
    }

    public static Map<String, Object> toMap(Corregimiento c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.id());
        m.put("distritoId", c.distritoId());
        m.put("codigo", c.codigo());
        m.put("nombre", c.nombre());
        m.put("activo", c.activo());
        return m;
    }

    public static Corregimiento toCorregimiento(Map<?, ?> m) {
        return new Corregimiento(
                str(m, "id"),
                str(m, "distritoId"),
                str(m, "codigo"),
                str(m, "nombre"),
                bool(m, "activo", true));
    }

    public static Map<String, Object> toMap(Tecnico t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.id());
        m.put("sucursalId", t.sucursalId());
        m.put("cedula", t.cedula());
        m.put("nombreCompleto", t.nombreCompleto());
        m.put("cargo", t.cargo());
        m.put("esConductor", t.esConductor());
        m.put("esAyudante", t.esAyudante());
        m.put("activo", t.activo());
        return m;
    }

    public static Tecnico toTecnico(Map<?, ?> m) {
        String id = strOr(m, "id", "");
        return new Tecnico(
                id,
                strOr(m, "sucursalId", DEFAULT_SUCURSAL),
                formatearIdentificacion(strOr(m, "cedula", ""), TipoCliente.NATURAL),
                strOr(m, "nombreCompleto", ""),
                strOr(m, "cargo", "Técnico de Laboratorio"),
                bool(m, "esConductor", false),
                bool(m, "esAyudante", false),
                bool(m, "activo", true)
        );
    }

    public static Map<String, Object> toMap(CategoriaEnsayo c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.id());
        m.put("codigo", c.codigo());
        m.put("descripcion", c.descripcion());
        m.put("activo", c.activo());
        return m;
    }

    public static CategoriaEnsayo toCategoriaEnsayo(Map<?, ?> m, String fallbackId) {
        String id = strOr(m, "id", fallbackId);
        String codigo = strOr(m, "codigo", "");
        String desc = strOr(m, "descripcion", "");
        if (codigo.isBlank() && !desc.isBlank()) {
            codigo = CategoriaEnsayo.normalizeCodigo(desc);
        }
        if (desc.isBlank() && !codigo.isBlank()) {
            desc = CategoriaEnsayo.defaultDescripcion(codigo);
        }
        return new CategoriaEnsayo(
                id,
                codigo,
                desc,
                bool(m, "activo", true)
        );
    }

    public static Map<String, Object> toMap(NormaEnsayo n) {
        return toMap(n, Map.of());
    }

    public static Map<String, Object> toMap(NormaEnsayo n, Map<String, String> categoriaDescripciones) {
        Map<String, Object> m = new LinkedHashMap<>();
        String catCode = CategoriaEnsayo.normalizeCodigo(n.categoria());
        String catDesc = (categoriaDescripciones != null && categoriaDescripciones.containsKey(catCode))
                ? categoriaDescripciones.get(catCode)
                : CategoriaEnsayo.defaultDescripcion(catCode);
        m.put("id", n.id());
        m.put("sucursalId", n.sucursalId());
        m.put("categoria", catCode);
        m.put("categoriaDescripcion", catDesc);
        m.put("codigoNorma", n.codigoNorma());
        m.put("descripcion", n.descripcion());
        m.put("precioUnitario", n.precioUnitario().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("activo", n.activo());
        return m;
    }

    public static NormaEnsayo toNormaEnsayo(Map<?, ?> m, String fallbackId) {
        String id = strOr(m, "id", fallbackId);
        String cat = CategoriaEnsayo.normalizeCodigo(str(m, "categoria"));
        return new NormaEnsayo(
                id,
                strOr(m, "sucursalId", DEFAULT_SUCURSAL),
                cat,
                strOr(m, "codigoNorma", ""),
                strOr(m, "descripcion", ""),
                bd(m, "precioUnitario", BigDecimal.ZERO),
                bool(m, "activo", true)
        );
    }

    public static Map<String, Object> toMap(ClausulaCotizacion c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.id());
        m.put("orden", c.orden());
        m.put("texto", c.texto());
        m.put("esGeneral", c.esGeneral());
        m.put("categoriaAsociada", c.categoriaAsociada() != null && !c.categoriaAsociada().isBlank() ? c.categoriaAsociada() : null);
        return m;
    }

    public static ClausulaCotizacion toClausula(Map<?, ?> m, String fallbackId) {
        String catStr = str(m, "categoriaAsociada");
        String cat = (catStr != null && !catStr.isBlank())
                ? CategoriaEnsayo.normalizeCodigo(catStr)
                : null;
        return new ClausulaCotizacion(
                strOr(m, "id", fallbackId),
                intVal(m, "orden", 1),
                strOr(m, "texto", ""),
                bool(m, "esGeneral", true),
                cat
        );
    }

    public static Map<String, Object> toMap(Cliente c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.id());
        m.put("empresaId", c.empresaId() != null ? c.empresaId() : "");
        m.put("sucursalId", c.sucursalId());
        m.put("tipoCliente", c.tipoCliente().name());
        m.put("identificacion", c.identificacion());
        m.put("digitoVerificador", c.digitoVerificador());
        m.put("nombreORazonSocial", c.nombreORazonSocial());
        m.put("apellido", c.apellido());
        m.put("direccionCompleta", c.direccionCompleta());
        m.put("telefono", c.telefono());
        m.put("correoElectronico", c.correoElectronico());
        m.put("observacion", c.observacion());
        m.put("fechaRegistro", c.fechaRegistro() != null ? c.fechaRegistro().toString() : Instant.now().toString());
        return m;
    }

    public static Cliente toCliente(Map<?, ?> m, String fallbackId) {
        TipoCliente tipo = parseEnum(TipoCliente.class, str(m, "tipoCliente"), TipoCliente.NATURAL);
        String rawId = strOr(m, "identificacion", "");
        String formattedId = formatearIdentificacion(rawId, tipo);
        String empresaId = tipo == TipoCliente.JURIDICO ? strOr(m, "empresaId", "").trim() : "";
        return new Cliente(
                strOr(m, "id", fallbackId),
                empresaId,
                strOr(m, "sucursalId", DEFAULT_SUCURSAL),
                tipo,
                formattedId,
                strOr(m, "digitoVerificador", "0"),
                strOr(m, "nombreORazonSocial", ""),
                strOr(m, "apellido", ""),
                strOr(m, "direccionCompleta", ""),
                strOr(m, "telefono", ""),
                strOr(m, "correoElectronico", ""),
                strOr(m, "observacion", ""),
                parseInstant(str(m, "fechaRegistro"))
        );
    }

    public static Map<String, Object> toMap(Acuerdo a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.id());
        m.put("acuerdo", a.acuerdo());
        m.put("clienteId", a.cliente() != null ? a.cliente().id() : "");
        m.put("cliente", a.cliente() != null ? toMap(a.cliente()) : Map.of());
        m.put("descripcion", a.descripcion());
        m.put("monto", a.monto() != null ? a.monto().setScale(2, RoundingMode.HALF_UP).doubleValue() : 0.0);
        m.put("fechainicio", a.fechainicio() != null ? a.fechainicio().toString() : "");
        m.put("fechafin", a.fechafin() != null ? a.fechafin().toString() : "");
        return m;
    }

    public static Acuerdo toAcuerdo(Map<?, ?> m, String fallbackId) {
        Map<?, ?> cliMap = asMap(m.get("cliente"));
        String cliIdFallback = strOr(m, "clienteId", "");
        Cliente cliente = (cliMap != null && !cliMap.isEmpty())
                ? toCliente(cliMap, cliIdFallback)
                : new Cliente(
                        cliIdFallback.isBlank() ? "CLI-N/A" : cliIdFallback,
                        "", DEFAULT_SUCURSAL, TipoCliente.NATURAL, "N/A", "0",
                        "", "", "", "", "", "", Instant.now());
        String fiRaw = str(m, "fechainicio");
        if (fiRaw == null || fiRaw.isBlank()) fiRaw = str(m, "fechaInicio");
        String ffRaw = str(m, "fechafin");
        if (ffRaw == null || ffRaw.isBlank()) ffRaw = str(m, "fechaFin");
        LocalDate fi = (fiRaw != null && !fiRaw.isBlank()) ? parseLocalDate(fiRaw) : null;
        LocalDate ff = (ffRaw != null && !ffRaw.isBlank()) ? parseLocalDate(ffRaw) : null;
        return new Acuerdo(
                strOr(m, "id", fallbackId),
                strOr(m, "acuerdo", ""),
                cliente,
                strOr(m, "descripcion", ""),
                bd(m, "monto", BigDecimal.ZERO),
                fi,
                ff
        );
    }

    public static Map<String, Object> toMap(Proyecto p) {
        Map<String, Object> m = new LinkedHashMap<>();
        Departament dep = p.departament() != null ? p.departament() : DEFAULT_DEPARTAMENT;
        m.put("id", p.id());
        m.put("clienteId", p.clienteId());
        m.put("departament", toMap(dep));
        m.put("departamentId", dep.id());
        m.put("departamentCode", dep.code());
        m.put("departamentName", dep.name());
        m.put("numeroSecuencial", p.numeroSecuencial());
        m.put("codigoProyecto", p.codigoProyecto());
        m.put("nombreProyecto", p.nombreProyecto());
        m.put("direccionUbicacion", p.direccionUbicacion());
        m.put("telefono", p.telefono());
        m.put("email", p.email());
        if (p.representante() != null) {
            Map<String, Object> rep = new LinkedHashMap<>();
            rep.put("identificacion", p.representante().identificacion());
            rep.put("digitoVerificador", p.representante().digitoVerificador());
            rep.put("nombreCompleto", p.representante().nombreCompleto());
            rep.put("telefono", p.representante().telefono());
            m.put("representante", rep);
        }
        return m;
    }

    public static Proyecto toProyecto(Map<?, ?> m, String fallbackId) {
        Map<?, ?> repMap = asMap(m.get("representante"));
        RepresentanteProyecto rep = null;
        if (repMap != null && str(repMap, "nombreCompleto") != null && !str(repMap, "nombreCompleto").isBlank()) {
            rep = new RepresentanteProyecto(
                    strOr(repMap, "identificacion", "N/A"),
                    strOr(repMap, "digitoVerificador", "0"),
                    strOr(repMap, "nombreCompleto", ""),
                    strOr(repMap, "telefono", "")
            );
        } else if (str(m, "representanteNombre") != null && !str(m, "representanteNombre").isBlank()) {
            rep = new RepresentanteProyecto(
                    strOr(m, "representanteIdentificacion", "N/A"),
                    strOr(m, "representanteDv", "0"),
                    strOr(m, "representanteNombre", ""),
                    strOr(m, "representanteTelefono", "")
            );
        }
        return new Proyecto(
                strOr(m, "id", fallbackId),
                strOr(m, "clienteId", ""),
                extractDepartament(m),
                longVal(m, "numeroSecuencial", 0L),
                strOr(m, "codigoProyecto", ""),
                strOr(m, "nombreProyecto", ""),
                strOr(m, "direccionUbicacion", ""),
                strOr(m, "telefono", ""),
                strOr(m, "email", ""),
                rep
        );
    }

    public static Map<String, Object> toMap(DetalleItemServicio d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.id());
        m.put("normaEnsayoId", d.normaEnsayoId());
        m.put("codigoNorma", d.codigoNorma());
        m.put("descripcion", d.descripcion());
        m.put("cantidad", d.cantidad().doubleValue());
        m.put("precioUnitario", d.precioUnitario().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("totalRenglon", d.totalRenglon().setScale(2, RoundingMode.HALF_UP).doubleValue());
        return m;
    }

    public static List<DetalleItemServicio> parseItems(Object rawItems) {
        List<DetalleItemServicio> result = new ArrayList<>();
        int idx = 1;
        for (Object item : asList(rawItems)) {
            Map<?, ?> im = asMap(item);
            if (im != null) {
                String id = strOr(im, "id", "ITEM-" + (idx++));
                String normaId = strOr(im, "normaEnsayoId", "");
                String codigoNorma = strOr(im, "codigoNorma", "");
                String desc = strOr(im, "descripcion", "");
                BigDecimal cant = bd(im, "cantidad", BigDecimal.ONE);
                BigDecimal pu = bd(im, "precioUnitario", BigDecimal.ZERO);
                result.add(DetalleItemServicio.calcular(id, normaId, codigoNorma, desc, cant, pu));
            }
        }
        return result;
    }

    public static Map<String, Object> toMap(Cotizacion c) {
        Map<String, Object> m = new LinkedHashMap<>();
        Departament dep = c.departament() != null ? c.departament() : DEFAULT_DEPARTAMENT;
        m.put("id", c.id());
        m.put("departament", toMap(dep));
        m.put("departamentId", dep.id());
        m.put("departamentCode", dep.code());
        m.put("departamentName", dep.name());
        m.put("numeroCotizacion", c.numeroCotizacion());
        m.put("codigoCotizacion", c.codigoCotizacion());
        m.put("fechaEmision", c.fechaEmision() != null ? c.fechaEmision().toString() : LocalDate.now().toString());
        m.put("laboratorio", c.laboratorio());
        String cotCat = CategoriaEnsayo.normalizeCodigo(c.categoriaEnsayo());
        m.put("categoriaEnsayo", cotCat);
        m.put("categoriaDescripcion", CategoriaEnsayo.defaultDescripcion(cotCat));
        m.put("lugarEnsayo", c.lugarEnsayo());
        m.put("clienteId", c.clienteId());
        m.put("proyectoId", c.proyectoId());
        m.put("items", c.items().stream().map(DomainMapper::toMap).toList());
        m.put("costoTotal", c.costoTotal().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("diasHabilesEntrega", c.diasHabilesEntrega());
        m.put("observacion", c.observacion());
        m.put("clausulasIds", c.clausulasIds());
        m.put("estado", c.estado() != null ? c.estado().name() : EstadoDocumento.EMITIDO.name());
        m.put("usuarioEmisorId", c.usuarioEmisorId());
        m.put("timestampCreacion", c.timestampCreacion() != null ? c.timestampCreacion().toString() : Instant.now().toString());
        return m;
    }

    public static Cotizacion toCotizacion(Map<?, ?> m, String fallbackId) {
        List<DetalleItemServicio> items = parseItems(m.get("items"));
        BigDecimal total = items.stream()
                .map(DetalleItemServicio::totalRenglon)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        if (items.isEmpty() && m.get("costoTotal") != null) {
            total = bd(m, "costoTotal", BigDecimal.ZERO);
        }
        return new Cotizacion(
                strOr(m, "id", fallbackId),
                extractDepartament(m),
                longVal(m, "numeroCotizacion", 0L),
                strOr(m, "codigoCotizacion", ""),
                parseLocalDate(str(m, "fechaEmision")),
                strOr(m, "laboratorio", "Lab. de Suelo y Ensayo de Materiales de Azuero"),
                CategoriaEnsayo.normalizeCodigo(str(m, "categoriaEnsayo")),
                strOr(m, "lugarEnsayo", "Prov. Los Santos"),
                strOr(m, "clienteId", ""),
                strOr(m, "proyectoId", ""),
                items,
                total,
                intVal(m, "diasHabilesEntrega", 15),
                strOr(m, "observacion", ""),
                parseStringList(m.get("clausulasIds")),
                parseEnum(EstadoDocumento.class, str(m, "estado"), EstadoDocumento.EMITIDO),
                strOr(m, "usuarioEmisorId", "admin"),
                parseInstant(str(m, "timestampCreacion"))
        );
    }

    public static Map<String, Object> toMap(AjusteOrden a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.id());
        m.put("fechaAjuste", a.fechaAjuste() != null ? a.fechaAjuste().toString() : Instant.now().toString());
        m.put("motivo", a.motivo());
        m.put("costoAnterior", a.costoAnterior().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("costoNuevo", a.costoNuevo().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("usuarioAjustadorId", a.usuarioAjustadorId());
        return m;
    }

    public static Map<String, Object> toMap(OrdenTrabajo o) {
        Map<String, Object> m = new LinkedHashMap<>();
        Departament dep = o.departament() != null ? o.departament() : DEFAULT_DEPARTAMENT;
        m.put("id", o.id());
        m.put("departament", toMap(dep));
        m.put("departamentId", dep.id());
        m.put("departamentCode", dep.code());
        m.put("departamentName", dep.name());
        m.put("numeroOrden", o.numeroOrden());
        m.put("codigoOrden", o.codigoOrden());
        m.put("cotizacionId", o.cotizacionId());
        m.put("fechaRegistro", o.fechaRegistro() != null ? o.fechaRegistro().toString() : LocalDate.now().toString());
        m.put("laboratorio", o.laboratorio());
        m.put("departamento", o.departamento() != null ? o.departamento().name() : Departamento.CENTRO_EXPERIMENTAL.name());
        m.put("categoriaEnsayo", CategoriaEnsayo.normalizeCodigo(o.categoriaEnsayo()));
        m.put("clienteId", o.clienteId());
        m.put("proyectoId", o.proyectoId());
        m.put("tecnicosAsignadosIds", o.tecnicosAsignadosIds());
        m.put("conductorAyudanteId", o.conductorAyudanteId());
        m.put("tipoServicio", o.tipoServicio() != null ? o.tipoServicio().name() : TipoServicioOrden.EXTERNA.name());
        m.put("numeroConvenio", o.numeroConvenio());
        m.put("notaSolicitud", o.notaSolicitud());
        m.put("modalidadPago", o.modalidadPago() != null ? o.modalidadPago().name() : ModalidadPago.CONTADO.name());
        m.put("items", o.items().stream().map(DomainMapper::toMap).toList());
        m.put("granTotal", o.granTotal().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("abonoSugerido", o.abonoSugerido().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("abonoRegistrado", o.abonoRegistrado().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("saldoPendiente", o.saldoPendiente().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("tipoMuestra", o.tipoMuestra() != null ? o.tipoMuestra().name() : TipoMuestra.CONCRETO.name());
        m.put("descripcionMuestra", o.descripcionMuestra());
        m.put("diasConservacionMuestra", o.diasConservacionMuestra());
        m.put("especificacionesMuestra", o.especificacionesMuestra());
        m.put("codigoInformeCEI", o.codigoInformeCEI());
        m.put("historialAjustes", o.historialAjustes().stream().map(DomainMapper::toMap).toList());
        m.put("estado", o.estado() != null ? o.estado().name() : EstadoDocumento.EN_PROCESO.name());
        m.put("motivoAnulacion", o.motivoAnulacion());
        m.put("usuarioRegistroId", o.usuarioRegistroId());
        m.put("timestampCreacion", o.timestampCreacion() != null ? o.timestampCreacion().toString() : Instant.now().toString());
        return m;
    }

    public static OrdenTrabajo toOrdenTrabajo(Map<?, ?> m, String fallbackId) {
        List<AjusteOrden> ajustes = new ArrayList<>();
        for (Object obj : asList(m.get("historialAjustes"))) {
            Map<?, ?> am = asMap(obj);
            if (am != null) {
                ajustes.add(new AjusteOrden(
                        strOr(am, "id", UUID.randomUUID().toString()),
                        parseInstant(str(am, "fechaAjuste")),
                        strOr(am, "motivo", ""),
                        bd(am, "costoAnterior", BigDecimal.ZERO),
                        bd(am, "costoNuevo", BigDecimal.ZERO),
                        strOr(am, "usuarioAjustadorId", "admin")
                ));
            }
        }
        return new OrdenTrabajo(
                strOr(m, "id", fallbackId),
                extractDepartament(m),
                longVal(m, "numeroOrden", 0L),
                strOr(m, "codigoOrden", ""),
                strOr(m, "cotizacionId", ""),
                parseLocalDate(str(m, "fechaRegistro")),
                strOr(m, "laboratorio", "Lab. de Suelo y Ensayo de Materiales de Azuero"),
                parseEnum(Departamento.class, str(m, "departamento"), Departamento.CENTRO_EXPERIMENTAL),
                CategoriaEnsayo.normalizeCodigo(str(m, "categoriaEnsayo")),
                strOr(m, "clienteId", ""),
                strOr(m, "proyectoId", ""),
                parseStringList(m.get("tecnicosAsignadosIds")),
                strOr(m, "conductorAyudanteId", ""),
                parseEnum(TipoServicioOrden.class, str(m, "tipoServicio"), TipoServicioOrden.EXTERNA),
                strOr(m, "numeroConvenio", ""),
                strOr(m, "notaSolicitud", ""),
                parseEnum(ModalidadPago.class, str(m, "modalidadPago"), ModalidadPago.CONTADO),
                parseItems(m.get("items")),
                bd(m, "granTotal", BigDecimal.ZERO),
                bd(m, "abonoSugerido", BigDecimal.ZERO),
                bd(m, "abonoRegistrado", BigDecimal.ZERO),
                bd(m, "saldoPendiente", BigDecimal.ZERO),
                parseEnum(TipoMuestra.class, str(m, "tipoMuestra"), TipoMuestra.CONCRETO),
                strOr(m, "descripcionMuestra", "Concreto"),
                intVal(m, "diasConservacionMuestra", 60),
                strOr(m, "especificacionesMuestra", ""),
                strOr(m, "codigoInformeCEI", ""),
                ajustes,
                parseEnum(EstadoDocumento.class, str(m, "estado"), EstadoDocumento.EN_PROCESO),
                strOr(m, "motivoAnulacion", ""),
                strOr(m, "usuarioRegistroId", "admin"),
                parseInstant(str(m, "timestampCreacion"))
        );
    }

    public static Map<String, Object> toMap(Factura f) {
        Map<String, Object> m = new LinkedHashMap<>();
        Departament dep = f.departament() != null ? f.departament() : DEFAULT_DEPARTAMENT;
        m.put("id", f.id());
        m.put("departament", toMap(dep));
        m.put("departamentId", dep.id());
        m.put("departamentCode", dep.code());
        m.put("departamentName", dep.name());
        m.put("ordenTrabajoId", f.ordenTrabajoId());
        m.put("numeroFacturaFiscal", f.numeroFacturaFiscal());
        m.put("fechaFactura", f.fechaFactura() != null ? f.fechaFactura().toString() : LocalDate.now().toString());
        m.put("subtotalServicios", f.subtotalServicios().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("cargoTransporte", f.cargoTransporte().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("cargoHonorariosTecnicos", f.cargoHonorariosTecnicos().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("descuento", f.descuento().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("totalAPagar", f.totalAPagar().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("estado", f.estado() != null ? f.estado().name() : EstadoDocumento.EMITIDO.name());
        m.put("usuarioFacturadorId", f.usuarioFacturadorId());
        return m;
    }

    public static Factura toFactura(Map<?, ?> m, String fallbackId) {
        return new Factura(
                strOr(m, "id", fallbackId),
                extractDepartament(m),
                strOr(m, "ordenTrabajoId", ""),
                longVal(m, "numeroFacturaFiscal", 0L),
                parseLocalDate(str(m, "fechaFactura")),
                bd(m, "subtotalServicios", BigDecimal.ZERO),
                bd(m, "cargoTransporte", BigDecimal.ZERO),
                bd(m, "cargoHonorariosTecnicos", BigDecimal.ZERO),
                bd(m, "descuento", BigDecimal.ZERO),
                bd(m, "totalAPagar", BigDecimal.ZERO),
                parseEnum(EstadoDocumento.class, str(m, "estado"), EstadoDocumento.EMITIDO),
                strOr(m, "usuarioFacturadorId", "admin")
        );
    }

    public static Map<String, Object> toMap(FilaInformeMensualMatriz r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nombreMes", r.nombreMes());
        m.put("mesNumero", r.mesNumero());
        m.put("capacidadSoporteSuelo", r.capacidadSoporteSuelo().doubleValue());
        m.put("compresionBloquesCilindros", r.compresionBloquesCilindros().doubleValue());
        m.put("sueloSubrasantes", r.sueloSubrasantes().doubleValue());
        m.put("otros", r.otros().doubleValue());
        m.put("percolacion", r.percolacion().doubleValue());
        m.put("concreto", r.concreto().doubleValue());
        m.put("materiales", r.materiales().doubleValue());
        m.put("agrimensura", r.agrimensura().doubleValue());
        m.put("totalMes", r.totalMes().doubleValue());
        return m;
    }

    public static Map<String, Object> toMap(FilaReporteCotizacionOrdenExcel r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("secuencial", r.secuencial());
        m.put("fecha", r.fecha() != null ? r.fecha().toString() : "");
        m.put("nombreCliente", r.nombreCliente());
        m.put("detalleCotizacion", r.detalleCotizacion());
        m.put("costoBalboas", r.costoBalboas().setScale(2, RoundingMode.HALF_UP).doubleValue());
        m.put("responsableTecnico", r.responsableTecnico());
        m.put("emitidoPorUsuario", r.emitidoPorUsuario());
        return m;
    }

    // ---- Helpers seguros ----

    public static Map<?, ?> asMap(Object obj) {
        if (obj instanceof JsonObject jo) return jo.getMap();
        if (obj instanceof Map<?, ?> m) return m;
        return null;
    }

    public static List<?> asList(Object obj) {
        if (obj instanceof JsonArray ja) return ja.getList();
        if (obj instanceof List<?> l) return l;
        return List.of();
    }

    public static List<String> parseStringList(Object obj) {
        List<String> out = new ArrayList<>();
        for (Object item : asList(obj)) {
            if (item != null && !String.valueOf(item).isBlank()) {
                out.add(String.valueOf(item).trim());
            }
        }
        return out;
    }

    public static String str(Map<?, ?> m, String key) {
        if (m == null) return null;
        Object v = m.get(key);
        return v == null ? null : String.valueOf(v);
    }

    public static String strOr(Map<?, ?> m, String key, String def) {
        String v = str(m, key);
        return (v == null || v.isBlank()) ? def : v.trim();
    }

    public static boolean bool(Map<?, ?> m, String key, boolean def) {
        if (m == null || m.get(key) == null) return def;
        Object v = m.get(key);
        if (v instanceof Boolean b) return b;
        return Boolean.parseBoolean(String.valueOf(v));
    }

    public static int intVal(Map<?, ?> m, String key, int def) {
        if (m == null || m.get(key) == null) return def;
        Object v = m.get(key);
        if (v instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (Exception e) {
            return def;
        }
    }

    public static long longVal(Map<?, ?> m, String key, long def) {
        if (m == null || m.get(key) == null) return def;
        Object v = m.get(key);
        if (v instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (Exception e) {
            return def;
        }
    }

    public static BigDecimal bd(Map<?, ?> m, String key, BigDecimal def) {
        if (m == null || m.get(key) == null) return def;
        Object v = m.get(key);
        if (v instanceof BigDecimal b) return b.setScale(2, RoundingMode.HALF_UP);
        if (v instanceof Number n) return BigDecimal.valueOf(n.doubleValue()).setScale(2, RoundingMode.HALF_UP);
        try {
            String s = String.valueOf(v).trim();
            return s.isEmpty() ? def : new BigDecimal(s).setScale(2, RoundingMode.HALF_UP);
        } catch (Exception e) {
            return def;
        }
    }

    public static <E extends Enum<E>> E parseEnum(Class<E> enumType, String raw, E def) {
        if (raw == null || raw.isBlank()) return def;
        try {
            return Enum.valueOf(enumType, raw.trim().toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            return def;
        }
    }

    public static LocalDate parseLocalDate(String raw) {
        if (raw == null || raw.isBlank()) return LocalDate.now();
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception e) {
            return LocalDate.now();
        }
    }

    public static Instant parseInstant(String raw) {
        if (raw == null || raw.isBlank()) return Instant.now();
        try {
            return Instant.parse(raw.trim());
        } catch (Exception e) {
            return Instant.now();
        }
    }

    // ================= PERMISOS GRANULARES POR ROL (RF-26) =================

    public static String str(Map<?, ?> m, String key, String def) {
        String val = str(m, key);
        return (val == null || val.isBlank()) ? def : val;
    }

    public static Map<String, Object> toMap(RoleDefinition r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.id());
        m.put("name", r.name());
        m.put("description", r.description());
        m.put("systemRole", r.systemRole());
        m.put("active", r.active());
        return m;
    }

    public static RoleDefinition toRoleDefinition(Map<?, ?> m) {
        String id = str(m, "id", str(m, "name", ""));
        String name = str(m, "name", id);
        return new RoleDefinition(
                id,
                name,
                str(m, "description", ""),
                bool(m, "systemRole", false),
                bool(m, "active", true)
        );
    }

    public static Map<String, Object> toMap(SubmenuResource s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("submenuCode", s.submenuCode());
        m.put("menuCode", s.menuCode());
        m.put("label", s.label());
        m.put("route", s.route());
        m.put("formCode", s.formCode());
        return m;
    }

    public static Map<String, Object> toMap(MenuResource menu) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("menuCode", menu.menuCode());
        m.put("groupKey", menu.groupKey());
        m.put("label", menu.label());
        m.put("submenus", menu.submenus().stream().map(DomainMapper::toMap).toList());
        return m;
    }

    public static Map<String, Object> toMap(FormResource f) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("formCode", f.formCode());
        m.put("menuCode", f.menuCode());
        m.put("submenuCode", f.submenuCode());
        m.put("label", f.label());
        m.put("route", f.route());
        m.put("supportsCrud", f.supportsCrud());
        return m;
    }

    public static Map<String, Object> toMap(MenuPermission p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("menuCode", p.menuCode());
        m.put("menuAccess", p.menuAccess());
        return m;
    }

    public static MenuPermission toMenuPermission(Map<?, ?> m) {
        return new MenuPermission(
                str(m, "menuCode", ""),
                bool(m, "menuAccess", false)
        );
    }

    public static Map<String, Object> toMap(SubmenuPermission p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("submenuCode", p.submenuCode());
        m.put("menuCode", p.menuCode());
        m.put("submenuAccess", p.submenuAccess());
        return m;
    }

    public static SubmenuPermission toSubmenuPermission(Map<?, ?> m) {
        return new SubmenuPermission(
                str(m, "submenuCode", ""),
                str(m, "menuCode", ""),
                bool(m, "submenuAccess", false)
        );
    }

    public static Map<String, Object> toMap(FormPermission p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("formCode", p.formCode());
        m.put("menuCode", p.menuCode());
        m.put("submenuCode", p.submenuCode());
        m.put("canRead", p.canRead());
        m.put("canCreate", p.canCreate());
        m.put("canEdit", p.canEdit());
        m.put("canDelete", p.canDelete());
        m.put("readOnly", p.isReadOnly());
        return m;
    }

    public static FormPermission toFormPermission(Map<?, ?> m) {
        return new FormPermission(
                str(m, "formCode", ""),
                str(m, "menuCode", ""),
                str(m, "submenuCode", ""),
                bool(m, "canRead", false),
                bool(m, "canCreate", false),
                bool(m, "canEdit", false),
                bool(m, "canDelete", false)
        );
    }

    public static Map<String, Object> toMap(RolePermissionMatrix mx) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", mx.id());
        m.put("roleId", mx.roleId());
        m.put("roleName", mx.roleName());
        m.put("menus", mx.menus().stream().map(DomainMapper::toMap).toList());
        m.put("submenus", mx.submenus().stream().map(DomainMapper::toMap).toList());
        m.put("forms", mx.forms().stream().map(DomainMapper::toMap).toList());
        m.put("updatedBy", mx.updatedBy());
        m.put("updatedAt", mx.updatedAt());
        return m;
    }

    public static RolePermissionMatrix toRolePermissionMatrix(Map<?, ?> m) {
        String roleId = str(m, "roleId", str(m, "id", ""));
        String roleName = str(m, "roleName", roleId);
        List<MenuPermission> menus = new ArrayList<>();
        for (Object item : asList(m.get("menus"))) {
            Map<?, ?> mm = asMap(item);
            if (!mm.isEmpty()) menus.add(toMenuPermission(mm));
        }
        List<SubmenuPermission> submenus = new ArrayList<>();
        for (Object item : asList(m.get("submenus"))) {
            Map<?, ?> sm = asMap(item);
            if (!sm.isEmpty()) submenus.add(toSubmenuPermission(sm));
        }
        List<FormPermission> forms = new ArrayList<>();
        for (Object item : asList(m.get("forms"))) {
            Map<?, ?> fm = asMap(item);
            if (!fm.isEmpty()) forms.add(toFormPermission(fm));
        }
        return new RolePermissionMatrix(
                str(m, "id", roleId),
                roleId,
                roleName,
                menus,
                submenus,
                forms,
                str(m, "updatedBy", "system"),
                str(m, "updatedAt", "")
        );
    }

    public static Map<String, Object> toMap(EffectivePermissionsResponse resp) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("username", resp.username());
        m.put("roles", resp.roles());
        m.put("superAdmin", resp.superAdmin());
        m.put("hierarchyPolicy", resp.hierarchyPolicy());
        m.put("menuAccess", resp.menuAccess());
        m.put("submenuAccess", resp.submenuAccess());
        Map<String, Object> formMap = new LinkedHashMap<>();
        resp.formPermissions().forEach((k, v) -> formMap.put(k, toMap(v)));
        m.put("formPermissions", formMap);
        return m;
    }

    // ================= RF-25 RECORDS (RolRecord, MenuPermisoRecord, PermisoRolRecord, MatrizPermisosResponse) =================

    public static Map<String, Object> toMap(RolRecord r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.id());
        m.put("codigo", r.codigo());
        m.put("descripcion", r.descripcion());
        m.put("activo", r.activo());
        return m;
    }

    public static Map<String, Object> toMap(MenuPermisoRecord r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.id());
        m.put("menuCode", r.menuCode());
        m.put("menuLabel", r.menuLabel());
        m.put("submenuCode", r.submenuCode());
        m.put("label", r.label());
        m.put("route", r.route());
        m.put("orden", r.orden());
        m.put("supportsCrud", r.supportsCrud());
        return m;
    }

    public static Map<String, Object> toMap(PermisoRolRecord p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.id());
        m.put("rolId", p.rolId());
        m.put("recursoId", p.recursoId());
        m.put("menuCode", p.menuCode());
        m.put("submenuCode", p.submenuCode());
        m.put("leer", p.leer());
        m.put("crear", p.crear());
        m.put("editar", p.editar());
        m.put("eliminar", p.eliminar());
        return m;
    }

    public static Map<String, Object> toMap(MatrizPermisosResponse resp) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rolId", resp.rolId());
        m.put("roleId", resp.rolId());
        m.put("rolNombre", resp.rolNombre());
        m.put("roleName", resp.rolNombre());
        m.put("hierarchyPolicy", resp.hierarchyPolicy());
        m.put("catalogo", resp.catalogo().stream().map(DomainMapper::toMap).toList());
        m.put("permisos", resp.permisos().stream().map(DomainMapper::toMap).toList());
        if (resp.matriz() != null) {
            m.put("menus", resp.matriz().menus().stream().map(DomainMapper::toMap).toList());
            m.put("submenus", resp.matriz().submenus().stream().map(DomainMapper::toMap).toList());
            m.put("forms", resp.matriz().forms().stream().map(DomainMapper::toMap).toList());
            m.put("updatedBy", resp.matriz().updatedBy());
            m.put("updatedAt", resp.matriz().updatedAt());
        }
        return m;
    }
}
