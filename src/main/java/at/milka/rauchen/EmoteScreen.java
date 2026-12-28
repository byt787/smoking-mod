package at.milka.rauchen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Auswahlrad für Emotes: anklicken oder Taste 1 bis 8. Mausrad, Pfeiltasten und die Pfeile in der Mitte blättern. */
public final class EmoteScreen extends Screen {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(RauchenClient.ID, "textures/gui/emote.png");
    private static final int W = 78, H = 26;
    private static final int GOLD = 0xFFE9C46A, LIGHT = 0xFFF1E3CF, DARK = 0xFF8A7F74;
    /** Abstand der Pfeile von der Mitte und wie weit daneben ein Klick noch zählt. */
    private static final int ARROW = 54, ARROW_SIZE = 11;

    /** Bleibt beim nächsten Öffnen auf derselben Seite. */
    private static int page;

    public EmoteScreen() {
        super(Component.translatable("rauchen.emotes"));
    }

    private static Emote[] emotes() {
        return Emote.PAGES[page];
    }

    private int x(int i) {
        return width / 2 + (int) Math.round(Math.sin(i * Math.PI / 4) * 112) - W / 2;
    }

    private int y(int i) {
        return height / 2 - (int) Math.round(Math.cos(i * Math.PI / 4) * 76) - H / 2;
    }

    private int at(double mx, double my) {
        for (int i = 0; i < emotes().length; i++) {
            if (mx >= x(i) && mx < x(i) + W && my >= y(i) && my < y(i) + H) return i;
        }
        return -1;
    }

    /** -1 für den linken Pfeil, 1 für den rechten, sonst 0. */
    private int arrowAt(double mx, double my) {
        if (Math.abs(my - height / 2.0) > ARROW_SIZE) return 0;
        if (Math.abs(mx - width / 2.0 + ARROW) <= ARROW_SIZE) return -1;
        return Math.abs(mx - width / 2.0 - ARROW) <= ARROW_SIZE ? 1 : 0;
    }

    private void turn(int by) {
        page = Math.floorMod(page + by, Emote.PAGES.length);
        RauchenClient.click();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, width, height, 0x60000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int cx = width / 2, cy = height / 2, arrow = arrowAt(mouseX, mouseY);
        g.centeredText(font, Component.translatable("rauchen.emotes.seite." + page), cx, cy - 4, GOLD);
        g.centeredText(font, "<", cx - ARROW, cy - 4, arrow < 0 ? 0xFFFFFFFF : LIGHT);
        g.centeredText(font, ">", cx + ARROW, cy - 4, arrow > 0 ? 0xFFFFFFFF : LIGHT);
        for (int i = 0; i < Emote.PAGES.length; i++) {
            int dot = cx - Emote.PAGES.length * 4 + i * 8 + 2;
            g.fill(dot, cy + 10, dot + 4, cy + 14, i == page ? GOLD : DARK);
        }
        int hovered = at(mouseX, mouseY);
        for (int i = 0; i < emotes().length; i++) {
            boolean active = i == hovered;
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x(i), y(i), 0f, active ? H : 0f, W, H, 128, 64);
            g.text(font, Integer.toString(i + 1), x(i) + 6, y(i) + 9, GOLD);
            g.text(font, emotes()[i].title(), x(i) + 16, y(i) + 9, active ? 0xFFFFFFFF : LIGHT);
        }
    }

    private void play(int i) {
        onClose();
        RauchenClient.click();
        RauchenClient.playEmote(emotes()[i]);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        int i = at(event.x(), event.y()), arrow = arrowAt(event.x(), event.y());
        if (i >= 0) play(i);
        else if (arrow != 0) turn(arrow);
        else return super.mouseClicked(event, doubled);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY == 0) return super.mouseScrolled(x, y, scrollX, scrollY);
        turn(scrollY < 0 ? 1 : -1);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int i = event.key() - '1';
        if (i >= 0 && i < emotes().length) {
            play(i);
            return true;
        }
        if (event.key() == InputConstants.KEY_RIGHT || event.key() == InputConstants.KEY_LEFT) {
            turn(event.key() == InputConstants.KEY_RIGHT ? 1 : -1);
            return true;
        }
        if (RauchenClient.emoteKey.matches(event)) {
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
