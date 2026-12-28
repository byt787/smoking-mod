package at.milka.rauchen;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RauchenClient implements ClientModInitializer {
    public static final String ID = "rauchen";
    public static final SmokeState STATE = Smoker.LOCAL.state;

    public static final Logger LOGGER = LoggerFactory.getLogger(ID);

    // Tastencodes: R, N und K sind in Minecraft selbst nicht belegt.
    public static KeyMapping key, boxKey, emoteKey;

    @Override
    public void onInitializeClient() {
        RauchenConfig.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, ID));
        key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rauchen.rauchen", 'R', category));
        boxKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rauchen.schachtel", 'N', category));
        emoteKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rauchen.emotes", 'K', category));
        ClientTickEvents.END_CLIENT_TICK.register(RauchenClient::tick);
        ClientPlayNetworking.registerGlobalReceiver(SmokeSignal.TYPE, (signal, context) -> Smoker.receive(signal));
        LevelRenderEvents.COLLECT_SUBMITS.register(WorldProps::render);
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new CigaretteLayer(avatar, context.getItemModelResolver()));
            }
        });
    }

    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            Smoker.OTHERS.clear();
            WorldProps.clear();
            HiddenSync.reset();
        }
        if (player == null || mc.level == null || !player.isAlive() || player.isSpectator()) {
            Smoker.LOCAL.clear();
            High.reset();
            restoreCamera();
            // Der Server erfährt auch vom Tod, damit bei den anderen nichts hängen bleibt.
            if (player != null && mc.level != null) announce(mc, player);
            return;
        }
        if (mc.isPaused()) return;

        while (boxKey.consumeClick()) mc.gui.setScreen(new SmokeBoxScreen());
        while (emoteKey.consumeClick()) mc.gui.setScreen(new EmoteScreen());
        WorldProps.tick(mc, player);
        High.tick(mc, player);
        tickLocal(mc, player);
        announce(mc, player);
        HiddenSync.tick(mc);
        tickOthers(mc, player);
    }

    private static void tickLocal(Minecraft mc, LocalPlayer player) {
        EmotePlayer emote = Smoker.LOCAL.emote;
        if (emote.isPlaying() && emote.time() > 3) {
            boolean moving = player.input.getMoveVector().lengthSquared() > 0f || !player.onGround() || player.isShiftKeyDown() || player.swinging || player.hurtTime > 0;
            if (moving) emote.stop();
        }
        emote.tick();
        if (!emote.isPlaying()) restoreCamera();

        boolean underWater = player.isUnderWater();
        if (underWater && STATE.isActive()) STATE.finish();
        Smoker.LOCAL.color = RauchenConfig.color;
        SmokeState.Event event = STATE.tick(key.isDown() && !underWater, player.isShiftKeyDown(), CigaretteRenderer.handFree(player), RauchenConfig.type);
        switch (event) {
            case LIT, READY -> message(mc, "rauchen.an.wegwerfen", STATE.type());
            case RING_READY -> {
                if (STATE.type() == SmokeType.SEIFENBLASEN) break;
                sound(player, SoundEvents.NOTE_BLOCK_HAT.value(), 0.35f, 1.8f);
                message(mc, "rauchen.ring", STATE.type());
            }
            case BURNED_OUT -> message(mc, "rauchen.leer", STATE.type());
            case EXHALE -> {
                mc.gui.hud.setOverlayMessage(Component.empty(), false);
                if (STATE.type().isWeed()) High.inhale(STATE.type(), STATE.strength());
            }
            default -> {}
        }
        effects(mc, Smoker.LOCAL, player, event);
    }

    private static void tickOthers(Minecraft mc, LocalPlayer self) {
        Smoker.OTHERS.entrySet().removeIf(entry -> {
            Smoker smoker = entry.getValue();
            // Wer außer Sicht ist, wird vergessen. Der Server meldet ihn beim Wiedersehen neu.
            if (!(mc.level.getPlayerByUUID(entry.getKey()) instanceof AbstractClientPlayer player) || !player.isAlive()) {
                return ++smoker.missing > 40;
            }
            smoker.missing = 0;
            smoker.emote.tick();
            SmokeState.Event event = smoker.tickRemote(player);
            if (player.distanceTo(self) < 48) effects(mc, smoker, player, event);
            return smoker.isIdle();
        });
    }

    /** Rauch, Geräusche und Asche, für einen selbst und für Mitspieler gleich. */
    private static void effects(Minecraft mc, Smoker smoker, AbstractClientPlayer player, SmokeState.Event event) {
        SmokeState state = smoker.state;
        SmokeType type = state.type();
        RandomSource random = player.getRandom();
        switch (event) {
            case FLAME -> sound(player, SoundEvents.FLINTANDSTEEL_USE, 0.5f, 1.3f);
            case READY -> {
                if (type == SmokeType.SHISHA) WorldProps.placeHookah(smoker, player);
                sound(player, SoundEvents.BUNDLE_REMOVE_ONE, 0.6f, 1.2f);
            }
            case ASH -> {
                Vec3 tip = tip(mc, smoker, player);
                for (int i = 0; i < 7; i++) SmokeParticles.ash(mc.level, tip);
            }
            case THROW -> {
                WorldProps.throwButt(player, CigaretteRenderer.cigarette(smoker), throwStart(player));
                sound(player, SoundEvents.CANDLE_EXTINGUISH, 0.5f, 1.4f);
            }
            case PUT_AWAY -> sound(player, SoundEvents.BUNDLE_INSERT, 0.6f, 1f);
            case EXHALE -> sound(player, SoundEvents.PLAYER_BREATH, 0.25f, 0.7f);
            default -> {}
        }
        WorldProps.tickHookah(smoker, player);

        if (state.isDragging() && state.dragTicks() % 7 == 1) {
            switch (type) {
                case SHISHA, BONG -> sound(player, SoundEvents.BUBBLE_POP, 0.5f, 0.6f + random.nextFloat() * 0.3f);
                case VAPE, SEIFENBLASEN -> sound(player, SoundEvents.PLAYER_BREATH, 0.05f, 1.8f);
                default -> sound(player, SoundEvents.CAMPFIRE_CRACKLE, 0.35f, 1.6f);
            }
        }
        if (state.isLit() && type.tip(0) != null && player.tickCount % 4 == 0) {
            Vec3 tip = tip(mc, smoker, player);
            SmokeParticles.puff(mc.level, tip, new Vec3(0, 0.012, 0), 0.022f * type.puffSize, 40, 0.55f, type.smokeColor);
            if (type == SmokeType.DRACHENPFEIFE && random.nextInt(3) == 0) SmokeParticles.spark(mc.level, tip, 0.012);
        }
        if (type == SmokeType.SEIFENBLASEN) {
            if (state.isBlowing()) bubbles(mc, smoker, player, random);
            return;
        }
        if (state.isExhaling()) exhale(mc, smoker, player, random);
        if (state.isRingTick()) ring(mc, smoker, player);
    }

    // Was die anderen zuletzt von einem selbst erfahren haben
    private static boolean sentSmoking, sentDragging;
    private static Emote sentEmote;

    /** Schickt Änderungen an die Mitspieler: über die Mod auf dem Server oder sonst über den {@link SkinChannel}. */
    private static void announce(Minecraft mc, LocalPlayer player) {
        boolean smoking = STATE.isSmoking(), dragging = STATE.isDragging();
        Emote emote = Smoker.LOCAL.emote.isPlaying() ? Smoker.LOCAL.emote.current() : null;
        if (!ClientPlayNetworking.canSend(SmokeSignal.TYPE)) {
            sentSmoking = sentDragging = false;
            sentEmote = null;
            if (RauchenConfig.shareWithoutServer) {
                int smoke = smoking ? SkinChannel.smokeCode(STATE.type().ordinal(), Smoker.LOCAL.color, SmokeType.COLOR_COUNT) : SkinChannel.NOTHING;
                HiddenSync.send(mc, player, smoke, dragging, STATE.isRing(), emote == null ? SkinChannel.NOTHING : emote.ordinal());
            } else {
                HiddenSync.silence(mc);
            }
            return;
        }
        HiddenSync.silence(mc);
        if (smoking && !sentSmoking) send(player, SmokeSignal.Kind.START, STATE.phase() == SmokeState.Phase.LIGHTING || !STATE.type().needsLighter ? 0 : SmokeSignal.ALREADY_LIT);
        if (!smoking && sentSmoking) send(player, SmokeSignal.Kind.END, 0);
        if (smoking && dragging && !sentDragging) send(player, SmokeSignal.Kind.DRAG, 0);
        if (smoking && !dragging && sentDragging) send(player, SmokeSignal.Kind.RELEASE, STATE.isRing() ? SmokeSignal.RING : 0);
        if (emote != sentEmote) {
            send(player, emote == null ? SmokeSignal.Kind.EMOTE_END : SmokeSignal.Kind.EMOTE, emote == null ? 0 : emote.ordinal());
        }
        sentSmoking = smoking;
        sentDragging = smoking && dragging;
        sentEmote = emote;
    }

    private static void send(LocalPlayer player, SmokeSignal.Kind kind, int value) {
        ClientPlayNetworking.send(SmokeSignal.of(player.getUUID(), kind, STATE.type(), Smoker.LOCAL.color, value));
    }

    private static CameraType previousCamera;

    static void playEmote(Emote emote) {
        Minecraft mc = Minecraft.getInstance();
        if (previousCamera == null) {
            previousCamera = mc.options.getCameraType();
            // In der Ich-Perspektive sieht man sich selbst nicht, deshalb von vorne zeigen.
            if (previousCamera.isFirstPerson()) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        }
        Smoker.LOCAL.emote.play(emote);
    }

    private static void restoreCamera() {
        if (previousCamera != null) Minecraft.getInstance().options.setCameraType(previousCamera);
        previousCamera = null;
    }

    private static Vec3 mouth(AbstractClientPlayer player) {
        return player.getEyePosition().add(0, -0.15, 0).add(player.getViewVector(1f).scale(0.45));
    }

    private static Vec3 throwStart(AbstractClientPlayer player) {
        double side = CigaretteRenderer.smokingArm(player) == HumanoidArm.RIGHT ? 1 : -1;
        Vec3 look = player.getViewVector(1f);
        return player.getEyePosition().add(look.scale(0.7)).add(look.cross(player.getUpVector(1f)).scale(side * 0.3)).add(0, -0.1, 0);
    }

    private static void exhale(Minecraft mc, Smoker smoker, AbstractClientPlayer player, RandomSource random) {
        SmokeState state = smoker.state;
        SmokeType type = state.type();
        Vec3 look = player.getViewVector(1f);
        Vec3 walk = player.getDeltaMovement().multiply(1, 0, 1);
        int count = type.puffs + (state.strength() > 0.5f ? 1 : 0);
        for (int i = 0; i < count; i++) {
            Vec3 spread = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.012 * type.puffSize);
            Vec3 speed = look.scale(0.07 + random.nextDouble() * 0.09).add(spread).add(walk);
            float size = type.puffSize * (0.06f + 0.07f * random.nextFloat() * (0.5f + state.strength()));
            int color = RauchenConfig.smokeColor(type, smoker.color, player.tickCount + i * 2);
            SmokeParticles.puff(mc.level, mouth(player), speed, size, 45 + random.nextInt(30), 0.55f, color);
            if (type == SmokeType.DRACHENPFEIFE) SmokeParticles.spark(mc.level, mouth(player).add(speed.scale(3)), 0.03);
        }
    }

    private static void ring(Minecraft mc, Smoker smoker, AbstractClientPlayer player) {
        Vec3 speed = player.getViewVector(1f).scale(0.12);
        Quaternionf facing = new Quaternionf().rotationYXZ(
            (float) Math.toRadians(180f - player.getYRot()), (float) Math.toRadians(-player.getXRot()), 0f);
        SmokeParticles.ring(mc.level, mouth(player).add(0, 0.05, 0), speed, facing, 0.2f, RauchenConfig.smokeColor(smoker.state.type(), smoker.color, player.tickCount * 2));
        sound(player, SoundEvents.BUBBLE_POP, 0.3f, 0.5f);
    }

    private static void bubbles(Minecraft mc, Smoker smoker, AbstractClientPlayer player, RandomSource random) {
        Vec3 look = player.getViewVector(1f);
        Vec3 spread = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.025);
        // Ohne gewählte Farbe schillert jede Blase anders.
        int color = smoker.color == RauchenConfig.NATURAL
            ? RauchenConfig.rainbow(random.nextInt(90))
            : RauchenConfig.smokeColor(SmokeType.SEIFENBLASEN, smoker.color, random.nextInt(90));
        SmokeParticles.bubble(mc.level, mouth(player), look.scale(0.08 + random.nextDouble() * 0.1).add(spread), 0.04f + random.nextFloat() * 0.09f, color);
        if (random.nextInt(4) == 0) sound(player, SoundEvents.BUBBLE_POP, 0.25f, 1.2f + random.nextFloat() * 0.6f);
    }

    /** Position der Glut in der Welt, passend zur Kameraansicht. */
    private static Vec3 tip(Minecraft mc, Smoker smoker, AbstractClientPlayer player) {
        Vector3f view = smoker == Smoker.LOCAL && mc.options.getCameraType().isFirstPerson() ? CigaretteRenderer.tipInView() : null;
        if (view != null) {
            // Die Hand wird immer mit Sichtfeld 70 gezeichnet, die Welt mit dem eingestellten.
            float fov = (float) (Math.tan(Math.toRadians(mc.options.fov().get() / 2.0)) / Math.tan(Math.toRadians(35)));
            Camera camera = mc.gameRenderer.mainCamera();
            view.mul(fov, fov, 1f).rotate(camera.rotation());
            return camera.position().add(view.x, view.y, view.z);
        }
        if (smoker.state.anim(SmokeState.Anim.MOUTH, 1f) > 0.7f) {
            return player.getEyePosition().add(player.getViewVector(1f).scale(0.6)).add(0, -0.15, 0);
        }
        double side = CigaretteRenderer.smokingArm(player) == HumanoidArm.RIGHT ? 1 : -1;
        Vec3 forward = Vec3.directionFromRotation(0f, player.yBodyRot);
        Vec3 right = Vec3.directionFromRotation(0f, player.yBodyRot + 90f);
        return player.position().add(forward.scale(0.65)).add(right.scale(side * 0.28)).add(0, player.isCrouching() ? 0.75 : 0.95, 0);
    }

    private static void sound(AbstractClientPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playLocalSound(player, sound, SoundSource.PLAYERS, volume, pitch);
    }

    static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    private static void message(Minecraft mc, String text, SmokeType type) {
        if (text.equals("rauchen.an.wegwerfen") && !type.disposable) text = "rauchen.an.einstecken";
        Component keyName = key.getTranslatedKeyMessage();
        mc.gui.hud.setOverlayMessage(Component.translatable(text, keyName, keyName), false);
    }
}
