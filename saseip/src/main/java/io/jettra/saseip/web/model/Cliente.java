package io.jettra.saseip.web.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Record del lado frontend {@code saseip} para representar un Cliente,
 * incluyendo la selección de {@code empresaId} y {@code sucursalId} (RF-10).
 */
public record Cliente(
        String id,
        String empresaId,
        String sucursalId,
        String tipoCliente,
        String identificacion,
        String digitoVerificador,
        String nombreORazonSocial,
        String apellido,
        String sedeInstitucional,
        String direccionCompleta,
        String telefono,
        String fax,
        String correoElectronico,
        String observacion
) {
    public Cliente {
        id = id != null ? id.trim() : "";
        tipoCliente = (tipoCliente != null && !tipoCliente.isBlank()) ? tipoCliente.trim().toUpperCase() : "NATURAL";
        boolean isJuridico = "JURIDICO".equalsIgnoreCase(tipoCliente);
        empresaId = isJuridico && empresaId != null ? empresaId.trim() : "";
        sucursalId = sucursalId != null ? sucursalId.trim() : "";
        identificacion = identificacion != null ? identificacion.trim() : "";
        digitoVerificador = (digitoVerificador != null && !digitoVerificador.isBlank()) ? digitoVerificador.trim() : "0";
        nombreORazonSocial = nombreORazonSocial != null ? nombreORazonSocial.trim() : "";
        apellido = apellido != null ? apellido.trim() : "";
        sedeInstitucional = (sedeInstitucional != null && !sedeInstitucional.isBlank())
                ? sedeInstitucional.trim() : "Centro Regional de Azuero";
        direccionCompleta = direccionCompleta != null ? direccionCompleta.trim() : "";
        telefono = telefono != null ? telefono.trim() : "";
        fax = fax != null ? fax.trim() : "";
        correoElectronico = correoElectronico != null ? correoElectronico.trim() : "";
        observacion = observacion != null ? observacion.trim() : "";
    }

    public boolean isJuridico() {
        return "JURIDICO".equalsIgnoreCase(tipoCliente);
    }

    public Map<String, Object> toPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("tipoCliente", tipoCliente);
        payload.put("empresaId", isJuridico() ? empresaId : "");
        if (!sucursalId.isBlank()) {
            payload.put("sucursalId", sucursalId);
        }
        payload.put("identificacion", identificacion);
        payload.put("digitoVerificador", digitoVerificador);
        payload.put("nombreORazonSocial", nombreORazonSocial);
        payload.put("apellido", apellido);
        payload.put("sedeInstitucional", sedeInstitucional);
        payload.put("direccionCompleta", direccionCompleta);
        payload.put("telefono", telefono);
        payload.put("fax", fax);
        payload.put("correoElectronico", correoElectronico);
        payload.put("observacion", observacion);
        return payload;
    }

    public static Cliente fromMap(Map<String, Object> m) {
        if (m == null) {
            return new Cliente("", "", "", "NATURAL", "", "0", "", "",
                    "Centro Regional de Azuero", "", "", "", "", "");
        }
        return new Cliente(
                str(m.get("id")),
                str(m.get("empresaId")),
                str(m.get("sucursalId")),
                str(m.get("tipoCliente")),
                str(m.get("identificacion")),
                str(m.get("digitoVerificador")),
                str(m.get("nombreORazonSocial")),
                str(m.get("apellido")),
                str(m.get("sedeInstitucional")),
                str(m.get("direccionCompleta")),
                str(m.get("telefono")),
                str(m.get("fax")),
                str(m.get("correoElectronico")),
                str(m.get("observacion"))
        );
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
