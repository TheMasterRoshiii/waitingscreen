package com.me.master.waitingscreen.util;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.Properties;

public final class NetworkLimits {
    private static final Properties VALUES = load();

    public static final int IMAGE_CHUNK_BYTES = positive("imageChunkBytes");
    public static final int MAX_IMAGE_BYTES = positive("maxImageBytes");
    public static final int MAX_MISSING_NAMES = positive("maxMissingNames");

    private NetworkLimits() {
    }

    private static Properties load() {
        Properties values = new Properties();
        try (InputStream input = Optional.ofNullable(NetworkLimits.class.getResourceAsStream("/waitingscreen.properties"))
                .orElseThrow(() -> new IOException("Missing waitingscreen.properties"))) {
            values.load(input);
            return values;
        } catch (IOException exception) {
            throw new AssertionError("Unable to load network limits", exception);
        }
    }

    private static int positive(String key) {
        String value = VALUES.getProperty(key);
        if (value == null) {
            throw new AssertionError("Missing network limit: " + key);
        }
        int parsed = Integer.parseInt(value);
        if (parsed <= 0) {
            throw new AssertionError("Network limit must be positive: " + key);
        }
        return parsed;
    }
}
