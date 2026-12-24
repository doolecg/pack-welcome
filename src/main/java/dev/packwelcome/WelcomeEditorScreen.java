package dev.packwelcome;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

/**
 * The editor behind the Config button in the mods list: a live preview on the left, the settings on the right. Changes go
 * to a draft and reach the file only when it is saved.
 */
public final class WelcomeEditorScreen extends Screen {
    private static final int HEADER = 22;
    private static final int FOOTER = 28;
    private static final int GAP = 6;
    private static final int ROW = 22;
    private static final int PANEL_COLOUR = 0xA0101216;
    private static final int DIM = 0xFFA0A0A0;
    private static final int GOOD = 0xFF77DD77;
    private static final int WARN = 0xFFFFCC55;
    private static final int BAD = 0xFFFF6B6B;
    private static final int[] SWATCHES = {0xFFAA00, 0x55CCFF, 0x55FF55, 0xFF5555, 0xFF55FF, 0xAA77FF, 0xFFE455, 0xFFFFFF};
    private static final int[] CODE_COLOURS = {
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
    };
    private static final String COLOUR_CODES = "0123456789abcdef";
    private static final String[] COLOUR_NAMES = {
        "black", "dark blue", "dark green", "dark aqua", "dark red", "dark purple", "gold", "grey",
        "dark grey", "blue", "green", "aqua", "red", "light purple", "yellow", "white"
    };
    private static final String FORMAT_CODES = "lonmr";
    private static final String[] FORMAT_LETTERS = {"B", "I", "U", "S", "R"};
    private static final String[] FORMAT_NAMES = {"bold", "italic", "underline", "strikethrough", "reset: plain white again"};
    private static final int COLOUR_COUNT = 16;
    private static final int CODE_COUNT = 21;

    private final Screen parent;
    private PackWelcomeConfig base;
    private PackWelcomeConfig.Draft saved;
    private PackWelcomeConfig.Draft draft;
    private PackWelcomeConfig checked;
    private WelcomeScreen preview;
    private List<String> images = List.of();
    private Tab tab = Tab.LOOK;
    private WelcomeScreen.Part selected;
    private int selectedIndex;
    private String status = "";
    private int statusColour;
    private long statusUntil;
    private int panelX;
    private int panelWidth;
    private int previewX;
    private int previewY;
    private int previewWidth;
    private int previewHeight;
    private float previewScale;
    private int contentBottom;
    private final List<Label> labels = new ArrayList<>();
    private final List<EditBox> labelBoxes = new ArrayList<>();
    private final List<EditBox> urlBoxes = new ArrayList<>();
    private EditBox titleBox;
    private EditBox colourBox;
    private EditBox closeBox;
    private EditBox versionBox;
    private MultiLineEditBox linesBox;
    private AbstractWidget logoButton;
    private AbstractWidget backgroundButton;
    private LogoHeightSlider logoSlider;
    private Button saveButton;
    private Button revertButton;
    private GuiEventListener lastText;
    private boolean rebuildPending;
    private Runnable afterRebuild;
    private int swatchX;
    private int swatchY;
    private int codesY;

