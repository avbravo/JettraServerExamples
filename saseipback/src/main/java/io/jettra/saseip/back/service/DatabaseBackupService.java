package io.jettra.saseip.back.service;

import io.jettra.json.JettraJson;
import io.jettra.saseip.back.repository.SaseipJettraRepository;
import io.jettra.saseip.back.util.DomainMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Servicio de respaldo (Backup) en directorio de disco y restauración/migración (MIGRAR)
 * de la base de datos JettraStore ({@code saseip_lsema_db}) en {@code saseipback} — RF-31.
 * <p>
 * Nomenclatura de archivo de backup: {@code <base-de-dato><fecha-hora-minutos-segundos>.json}
 * (ej. {@code saseip_lsema_db20261214142530.json}).
 */
public class DatabaseBackupService {

    private static final JettraJson JSON = new JettraJson();
    private static final DateTimeFormatter FILE_TS_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final String DEFAULT_BACKUP_DIR = "~/saseip-backups";

    private final SaseipJettraRepository repository;
    private final String database;

    public DatabaseBackupService(SaseipJettraRepository repository, String database) {
        this.repository = repository;
        this.database = (database != null && !database.isBlank()) ? database.trim() : "saseip_lsema_db";
    }

    public String getDatabase() {
        return database;
    }

    public String getDefaultDirectoryDisplay() {
        return resolveDirectory(DEFAULT_BACKUP_DIR).toAbsolutePath().normalize().toString();
    }

    /**
     * Expande {@code ~} y {@code $HOME} al directorio home del usuario actual del sistema operativo.
     */
    public Path resolveDirectory(String rawDirectory) {
        String raw = (rawDirectory == null || rawDirectory.isBlank()) ? DEFAULT_BACKUP_DIR : rawDirectory.trim();
        String userHome = System.getProperty("user.home", ".");
        if (raw.equals("~") || raw.equals("$HOME")) {
            raw = userHome;
        } else if (raw.startsWith("~/")) {
            raw = userHome + raw.substring(1);
        } else if (raw.startsWith("$HOME/")) {
            raw = userHome + raw.substring(5);
        } else if (raw.contains("$HOME")) {
            raw = raw.replace("$HOME", userHome);
        }
        return Path.of(raw).toAbsolutePath().normalize();
    }

    /**
     * Genera el nombre exacto de respaldo en formato compacto {@code .jettraback}:
     * {@code <base-de-dato><fecha-hora-minutos-segundos>.jettraback}.
     */
    public String buildBackupFileName() {
        return buildBackupFileName(ZonedDateTime.now(ZoneOffset.ofHours(-5)));
    }

    public String buildBackupFileName(ZonedDateTime timestamp) {
        String safeDb = database.replaceAll("[^A-Za-z0-9_\\-]", "_");
        return safeDb + timestamp.format(FILE_TS_FMT) + JettrabackCodec.EXTENSION;
    }

    public JettrabackCodec.EncodedBackup exportJettraback(String exportedBy) throws IOException {
        Map<String, Object> backupData = repository.exportDatabaseBackup(exportedBy);
        return JettrabackCodec.encode(backupData);
    }

    /**
     * Genera el respaldo compacto {@code .jettraback} de la base de datos y lo almacena en el directorio seleccionado
     * con la sintaxis {@code <base-de-dato><fecha-hora-minutos-segundos>.jettraback}.
     */
    public Map<String, Object> createBackupInDirectory(String targetDirectory, String exportedBy) throws IOException {
        Path dir = resolveDirectory(targetDirectory);
        if (Files.exists(dir) && !Files.isDirectory(dir)) {
            throw new IllegalArgumentException("La ruta especificada no es un directorio válido: " + dir);
        }
        Files.createDirectories(dir);

        Map<String, Object> backupData = repository.exportDatabaseBackup(exportedBy);
        JettrabackCodec.EncodedBackup encoded = JettrabackCodec.encode(backupData);
        String fileName = buildBackupFileName();
        Path filePath = dir.resolve(fileName);
        Files.write(filePath, encoded.bytes());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("format", "JETTRABACK_V1");
        result.put("extension", JettrabackCodec.EXTENSION);
        result.put("database", database);
        result.put("fileName", fileName);
        result.put("directory", dir.toString());
        result.put("fullPath", filePath.toString());
        result.put("sizeBytes", encoded.bytes().length);
        result.put("rawJsonBytes", encoded.rawJsonBytes());
        result.put("spaceSavedPercent", encoded.spaceSavedPercent());
        result.put("bucketCount", backupData.getOrDefault("bucketCount", 0));
        result.put("totalRecords", backupData.getOrDefault("totalRecords", 0));
        result.put("exportedAt", backupData.getOrDefault("exportedAt", ""));
        result.put("exportedBy", backupData.getOrDefault("exportedBy", exportedBy));
        result.put("countsByBucket", backupData.getOrDefault("countsByBucket", Map.of()));
        return result;
    }

