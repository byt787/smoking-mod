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
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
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
            boolean sharing = "teilen".equals(System.getenv("RAUCHEN_DEMO"));
            if (sharing) share(mc, role.equals("Raucher"));
            else if (role.equals("Raucher")) smoke(mc);
            else watch(mc);
            if (tick > (sharing ? 1500 : 890)) mc.stop();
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

    /** Beide machen mit: Joint drehen und weitergeben, Feuer geben, Shisha-Runde, Lolli. */
    private void share(Minecraft mc, boolean first) {
        if (first) {
            select(20, SmokeType.JOINT, 4);
            select(560, SmokeType.ZIGARETTE, 5);
            select(980, SmokeType.SHISHA, 6);
            select(1340, SmokeType.LOLLI, 3);
            RauchenClient.key.setDown(in(40, 41) || in(70, 71) || in(100, 101) || in(130, 131) || in(985, 986) || in(1060, 1080) || in(1350, 1351));
            if (in(300, 300) || in(780, 780)) shareKey();
            if (tick == 890 || tick == 1260) RauchenClient.STATE.finish();
            shots(mc, "raucher", 540, 770, 805, 830);
        } else {
            select(20, SmokeType.VAPE, 7);
            RauchenClient.key.setDown(in(500, 525));
            if (in(450, 450) || in(620, 620) || in(1180, 1180)) shareKey();
            if (tick == 570) RauchenClient.STATE.finish();
            shots(mc, "zuschauer", 105, 260, 390, 490, 520, 655, 850, 1100, 1240, 1330, 1470);
        }
        if (tick == 280 || tick == 480 || tick == 850 || tick == 1240 || tick == 1330) {
            System.out.println("[demo] " + mc.getUser().getName() + " " + tick + ": " + RauchenClient.STATE.phase() + " " + RauchenClient.STATE.type());
        }
    }

    private static void shareKey() {
        KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate('J'));
    }

    private void shots(Minecraft mc, String name, int... ticks) {
        for (int at : ticks) {
            if (tick == at) Screenshot.grab(mc.gameDirectory, name + "_" + at + ".png", mc.gameRenderer.mainRenderTarget(), 1, text -> {});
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
        shots(mc, "zuschauer", 78, 130, 172, 205, 330, 378, 445, 485, 505, 615, 660, 685, 775, 800, 830, 860);
    }
}