    public WelcomeEditorScreen(Screen parent) {
        super(Component.literal("Pack Welcome editor"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (base == null) {
            base = PackWelcome.get().config();
            saved = base.draft();
            draft = saved.copy();
        }

        images = base.imageFiles();
        checked = base.withDraft(draft);
        labels.clear();
        labelBoxes.clear();
        urlBoxes.clear();
        titleBox = null;
        colourBox = null;
        closeBox = null;
        versionBox = null;
        linesBox = null;
        logoButton = null;
        backgroundButton = null;
        logoSlider = null;
        panelWidth = Math.clamp(width * 2 / 5, 200, 300);
        panelX = width - panelWidth - GAP;
        contentBottom = height - FOOTER - 2;
        int frameWidth = panelX - GAP * 3;
        int frameHeight = height - HEADER - FOOTER - 44;
        previewScale = Math.min((float) frameWidth / width, (float) frameHeight / height);
        previewWidth = Math.round(width * previewScale);
        previewHeight = Math.round(height * previewScale);
        previewX = GAP + (frameWidth - previewWidth) / 2;
        previewY = HEADER + 4;
        if (preview == null) {
            preview = WelcomeScreen.preview(checked);
            preview.init(width, height);
        } else {
            preview.init(width, height);
            preview.show(checked);
        }

        int tabWidth = (panelWidth - 6) / 4;
        for (Tab each : Tab.values()) {
            Component label = each == tab
                ? Component.literal(each.label).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)
                : Component.literal(each.label);
            addRenderableWidget(
                Button.builder(label, b -> openTab(each)).bounds(panelX + each.ordinal() * (tabWidth + 2), HEADER, tabWidth, 18).build()
            );
        }

        int y = HEADER + 24;
        switch (tab) {
            case LOOK:
                initLook(y);
                break;
            case TEXT:
                initText(y);
                break;
            case BUTTONS:
                initButtons(y);
                break;
            case SHOW:
                initShow(y);
                break;
        }

        int buttonWidth = Math.min(100, (width - GAP * 2 - 12) / 4);
        int footerY = height - FOOTER + 4;
        int footerX = (width - buttonWidth * 4 - 12) / 2;
        addRenderableWidget(
            Button.builder(Component.literal("Test"), b -> test())
                .bounds(footerX, footerY, buttonWidth, 20)
                .tooltip(Tooltip.create(Component.literal("Open the welcome screen full size, as players see it.")))
                .build()
        );
        revertButton = addRenderableWidget(
            Button.builder(Component.literal("Revert"), b -> revert())
                .bounds(footerX + buttonWidth + 4, footerY, buttonWidth, 20)
                .tooltip(Tooltip.create(Component.literal("Throw away the changes since the last save.")))
                .build()
        );
        saveButton = addRenderableWidget(
            Button.builder(Component.literal("Save"), b -> save())
                .bounds(footerX + (buttonWidth + 4) * 2, footerY, buttonWidth, 20)
                .tooltip(Tooltip.create(Component.literal("Write config/packwelcome.json. Ship that file and the config/packwelcome/ folder with your pack.")))
                .build()
        );
        addRenderableWidget(
            Button.builder(Component.literal("Done"), b -> onClose()).bounds(footerX + (buttonWidth + 4) * 3, footerY, buttonWidth, 20).build()
        );
        updateFooter();
    }

    private void initLook(int y) {
        int x = panelX;
        int w = panelWidth;
        addRenderableWidget(
            CycleButton.builder(s -> Component.literal(s == PackWelcomeConfig.Style.MODERN ? "Card" : "Plain text"), checked.style())
                .withValues(PackWelcomeConfig.Style.values())
                .withTooltip(s -> Tooltip.create(Component.literal(
                    s == PackWelcomeConfig.Style.MODERN
                        ? "A card in your colour, with a logo and background picture."
                        : "Plain text over the game's own background, like a vanilla screen."
                )))
                .create(x, y, w, 20, Component.literal("Style"), (b, v) -> {
                    draft.style = v.name().toLowerCase(Locale.ROOT);
                    changed();
                    updateLookActive();
                })
        );
        y += ROW;
        labels.add(new Label("Colour", x, y + 6, 0xFFFFFFFF, 0));
        colourBox = addRenderableWidget(new EditBox(font, x + 40, y, 58, 20, Component.literal("Accent colour")));
        colourBox.setMaxLength(7);
        colourBox.setValue(nz(draft.accentColor));
        colourBox.moveCursorToStart(false);
        colourBox.setHint(Component.literal("#FFAA00"));
        colourBox.setResponder(v -> {
            draft.accentColor = v;
            tintColourBox();
            changed();
        });
        tintColourBox();
        swatchX = x + 102;
        swatchY = y + 5;
        y += ROW;
        logoButton = addRenderableWidget(imageButton(x, y, w, "Logo", draft.logo, v -> {
            draft.logo = v;
            changed();
        }));
        y += ROW;
        logoSlider = addRenderableWidget(new LogoHeightSlider(x, y, w, 20));
        y += ROW;
        backgroundButton = addRenderableWidget(imageButton(x, y, w, "Background", draft.background, v -> {
            draft.background = v;
            changed();
        }));
        y += ROW;
        addRenderableWidget(
            CycleButton.onOffBuilder(draft.animate)
                .withTooltip(v -> Tooltip.create(Component.literal("The card slides in and the logo floats a little.")))
                .create(x, y, w, 20, Component.literal("Animation"), (b, v) -> {
                    draft.animate = v;
                    changed();
                })
        );
        y += ROW;
        int half = (w - 2) / 2;
        addRenderableWidget(Button.builder(Component.literal("Open image folder"), b -> openImageFolder()).bounds(x, y, half, 20).build());
        addRenderableWidget(
            Button.builder(Component.literal("Reload images"), b -> reloadImages())
                .bounds(x + half + 2, y, w - half - 2, 20)
                .tooltip(Tooltip.create(Component.literal("Read the folder again after you add or change a picture.")))
                .build()
        );
        y += 24;
        labels.add(new Label("Or drop .png files on this window: a wide picture becomes the background, anything else the logo.", x, y, DIM, w));
        updateLookActive();
    }

    private void initText(int y) {
        int x = panelX;
        int w = panelWidth;
        labels.add(new Label("Title", x, y + 6, 0xFFFFFFFF, 0));
        titleBox = addRenderableWidget(new EditBox(font, x + 30, y, w - 30, 20, Component.literal("Title")));
        titleBox.setMaxLength(PackWelcomeConfig.MAX_TITLE_LENGTH);
        titleBox.setValue(nz(draft.title));
        titleBox.moveCursorToStart(false);
        titleBox.setHint(Component.literal("&6&lWelcome!"));
        titleBox.setResponder(v -> {
            draft.title = v;
            changed();
        });
        y += 23;
        codesY = y;
        y += 14;
        linesBox = addRenderableWidget(
            MultiLineEditBox.builder()
                .setX(x)
                .setY(y)
                .setPlaceholder(Component.literal("The welcome text. Each line here is a line on the screen."))
                .build(font, w, Math.max(40, contentBottom - y - 11), Component.literal("Welcome text"))
        );
        linesBox.setCharacterLimit(32000);
        linesBox.setValue(String.join("\n", draft.lines));
        linesBox.setValueListener(v -> {
            draft.lines = new ArrayList<>(Arrays.asList(v.split("\n", -1)));
            changed();
        });
        if (lastText == null) {
            lastText = linesBox;
        }
    }

    private void initButtons(int y) {
        int x = panelX;
        int w = panelWidth;
        int labelWidth = (w - 32) * 2 / 5;
        int urlX = x + labelWidth + 2;
        int urlWidth = w - 32 - labelWidth - 2;
        List<PackWelcomeConfig.Draft.Button> buttons = draft.buttons;

        for (int i = 0; i < buttons.size(); i++) {
            PackWelcomeConfig.Draft.Button button = buttons.get(i);
            int index = i;
            EditBox label = addRenderableWidget(new EditBox(font, x, y, labelWidth, 20, Component.literal("Button label")));
            label.setMaxLength(PackWelcomeConfig.MAX_LABEL_LENGTH);
            label.setValue(nz(button.label));
            label.moveCursorToStart(false);
            label.setHint(Component.literal("Label"));
            label.setResponder(v -> {
                button.label = v;
                changed();
            });
            labelBoxes.add(label);
            EditBox url = addRenderableWidget(new EditBox(font, urlX, y, urlWidth, 20, Component.literal("Button link")));
            url.setMaxLength(500);
            url.setValue(nz(button.url));
            url.moveCursorToStart(false);
            url.setHint(Component.literal("https://"));
            url.setResponder(v -> {
                button.url = v;
                tintUrl(url);
                changed();
            });
            tintUrl(url);
            urlBoxes.add(url);
            Button up = addRenderableWidget(
                Button.builder(Component.literal("↑"), b -> moveButtonUp(index))
                    .bounds(x + w - 30, y, 14, 20)
                    .tooltip(Tooltip.create(Component.literal("Move left")))
                    .build()
            );
            up.active = i > 0;
            addRenderableWidget(
                Button.builder(Component.literal("×"), b -> removeButton(index))
                    .bounds(x + w - 14, y, 14, 20)
                    .tooltip(Tooltip.create(Component.literal("Remove")))
                    .build()
            );
            y += ROW;
        }

        if (buttons.size() < PackWelcomeConfig.MAX_BUTTONS) {
            addRenderableWidget(Button.builder(Component.literal("+ Add a link button"), b -> addButton()).bounds(x, y, w, 20).build());
            y += ROW;
        } else {
            labels.add(new Label(PackWelcomeConfig.MAX_BUTTONS + " link buttons is the most a screen can have.", x, y + 4, DIM, 0));
            y += ROW;
        }

        y += 4;
        labels.add(new Label("Close button", x, y + 6, 0xFFFFFFFF, 0));
        closeBox = addRenderableWidget(new EditBox(font, x + 66, y, w - 66, 20, Component.literal("Close button")));
        closeBox.setMaxLength(PackWelcomeConfig.MAX_LABEL_LENGTH);
        closeBox.setValue(nz(draft.closeLabel));
        closeBox.moveCursorToStart(false);
        closeBox.setHint(Component.literal("Continue"));
        closeBox.setResponder(v -> {
            draft.closeLabel = v;
            changed();
        });
        y += 24;
        labels.add(new Label("Links open in the player's browser after the game asks them. Labels can use & colour codes.", x, y, DIM, w));
    }

    private void initShow(int y) {
        int x = panelX;
        int w = panelWidth;
        addRenderableWidget(CycleButton.onOffBuilder(draft.enabled).create(x, y, w, 20, Component.literal("Welcome screen"), (b, v) -> {
            draft.enabled = v;
            changed();
        }));
        y += ROW;
        addRenderableWidget(
            CycleButton.builder(v -> Component.literal(v == PackWelcomeConfig.ShowOn.TITLE ? "Title screen" : "Joining a world"), checked.showOn())
                .withValues(PackWelcomeConfig.ShowOn.values())
                .create(x, y, w, 20, Component.literal("Show on"), (b, v) -> {
                    draft.showOn = v == PackWelcomeConfig.ShowOn.TITLE ? "title" : "world";
                    changed();
                })
        );
        y += ROW;
        addRenderableWidget(
            CycleButton.booleanBuilder(Component.literal("Every launch"), Component.literal("Once per version"), draft.showEveryTime)
                .create(x, y, w, 20, Component.literal("Show"), (b, v) -> {
                    draft.showEveryTime = v;
                    changed();
                })
        );
        y += ROW;
        labels.add(new Label("Version", x, y + 6, 0xFFFFFFFF, 0));
        versionBox = addRenderableWidget(new EditBox(font, x + 44, y, w - 44, 20, Component.literal("Version")));
        versionBox.setMaxLength(64);
        versionBox.setValue(nz(draft.version));
        versionBox.moveCursorToStart(false);
        versionBox.setHint(Component.literal("1"));
        versionBox.setResponder(v -> {
            draft.version = v;
            changed();
        });
        y += 24;
        y += hint("Change the version with each pack update you want players to read about: everyone sees the screen once more.", x, y, w) + 4;
        addRenderableWidget(Button.builder(Component.literal("Show it again on this PC"), b -> {
            PackWelcome.get().forgetSeen();
            setStatus("This game will show the screen again next time.", GOOD);
        }).bounds(x, y, w, 20).tooltip(Tooltip.create(Component.literal("Forget that you closed it, so you can see it like a new player."))).build());
    }

    private int hint(String text, int x, int y, int width) {
        labels.add(new Label(text, x, y, DIM, width));
        return font.wordWrapHeight(FormattedText.of(text), width);
    }

    private CycleButton<String> imageButton(int x, int y, int w, String name, String current, Consumer<String> set) {
        List<String> values = new ArrayList<>();
        values.add("");
        values.addAll(images);
        String value = nz(current).trim();
        if (!values.contains(value)) {
            values.add(value);
        }
        return CycleButton.builder(v -> Component.literal(v.isEmpty() ? "None" : v), value)
            .withValues(values)
            .withTooltip(v -> Tooltip.create(Component.literal(
                images.isEmpty()
                    ? "No pictures yet: put .png files in config/packwelcome/ or drop them on this window."
                    : "Pictures from config/packwelcome/. Click to go through them, right-click to go back."
            )))
            .create(x, y, w, 20, Component.literal(name), (b, v) -> set.accept(v));
    }

    private void updateLookActive() {
        boolean card = checked.style() == PackWelcomeConfig.Style.MODERN;
        for (AbstractWidget widget : new AbstractWidget[] {logoButton, backgroundButton, logoSlider, colourBox}) {
            if (widget != null) {
                widget.active = card;
            }
        }
    }

    private void openTab(Tab next) {
        tab = next;
        rebuildSoon(null);
    }

    /** Rebuilds on the next tick, so that no widget is replaced while it is still handling its own click. */
    private void rebuildSoon(Runnable after) {
        rebuildPending = true;
        afterRebuild = after;
    }

    private void changed() {
        checked = base.withDraft(draft);
        if (preview != null) {
            preview.show(checked);
        }
        updateFooter();
    }

    private boolean dirty() {
        return !draft.sameAs(saved);
    }

    private void updateFooter() {
        boolean dirty = dirty();
        if (saveButton != null) {
            saveButton.active = dirty || base.fileProblem() != null;
            revertButton.active = dirty;
        }
    }

    private void tintColourBox() {
        int colour = PackWelcomeConfig.colourOf(colourBox.getValue());
        colourBox.setTextColor(colour == PackWelcomeConfig.NOT_A_COLOUR ? BAD : colour);
    }

    private static void tintUrl(EditBox box) {
        String value = box.getValue();
        box.setTextColor(value.isBlank() || PackWelcomeConfig.webAddress(value) != null ? 0xFFE0E0E0 : BAD);
    }

    private void addButton() {
        draft.buttons.add(new PackWelcomeConfig.Draft.Button("", "https://"));
        changed();
        rebuildSoon(() -> focus(labelBoxes.get(labelBoxes.size() - 1)));
    }

    private void removeButton(int index) {
        if (index < draft.buttons.size()) {
            draft.buttons.remove(index);
        }
        changed();
        rebuildSoon(null);
    }

    private void moveButtonUp(int index) {
        if (index < 1 || index >= draft.buttons.size()) {
            return;
        }
        PackWelcomeConfig.Draft.Button button = draft.buttons.remove(index);
        draft.buttons.add(index - 1, button);
        changed();
        rebuildSoon(null);
    }

    private void save() {
        draft.buttons.removeIf(b -> nz(b.label).isBlank() && (nz(b.url).isBlank() || nz(b.url).trim().equals("https://")));
        try {
            PackWelcome.get().save(draft.copy());
            base = PackWelcome.get().config();
            saved = draft.copy();
            setStatus("Saved config/packwelcome.json", GOOD);
        } catch (IOException | RuntimeException e) {
            PackWelcome.LOGGER.warn("Could not save the welcome screen settings: {}", e.toString());
            setStatus("Could not save: " + e.getMessage(), BAD);
        }
        changed();
        rebuildSoon(null);
    }

    private void revert() {
        draft = saved.copy();
        changed();
        rebuildSoon(null);
        setStatus("Back to the saved settings", DIM);
    }

    private void test() {
        minecraft.gui.setScreen(WelcomeScreen.test(this, checked));
    }

    private void openImageFolder() {
        Path folder = base.imageFolder();
        try {
            Files.createDirectories(folder);
            Blaze3D.openPath(folder);
        } catch (IOException | RuntimeException e) {
            setStatus("Could not open " + folder + ": " + e.getMessage(), BAD);
        }
    }

    private void reloadImages() {
        images = base.imageFiles();
        if (preview != null) {
            preview.reloadImages();
        }
        rebuildSoon(null);
        setStatus(images.size() + (images.size() == 1 ? " picture" : " pictures") + " in config/packwelcome/", DIM);
    }

    private void setStatus(String text, int colour) {
        status = text;
        statusColour = colour;
        statusUntil = System.currentTimeMillis() + 6000L;
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        Path folder = base.imageFolder();
        String added = null;
        PngFile addedPng = null;

        for (Path file : files) {
            String name = file.getFileName().toString();
            if (!name.toLowerCase(Locale.ROOT).endsWith(".png")) {
                setStatus(name + " is not a .png file", BAD);
                continue;
            }
            PngFile png = PngFile.read(file.getParent(), name);
            if (png == null) {
                setStatus(name + " can't be used: it has to be a PNG of at most 4096x4096 and 8 MB", BAD);
                continue;
            }
            try {
                Files.createDirectories(folder);
                String target = freeName(folder, safeName(name), png.bytes());
                Files.write(folder.resolve(target), png.bytes());
                added = target;
                addedPng = png;
            } catch (IOException | RuntimeException e) {
                setStatus("Could not copy " + name + ": " + e.getMessage(), BAD);
            }
        }

        if (added == null) {
            return;
        }
        boolean wide = addedPng.width() >= 960 && addedPng.width() >= addedPng.height() * 3 / 2;
        boolean asBackground = selected == WelcomeScreen.Part.BACKGROUND || selected != WelcomeScreen.Part.LOGO && wide;
        if (asBackground) {
            draft.background = added;
        } else {
            draft.logo = added;
        }

        if (checked.style() != PackWelcomeConfig.Style.MODERN) {
            draft.style = "modern";
        }

        images = base.imageFiles();
        tab = Tab.LOOK;
        changed();
        rebuildWidgets();
        setStatus("Added " + added + " as the " + (asBackground ? "background" : "logo"), GOOD);
    }

    private static String safeName(String name) {
        String stem = name.substring(0, name.length() - 4).replaceAll("[^A-Za-z0-9_.-]", "_").replace("..", "_");
        if (stem.isEmpty() || !Character.isLetterOrDigit(stem.charAt(0)) && stem.charAt(0) != '_') {
            stem = "image" + stem;
        }
        if (stem.length() > 56) {
            stem = stem.substring(0, 56);
        }
        return stem + ".png";
    }

    /** A picture that is already there under this name is reused, a different one gets a number. */
    private static String freeName(Path folder, String name, byte[] bytes) throws IOException {
        String stem = name.substring(0, name.length() - 4);
        for (int n = 1; n < 1000; n++) {
            String candidate = n == 1 ? name : stem + "-" + n + ".png";
            Path file = folder.resolve(candidate);
            if (!Files.exists(file) || Arrays.equals(Files.readAllBytes(file), bytes)) {
                return candidate;
            }
        }
        throw new IOException("too many pictures called " + name);
    }

    private boolean overPreview(double x, double y) {
        return x >= previewX && y >= previewY && x < previewX + previewWidth && y < previewY + previewHeight;
    }

    private WelcomeScreen.Region regionAt(double x, double y) {
        if (!overPreview(x, y) || preview == null) {
            return null;
        }
        double vx = (x - previewX) / previewScale;
        double vy = (y - previewY) / previewScale;
        WelcomeScreen.Region found = null;
        for (WelcomeScreen.Region region : preview.regions()) {
            // No break: regions are listed back to front, and the front one counts.
            if (region.contains(vx, vy)) {
                found = region;
            }
        }
        return found;
    }

    private static String describe(WelcomeScreen.Region region) {
        return switch (region.part()) {
            case BACKGROUND -> "Background";
            case CARD -> "Card and colour";
            case LOGO -> "Logo: scroll to resize";
            case TITLE -> "Title";
            case TEXT -> "Welcome text";
            case LINK -> "Link button " + (region.index() + 1);
            case CLOSE -> "Close button";
        };
    }

    private void select(WelcomeScreen.Region region) {
        selected = region.part();
        selectedIndex = region.index();
        Tab next = switch (region.part()) {
            case BACKGROUND, CARD, LOGO -> Tab.LOOK;
            case TITLE, TEXT -> Tab.TEXT;
            case LINK, CLOSE -> Tab.BUTTONS;
        };
        if (next != tab) {
            tab = next;
            rebuildWidgets();
        }
        GuiEventListener target = switch (region.part()) {
            case BACKGROUND -> backgroundButton;
            case CARD -> colourBox;
            case LOGO -> logoButton;
            case TITLE -> titleBox;
            case TEXT -> linesBox;
            case LINK -> {
                int index = draftIndexOfLink(region.index());
                yield index >= 0 && index < labelBoxes.size() ? labelBoxes.get(index) : null;
            }
            case CLOSE -> closeBox;
        };
        if (target != null) {
            focus(target);
        }
    }

    private void focus(GuiEventListener target) {
        setFocused(target);
        if (target instanceof EditBox || target instanceof MultiLineEditBox) {
            lastText = target;
        }
    }

    /** The draft can hold buttons that are not shown because they are not finished yet, so the two indexes differ. */
    private int draftIndexOfLink(int shown) {
        int count = 0;
        for (int i = 0; i < draft.buttons.size(); i++) {
            PackWelcomeConfig.Draft.Button b = draft.buttons.get(i);
            if (b != null && !nz(b.label).isBlank() && PackWelcomeConfig.webAddress(b.url) != null) {
                if (count == shown) {
                    return i;
                }
                count++;
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            WelcomeScreen.Region region = regionAt(event.x(), event.y());
            if (region != null) {
                select(region);
                AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
                return true;
            }
            if (tab == Tab.LOOK && colourBox != null && colourBox.active) {
                int swatch = swatchAt(event.x(), event.y());
                if (swatch >= 0) {
                    colourBox.setValue(String.format("#%06X", SWATCHES[swatch]));
                    AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
                    return true;
                }
            }
            if (tab == Tab.TEXT) {
                int code = codeAt(event.x(), event.y());
                if (code >= 0) {
                    insertCode(code < COLOUR_COUNT ? COLOUR_CODES.charAt(code) : FORMAT_CODES.charAt(code - COLOUR_COUNT));
                    AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        WelcomeScreen.Region region = regionAt(x, y);
        if (region != null && region.part() == WelcomeScreen.Part.LOGO && checked.logoName().length() > 0) {
            int next = Math.clamp(draft.logoHeight + (scrollY > 0.0 ? 8 : -8), PackWelcomeConfig.MIN_LOGO_HEIGHT, PackWelcomeConfig.MAX_LOGO_HEIGHT);
            draft.logoHeight = next;
            if (logoSlider != null) {
                logoSlider.show(next);
            }
            changed();
            return true;
        }
        if (region != null && region.part() == WelcomeScreen.Part.TEXT) {
            return preview.mouseScrolled((x - previewX) / previewScale, (y - previewY) / previewScale, scrollX, scrollY);
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.hasControlDownWithQuirk() && event.key() == InputConstants.KEY_S) {
            save();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void tick() {
        if (rebuildPending) {
            rebuildPending = false;
            rebuildWidgets();
            Runnable after = afterRebuild;
            afterRebuild = null;
            if (after != null) {
                after.run();
            }
        }
        GuiEventListener focused = getFocused();
        if (focused instanceof MultiLineEditBox || focused == titleBox || focused == closeBox || labelBoxes.contains(focused)) {
            lastText = focused;
        }
    }

    private int swatchAt(double x, double y) {
        if (y < swatchY || y >= swatchY + 10) {
            return -1;
        }
        for (int i = 0; i < SWATCHES.length; i++) {
            int sx = swatchX + i * 12;
            if (x >= sx && x < sx + 10 && sx + 10 <= panelX + panelWidth) {
                return i;
            }
        }
        return -1;
    }

    private int codeWidth() {
        return Math.max(8, (panelWidth + 1) / CODE_COUNT);
    }

    private int codeAt(double x, double y) {
        if (y < codesY || y >= codesY + 11 || x < panelX) {
            return -1;
        }
        int index = (int) ((x - panelX) / codeWidth());
        return index < CODE_COUNT ? index : -1;
    }

    private void insertCode(char code) {
        GuiEventListener target = lastText != null && children().contains(lastText) ? lastText : linesBox;
        if (target == null) {
            return;
        }
        setFocused(target);
        if (target instanceof EditBox box) {
            box.insertText("&" + code);
        } else if (target instanceof MultiLineEditBox box) {
            box.charTyped(new CharacterEvent('&'));
            box.charTyped(new CharacterEvent(code));
        }
    }

    @Override
    public void onClose() {
        if (!dirty()) {
            close();
            return;
        }
        minecraft.gui.setScreen(
            new ConfirmScreen(
                save -> {
                    if (save) {
                        save();
                        if (dirty()) {
                            minecraft.gui.setScreen(this);
                            return;
                        }
                    }
                    close();
                },
                Component.literal("Save the welcome screen?"),
                Component.literal("You have changes that are not saved yet."),
                Component.literal("Save"),
                Component.literal("Discard")
            )
        );
    }

    private void close() {
        if (preview != null) {
            preview.removed();
        }
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed() {
        if (preview != null) {
            preview.removed();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        int accent = checked.accentColor();
        graphics.fill(panelX - 4, HEADER - 3, panelX + panelWidth + 4, height - FOOTER, PANEL_COLOUR);
        graphics.text(font, title, GAP, 7, 0xFFFFFFFF);
        int after = GAP + font.width(title) + 10;
        if (System.currentTimeMillis() < statusUntil) {
            graphics.text(font, status, after, 7, statusColour);
        } else if (dirty()) {
            graphics.text(font, "● Not saved", after, 7, WARN);
        }

        String file = "config/packwelcome.json";
        graphics.text(font, file, width - GAP - font.width(file), 7, 0xFF707070);
        int x0 = previewX;
        int y0 = previewY;
        int x1 = x0 + previewWidth;
        int y1 = y0 + previewHeight;
        graphics.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF000000);
        graphics.outline(x0 - 2, y0 - 2, previewWidth + 4, previewHeight + 4, 0xFF3A3D44);
        graphics.enableScissor(x0, y0, x1, y1);
        graphics.pose().pushMatrix();
        graphics.pose().translate(x0, y0);
        graphics.pose().scale(previewScale, previewScale);
        graphics.extractWithoutMouse(() -> {
            preview.extractBackground(graphics);
            preview.extractRenderState(graphics);
        });
        graphics.pose().popMatrix();
        graphics.disableScissor();
        WelcomeScreen.Region hovered = regionAt(mouseX, mouseY);

        for (WelcomeScreen.Region region : preview.regions()) {
            if (region.part() == selected && region.index() == selectedIndex && region.part() != WelcomeScreen.Part.BACKGROUND) {
                outlineRegion(graphics, region, 0xFFFFE455);
            }
        }

        if (hovered != null) {
            outlineRegion(graphics, hovered, 0xC0FFFFFF);
            tooltip(graphics, describe(hovered), mouseX, mouseY);
        }

        drawProblems(graphics, y1 + GAP);

        for (Label label : labels) {
            if (label.wrap() > 0) {
                graphics.textWithWordWrap(font, FormattedText.of(label.text()), label.x(), label.y(), label.wrap(), label.colour());
            } else {
                graphics.text(font, label.text(), label.x(), label.y(), label.colour());
            }
        }

        super.extractRenderState(graphics);
        int tabWidth = (panelWidth - 6) / 4;
        int tabX = panelX + tab.ordinal() * (tabWidth + 2);
        graphics.fill(tabX + 2, HEADER + 18, tabX + tabWidth - 2, HEADER + 20, accent);
        if (tab == Tab.LOOK && colourBox != null) {
            drawSwatches(graphics, mouseX, mouseY);
        }

        if (tab == Tab.TEXT) {
            drawCodes(graphics, mouseX, mouseY);
        }
    }

    private void outlineRegion(GuiGraphicsExtractor graphics, WelcomeScreen.Region region, int colour) {
        int x = previewX + Math.round(region.x() * previewScale) - 1;
        int y = previewY + Math.round(region.y() * previewScale) - 1;
        int w = Math.max(2, Math.round(region.width() * previewScale)) + 2;
        int h = Math.max(2, Math.round(region.height() * previewScale)) + 2;
        int right = Math.min(x + w, previewX + previewWidth);
        int bottom = Math.min(y + h, previewY + previewHeight);
        graphics.outline(Math.max(x, previewX), Math.max(y, previewY), right - Math.max(x, previewX), bottom - Math.max(y, previewY), colour);
    }

    private void drawProblems(GuiGraphicsExtractor graphics, int y) {
        int x = GAP;
        int width = Math.max(80, panelX - GAP * 3);
        int bottom = height - FOOTER - 2;
        List<String> lines = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        if (base.fileProblem() != null) {
            lines.add(base.fileProblem() + ". Saving replaces the file.");
            colours.add(BAD);
        }

        for (String problem : checked.problems()) {
            lines.add(problem);
            colours.add(WARN);
        }

        for (String[] image : new String[][] {{"Logo", checked.logoName()}, {"Background", checked.backgroundName()}}) {
            if (!image[1].isEmpty() && !images.contains(image[1])) {
                lines.add(image[0] + " " + image[1] + " is not in config/packwelcome/");
                colours.add(WARN);
            }
        }

        if (lines.isEmpty()) {
            lines.add("✔ Ready. Click any part of the screen to edit it.");
            colours.add(GOOD);
        }

        lines.add("Scroll over the logo to resize it. Test shows the screen full size. Ctrl+S saves.");
        colours.add(DIM);

        for (int i = 0; i < lines.size(); i++) {
            String text = (colours.get(i) == WARN || colours.get(i) == BAD ? "⚠ " : "") + lines.get(i);
            int height = font.wordWrapHeight(FormattedText.of(text), width);
            if (y + height > bottom) {
                break;
            }

            graphics.textWithWordWrap(font, FormattedText.of(text), x, y, width, colours.get(i));
            y += height + 2;
        }
    }

    private void drawSwatches(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int current = checked.accentColor() & 0xFFFFFF;
        int hovered = colourBox.active ? swatchAt(mouseX, mouseY) : -1;
        for (int i = 0; i < SWATCHES.length; i++) {
            int sx = swatchX + i * 12;
            if (sx + 10 > panelX + panelWidth) {
                break;
            }
            int border = SWATCHES[i] == current ? 0xFFFFFFFF : i == hovered ? DIM : 0xFF000000;
            graphics.fill(sx - 1, swatchY - 1, sx + 11, swatchY + 11, border);
            graphics.fill(sx, swatchY, sx + 10, swatchY + 10, 0xFF000000 | SWATCHES[i]);
        }
        if (hovered >= 0) {
            tooltip(graphics, String.format("#%06X", SWATCHES[hovered]), mouseX, mouseY);
        }
    }

    private void drawCodes(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int w = codeWidth();
        int hovered = codeAt(mouseX, mouseY);
        for (int i = 0; i < CODE_COUNT; i++) {
            int cx = panelX + i * w;
            int border = i == hovered ? 0xFFFFFFFF : 0xFF000000;
            graphics.fill(cx, codesY, cx + w - 1, codesY + 11, border);
            if (i < COLOUR_COUNT) {
                graphics.fill(cx + 1, codesY + 1, cx + w - 2, codesY + 10, 0xFF000000 | CODE_COLOURS[i]);
            } else {
                graphics.fill(cx + 1, codesY + 1, cx + w - 2, codesY + 10, 0xFF2A2D33);
                Component letter = Component.literal(FORMAT_LETTERS[i - COLOUR_COUNT]).withStyle(ChatFormatting.getByCode(FORMAT_CODES.charAt(i - COLOUR_COUNT)));
                graphics.centeredText(font, letter, cx + w / 2, codesY + 2, 0xFFFFFFFF);
            }
        }
        if (hovered >= 0) {
            String tip = hovered < COLOUR_COUNT
                ? "&" + COLOUR_CODES.charAt(hovered) + "  " + COLOUR_NAMES[hovered]
                : "&" + FORMAT_CODES.charAt(hovered - COLOUR_COUNT) + "  " + FORMAT_NAMES[hovered - COLOUR_COUNT];
            tooltip(graphics, tip + "\nClick to put it at the cursor. Type && for a plain &.", mouseX, mouseY);
        }
    }

    private void tooltip(GuiGraphicsExtractor graphics, String text, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        for (String line : text.split("\n")) {
            lines.add(Component.literal(line));
        }
        graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }

    private static String nz(String text) {
        return text == null ? "" : text;
    }

    private record Label(String text, int x, int y, int colour, int wrap) {
    }

    private final class LogoHeightSlider extends AbstractSliderButton {
        private static final int MIN = PackWelcomeConfig.MIN_LOGO_HEIGHT;
        private static final int MAX = PackWelcomeConfig.MAX_LOGO_HEIGHT;

        LogoHeightSlider(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(), toValue(draft.logoHeight));
            updateMessage();
            setTooltip(Tooltip.create(Component.literal("Tallest the logo is drawn. Small windows shrink it further. You can also scroll over the logo.")));
        }

        private static double toValue(int pixels) {
            return (Math.clamp(pixels, MIN, MAX) - MIN) / (double) (MAX - MIN);
        }

        private int pixels() {
            return MIN + (int) Math.round(value * (MAX - MIN) / 4.0) * 4;
        }

        void show(int pixels) {
            value = toValue(pixels);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal("Logo height: " + pixels()));
        }

        @Override
        protected void applyValue() {
            draft.logoHeight = pixels();
            changed();
        }
    }

    private enum Tab {
        LOOK("Look"),
        TEXT("Text"),
        BUTTONS("Buttons"),
        SHOW("When");

        final String label;

        Tab(String label) {
            this.label = label;
        }
    }
}
