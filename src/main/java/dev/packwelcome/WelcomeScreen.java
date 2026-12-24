package dev.packwelcome;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.FittingMultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.network.chat.Component;

/** The welcome screen players see. The editor also draws it, scaled down, as its preview. */
public final class WelcomeScreen extends Screen {
    private static final int SIDE_MARGIN = 100;
    private static final int BUTTONS_PER_ROW = 3;
    private static final int ROW_HEIGHT = 28;
    private static final int CARD_MAX_WIDTH = 320;
    private static final int CARD_PADDING = 14;
    private static final int CARD_COLOUR = 0xD0141419;
    private static final int SHADOW_COLOUR = 0x50000000;
    private static final int BACKGROUND_DIM = 0x50000000;
    private static final long SLIDE_MILLIS = 350;
    private static final int SLIDE_DISTANCE = 14;

    private final Screen parent;
    private PackWelcomeConfig config;
    private boolean modern;
    private Component heading;
    private boolean preview;
    private boolean test;
    private final FrameLayout layout = new FrameLayout(0, 0, 0, 0);
    private StringWidget classicTitle;
    private FittingMultiLineTextWidget text;
    private final List<Button> linkButtons = new ArrayList<>();
    private Button closeButton;
    private int buttonRows;
    private boolean imagesLoaded;
    private Image logo;
    private Image background;
    private long openedAt = -1L;
    private int cardX;
    private int cardY;
    private int cardWidth;
    private int cardHeight;
    private int logoX;
    private int logoY;
    private int logoWidth;
    private int logoHeight;
    private int titleY;
    private int titleScale;
    private int dividerY;

    public WelcomeScreen(Screen parent, PackWelcomeConfig config) {
        super(Component.literal(config.title()));
        this.parent = parent;
        this.config = config;
        modern = config.style() == PackWelcomeConfig.Style.MODERN;
        heading = title;
    }

    static WelcomeScreen preview(PackWelcomeConfig config) {
        WelcomeScreen screen = new WelcomeScreen(null, config);
        screen.preview = true;
        return screen;
    }

    static WelcomeScreen test(Screen editor, PackWelcomeConfig config) {
        WelcomeScreen screen = new WelcomeScreen(editor, config);
        screen.test = true;
        return screen;
    }

    void show(PackWelcomeConfig next) {
        if (!next.logoName().equals(config.logoName())) {
            if (logo != null) {
                logo.texture().close();
                logo = null;
            }
            imagesLoaded = false;
        }
        if (!next.backgroundName().equals(config.backgroundName())) {
            if (background != null) {
                background.texture().close();
                background = null;
            }
            imagesLoaded = false;
        }
        config = next;
        modern = next.style() == PackWelcomeConfig.Style.MODERN;
        heading = Component.literal(next.title());
        rebuildWidgets();
    }

    void reloadImages() {
        freeImages();
        rebuildWidgets();
    }

    /** Where each part is drawn, back to front, for the editor to find what is under the mouse. */
    List<Region> regions() {
        List<Region> out = new ArrayList<>();
        out.add(new Region(Part.BACKGROUND, 0, 0, 0, width, height));
        if (modern) {
            out.add(new Region(Part.CARD, 0, cardX, cardY, cardWidth, cardHeight));
            if (logoHeight > 0) {
                out.add(new Region(Part.LOGO, 0, logoX, logoY, logoWidth, logoHeight));
            }
            int titleWidth = Math.max(40, font.width(heading) * titleScale);
            out.add(new Region(Part.TITLE, 0, (width - titleWidth) / 2, titleY - 2, titleWidth, font.lineHeight * titleScale + 3));
        } else if (classicTitle != null) {
            out.add(widgetRegion(Part.TITLE, 0, classicTitle));
        }
        if (text != null) {
            out.add(widgetRegion(Part.TEXT, 0, text));
        }
        for (int i = 0; i < linkButtons.size(); i++) {
            out.add(widgetRegion(Part.LINK, i, linkButtons.get(i)));
        }
        if (closeButton != null) {
            out.add(widgetRegion(Part.CLOSE, 0, closeButton));
        }
        return out;
    }

