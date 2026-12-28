package at.milka.rauchen.test;

import at.milka.rauchen.Emote;
import at.milka.rauchen.EmoteScreen;
import at.milka.rauchen.RauchenClient;
import at.milka.rauchen.RauchenConfig;
import at.milka.rauchen.SmokeSignal;
import at.milka.rauchen.SmokeType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.input.KeyEvent;

/** Zwei Clients auf einem Server: "Raucher" macht etwas, "Zuschauer" macht Bilder davon. */
public class MultiplayerDemo implements ClientModInitializer {
    private int tick;

    @Override
    public void onInitializeClient() {
        String role = System.getenv("RAUCHEN_ROLLE");
        if (role == null) return;
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null) return;
            mc.options.pauseOnLostFocus = false;
            // Beide warten, bis sie sich sehen, dann läuft die Zeit für beide gleich.
            if (tick == 0 && mc.level.players().size() < 2) return;
            tick++;
            if (role.equals("Raucher")) smoke(mc); else watch(mc);
            if (tick > 890) mc.stop();
        });
    }

    private void smoke(Minecraft mc) {
        if (tick == 1) System.out.println("[demo] Server hat die Mod: " + ClientPlayNetworking.canSend(SmokeSignal.TYPE));
        select(20, SmokeType.ZIGARETTE, 0);
        select(400, SmokeType.SHISHA, 5);
        select(580, SmokeType.BONG, 4);
        RauchenClient.key.setDown(in(40, 41) || in(140, 180) || in(290, 330) || in(370, 372) || in(410, 411) || in(460, 490) || in(550, 552) || in(590, 591) || in(620, 665));
        mc.options.keyShift.setDown(in(365, 375) || in(545, 555) || in(710, 714));
        if (tick == 712) RauchenClient.STATE.finish();
        if (tick == 750) {
            mc.gui.setScreen(new EmoteScreen());
            mc.gui.screen().keyPressed(new KeyEvent('1' + Emote.TANZEN.ordinal(), 0, 0));
        }
    }

    private void select(int at, SmokeType type, int color) {
        if (tick != at) return;
        RauchenConfig.type = type;
        RauchenConfig.color = color;
    }

    private boolean in(int from, int to) {
        return tick >= from && tick <= to;
    }

    private void watch(Minecraft mc) {
        for (int at : new int[] {78, 130, 172, 205, 330, 378, 445, 485, 505, 615, 660, 685, 775, 800, 830, 860}) {
            if (tick == at) Screenshot.grab(mc.gameDirectory, "zuschauer_" + at + ".png", mc.gameRenderer.mainRenderTarget(), 1, text -> {});
        }
    }
}
