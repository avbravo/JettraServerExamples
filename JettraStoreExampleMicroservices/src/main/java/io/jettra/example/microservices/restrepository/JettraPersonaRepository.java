package io.jettra.example.microservices.restrepository;

import io.jettra.driver.JettraClient;
import io.jettra.example.microservices.model.Persona;
import io.jettra.store.core.JettraBucketSchema;
import io.jettra.store.core.JettraId;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Implementación persistente de {@link PersonaRepository} respaldada por {@link JettraClient}
 * sobre el bucket {@code Personas} en JettraStore.
 */
public class JettraPersonaRepository implements PersonaRepository {

    public static final String ENGINE = "DOCUMENT";
    public static final String BUCKET = "Personas";

    private final JettraClient client;
    private final String database;

    public JettraPersonaRepository(JettraClient client, String database) {
        this.client = client;
        this.database = database;
    }

    public void initBucketAndIndexes() {
        List<JettraBucketSchema.AttributeRule> schema = List.of(
                new JettraBucketSchema.AttributeRule("id", "String", "NOT_NULL", "Identificador único de la persona"),
                new JettraBucketSchema.AttributeRule("name", "String", "NOT_NULL", "Nombre de la persona")
        );
        client.createBucket(database, ENGINE, BUCKET, JettraBucketSchema.StructureType.DEFINED, schema);
    }

    public void seedDefaultsIfEmpty() {
        if (count() == 0) {
            save(new Persona(null, "Ana Pérez"));
            save(new Persona(null, "Carlos Gómez"));
        }
    }

    @Override
    public Persona findById(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        Map<String, Object> doc = client.findBucketRecordById(database, BUCKET, id.trim());
        return doc != null ? toRecord(doc) : null;
    }

    @Override
    public List<Persona> findAll() {
        List<Map<String, Object>> docs = client.findAllBucketRecords(database, BUCKET);
        List<Persona> result = new ArrayList<>();
        for (Map<String, Object> doc : docs) {
            if (doc != null) {
                result.add(toRecord(doc));
            }
        }
        return result;
    }

    @Override
    public Persona save(Persona persona) {
        if (persona == null) {
            throw new IllegalArgumentException("La persona no puede ser nula");
        }
        String id = (persona.id() != null && !persona.id().isBlank())
                ? persona.id().trim()
                : JettraId.generate(database, BUCKET).toHexString();
        Persona toStore = new Persona(id, persona.name());
        String storedId = client.insertBucketRecord(database, ENGINE, BUCKET, id, toMap(toStore));
        String finalId = (storedId != null && !storedId.isBlank()) ? storedId : id;
        Persona saved = findById(finalId);
        return saved != null ? saved : new Persona(finalId, persona.name());
    }

    @Override
    public Persona update(String id, Persona persona) {
        if (id == null || id.isBlank() || persona == null) {
            throw new IllegalArgumentException("ID y datos de persona son obligatorios para actualizar");
        }
        String cleanId = id.trim();
        Persona updated = new Persona(cleanId, persona.name());
        client.upsertBucketRecord(database, ENGINE, BUCKET, cleanId, toMap(updated));
        Persona reloaded = findById(cleanId);
        return reloaded != null ? reloaded : updated;
    }

    @Override
    public boolean deleteById(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        return client.deleteBucketRecord(database, ENGINE, BUCKET, id.trim());
    }

    @Override
    public List<Persona> findByCategoria(String categoria) {
        if (categoria == null || categoria.isBlank()) {
            return findAll();
        }
        String needle = categoria.trim().toLowerCase();
        return findAll().stream()
                .filter(p -> p.name() != null && p.name().toLowerCase().contains(needle))
                .toList();
    }

    @Override
    public long count() {
        return findAll().size();
    }

    private static Map<String, Object> toMap(Persona p) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", p.id());
        map.put("name", p.name());
        return map;
    }

    private static Persona toRecord(Map<String, Object> doc) {
        Object idObj = doc.get("id");
        if (idObj == null) {
            idObj = doc.get("_id");
        }
        String id = idObj != null ? String.valueOf(idObj) : null;
        String name = doc.get("name") != null ? String.valueOf(doc.get("name")) : null;
        return new Persona(id, name);
    }
}
