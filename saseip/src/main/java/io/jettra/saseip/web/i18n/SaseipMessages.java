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
        try (InputStream in = SaseipMessages.class.getResourceAsStream(DEFAULT_RESOURCE)) {
            if (in != null) {
                try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    props.load(reader);
                }
            }
        } catch (IOException ignored) {
        }
        String externalPath = System.getProperty("saseip.messages.file");
        if (externalPath != null && !externalPath.isBlank()) {
            Path p = Path.of(externalPath.trim());
            if (Files.isRegularFile(p)) {
                try (InputStream in = Files.newInputStream(p);
                     InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    props.load(reader);
                } catch (IOException ignored) {
                }
            }
        }
        return props;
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
