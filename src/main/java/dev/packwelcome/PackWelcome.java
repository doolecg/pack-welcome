package dev.packwelcome;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PackWelcome {
    public static final String MOD_ID = "packwelcome";
    public static final Logger LOGGER = LoggerFactory.getLogger("Pack Welcome");

    private static PackWelcome instance;

    private final Path seenFile;
    private final Path configFile;
    private PackWelcomeConfig config;
    private String seenVersion;
    private boolean shownThisLaunch;

    private PackWelcome() {
        Path configDir = Minecraft.getInstance().gameDirectory.toPath().resolve("config");
        seenFile = configDir.resolve("packwelcome-seen.json");
        configFile = configDir.resolve("packwelcome.json");
        config = PackWelcomeConfig.load(configFile);
        seenVersion = readSeen(seenFile);
    }

    public static PackWelcome get() {
        if (instance == null) {
            instance = new PackWelcome();
        }
        return instance;
    }

    public PackWelcomeConfig config() {
        return config;
    }

    public Path configFile() {
        return configFile;
    }

    public void save(PackWelcomeConfig.Draft draft) throws IOException {
        PackWelcomeConfig.save(configFile, draft);
        config = PackWelcomeConfig.load(configFile);
    }

    public void forgetSeen() {
        seenVersion = null;
        try {
            Files.deleteIfExists(seenFile);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not delete {}: {}", seenFile.getFileName(), e.toString());
        }
    }

    /** Whether the screen has to open now. It opens at most once per launch, even with {@code showEveryTime}. */
    public boolean due(PackWelcomeConfig.ShowOn where) {
        if (shownThisLaunch || !config.enabled() || config.showOn() != where) {
            return false;
        }
        return config.showEveryTime() || !config.version().equals(seenVersion);
    }

    public void opened() {
        shownThisLaunch = true;
    }

    public void closed() {
        String version = config.version();
        if (version.equals(seenVersion)) {
            return;
        }
        seenVersion = version;
        try {
            Files.createDirectories(seenFile.getParent());
            JsonObject json = new JsonObject();
            json.addProperty("seenVersion", version);
            try (Writer writer = Files.newBufferedWriter(seenFile, StandardCharsets.UTF_8)) {
                new Gson().toJson(json, writer);
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not save {}: {}", seenFile.getFileName(), e.toString());
        }
    }

    private static String readSeen(Path file) {
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject json = new Gson().fromJson(reader, JsonObject.class);
            if (json != null && json.has("seenVersion") && json.get("seenVersion").isJsonPrimitive()) {
                return json.get("seenVersion").getAsString();
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not read {}, the welcome screen will show again: {}", file.getFileName(), e.toString());
        }
        return null;
    }
}
