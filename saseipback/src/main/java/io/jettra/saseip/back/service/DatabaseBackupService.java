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
     * Genera el nombre exacto de respaldo según RF-31:
     * {@code <base-de-dato><fecha-hora-minutos-segundos>.json}.
     */
    public String buildBackupFileName() {
        return buildBackupFileName(ZonedDateTime.now(ZoneOffset.ofHours(-5)));
    }

    public String buildBackupFileName(ZonedDateTime timestamp) {
        String safeDb = database.replaceAll("[^A-Za-z0-9_\\-]", "_");
        return safeDb + timestamp.format(FILE_TS_FMT) + ".json";
    }

    /**
     * Genera el respaldo completo de la base de datos y lo almacena en el directorio seleccionado
     * con la sintaxis {@code <base-de-dato><fecha-hora-minutos-segundos>.json}.
     */
    public Map<String, Object> createBackupInDirectory(String targetDirectory, String exportedBy) throws IOException {
        Path dir = resolveDirectory(targetDirectory);
        if (Files.exists(dir) && !Files.isDirectory(dir)) {
            throw new IllegalArgumentException("La ruta especificada no es un directorio válido: " + dir);
        }
        Files.createDirectories(dir);

        Map<String, Object> backupData = repository.exportDatabaseBackup(exportedBy);
        String fileName = buildBackupFileName();
        Path filePath = dir.resolve(fileName);
        String serialized = JSON.toJson(backupData);
        Files.writeString(filePath, serialized, StandardCharsets.UTF_8);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("database", database);
        result.put("fileName", fileName);
        result.put("directory", dir.toString());
        result.put("fullPath", filePath.toString());
        result.put("sizeBytes", Files.size(filePath));
        result.put("bucketCount", backupData.getOrDefault("bucketCount", 0));
        result.put("totalRecords", backupData.getOrDefault("totalRecords", 0));
        result.put("exportedAt", backupData.getOrDefault("exportedAt", ""));
        result.put("exportedBy", backupData.getOrDefault("exportedBy", exportedBy));
        result.put("countsByBucket", backupData.getOrDefault("countsByBucket", Map.of()));
        return result;
    }

    /**
     * Lista los archivos de backup ({@code .json}) disponibles en el directorio indicado.
     */
    public Map<String, Object> listBackupsInDirectory(String targetDirectory) {
        Path dir = resolveDirectory(targetDirectory);
        List<Map<String, Object>> files = new ArrayList<>();
        boolean exists = Files.exists(dir) && Files.isDirectory(dir);
        if (exists) {
            try (Stream<Path> stream = Files.list(dir)) {
                List<Path> sorted = stream
                        .filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".json"))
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
     * Restaura/migra la base de datos a partir del contenido JSON subido desde el disco (botón MIGRAR).
     */
    public Map<String, Object> migrateFromPayload(Map<?, ?> payload, String mode, String restoredBy) {
        if (payload == null) {
            throw new IllegalArgumentException("Debe subir un archivo de respaldo JSON válido antes de presionar MIGRAR.");
        }
        Map<?, ?> effectiveBackup = payload;
        Object rawJsonField = payload.get("backupJson");
        if (rawJsonField instanceof String jsonStr && !jsonStr.isBlank()) {
            Map<?, ?> parsed = JSON.fromJson(jsonStr, Map.class);
            if (parsed == null || parsed.isEmpty()) {
                throw new IllegalArgumentException("El contenido del archivo de respaldo JSON está vacío o es inválido.");
            }
            effectiveBackup = parsed;
        }
        String effectiveMode = (mode != null && !mode.isBlank())
                ? mode
                : DomainMapper.str(payload, "mode", "MERGE");

        Map<String, Object> summary = new LinkedHashMap<>(
                repository.restoreDatabaseBackup(effectiveBackup, effectiveMode, restoredBy));
        summary.put("migrated", true);
        if (payload.get("fileName") != null && !String.valueOf(payload.get("fileName")).isBlank()) {
            summary.put("sourceFileName", String.valueOf(payload.get("fileName")).trim());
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