    private static Region widgetRegion(Part part, int index, AbstractWidget widget) {
        return new Region(part, index, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
    }

    @Override
    protected void init() {
        classicTitle = null;
        text = null;
        linkButtons.clear();
        closeButton = null;
        if (modern) {
            initModern();
        } else {
            initClassic();
        }
    }

    private void initClassic() {
        LinearLayout content = layout.addChild(LinearLayout.vertical().spacing(8));
        content.defaultCellSetting().alignHorizontallyCenter();
        classicTitle = content.addChild(new StringWidget(heading, font));
        text = content.addChild(
            new FittingMultiLineTextWidget(0, 0, width - SIDE_MARGIN, height - SIDE_MARGIN, Component.literal(config.text()), font)
        );
        List<PackWelcomeConfig.LinkButton> links = config.buttons();
        buttonRows = 1;
        LinearLayout row = null;
        for (int i = 0; i < links.size(); i++) {
            if (i % BUTTONS_PER_ROW == 0) {
                row = content.addChild(LinearLayout.horizontal().spacing(8));
                buttonRows++;
            }
            PackWelcomeConfig.LinkButton link = links.get(i);
            Component label = Component.literal(Colours.apply(link.label()));
            linkButtons.add(row.addChild(
                Button.builder(label, b -> ConfirmLinkScreen.confirmLinkNow(this, link.url(), true)).width(buttonWidth(label)).build()
            ));
        }
        Component close = Component.literal(config.closeLabel());
        closeButton = content.addChild(Button.builder(close, b -> onClose()).width(Math.max(150, buttonWidth(close))).build());
        layout.visitWidgets(this::addRenderableWidget);
        repositionElements();
    }

    private int buttonWidth(Component label) {
        return Math.clamp(font.width(label) + 20, 80, 150);
    }

    @Override
    protected void repositionElements() {
        if (modern) {
            rebuildWidgets();
            return;
        }
        if (text != null) {
            int room = height - 40 - 17 - buttonRows * ROW_HEIGHT;
            text.setWidth(Math.max(100, width - SIDE_MARGIN));
            text.setHeight(Math.max(30, room));
            text.minimizeHeight();
        }
        layout.arrangeElements();
        FrameLayout.centerInRectangle(layout, getRectangle());
    }

    private void initModern() {
        if (!imagesLoaded) {
            imagesLoaded = true;
            if (logo == null) {
                logo = upload(config.readLogo());
            }

            if (background == null) {
                background = upload(config.readBackground());
            }
        }

        if (openedAt < 0L) {
            openedAt = preview ? 0L : System.currentTimeMillis();
        }

        cardWidth = Math.min(width - 24, CARD_MAX_WIDTH);
        int inner = cardWidth - CARD_PADDING * 2;
        logoWidth = 0;
        logoHeight = 0;
        if (logo != null) {
            double scale = Math.min((double) inner / logo.width(), (double) Math.min(config.logoHeight(), height / 4) / logo.height());
            logoWidth = Math.max(1, (int) Math.round(logo.width() * scale));
            logoHeight = Math.max(1, (int) Math.round(logo.height() * scale));
        }

        boolean hasTitle = !heading.getString().isBlank();
        titleScale = font.width(heading) * 2 <= inner ? 2 : 1;
        int titleHeight = hasTitle ? font.lineHeight * titleScale : 0;
        List<PackWelcomeConfig.LinkButton> links = config.buttons();
        int linkRows = (links.size() + BUTTONS_PER_ROW - 1) / BUTTONS_PER_ROW;
        // Everything but the text: padding, logo, title, divider, link rows and the close button.
        int fixed = CARD_PADDING
            + (logoHeight > 0 ? logoHeight + 8 : 0)
            + (hasTitle ? titleHeight + 6 : 0)
            + 1
            + 8
            + 10
            + linkRows * 24
            + 20
            + CARD_PADDING;
        CardText body = new CardText(0, 0, inner, Math.max(30, height - 16 - fixed), Component.literal(config.text()), font);
        body.minimizeHeight();
        cardHeight = fixed + body.getHeight();
        cardX = (width - cardWidth) / 2;
        cardY = Math.max(8, (height - cardHeight) / 2);
        int y = cardY + CARD_PADDING;
        logoX = cardX + (cardWidth - logoWidth) / 2;
        logoY = y;
        if (logoHeight > 0) {
            y += logoHeight + 8;
        }

        titleY = y;
        if (hasTitle) {
            y += titleHeight + 6;
        }

        dividerY = y;
        y += 9;
        body.setPosition(cardX + CARD_PADDING, y);
        text = addRenderableWidget(body);
        y += body.getHeight() + 10;

        for (int start = 0; start < links.size(); start += BUTTONS_PER_ROW) {
            int count = Math.min(BUTTONS_PER_ROW, links.size() - start);
            int width = (inner - 6 * (count - 1)) / count;

            for (int i = 0; i < count; i++) {
                PackWelcomeConfig.LinkButton link = links.get(start + i);
                Component label = Component.literal(Colours.apply(link.label()));
                linkButtons.add(addRenderableWidget(
                    Button.builder(label, b -> ConfirmLinkScreen.confirmLinkNow(this, link.url(), true))
                        .bounds(cardX + CARD_PADDING + i * (width + 6), y, width, 20)
                        .build()
                ));
            }

            y += 24;
        }

        Component close = Component.literal(config.closeLabel());
        closeButton = addRenderableWidget(Button.builder(close, b -> onClose()).bounds(cardX + CARD_PADDING, y, inner, 20).build());
    }

    private static Image upload(PngFile png) {
        if (png == null) {
            return null;
        }
        try (NativeImage pixels = NativeImage.read(new ByteArrayInputStream(png.bytes()))) {
            return new Image(TextureResources.from2dImage(() -> "packwelcome " + png.name(), pixels), pixels.getWidth(), pixels.getHeight());
        } catch (IOException | RuntimeException e) {
            PackWelcome.LOGGER.warn("Could not load image {}: {}", png.name(), e.toString());
            return null;
        }
    }

    private static GpuSampler smooth() {
        return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        if (!modern || background == null) {
            if (preview) {
                graphics.fillGradient(0, 0, width, height, 0xFF2A3340, 0xFF14171C);
                extractMenuBackgroundTexture(graphics, MENU_BACKGROUND, 0, 0, 0.0F, 0.0F, width, height);
            } else {
                super.extractBackground(graphics);
            }
            return;
        }
        double screenRatio = (double) width / height;
        double imageRatio = (double) background.width() / background.height();
        float u0 = 0.0F;
        float u1 = 1.0F;
        float v0 = 0.0F;
        float v1 = 1.0F;
        if (imageRatio > screenRatio) {
            float keep = (float) (screenRatio / imageRatio);
            u0 = (1.0F - keep) / 2.0F;
            u1 = u0 + keep;
        } else {
            float keep = (float) (imageRatio / screenRatio);
            v0 = (1.0F - keep) / 2.0F;
            v1 = v0 + keep;
        }
        graphics.blit(background.texture().textureView(), smooth(), 0, 0, width, height, u0, u1, v0, v1);
        graphics.fill(0, 0, width, height, BACKGROUND_DIM);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (!modern) {
            super.extractRenderState(graphics);
            return;
        }

        long now = System.currentTimeMillis();
        float slide = 0.0F;
        if (config.animate() && !preview) {
            float t = Math.min(1.0F, (float) (now - openedAt) / SLIDE_MILLIS);
            float eased = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
            slide = (1.0F - eased) * SLIDE_DISTANCE;
        }

        graphics.pose().pushMatrix();
        graphics.pose().translate(0.0F, slide);
        int x0 = cardX;
        int y0 = cardY;
        int x1 = x0 + cardWidth;
        int y1 = y0 + cardHeight;
        int accent = config.accentColor();
        graphics.fill(x0 + 1, y0 + 3, x1 + 2, y1 + 3, SHADOW_COLOUR);
        graphics.fill(x0 + 1, y0, x1 - 1, y1, CARD_COLOUR);
        graphics.fill(x0, y0 + 1, x0 + 1, y1 - 1, CARD_COLOUR);
        graphics.fill(x1 - 1, y0 + 1, x1, y1 - 1, CARD_COLOUR);
        graphics.fill(x0 + 1, y0, x1 - 1, y0 + 2, accent);
        graphics.fill(x0 + 1, y1 - 1, x1 - 1, y1, withAlpha(accent, 96));
        if (logo != null) {
            float bob = config.animate() ? (float) Math.sin(now / 700.0) * 1.5F : 0.0F;
            graphics.pose().pushMatrix();
            graphics.pose().translate(0.0F, bob);
            graphics.blit(
                logo.texture().textureView(), smooth(), logoX, logoY, logoX + logoWidth, logoY + logoHeight, 0.0F, 1.0F, 0.0F, 1.0F
            );
            graphics.pose().popMatrix();
        }

        if (!heading.getString().isBlank()) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(width / 2.0F, titleY);
            graphics.pose().scale(titleScale, titleScale);
            graphics.centeredText(font, heading, 0, 0, 0xFFFFFFFF);
            graphics.pose().popMatrix();
        }

        int half = (cardWidth - CARD_PADDING * 2) / 4;
        int mid = width / 2;

        for (int dx = -half; dx < half; dx += 2) {
            int alpha = Math.round(255.0F * (1.0F - (float) Math.abs(dx + 1) / half));
            graphics.fill(mid + dx, dividerY, mid + dx + 2, dividerY + 1, withAlpha(accent, Math.max(0, alpha)));
        }

        super.extractRenderState(graphics);
        graphics.pose().popMatrix();
    }

