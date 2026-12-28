package at.milka.rauchen.test;

import at.milka.rauchen.RauchenClient;
import at.milka.rauchen.RauchenConfig;
import at.milka.rauchen.SmokeState;
import at.milka.rauchen.SmokeType;
import at.milka.rauchen.Smoker;
import at.milka.rauchen.SmokeBoxScreen;
import at.milka.rauchen.EmoteScreen;
import at.milka.rauchen.Emote;
import at.milka.rauchen.High;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;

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
        c.runOnClient(mc -> mc.options.fov().set(45));
        for (int i = 0; i < Emote.values().length; i++) {
            in.holdKeyFor(RauchenClient.emoteKey, 1);
            c.waitForScreen(EmoteScreen.class);
            in.pressKey('1' + i);
            c.waitTicks(17);
            check(Smoker.LOCAL.emote.current() == Emote.values()[i], "Emote " + Emote.values()[i]);
            c.takeScreenshot("x_" + Emote.values()[i]);
        }
        in.holdKeyFor(o -> o.keyJump, 3);
        c.waitTicks(20);
        check(Smoker.LOCAL.emote.current() == null, "Bewegung beendet Emote");
        check(c.computeOnClient(mc -> mc.options.getCameraType().isFirstPerson()), "Kamera wieder in Ich-Perspektive");
        c.runOnClient(mc -> mc.options.fov().set(70));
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

            c.runOnClient(mc -> RauchenConfig.color = RauchenConfig.NATURAL);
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
