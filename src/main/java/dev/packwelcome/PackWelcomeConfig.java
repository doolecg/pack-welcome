package dev.packwelcome;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** The settings in {@code config/packwelcome.json}. A value that cannot be used is replaced by its default. */
public final class PackWelcomeConfig {
    private static final long MAX_FILE_BYTES = 256 * 1024;

    public static final int MAX_LINES = 400;
    public static final int MAX_LINE_LENGTH = 1000;
    public static final int MAX_BUTTONS = 6;
    public static final int MAX_LABEL_LENGTH = 40;
    public static final int MAX_TITLE_LENGTH = 200;
    public static final int MIN_LOGO_HEIGHT = 16;
    public static final int MAX_LOGO_HEIGHT = 256;
    /** Every real colour here is opaque, so 0 cannot be one. */
    static final int NOT_A_COLOUR = 0;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static final String IMAGE_FOLDER = "packwelcome";

    private final Draft source;
    private final List<String> problems = new ArrayList<>();
    private final boolean enabled;
    private final ShowOn showOn;
    private final String title;
    private final List<String> lines;
    private final List<LinkButton> buttons;
    private final String closeLabel;
    private final String version;
    private final boolean showEveryTime;
    private final Style style;
    private final int accentColor;
    private final Path imageFolder;
    private final String logo;
    private final int logoHeight;
    private final String background;
    private final boolean animate;
    private final String fileProblem;

    private PackWelcomeConfig(Draft file, Path imageFolder, String fileProblem) {
        source = file.copy();
        this.fileProblem = fileProblem;
        enabled = file.enabled;
        showOn = parseShowOn(file.showOn);
        title = clip(file.title == null ? "" : file.title, MAX_TITLE_LENGTH);
        lines = checkedLines(file.lines);
        buttons = checkedButtons(file.buttons);
        closeLabel = file.closeLabel == null || file.closeLabel.isBlank() ? "Continue" : clip(file.closeLabel, MAX_LABEL_LENGTH);
        version = file.version == null || file.version.isBlank() ? "1" : file.version.trim();
        showEveryTime = file.showEveryTime;
        style = parseStyle(file.style);
        accentColor = parseColour(file.accentColor);
        this.imageFolder = imageFolder;
        logo = imageName(file.logo, "logo");
        logoHeight = Math.max(MIN_LOGO_HEIGHT, Math.min(MAX_LOGO_HEIGHT, file.logoHeight));
        background = imageName(file.background, "background");
        animate = file.animate;
    }

    public boolean enabled() {
        return enabled;
    }

    public ShowOn showOn() {
        return showOn;
    }

    public String title() {
        return Colours.apply(title);
    }

