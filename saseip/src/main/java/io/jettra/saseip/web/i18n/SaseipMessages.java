package io.jettra.saseip.web.i18n;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.Properties;

/**
 * Cargador centralizado de etiquetas y mensajes desde {@code message.properties} (UTF-8)
 * para todas las vistas {@code *FluxView} del proyecto {@code saseip}.
 * <p>
 * Permite opcionalmente sobrescribir el archivo de propiedades mediante la propiedad del sistema
 * {@code -Dsaseip.messages.file=/ruta/message.properties}.
 */
public final class SaseipMessages {

    private static final String DEFAULT_RESOURCE = "/message.properties";
    private static final Properties MESSAGES = loadMessages();

    private SaseipMessages() {
    }

    private static Properties loadMessages() {
        Properties props = new Properties();
        InputStream in = SaseipMessages.class.getResourceAsStream(DEFAULT_RESOURCE);
        if (in == null) {
            ClassLoader cl = Thread.currentThread().getContextClassLoader();
            if (cl != null) {
                in = cl.getResourceAsStream("message.properties");
            }
        }
        if (in != null) {
            try (InputStream stream = in;
                 InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                props.load(reader);
            } catch (IOException ignored) {
            }
        }
        String externalPath = System.getProperty("saseip.messages.file");
        if (externalPath != null && !externalPath.isBlank()) {
            Path p = Path.of(externalPath.trim());
            if (Files.isRegularFile(p)) {
                try (InputStream ext = Files.newInputStream(p);
                     InputStreamReader reader = new InputStreamReader(ext, StandardCharsets.UTF_8)) {
                    props.load(reader);
                } catch (IOException ignored) {
                }
            }
        }
        // Defensa contra doble codificación UTF-8 -> ISO-8859-1 (ej. \u00f0\u009f... o \u00c3\u00b3)
        Properties normalized = new Properties();
        for (String name : props.stringPropertyNames()) {
            normalized.setProperty(name, repairMojibake(props.getProperty(name)));
        }
        return normalized;
    }

    static String repairMojibake(String value) {
        if (value == null || value.isEmpty()) return value;
        boolean hasMojibakeMarker = value.indexOf('\u00C3') >= 0
                || value.indexOf('\u00C2') >= 0
                || value.indexOf('\u00E2') >= 0
                || value.indexOf('\u00F0') >= 0;
        if (!hasMojibakeMarker) {
            return value;
        }
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) > 0xFF) {
                return value;
            }
        }
        byte[] latin1Bytes = value.getBytes(StandardCharsets.ISO_8859_1);
        String decoded = new String(latin1Bytes, StandardCharsets.UTF_8);
        return decoded.indexOf('\uFFFD') >= 0 ? value : decoded;
    }

    /**
     * Obtiene la etiqueta asociada a {@code key} desde {@code message.properties}.
     * Si la clave no existe, retorna la propia clave para diagnóstico inmediato.
     */
    public static String get(String key) {
        if (key == null) return "";
        return MESSAGES.getProperty(key, key);
    }

    /**
     * Obtiene y formatea una etiqueta parametrizada ({@code {0}}, {@code {1}}, ...) desde {@code message.properties}.
     */
    public static String format(String key, Object... args) {
        String pattern = get(key);
        if (args == null || args.length == 0) {
            return pattern;
        }
        return MessageFormat.format(pattern, args);
    }

    public static boolean containsKey(String key) {
        return key != null && MESSAGES.containsKey(key);
    }
}