    /**
     * Lista los archivos de respaldo ({@code .jettraback}) disponibles en el directorio indicado.
     */
    public Map<String, Object> listBackupsInDirectory(String targetDirectory) {
        Path dir = resolveDirectory(targetDirectory);
        List<Map<String, Object>> files = new ArrayList<>();
        boolean exists = Files.exists(dir) && Files.isDirectory(dir);
        if (exists) {
            try (Stream<Path> stream = Files.list(dir)) {
                List<Path> sorted = stream
                        .filter(Files::isRegularFile)
                        .filter(p -> JettrabackCodec.isJettrabackFileName(p.getFileName().toString()))
                        .sorted(Comparator.comparingLong(DatabaseBackupService::lastModifiedSafe).reversed())
                        .toList();
                for (Path p : sorted) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("fileName", p.getFileName().toString());
                    item.put("fullPath", p.toAbsolutePath().normalize().toString());
                    try {
                        item.put("sizeBytes", Files.size(p));
                        item.put("lastModified", Files.getLastModifiedTime(p).toInstant().toString());
                    } catch (IOException ignored) {
                        item.put("sizeBytes", 0L);
                        item.put("lastModified", "");
                    }
                    files.add(item);
                }
            } catch (IOException ignored) {
            }
        }
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("directory", dir.toString());
        resp.put("exists", exists);
        resp.put("count", files.size());
        resp.put("files", files);
        return resp;
    }

    /**
     * Restaura/migra la base de datos exclusivamente a partir de un archivo {@code .jettraback}
     * subido desde el disco (botón {@code MIGRAR}).
     */
    public Map<String, Object> migrateFromPayload(Map<?, ?> payload, String mode, String restoredBy) throws IOException {
        if (payload == null) {
            throw new IllegalArgumentException("Debe subir un archivo con extensión .jettraback antes de presionar MIGRAR.");
        }
        String fileName = DomainMapper.str(payload, "fileName", "").trim();
        if (!fileName.isBlank() && !JettrabackCodec.isJettrabackFileName(fileName)) {
            throw new IllegalArgumentException(
                    "Extensión no permitida ('" + fileName + "'). La restauración requiere un archivo con extensión .jettraback.");
        }
        String b64 = DomainMapper.str(payload, "backupBase64", "").trim();
        if (b64.isBlank()) {
            throw new IllegalArgumentException(
                    "Debe subir un archivo binario con extensión .jettraback (campo backupBase64 obligatorio).");
        }
        byte[] rawBytes = JettrabackCodec.decodeFromBase64(b64);
        String effectiveMode = (mode != null && !mode.isBlank())
                ? mode
                : DomainMapper.str(payload, "mode", "MERGE");
        return migrateFromBytes(rawBytes, fileName, effectiveMode, restoredBy);
    }

    public Map<String, Object> migrateFromBytes(byte[] jettrabackBytes, String fileName, String mode, String restoredBy) throws IOException {
        if (fileName != null && !fileName.isBlank() && !JettrabackCodec.isJettrabackFileName(fileName)) {
            throw new IllegalArgumentException(
                    "Extensión no permitida ('" + fileName + "'). La restauración requiere un archivo con extensión .jettraback.");
        }
        Map<String, Object> decodedBackup = JettrabackCodec.decode(jettrabackBytes);
        Map<String, Object> summary = new LinkedHashMap<>(
                repository.restoreDatabaseBackup(decodedBackup, mode, restoredBy));
        summary.put("migrated", true);
        summary.put("format", "JETTRABACK_V1");
        summary.put("sizeBytes", jettrabackBytes != null ? jettrabackBytes.length : 0);
        if (fileName != null && !fileName.isBlank()) {
            summary.put("sourceFileName", fileName.trim());
        }
        return summary;
    }

    private static long lastModifiedSafe(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (IOException e) {
            return 0L;
        }
    }
}