    private static int withAlpha(int colour, int alpha) {
        return alpha << 24 | colour & 0xFFFFFF;
    }

    @Override
    public void removed() {
        freeImages();
    }

    private void freeImages() {
        if (logo != null) {
            logo.texture().close();
            logo = null;
        }
        if (background != null) {
            background.texture().close();
            background = null;
        }
        imagesLoaded = false;
    }

    @Override
    public void onClose() {
        if (preview) {
            return;
        }
        if (!test) {
            PackWelcome.get().closed();
        }
        minecraft.gui.setScreen(parent);
    }

    private static final class CardText extends FittingMultiLineTextWidget {
        CardText(int x, int y, int width, int height, Component message, Font font) {
            super(x, y, width, height, message, font);
        }

        @Override
        protected void extractBackground(GuiGraphicsExtractor graphics) {
            if (showingScrollBar()) {
                graphics.fill(getX(), getY(), getRight(), getBottom(), 0x40000000);
            }
        }
    }

    private record Image(TextureResources texture, int width, int height) {
    }

    enum Part {
        BACKGROUND,
        CARD,
        LOGO,
        TITLE,
        TEXT,
        LINK,
        CLOSE
    }

    record Region(Part part, int index, int x, int y, int width, int height) {
        boolean contains(double px, double py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }
    }
}
