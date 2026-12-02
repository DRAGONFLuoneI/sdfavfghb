package com.apex.fabric.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Saves the local look settings next to the other config files. */
public final class ClientConfigIO {
    private ClientConfigIO() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("apex-client.properties");
    }

    public static void load() {
        Path f = file();
        if (!Files.exists(f)) return;
        try (InputStream in = Files.newInputStream(f)) {
            Properties props = new Properties();
            props.load(in);
            int[] arr = ClientState.LOCAL.toArray();
            for (int i = 0; i < arr.length; i++) {
                String v = props.getProperty("c" + i);
                if (v != null) arr[i] = Integer.parseInt(v.trim());
            }
            ClientState.LOCAL.fromArray(arr);
        } catch (Exception ignored) {
            // broken file: keep defaults
        }
    }

    public static void save() {
        try (OutputStream out = Files.newOutputStream(file())) {
            Properties props = new Properties();
            int[] arr = ClientState.LOCAL.toArray();
            for (int i = 0; i < arr.length; i++) props.setProperty("c" + i, Integer.toString(arr[i]));
            props.store(out, "Apex client look settings");
        } catch (Exception ignored) {
            // read-only config dir: settings simply will not persist
        }
    }
}