    public String text() {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                text.append('\n');
            }
            text.append(Colours.apply(lines.get(i))).append(Colours.RESET);
        }
        return text.toString();
    }

    public List<LinkButton> buttons() {
        return buttons;
    }

    public String closeLabel() {
        return Colours.apply(closeLabel);
    }

    public String version() {
        return version;
    }

    public boolean showEveryTime() {
        return showEveryTime;
    }

    public Style style() {
        return style;
    }

    public int accentColor() {
        return accentColor;
    }

    public String logoName() {
        return logo;
    }

    public String backgroundName() {
        return background;
    }

    public PngFile readLogo() {
        return logo.isEmpty() ? null : PngFile.read(imageFolder, logo);
    }

    public int logoHeight() {
        return logoHeight;
    }

    public PngFile readBackground() {
        return background.isEmpty() ? null : PngFile.read(imageFolder, background);
    }

    public boolean animate() {
        return animate;
    }

    public List<String> problems() {
        return Collections.unmodifiableList(problems);
    }

    public String fileProblem() {
        return fileProblem;
    }

    public Path imageFolder() {
        return imageFolder;
    }

    public Draft draft() {
        return source.copy();
    }

    public PackWelcomeConfig withDraft(Draft draft) {
        return new PackWelcomeConfig(draft, imageFolder, null);
    }

    public List<String> imageFiles() {
        List<String> names = new ArrayList<>();
        if (!Files.isDirectory(imageFolder)) {
            return names;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(imageFolder, "*.{png,PNG}")) {
            for (Path file : files) {
                String name = file.getFileName().toString();
                if (PngFile.validName(name) && Files.isRegularFile(file)) {
                    names.add(name);
                }
            }
        } catch (IOException | RuntimeException e) {
            PackWelcome.LOGGER.warn("Could not list {}: {}", imageFolder, e.toString());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    static PackWelcomeConfig load(Path file) {
        Path images = file.resolveSibling(IMAGE_FOLDER);
        PackWelcomeConfig config;
        if (!Files.isRegularFile(file)) {
            writeDefaults(file);
            config = new PackWelcomeConfig(new Draft(), images, null);
        } else {
            String[] problem = new String[1];
            Draft draft = read(file, problem);
            if (draft == null) {
                Draft off = new Draft();
                off.enabled = false;
                config = new PackWelcomeConfig(off, images, problem[0]);
            } else {
                config = new PackWelcomeConfig(draft, images, null);
            }
        }
        for (String problem : config.problems) {
            PackWelcome.LOGGER.warn(problem);
        }
        return config;
    }

    static void save(Path file, Draft draft) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
            GSON.toJson(draft, writer);
        }
        try {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static Draft read(Path file, String[] problem) {
        try {
            if (Files.size(file) > MAX_FILE_BYTES) {
                problem[0] = file.getFileName() + " is too large to be a settings file";
                PackWelcome.LOGGER.warn("{}, the welcome screen is off", problem[0]);
                return null;
            }
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                Draft draft = GSON.fromJson(reader, Draft.class);
                if (draft == null) {
                    throw new IOException("the file is empty");
                }
                return draft;
            }
        } catch (IOException | RuntimeException e) {
            problem[0] = "Could not read " + file.getFileName() + ": " + e.getMessage();
            PackWelcome.LOGGER.warn("Could not read {}, the welcome screen is off: {}", file.getFileName(), e.toString());
            return null;
        }
    }

    private static void writeDefaults(Path file) {
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                GSON.toJson(new Draft(), writer);
            }
        } catch (IOException | RuntimeException e) {
            PackWelcome.LOGGER.warn("Could not create {}: {}", file.getFileName(), e.toString());
        }
    }

    private ShowOn parseShowOn(String text) {
        if (text != null) {
            switch (text.trim().toLowerCase(Locale.ROOT)) {
                case "title":
                    return ShowOn.TITLE;
                case "world":
                    return ShowOn.WORLD;
            }
        }
        problems.add("Ignoring \"showOn\": it has to be \"title\" or \"world\"");
        return ShowOn.TITLE;
    }

    private Style parseStyle(String text) {
        if (text != null) {
            switch (text.trim().toLowerCase(Locale.ROOT)) {
                case "modern":
                    return Style.MODERN;
                case "classic":
                    return Style.CLASSIC;
            }
        }
        problems.add("Ignoring \"style\": it has to be \"modern\" or \"classic\"");
        return Style.MODERN;
    }

    /** The opaque colour written as {@code #RRGGBB}, or {@link #NOT_A_COLOUR}. */
    public static int colourOf(String text) {
        String hex = text == null ? "" : text.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        return hex.matches("[0-9A-Fa-f]{6}") ? 0xFF000000 | Integer.parseInt(hex, 16) : NOT_A_COLOUR;
    }

    private int parseColour(String text) {
        int colour = colourOf(text);
        if (colour == NOT_A_COLOUR) {
            problems.add("Ignoring \"accentColor\": it has to look like \"#FFAA00\"");
            return 0xFFFFAA00;
        }
        return colour;
    }

    private String imageName(String text, String key) {
        String name = text == null ? "" : text.trim();
        if (name.isEmpty() || PngFile.validName(name)) {
            return name;
        }
        problems.add("Ignoring \"" + key + "\": it has to be the name of a .png file in config/" + IMAGE_FOLDER + "/, like \"logo.png\"");
        return "";
    }

    private List<String> checkedLines(List<String> lines) {
        List<String> out = new ArrayList<>();
        if (lines == null) {
            return out;
        }
        for (String line : lines) {
            if (out.size() >= MAX_LINES) {
                problems.add("Only the first " + MAX_LINES + " lines of the welcome text are shown");
                break;
            }
            out.add(line == null ? "" : clip(line, MAX_LINE_LENGTH));
        }
        return out;
    }

    private List<LinkButton> checkedButtons(List<Draft.Button> buttons) {
        List<LinkButton> out = new ArrayList<>();
        if (buttons == null) {
            return out;
        }
        int number = 0;
        for (Draft.Button button : buttons) {
            number++;
            if (button == null || button.label == null || button.label.isBlank()) {
                problems.add("Skipping button " + number + ": it has no label");
                continue;
            }
            URI url = webAddress(button.url);
            if (url == null) {
                problems.add("Skipping button \"" + button.label + "\": its url has to start with http:// or https://");
                continue;
            }
            if (out.size() >= MAX_BUTTONS) {
                problems.add("Only the first " + MAX_BUTTONS + " buttons are shown");
                break;
            }
            out.add(new LinkButton(clip(button.label, MAX_LABEL_LENGTH), url));
        }
        return out;
    }

    static URI webAddress(String text) {
        if (text == null) {
            return null;
        }
        try {
            URI uri = new URI(text.trim());
            String scheme = uri.getScheme();
            if (scheme != null && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https")) && uri.getHost() != null) {
                return uri;
            }
        } catch (Exception e) {
            // Not an address at all: handled below, the same as one that is not for the web.
        }
        return null;
    }

    private static String clip(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }

    /** The file as Gson reads and writes it. The editor changes a copy. An option missing from the file keeps the value given here. */
    public static final class Draft {
        public boolean enabled = true;
        public String showOn = "title";
        public String title = "&6&lWelcome to the pack!";
        public List<String> lines = new ArrayList<>(
            List.of(
                "This is an example. Edit &econfig/packwelcome.json&r to change it,",
                "or open the editor from the mods list.",
                "",
                "&aLines&r can use &b&& colour codes&r, like &c&&c&r for red.",
                "Long lines wrap, and long texts scroll.",
                "",
                "Change \"version\" to show this screen again after a pack update."
            )
        );
        public List<Button> buttons = new ArrayList<>(List.of(new Button("Website", "https://example.com")));
        public String closeLabel = "Continue";
        public String version = "1";
        public boolean showEveryTime = false;
        public String style = "modern";
        public String accentColor = "#FFAA00";
        public String logo = "";
        public int logoHeight = 64;
        public String background = "";
        public boolean animate = true;

        public Draft copy() {
            Draft copy = new Draft();
            copy.enabled = enabled;
            copy.showOn = showOn;
            copy.title = title;
            copy.lines = lines == null ? new ArrayList<>() : new ArrayList<>(lines);
            copy.buttons = new ArrayList<>();
            if (buttons != null) {
                for (Button button : buttons) {
                    if (button != null) {
                        copy.buttons.add(new Button(button.label, button.url));
                    }
                }
            }
            copy.closeLabel = closeLabel;
            copy.version = version;
            copy.showEveryTime = showEveryTime;
            copy.style = style;
            copy.accentColor = accentColor;
            copy.logo = logo;
            copy.logoHeight = logoHeight;
            copy.background = background;
            copy.animate = animate;
            return copy;
        }

        public boolean sameAs(Draft other) {
            return GSON.toJson(this).equals(GSON.toJson(other));
        }

        public static final class Button {
            public String label;
            public String url;

            public Button(String label, String url) {
                this.label = label;
                this.url = url;
            }
        }
    }

    public record LinkButton(String label, URI url) {
    }

    public enum ShowOn {
        TITLE,
        WORLD
    }

    public enum Style {
        MODERN,
        CLASSIC
    }
}
