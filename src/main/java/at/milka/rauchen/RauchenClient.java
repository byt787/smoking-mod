package at.milka.rauchen;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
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
    public static final SmokeState STATE = new SmokeState();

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
        LevelRenderEvents.COLLECT_SUBMITS.register(WorldProps::render);
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new CigaretteLayer(avatar, context.getItemModelResolver()));
            }
        });
    }

    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !player.isAlive() || player.isSpectator()) {
            STATE.reset();
            WorldProps.clear();
            Emote.reset();
            return;
        }
        if (mc.isPaused()) return;

        while (boxKey.consumeClick()) mc.gui.setScreen(new SmokeBoxScreen());
        while (emoteKey.consumeClick()) mc.gui.setScreen(new EmoteScreen());
        Emote.tick(player);
        WorldProps.tick(mc, player);

        boolean underWater = player.isUnderWater();
        if (underWater && STATE.isActive()) STATE.finish();

        SmokeType type = RauchenConfig.type;
        switch (STATE.tick(key.isDown() && !underWater, player.isShiftKeyDown(), CigaretteRenderer.handFree(player), type)) {
            case FLAME -> sound(player, SoundEvents.FLINTANDSTEEL_USE, 0.5f, 1.3f);
            case LIT -> message(mc, "rauchen.an.wegwerfen", STATE.type());
            case READY -> {
                if (type == SmokeType.SHISHA) WorldProps.placeHookah(player);
                sound(player, SoundEvents.BUNDLE_REMOVE_ONE, 0.6f, 1.2f);
                message(mc, "rauchen.an.einstecken", STATE.type());
            }
            case RING_READY -> {
                sound(player, SoundEvents.NOTE_BLOCK_HAT.value(), 0.35f, 1.8f);
                message(mc, "rauchen.ring", STATE.type());
            }
            case ASH -> {
                Vec3 tip = tip(mc, player);
                for (int i = 0; i < 7; i++) SmokeParticles.ash(mc.level, tip);
            }
            case THROW -> {
                WorldProps.throwButt(player, CigaretteRenderer.cigarette(STATE), throwStart(player));
                sound(player, SoundEvents.CANDLE_EXTINGUISH, 0.5f, 1.4f);
            }
            case PUT_AWAY -> sound(player, SoundEvents.BUNDLE_INSERT, 0.6f, 1f);
            case BURNED_OUT -> message(mc, "rauchen.leer", STATE.type());
            case EXHALE -> {
                sound(player, SoundEvents.PLAYER_BREATH, 0.25f, 0.7f);
                mc.gui.hud.setOverlayMessage(Component.empty(), false);
            }
            case START, FLICK, NONE -> {}
        }

        type = STATE.type();
        RandomSource random = player.getRandom();
        if (STATE.isDragging() && STATE.dragTicks() % 7 == 1) {
            switch (type) {
                case SHISHA -> sound(player, SoundEvents.BUBBLE_POP, 0.5f, 0.6f + random.nextFloat() * 0.3f);
                case VAPE -> sound(player, SoundEvents.PLAYER_BREATH, 0.05f, 1.8f);
                default -> sound(player, SoundEvents.CAMPFIRE_CRACKLE, 0.35f, 1.6f);
            }
        }
        if (STATE.isLit() && type.needsLighter && player.tickCount % 4 == 0) {
            SmokeParticles.puff(mc.level, tip(mc, player), new Vec3(0, 0.012, 0), 0.022f * type.puffSize, 40, 0.55f, type.smokeColor);
        }
        if (STATE.isExhaling()) exhale(mc, player, type, random);
        if (STATE.isRingTick()) ring(mc, player, type);
    }

    private static Vec3 mouth(LocalPlayer player) {
        return player.getEyePosition().add(0, -0.15, 0).add(player.getViewVector(1f).scale(0.45));
    }

    private static Vec3 throwStart(LocalPlayer player) {
        double side = CigaretteRenderer.smokingArm(player) == HumanoidArm.RIGHT ? 1 : -1;
        Vec3 look = player.getViewVector(1f);
        return player.getEyePosition().add(look.scale(0.7)).add(look.cross(player.getUpVector(1f)).scale(side * 0.3)).add(0, -0.1, 0);
    }

    private static void exhale(Minecraft mc, LocalPlayer player, SmokeType type, RandomSource random) {
        Vec3 look = player.getViewVector(1f);
        Vec3 walk = player.getDeltaMovement().multiply(1, 0, 1);
        int count = type.puffs + (STATE.strength() > 0.5f ? 1 : 0);
        for (int i = 0; i < count; i++) {
            Vec3 spread = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.012 * type.puffSize);
            Vec3 speed = look.scale(0.07 + random.nextDouble() * 0.09).add(spread).add(walk);
            float size = type.puffSize * (0.06f + 0.07f * random.nextFloat() * (0.5f + STATE.strength()));
            int color = RauchenConfig.smokeColor(type, player.tickCount + i * 2);
            SmokeParticles.puff(mc.level, mouth(player), speed, size, 45 + random.nextInt(30), 0.55f, color);
        }
    }

    private static void ring(Minecraft mc, LocalPlayer player, SmokeType type) {
        Vec3 speed = player.getViewVector(1f).scale(0.12);
        Quaternionf facing = new Quaternionf().rotationYXZ(
            (float) Math.toRadians(180f - player.getYRot()), (float) Math.toRadians(-player.getXRot()), 0f);
        SmokeParticles.ring(mc.level, mouth(player).add(0, 0.05, 0), speed, facing, 0.2f, RauchenConfig.smokeColor(type, player.tickCount * 2));
        sound(player, SoundEvents.BUBBLE_POP, 0.3f, 0.5f);
    }

    /** Position der Glut in der Welt, passend zur Kameraansicht. */
    private static Vec3 tip(Minecraft mc, LocalPlayer player) {
        Vector3f view = mc.options.getCameraType().isFirstPerson() ? CigaretteRenderer.tipInView() : null;
        if (view != null) {
            // Die Hand wird immer mit Sichtfeld 70 gezeichnet, die Welt mit dem eingestellten.
            float fov = (float) (Math.tan(Math.toRadians(mc.options.fov().get() / 2.0)) / Math.tan(Math.toRadians(35)));
            Camera camera = mc.gameRenderer.mainCamera();
            view.mul(fov, fov, 1f).rotate(camera.rotation());
            return camera.position().add(view.x, view.y, view.z);
        }
        if (STATE.anim(SmokeState.Anim.MOUTH, 1f) > 0.7f) {
            return player.getEyePosition().add(player.getViewVector(1f).scale(0.6)).add(0, -0.15, 0);
        }
        double side = CigaretteRenderer.smokingArm(player) == HumanoidArm.RIGHT ? 1 : -1;
        Vec3 forward = Vec3.directionFromRotation(0f, player.yBodyRot);
        Vec3 right = Vec3.directionFromRotation(0f, player.yBodyRot + 90f);
        return player.position().add(forward.scale(0.65)).add(right.scale(side * 0.28)).add(0, player.isCrouching() ? 0.75 : 0.95, 0);
    }

    private static void sound(LocalPlayer player, SoundEvent sound, float volume, float pitch) {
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
