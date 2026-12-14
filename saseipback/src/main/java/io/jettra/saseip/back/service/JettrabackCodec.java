package io.jettra.saseip.back.service;

import io.jettra.json.JettraJson;
import io.jettra.json.JsonArray;
import io.jettra.json.JsonObject;
import io.jettra.saseip.back.util.DomainMapper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Codificador/Decodificador del formato propietario simplificado {@code .jettraback}
 * para respaldos compactos de bases de datos JettraStore.
 * <p>
 * Estructura binaria:
 * <ol>
 *   <li>Cabecera mágica fija de 8 bytes: {@code JTBK0001}</li>
 *   <li>Flujo GZIP de una representación tabular compacta por bucket:
 *       {@code {"f":"JTBK","v":1,"db":...,"ts":...,"by":...,"n":...,"b":{"<bucket>":{"k":[claves],"r":[[valores],...]}}}}
 *       donde las claves de campo se almacenan una sola vez por bucket y no se repiten en cada registro.</li>
 * </ol>
 */
public final class JettrabackCodec {

    public static final String EXTENSION = ".jettraback";
    public static final String CONTENT_TYPE = "application/x-jettraback";
    public static final byte[] MAGIC = "JTBK0001".getBytes(StandardCharsets.US_ASCII);

    private static final JettraJson JSON = new JettraJson();

    private JettrabackCodec() {
    }

    public record EncodedBackup(byte[] bytes, int rawJsonBytes, int compactJsonBytes, double spaceSavedPercent) {
    }

    public static boolean isJettrabackFileName(String fileName) {
        return fileName != null && fileName.trim().toLowerCase(Locale.ROOT).endsWith(EXTENSION);
    }

    public static boolean hasValidMagic(byte[] data) {
        if (data == null || data.length < MAGIC.length + 2) return false;
        for (int i = 0; i < MAGIC.length; i++) {
            if (data[i] != MAGIC[i]) return false;
        }
        return true;
    }

    /**
     * Codifica el mapa completo de respaldo en un arreglo binario compacto {@code .jettraback}
     * (cabecera {@code JTBK0001} + tabla columnar de claves únicas por bucket + compresión GZIP).
     */
    public static EncodedBackup encode(Map<String, Object> backupData) throws IOException {
        if (backupData == null) {
            throw new IllegalArgumentException("Los datos de respaldo son obligatorios.");
        }
        String rawJson = JSON.toJson(backupData);
        int rawBytes = rawJson.getBytes(StandardCharsets.UTF_8).length;

        Map<?, ?> rawBuckets = DomainMapper.asMap(backupData.get("buckets"));
        Map<String, Object> compactBuckets = new LinkedHashMap<>();
        int totalRecords = 0;

        if (rawBuckets != null) {
            for (Map.Entry<?, ?> entry : rawBuckets.entrySet()) {
                String bucketName = String.valueOf(entry.getKey());
                List<?> records = DomainMapper.asList(entry.getValue());
                if (records.isEmpty()) {
                    continue; // Omitir buckets vacíos para ahorrar espacio
                }
                Set<String> keySet = new LinkedHashSet<>();
                List<Map<String, Object>> normalizedRows = new ArrayList<>();
                for (Object item : records) {
                    Map<?, ?> rec = DomainMapper.asMap(item);
                    if (rec == null || rec.isEmpty()) continue;
                    Map<String, Object> clean = new LinkedHashMap<>();
                    rec.forEach((k, v) -> {
                        String ks = String.valueOf(k);
                        if (!"_version".equals(ks) && v != null) {
                            clean.put(ks, unwrap(v));
                            keySet.add(ks);
                        }
                    });
                    if (!clean.isEmpty()) {
                        normalizedRows.add(clean);
                    }
                }
                if (normalizedRows.isEmpty()) continue;

                List<String> keys = new ArrayList<>(keySet);
                List<List<Object>> rows = new ArrayList<>(normalizedRows.size());
                for (Map<String, Object> rowMap : normalizedRows) {
                    List<Object> values = new ArrayList<>(keys.size());
                    for (String k : keys) {
                        values.add(rowMap.get(k));
                    }
                    rows.add(values);
                }
                Map<String, Object> compactBucket = new LinkedHashMap<>();
                compactBucket.put("k", keys);
                compactBucket.put("r", rows);
                compactBuckets.put(bucketName, compactBucket);
                totalRecords += rows.size();
            }
        }

        Map<String, Object> compactPayload = new LinkedHashMap<>();
        compactPayload.put("f", "JTBK");
        compactPayload.put("v", 1);
        compactPayload.put("db", backupData.getOrDefault("database", "saseip_lsema_db"));
        compactPayload.put("ts", backupData.getOrDefault("exportedAt", ""));
        compactPayload.put("by", backupData.getOrDefault("exportedBy", "system"));
        compactPayload.put("n", totalRecords);
        compactPayload.put("b", compactBuckets);

        byte[] compactJsonBytes = JSON.toJson(compactPayload).getBytes(StandardCharsets.UTF_8);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        baos.write(MAGIC);
        try (GZIPOutputStream gzip = new GZIPOutputStream(baos)) {
            gzip.write(compactJsonBytes);
        }
        byte[] encoded = baos.toByteArray();
        double savedPct = rawBytes > 0
                ? Math.max(0.0, Math.round(((rawBytes - encoded.length) * 1000.0) / rawBytes) / 10.0)
                : 0.0;
        return new EncodedBackup(encoded, rawBytes, compactJsonBytes.length, savedPct);
    }

