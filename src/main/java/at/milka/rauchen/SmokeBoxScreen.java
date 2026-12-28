package at.milka.rauchen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Die Schachtel: Sorte, Farbe und Extras auswählen. */
public final class SmokeBoxScreen extends Screen {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(RauchenClient.ID, "textures/gui/schachtel.png");
    private static final Identifier PARTS = Identifier.fromNamespaceAndPath(RauchenClient.ID, "textures/gui/teile.png");
    private static final int WIDTH = 226, HEIGHT = 222;
    private static final int TAB_W = 98, TAB_Y = 10;
    private static final int SLOT = 38, SLOT_GAP = 4, SLOT_Y = 48, PER_ROW = 5;
    private static final int SWATCH = 16, SWATCH_GAP = 5, SWATCH_Y = 148;
    private static final int BUTTON_W = 98, BUTTON_H = 18, BUTTON_Y = 171;
    private static final int GOLD = 0xFFE9C46A, INK = 0xFF4A2A22, CREAM = 0xFFF1E3CF;

    /** Knopf, der mit jedem Klick zum nächsten Wert schaltet. */
    private record Option(Supplier<Component> text, Consumer<Integer> change) {}

    private int left, top;
    private boolean snacks = RauchenConfig.type.isSnack();
    private List<SmokeType> types = List.of();
    private final List<Option> options = new ArrayList<>();

    public SmokeBoxScreen() {
        super(Component.translatable("rauchen.schachtel"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        refresh();
    }

    /** Stellt Sorten und Knöpfe passend zur Auswahl zusammen. */
    private void refresh() {
        types = Arrays.stream(SmokeType.values()).filter(type -> type.isSnack() == snacks).toList();
        options.clear();
        SmokeType type = RauchenConfig.type;
        if (!types.contains(type)) return;
        if (type.hasDesign()) add("rauchen.design", () -> RauchenConfig.design, value -> RauchenConfig.design = value);
        if (type == SmokeType.VAPE) add("rauchen.flavor", () -> RauchenConfig.flavor, value -> RauchenConfig.flavor = value);
        if (type.isWeed()) add("rauchen.trip", () -> RauchenConfig.trip, value -> RauchenConfig.trip = value);
        if (type.hasTricks()) add("rauchen.trick", () -> RauchenConfig.trick, value -> RauchenConfig.trick = value);
        if (type == SmokeType.JOINT) {
            options.add(new Option(() -> Component.translatable(RauchenConfig.roll ? "rauchen.drehen.an" : "rauchen.drehen.aus"), step -> RauchenConfig.roll = !RauchenConfig.roll));
        }
    }

    private <E extends Enum<E>> void add(String label, Supplier<E> value, Consumer<E> setter) {
        options.add(new Option(() -> Component.translatable(label, Look.title(value.get())), step -> {
            E[] all = value.get().getDeclaringClass().getEnumConstants();
            setter.accept(all[Math.floorMod(value.get().ordinal() + step, all.length)]);
        }));
    }

    private int tabX(int i) {
        return left + 13 + i * (TAB_W + 4);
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

    private int buttonX(int i) {
        // Ein einzelner Knopf in der Reihe steht in der Mitte.
        if (i == options.size() - 1 && i % 2 == 0) return left + (WIDTH - BUTTON_W) / 2;
        return left + 13 + i % 2 * (BUTTON_W + 4);
    }

    private int buttonY(int i) {
        return top + BUTTON_Y + i / 2 * (BUTTON_H + 3);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, top, 0f, 0f, WIDTH, HEIGHT, 256, 256);
    }

    private void button(GuiGraphicsExtractor g, Component text, int x, int y, boolean active) {
        g.blit(RenderPipelines.GUI_TEXTURED, PARTS, x, y, 0f, active ? 60f : 40f, BUTTON_W, BUTTON_H, 128, 128);
        g.text(font, text, x + (BUTTON_W - font.width(text)) / 2, y + 5, active ? 0xFFFFFFFF : CREAM);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        for (int i = 0; i < 2; i++) {
            boolean active = snacks == (i == 1);
            Component text = Component.translatable(i == 0 ? "rauchen.reiter.rauchen" : "rauchen.reiter.snacks");
            int x = tabX(i), color = active ? GOLD : inside(mouseX, mouseY, x, top + TAB_Y, TAB_W, 18) ? 0xFFFFFFFF : 0xFFC98F86;
            g.centeredText(font, text, x + TAB_W / 2, top + TAB_Y + 4, color);
            if (active) g.fill(x + 12, top + TAB_Y + 16, x + TAB_W - 12, top + TAB_Y + 18, GOLD);
        }

        Component shown = types.contains(RauchenConfig.type) ? RauchenConfig.type.title() : null;
        for (int i = 0; i < types.size(); i++) {
            int x = slotX(i), y = slotY(i);
            g.blit(RenderPipelines.GUI_TEXTURED, PARTS, x, y, 0f, 0f, SLOT, SLOT, 128, 128);
            if (inside(mouseX, mouseY, x, y, SLOT, SLOT)) {
                shown = types.get(i).title();
                g.fill(x + 2, y + 2, x + SLOT - 2, y + SLOT - 2, 0x40FFFFFF);
            }
            if (types.get(i) == RauchenConfig.type) {
                g.outline(x - 1, y - 1, SLOT + 2, SLOT + 2, GOLD);
                g.outline(x, y, SLOT, SLOT, GOLD);
            }
            g.pose().pushMatrix();
            g.pose().translate(x + 3, y + 3);
            g.pose().scale(2f, 2f);
            g.fakeItem(CigaretteRenderer.icon(types.get(i)), 0, 0);
            g.pose().popMatrix();
        }
        if (shown != null) g.text(font, shown, left + (WIDTH - font.width(shown)) / 2, top + 134, INK, false);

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
            if (inside(mouseX, mouseY, x, y, SWATCH, SWATCH)) g.fill(x, y, x + SWATCH, y + SWATCH, 0x50FFFFFF);
        }
        for (int i = 0; i < options.size(); i++) {
            button(g, options.get(i).text.get(), buttonX(i), buttonY(i), inside(mouseX, mouseY, buttonX(i), buttonY(i), BUTTON_W, BUTTON_H));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double x = event.x(), y = event.y();
        for (int i = 0; i < 2; i++) {
            if (inside(x, y, tabX(i), top + TAB_Y, TAB_W, 18)) {
                snacks = i == 1;
                refresh();
                RauchenClient.click();
                return true;
            }
        }
        for (int i = 0; i < types.size(); i++) {
            if (inside(x, y, slotX(i), slotY(i), SLOT, SLOT)) {
                // Wer die Sorte wechselt, legt die alte erst weg.
                if (types.get(i) != RauchenConfig.type) RauchenClient.STATE.finish();
                RauchenConfig.type = types.get(i);
                return changed();
            }
        }
        for (int i = 0; i < RauchenConfig.COLORS.length; i++) {
            if (inside(x, y, swatchX(i), top + SWATCH_Y, SWATCH, SWATCH)) {
                RauchenConfig.color = i;
                return changed();
            }
        }
        for (int i = 0; i < options.size(); i++) {
            if (inside(x, y, buttonX(i), buttonY(i), BUTTON_W, BUTTON_H)) {
                // Rechtsklick geht einen Wert zurück.
                options.get(i).change.accept(event.button() == 1 ? -1 : 1);
                return changed();
            }
        }
        return super.mouseClicked(event, doubled);
    }

    private boolean changed() {
        Smoker.LOCAL.borrowed = null;
        RauchenConfig.save();
        RauchenClient.click();
        refresh();
        return true;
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
