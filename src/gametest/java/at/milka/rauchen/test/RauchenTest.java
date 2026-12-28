package at.milka.rauchen.test;

import at.milka.rauchen.RauchenClient;
import at.milka.rauchen.RauchenConfig;
import at.milka.rauchen.SmokeState;
import at.milka.rauchen.SmokeType;
import at.milka.rauchen.Smoker;
import at.milka.rauchen.SmokeBoxScreen;
import at.milka.rauchen.EmoteScreen;
import at.milka.rauchen.Emote;
import com.mojang.blaze3d.platform.InputConstants;
import at.milka.rauchen.High;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public class RauchenTest implements FabricClientGameTest {
    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        System.out.println("[rauchen-test] ok: " + what);
    }

    private static void camera(ClientGameTestContext c, CameraType type) {
        c.runOnClient(mc -> mc.options.setCameraType(type));
    }

    /** Wartet jeweils so viele Ticks und macht dann ein Bild. */
    private static void shots(ClientGameTestContext c, String name, int... waits) {
        for (int i = 0; i < waits.length; i++) {
            c.waitTicks(waits[i]);
            c.takeScreenshot(name + "_" + i);
        }
    }

    /** Menüs, alle Sorten, Rauchringe und Emotes. */
    private static void extras(ClientGameTestContext c, TestSingleplayerContext world, TestInput in) {
        in.holdKeyFor(RauchenClient.boxKey, 1);
        c.waitForScreen(SmokeBoxScreen.class);
        c.waitTicks(2);
        c.takeScreenshot("m_schachtel");
        in.pressKey(RauchenClient.boxKey);
        c.waitTicks(2);
        in.holdKeyFor(RauchenClient.emoteKey, 1);
        c.waitForScreen(EmoteScreen.class);
        c.takeScreenshot("m_emotes");
        in.pressKey(RauchenClient.emoteKey);
        c.waitTicks(3);

        int color = 0;
        String wanted = System.getenv().getOrDefault("RAUCHEN_SORTEN", "");
        for (SmokeType type : SmokeType.values()) {
            if (!wanted.isEmpty() && !wanted.contains(type.name())) continue;
            RauchenConfig.type = type;
            RauchenConfig.color = color;
            color = (color + 2) % RauchenConfig.COLORS.length;
            String name = "s_" + type.id();
            in.holdKeyFor(RauchenClient.key, 1);
            c.waitTicks(type.needsLighter ? 80 : 25);
            check(RauchenClient.STATE.phase() == SmokeState.Phase.SMOKING && RauchenClient.STATE.type() == type, type + " wird geraucht");
            c.takeScreenshot(name + "_1ruhe");
            in.holdKey(RauchenClient.key);
            c.waitTicks(40);
            check(RauchenClient.STATE.isRingWindow(), type + " im Zeitfenster fuer Ringe");
            c.takeScreenshot(name + "_2zug");
            in.releaseKey(RauchenClient.key);
            c.waitTicks(28);
            c.takeScreenshot(name + "_3ringe");
            c.waitTicks(40);
            in.holdKeyFor(RauchenClient.key, 25);
            c.waitTicks(16);
            c.takeScreenshot(name + "_4wolke");
            camera(c, CameraType.THIRD_PERSON_FRONT);
            c.runOnClient(mc -> mc.options.fov().set(40));
            in.holdKey(RauchenClient.key);
            c.waitTicks(12);
            c.takeScreenshot(name + "_5f5");
            in.releaseKey(RauchenClient.key);
            c.runOnClient(mc -> mc.options.fov().set(70));
            camera(c, CameraType.FIRST_PERSON);
            c.waitTicks(5);
            in.holdKey(o -> o.keyShift);
            c.waitTicks(3);
            in.holdKeyFor(RauchenClient.key, 1);
            c.waitTicks(25);
            in.releaseKey(o -> o.keyShift);
            check(!RauchenClient.STATE.isActive(), type + " beendet");
            check(type.isWeed() == (High.level() > 0f) || !type.isWeed(), type + " Bildeffekt");
        }
        RauchenConfig.type = SmokeType.ZIGARETTE;
        RauchenConfig.color = 0;
        c.waitTicks(5);
        c.runOnClient(mc -> mc.options.fov().set(75));
        for (int page = 0; page < Emote.PAGES.length; page++) {
            for (int i = 0; i < Emote.PAGES[page].length; i++) {
                Emote emote = Emote.PAGES[page][i];
                in.holdKeyFor(RauchenClient.emoteKey, 1);
                c.waitForScreen(EmoteScreen.class);
                // Das Rad merkt sich die Seite.
                if (i == 0 && page > 0) {
                    in.pressKey(InputConstants.KEY_RIGHT);
                    c.takeScreenshot("m_emotes_" + page);
                }
                in.pressKey('1' + i);
                c.waitTicks(17);
                check(Smoker.LOCAL.emote.current() == emote, "Emote " + emote);
                c.takeScreenshot("x_" + page + i + "_" + emote);
                c.waitTicks(6);
                c.takeScreenshot("x_" + page + i + "_" + emote + "_b");
            }
        }
        in.holdKeyFor(o -> o.keyJump, 3);
        c.waitTicks(20);
        check(Smoker.LOCAL.emote.current() == null, "Bewegung beendet Emote");
        check(c.computeOnClient(mc -> mc.options.getCameraType().isFirstPerson()), "Kamera wieder in Ich-Perspektive");
        c.runOnClient(mc -> mc.options.fov().set(70));
    }

    private static void click(ClientGameTestContext c, TestInput in, int x, int y) {
        c.runOnClient(mc -> {
            var screen = mc.gui.screen();
            screen.mouseClicked(new MouseButtonEvent((screen.width - 226) / 2.0 + x, (screen.height - 222) / 2.0 + y, new MouseButtonInfo(0, 0)), false);
        });
        c.waitTicks(1);
    }

    private static void putAway(ClientGameTestContext c, TestInput in) {
        in.holdKey(o -> o.keyShift);
        c.waitTicks(2);
        in.holdKeyFor(RauchenClient.key, 1);
        c.waitTicks(22);
        in.releaseKey(o -> o.keyShift);
        check(!RauchenClient.STATE.isActive(), "weggelegt");
    }

    /** Neues aus Version 4: Menü mit Mustern, Joint drehen, Tricks und Trips. */
    private static void neu(ClientGameTestContext c, TestInput in) {
        in.holdKeyFor(RauchenClient.boxKey, 1);
        c.waitForScreen(SmokeBoxScreen.class);
        click(c, in, 160, 20);
        c.takeScreenshot("n_menue_snacks");
        click(c, in, 60, 20);
        click(c, in, 18 + 3 * 42, 60);
        check(RauchenConfig.type == SmokeType.VAPE, "Vape gewaehlt");
        click(c, in, 60, 180);
        click(c, in, 160, 180);
        c.takeScreenshot("n_menue_vape");
        in.pressKey(RauchenClient.boxKey);
        c.waitTicks(2);
        in.holdKeyFor(RauchenClient.key, 1);
        c.waitTicks(20);
        in.holdKeyFor(RauchenClient.key, 25);
        c.waitTicks(12);
        c.takeScreenshot("n_vape_erdbeere");
        putAway(c, in);

        for (int trick = 1; trick < 4; trick++) {
            in.holdKeyFor(RauchenClient.boxKey, 1);
            c.waitForScreen(SmokeBoxScreen.class);
            click(c, in, 113, 200);
            click(c, in, 60, 180);
            in.pressKey(RauchenClient.boxKey);
            c.waitTicks(2);
            in.holdKeyFor(RauchenClient.key, 1);
            c.waitTicks(20);
            in.holdKeyFor(RauchenClient.key, 41);
            c.waitTicks(24);
            c.takeScreenshot("n_trick_" + trick);
            c.waitTicks(10);
            putAway(c, in);
        }

        RauchenConfig.type = SmokeType.JOINT;
        RauchenConfig.roll = true;
        String trips = System.getenv("RAUCHEN_NEU");
        for (int trip = 1; trip < 5; trip++) {
            if (trip > 1 && trip < 3 && trips.equals("kurz")) {
                in.holdKeyFor(RauchenClient.boxKey, 1);
                c.waitForScreen(SmokeBoxScreen.class);
                click(c, in, 160, 180);
                in.pressKey(RauchenClient.boxKey);
                c.waitTicks(2);
                continue;
            }
            in.holdKeyFor(RauchenClient.boxKey, 1);
            c.waitForScreen(SmokeBoxScreen.class);
            click(c, in, 160, 180);
            if (trip == 1) c.takeScreenshot("n_menue_joint");
            in.pressKey(RauchenClient.boxKey);
            c.waitTicks(2);
            if (trip == 1) c.runOnClient(mc -> RauchenConfig.roll = true);
            in.holdKeyFor(RauchenClient.key, 1);
            for (int step = 0; step < 3; step++) {
                c.waitTicks(16);
                check(RauchenClient.STATE.phase() == SmokeState.Phase.ROLLING && RauchenClient.STATE.rollStep() == step, "Drehen Schritt " + step);
                if (trip == 1) c.takeScreenshot("n_drehen_" + step);
                if (trip == 2 && step == 1) {
                    camera(c, CameraType.THIRD_PERSON_FRONT);
                    c.waitTicks(3);
                    c.takeScreenshot("n_drehen_f5");
                    camera(c, CameraType.FIRST_PERSON);
                }
                in.holdKeyFor(RauchenClient.key, 1);
            }
            c.waitTicks(12);
            if (trip == 1) c.takeScreenshot("n_drehen_3");
            c.waitTicks(52);
            check(RauchenClient.STATE.phase() == SmokeState.Phase.SMOKING, "Joint gedreht und angezuendet");
            for (int i = 0; i < 4; i++) {
                in.holdKeyFor(RauchenClient.key, 58);
                c.waitTicks(20);
            }
            in.lookAt(60f, trip == 4 ? 18f : -8f);
            c.waitTicks(80);
            c.takeScreenshot("n_trip_" + trip);
            in.moveCursor(60, 0);
            c.waitTicks(2);
            c.takeScreenshot("n_trip_" + trip + "_bewegt");
            in.lookAt(0f, 5f);
            putAway(c, in);
            c.runOnClient(mc -> High.reset());
        }
    }

    /** Bilderfolge für ein Vorschau-GIF: anzünden, ziehen, ausatmen, wegschnippen. */
    private static void film(ClientGameTestContext c, TestInput in) {
        for (int tick = 0; tick < 240; tick++) {
            switch (tick) {
                case 2, 205 -> in.holdKey(RauchenClient.key);
                case 4, 207 -> in.releaseKey(RauchenClient.key);
                case 70 -> in.holdKey(RauchenClient.key);
                case 200 -> in.holdKey(o -> o.keyShift);
                case 210 -> in.releaseKey(o -> o.keyShift);
                default -> {}
            }
            if (tick < 200 && RauchenClient.STATE.isRingWindow()) in.releaseKey(RauchenClient.key);
            c.waitTick();
            if (tick % 2 == 0) c.takeScreenshot("film");
        }
    }

    @Override
    public void runTest(ClientGameTestContext c) {
        TestInput in = c.getInput();
        try (var world = c.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("gamemode survival @a");
            in.lookAt(0f, 5f);
            c.waitTicks(20);

            c.runOnClient(mc -> {
                RauchenConfig.color = RauchenConfig.NATURAL;
                RauchenConfig.roll = false;
            });
            if (System.getenv("RAUCHEN_NEU") != null) {
                neu(c, in);
                return;
            }
            if (System.getenv("RAUCHEN_FILM") != null) {
                film(c, in);
                return;
            }

            String only = System.getenv().getOrDefault("RAUCHEN_TEST", "alles");
            if (!only.equals("basis")) extras(c, world, in);
            if (only.equals("extras")) return;

            in.holdKeyFor(RauchenClient.key, 1);
            shots(c, "a_anzuenden", 4, 4, 5, 9, 5, 7, 5, 6);
            check(RauchenClient.STATE.phase() == SmokeState.Phase.SMOKING, "R zuendet an");
            c.waitTicks(40);
            c.takeScreenshot("b_ruhe");

            in.holdKey(RauchenClient.key);
            shots(c, "c_ziehen", 3, 3, 24);
            check(RauchenClient.STATE.isDragging(), "R halten zieht");
            in.releaseKey(RauchenClient.key);
            shots(c, "d_ausatmen", 4, 8, 12);
            c.waitTicks(40);

            c.runOnClient(mc -> mc.options.fov().set(30));
            camera(c, CameraType.THIRD_PERSON_FRONT);
            c.waitTicks(10);
            c.takeScreenshot("e_f5_ruhe");
            in.holdKey(RauchenClient.key);
            c.waitTicks(15);
            c.takeScreenshot("e_f5_zug");
            in.releaseKey(RauchenClient.key);
            camera(c, CameraType.FIRST_PERSON);
            c.runOnClient(mc -> mc.options.fov().set(70));

            world.getServer().runCommand("item replace entity @a weapon.offhand with shield");
            world.getServer().runCommand("item replace entity @a weapon.mainhand with diamond_sword");
            c.waitTicks(60);
            c.takeScreenshot("f_schild_ruhe");
            in.holdKey(RauchenClient.key);
            c.waitTicks(20);
            c.takeScreenshot("f_schild_zug");
            in.releaseKey(RauchenClient.key);
            world.getServer().runCommand("item replace entity @a weapon.offhand with air");
            c.waitTicks(60);

            in.holdKey(o -> o.keyShift);
            c.waitTicks(5);
            in.holdKeyFor(RauchenClient.key, 1);
            shots(c, "g_schnippen", 5, 3, 2, 2, 3);
            in.releaseKey(o -> o.keyShift);
            c.waitTicks(10);
            check(!RauchenClient.STATE.isActive(), "Schleichen + R schnippt weg");

            in.holdKeyFor(RauchenClient.key, 1);
            c.waitTicks(60);
            check(RauchenClient.STATE.isLit(), "neue Zigarette");
            world.getServer().runCommand("execute at @p run fill ~-2 ~ ~-2 ~2 ~3 ~2 water");
            c.waitTicks(40);
            check(!RauchenClient.STATE.isActive(), "geht unter Wasser aus");
        }
    }
}
