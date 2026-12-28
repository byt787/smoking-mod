package at.milka.rauchen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Die Schachtel: Sorte und Farbe auswählen. */
public final class SmokeBoxScreen extends Screen {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(RauchenClient.ID, "textures/gui/schachtel.png");
    private static final int WIDTH = 226, HEIGHT = 208;
    private static final int SLOT = 38, SLOT_GAP = 4, SLOT_Y = 48, PER_ROW = 5;
    private static final int SWATCH = 16, SWATCH_GAP = 5, SWATCH_Y = 164;
    private static final int GOLD = 0xFFE9C46A, INK = 0xFF4A2A22;

    private int left, top;

    public SmokeBoxScreen() {
        super(Component.translatable("rauchen.schachtel"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
    }

    private int slotX(int i) {
        return left + (WIDTH - PER_ROW * SLOT - (PER_ROW - 1) * SLOT_GAP) / 2 + i % PER_ROW * (SLOT + SLOT_GAP);
    }

    private int slotY(int i) {
        return top + SLOT_Y + i / PER_ROW * (SLOT + SLOT_GAP);
    }

    private int swatchX(int i) {
        int count = RauchenConfig.COLORS.length;
        return left + (WIDTH - count * SWATCH - (count - 1) * SWATCH_GAP) / 2 + i * (SWATCH + SWATCH_GAP);
    }

    private static boolean inside(double mx, double my, int x, int y, int size) {
        return mx >= x && mx < x + size && my >= y && my < y + size;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, top, 0f, 0f, WIDTH, HEIGHT, 256, 256);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.centeredText(font, title, left + WIDTH / 2, top + 14, GOLD);

        SmokeType shown = RauchenConfig.type;
        SmokeType[] types = SmokeType.values();
        for (int i = 0; i < types.length; i++) {
            int x = slotX(i), y = slotY(i);
            boolean hovered = inside(mouseX, mouseY, x, y, SLOT);
            if (hovered) shown = types[i];
            if (hovered) g.fill(x + 2, y + 2, x + SLOT - 2, y + SLOT - 2, 0x40FFFFFF);
            if (types[i] == RauchenConfig.type) {
                g.outline(x - 1, y - 1, SLOT + 2, SLOT + 2, GOLD);
                g.outline(x, y, SLOT, SLOT, GOLD);
            }
            g.pose().pushMatrix();
            g.pose().translate(x + 3, y + 3);
            g.pose().scale(2f, 2f);
            g.fakeItem(CigaretteRenderer.icon(types[i]), 0, 0);
            g.pose().popMatrix();
        }
        centered(g, shown.title(), top + 134);
        centered(g, Component.translatable("rauchen.farbe"), top + 151);

        for (int i = 0; i < RauchenConfig.COLORS.length; i++) {
            int x = swatchX(i), y = top + SWATCH_Y;
            boolean selected = i == RauchenConfig.color;
            g.fill(x - 1, y - 1, x + SWATCH + 1, y + SWATCH + 1, selected ? GOLD : INK);
            if (i == RauchenConfig.RAINBOW) {
                for (int c = 0; c < SWATCH; c++) {
                    g.fill(x + c, y, x + c + 1, y + SWATCH, 0xFF000000 | RauchenConfig.rainbow(c / (SWATCH * 0.012f)));
                }
            } else {
                g.fill(x, y, x + SWATCH, y + SWATCH, 0xFF000000 | RauchenConfig.COLORS[i]);
                g.fill(x, y, x + SWATCH, y + 2, 0x50FFFFFF);
                g.fill(x, y + SWATCH - 2, x + SWATCH, y + SWATCH, 0x30000000);
            }
            if (inside(mouseX, mouseY, x, y, SWATCH)) g.fill(x, y, x + SWATCH, y + SWATCH, 0x50FFFFFF);
        }
    }

    private void centered(GuiGraphicsExtractor g, Component text, int y) {
        g.text(font, text, left + (WIDTH - font.width(text)) / 2, y, INK, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        SmokeType[] types = SmokeType.values();
        for (int i = 0; i < types.length; i++) {
            if (inside(event.x(), event.y(), slotX(i), slotY(i), SLOT)) {
                select(types[i], RauchenConfig.color);
                return true;
            }
        }
        for (int i = 0; i < RauchenConfig.COLORS.length; i++) {
            if (inside(event.x(), event.y(), swatchX(i), top + SWATCH_Y, SWATCH)) {
                select(RauchenConfig.type, i);
                return true;
            }
        }
        return super.mouseClicked(event, doubled);
    }

    private static void select(SmokeType type, int color) {
        // Wer die Sorte wechselt, legt die alte erst weg.
        if (type != RauchenConfig.type) RauchenClient.STATE.finish();
        RauchenConfig.type = type;
        RauchenConfig.color = color;
        RauchenConfig.save();
        RauchenClient.click();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (RauchenClient.boxKey.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