    /**
     * Decodifica bytes de un archivo {@code .jettraback} (validando cabecera {@code JTBK0001} + GZIP)
     * y reconstruye el mapa estándar con el nodo {@code buckets} para {@code restoreDatabaseBackup}.
     */
    public static Map<String, Object> decode(byte[] rawBytes) throws IOException {
        if (!hasValidMagic(rawBytes)) {
            throw new IllegalArgumentException(
                    "Archivo inválido: se requiere un archivo de respaldo con formato .jettraback válido (cabecera JTBK0001).");
        }
        byte[] gzData = Arrays.copyOfRange(rawBytes, MAGIC.length, rawBytes.length);
        byte[] uncompressed;
        try (GZIPInputStream gis = new GZIPInputStream(new ByteArrayInputStream(gzData));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = gis.read(buf)) >= 0) {
                out.write(buf, 0, n);
            }
            uncompressed = out.toByteArray();
        } catch (IOException e) {
            throw new IllegalArgumentException("El archivo .jettraback está dañado o no tiene compresión válida: " + e.getMessage(), e);
        }

        String compactJson = new String(uncompressed, StandardCharsets.UTF_8);
        Map<?, ?> root = JSON.fromJson(compactJson, Map.class);
        if (root == null || !"JTBK".equals(String.valueOf(root.get("f")))) {
            throw new IllegalArgumentException("El contenido del archivo .jettraback no corresponde al formato JTBK.");
        }

        Map<?, ?> compactBuckets = DomainMapper.asMap(root.get("b"));
        Map<String, Object> expandedBuckets = new LinkedHashMap<>();
        Map<String, Integer> countsByBucket = new LinkedHashMap<>();
        int totalRecords = 0;

        if (compactBuckets != null) {
            for (Map.Entry<?, ?> entry : compactBuckets.entrySet()) {
                String bucketName = String.valueOf(entry.getKey());
                Map<?, ?> bObj = DomainMapper.asMap(entry.getValue());
                List<?> rawKeys = DomainMapper.asList(bObj.get("k"));
                List<?> rawRows = DomainMapper.asList(bObj.get("r"));
                List<String> keys = new ArrayList<>(rawKeys.size());
                for (Object k : rawKeys) keys.add(String.valueOf(k));

                List<Map<String, Object>> docs = new ArrayList<>(rawRows.size());
                for (Object rowObj : rawRows) {
                    List<?> vals = DomainMapper.asList(rowObj);
                    Map<String, Object> doc = new LinkedHashMap<>();
                    for (int i = 0; i < keys.size() && i < vals.size(); i++) {
                        Object v = unwrap(vals.get(i));
                        if (v != null) {
                            doc.put(keys.get(i), v);
                        }
                    }
                    if (!doc.isEmpty()) {
                        docs.add(doc);
                    }
                }
                expandedBuckets.put(bucketName, docs);
                countsByBucket.put(bucketName, docs.size());
                totalRecords += docs.size();
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("format", "JETTRABACK_V1");
        result.put("version", root.get("v") != null ? root.get("v") : 1);
        result.put("database", root.get("db") != null ? String.valueOf(root.get("db")) : "saseip_lsema_db");
        result.put("exportedAt", root.get("ts") != null ? String.valueOf(root.get("ts")) : "");
        result.put("exportedBy", root.get("by") != null ? String.valueOf(root.get("by")) : "system");
        result.put("bucketCount", expandedBuckets.size());
        result.put("totalRecords", totalRecords);
        result.put("countsByBucket", countsByBucket);
        result.put("buckets", expandedBuckets);
        return result;
    }

    public static String encodeToBase64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    public static byte[] decodeFromBase64(String b64) {
        if (b64 == null || b64.isBlank()) {
            throw new IllegalArgumentException("El contenido del archivo .jettraback está vacío.");
        }
        String clean = b64.trim();
        int comma = clean.indexOf(',');
        if (clean.startsWith("data:") && comma > 0) {
            clean = clean.substring(comma + 1);
        }
        try {
            return Base64.getDecoder().decode(clean);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("El contenido codificado del archivo .jettraback es inválido.", e);
        }
    }

    private static Object unwrap(Object v) {
        if (v == null) return null;
        if (v instanceof JsonObject jo) {
            Map<String, Object> m = new LinkedHashMap<>();
            jo.getMap().forEach((k, val) -> m.put(String.valueOf(k), unwrap(val)));
            return m;
        }
        if (v instanceof JsonArray ja) {
            List<Object> l = new ArrayList<>();
            for (Object it : ja.getList()) l.add(unwrap(it));
            return l;
        }
        if (v instanceof Map<?, ?> map) {
            Map<String, Object> m = new LinkedHashMap<>();
            map.forEach((k, val) -> m.put(String.valueOf(k), unwrap(val)));
            return m;
        }
        if (v instanceof List<?> list) {
            List<Object> l = new ArrayList<>();
            for (Object it : list) l.add(unwrap(it));
            return l;
        }
        return v;
    }
}
