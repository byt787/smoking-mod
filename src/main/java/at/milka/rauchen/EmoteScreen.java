package at.milka.rauchen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Auswahlrad für Emotes: anklicken oder Taste 1 bis 8. */
public final class EmoteScreen extends Screen {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(RauchenClient.ID, "textures/gui/emote.png");
    private static final int W = 78, H = 26;
    private static final int GOLD = 0xFFE9C46A;

    public EmoteScreen() {
        super(Component.translatable("rauchen.emotes"));
    }

    private int x(int i) {
        return width / 2 + (int) Math.round(Math.sin(i * Math.PI / 4) * 112) - W / 2;
    }

    private int y(int i) {
        return height / 2 - (int) Math.round(Math.cos(i * Math.PI / 4) * 76) - H / 2;
    }

    private int at(double mx, double my) {
        for (int i = 0; i < Emote.values().length; i++) {
            if (mx >= x(i) && mx < x(i) + W && my >= y(i) && my < y(i) + H) return i;
        }
        return -1;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, width, height, 0x60000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.centeredText(font, title, width / 2, height / 2 - 4, GOLD);
        int hovered = at(mouseX, mouseY);
        for (int i = 0; i < Emote.values().length; i++) {
            boolean active = i == hovered;
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x(i), y(i), 0f, active ? H : 0f, W, H, 128, 64);
            g.text(font, Integer.toString(i + 1), x(i) + 6, y(i) + 9, GOLD);
            g.text(font, Emote.values()[i].title(), x(i) + 16, y(i) + 9, active ? 0xFFFFFFFF : 0xFFF1E3CF);
        }
    }

    private void play(int i) {
        onClose();
        RauchenClient.click();
        RauchenClient.playEmote(Emote.values()[i]);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        int i = at(event.x(), event.y());
        if (i < 0) return super.mouseClicked(event, doubled);
        play(i);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int i = event.key() - '1';
        if (i >= 0 && i < Emote.values().length) {
            play(i);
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
