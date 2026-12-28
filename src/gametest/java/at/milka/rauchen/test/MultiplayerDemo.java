package at.milka.rauchen.test;

import at.milka.rauchen.Emote;
import at.milka.rauchen.EmoteProbe;
import at.milka.rauchen.EmoteScreen;
import at.milka.rauchen.RauchenClient;
import at.milka.rauchen.RadioProbe;
import at.milka.rauchen.RauchenConfig;
import at.milka.rauchen.SmokeSignal;
import at.milka.rauchen.SmokeType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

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
            boolean radio = "radio".equals(System.getenv("RAUCHEN_DEMO"));
            boolean duo = "zuzweit".equals(System.getenv("RAUCHEN_DEMO"));
            if (duo) duo(mc, role.equals("Raucher"));
            else if (radio) radio(mc, role.equals("Raucher"));
            else if (sharing) share(mc, role.equals("Raucher"));
            else if (role.equals("Raucher")) smoke(mc);
            else watch(mc);
            if (tick > (duo ? 1560 : radio ? 880 : sharing ? 1500 : 890)) mc.stop();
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

    /** Einer pinkelt und macht Musik aus einem Ordner an, den der andere nicht hat. */
    private void radio(Minecraft mc, boolean first) {
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (first) {
            if (tick == 40) KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate('Y'));
            if (tick == 230) KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate('U'));
            // Erster Song in der Liste, später weiter und aus.
            if (tick == 240) click(mc, 140, 47);
            if (tick == 250) mc.gui.setScreen(null);
            if (tick == 470) KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate('U'));
            if (tick == 480) click(mc, 75, 180);
            if (tick == 600) click(mc, 75, 180);
            if (tick == 840) click(mc, 45, 180);
            shots(mc, "raucher", 80, 236, 300, 495, 780);
        } else {
            shots(mc, "zuschauer", 100, 160, 235, 330, 520, 860);
        }
        if (first && System.getenv("RAUCHEN_SPRACHCHAT") != null && tick == 1) RadioProbe.fakeVoiceChat();
        if (tick % 60 == 0 && tick >= 240) System.out.println("[demo] " + mc.getUser().getName() + " " + tick + ": " + RadioProbe.state());
    }

    /** Emotes zu zweit: High Five, Umarmung, ein Antrag mit Ja und einer ohne Antwort. Dazwischen ein Tanz mit langer Nummer. */
    private void duo(Minecraft mc, boolean first) {
        if (first) {
            emote(mc, 20, Emote.FLOSS);
            emote(mc, 160, Emote.HIGH_FIVE);
            emote(mc, 420, Emote.UMARMEN);
            emote(mc, 740, Emote.ANTRAG);
            emote(mc, 1130, Emote.ANTRAG);
            shots(mc, "raucher", 100, 290, 380, 570, 650, 800, 880, 915, 985, 1030, 1515);
        } else {
            if (tick == 340 || tick == 540 || tick == 870) shareKey();
            shots(mc, "zuschauer", 140, 270, 330, 349, 530, 580, 860, 878, 920, 960, 1300);
        }
        if (tick % 20 == 0 && tick >= 80) {
            StringBuilder all = new StringBuilder();
            for (var player : mc.level.players()) all.append(' ').append(player.getName().getString()).append('=').append(EmoteProbe.state(player.getId()));
            System.out.println("[demo] " + mc.getUser().getName() + " " + tick + ":" + all);
        }
    }

    private void emote(Minecraft mc, int at, Emote emote) {
        if (tick != at) return;
        EmoteProbe.play(emote);
    }

    private static void click(Minecraft mc, int x, int y) {
        var screen = mc.gui.screen();
        screen.mouseClicked(new MouseButtonEvent((screen.width - 300) / 2.0 + x, (screen.height - 206) / 2.0 + y, new MouseButtonInfo(0, 0)), false);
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
