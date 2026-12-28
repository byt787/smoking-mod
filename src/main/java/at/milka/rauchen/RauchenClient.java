package at.milka.rauchen;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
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

    // Tastencodes: Weder Minecraft selbst noch Simple Voice Chat (M, N, H, V) benutzt R, B, K, J, U oder Y.
    public static KeyMapping key, boxKey, emoteKey, shareKey, radioKey, peeKey;

    @Override
    public void onInitializeClient() {
        RauchenConfig.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, ID));
        key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rauchen.rauchen", 'R', category));
        boxKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rauchen.schachtel", 'B', category));
        emoteKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rauchen.emotes", 'K', category));
        shareKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rauchen.teilen", 'J', category));
        radioKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rauchen.radio", 'U', category));
        peeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.rauchen.pinkeln", 'Y', category));
        RadioLibrary.rescan();
        ClientLifecycleEvents.CLIENT_STARTED.register(RauchenClient::moveOldKeys);
        ClientTickEvents.END_CLIENT_TICK.register(RauchenClient::tick);
        ClientPlayNetworking.registerGlobalReceiver(SmokeSignal.TYPE, (signal, context) -> Smoker.receive(signal));
        ClientPlayNetworking.registerGlobalReceiver(RadioSignal.TYPE, (signal, context) -> Radio.receive(signal));
        ClientPlayNetworking.registerGlobalReceiver(RadioBlock.TYPE, (block, context) -> Radio.receive(block));
        LevelRenderEvents.COLLECT_SUBMITS.register(WorldProps::render);
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new CigaretteLayer(avatar, context.getItemModelResolver()));
            }
        });
    }

    /** Bis 5.0 lagen drei Tasten auf N, H und I. Wer sie nie geändert hat, bekommt einmalig die neuen. */
    private static void moveOldKeys(Minecraft mc) {
        if (!RauchenConfig.oldKeys) return;
        move(boxKey, 'N');
        move(radioKey, 'H');
        move(peeKey, 'I');
        KeyMapping.resetMapping();
        mc.options.save();
        RauchenConfig.oldKeys = false;
        RauchenConfig.save();
    }

    private static void move(KeyMapping mapping, int old) {
        if (KeyMappingHelper.getBoundKeyOf(mapping).getValue() == old) mapping.setKey(mapping.getDefaultKey());
    }

    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            Smoker.OTHERS.clear();
            WorldProps.clear();
            HiddenSync.reset();
            Radio.reset();
        } else {
            Radio.tick(mc, player);
        }
        if (player == null || mc.level == null || !player.isAlive() || player.isSpectator()) {
            Smoker.LOCAL.clear();
            Sharing.reset();
            Together.reset();
            High.reset();
            restoreCamera();
            // Der Server erfährt auch vom Tod, damit bei den anderen nichts hängen bleibt.
            if (player != null && mc.level != null) announce(mc, player);
            return;
        }
        if (mc.isPaused()) return;

        while (boxKey.consumeClick()) mc.gui.setScreen(new SmokeBoxScreen());
        while (emoteKey.consumeClick()) mc.gui.setScreen(new EmoteScreen());
        while (radioKey.consumeClick()) mc.gui.setScreen(new RadioScreen());
        while (peeKey.consumeClick()) pee();
        while (shareKey.consumeClick()) Sharing.press(mc, player);
        Sharing.tick(mc, player);
        Together.tick(mc, player);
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
        if (!STATE.isActive()) Smoker.LOCAL.borrowed = null;
        Look own = RauchenConfig.look(), borrowed = Smoker.LOCAL.borrowed;
        Smoker.LOCAL.look = borrowed == null ? own : new Look(borrowed.color(), borrowed.design(), borrowed.flavor(), own.trick());
        STATE.rollFirst = RauchenConfig.roll;
        SmokeState.Event event = STATE.tick(key.isDown() && !underWater, player.isShiftKeyDown(), CigaretteRenderer.handFree(player), RauchenConfig.type);
        switch (event) {
            case START, ROLL_STEP -> {
                if (STATE.isRolling() && STATE.rollStep() < SmokeState.ROLL_STEPS - 1) message(mc, "rauchen.drehen." + STATE.rollStep(), STATE.type());
                else if (STATE.isRolling()) mc.gui.hud.setOverlayMessage(Component.empty(), false);
            }
            case LIT, READY -> hint(mc, STATE.type());
            case RING_READY -> {
                if (!STATE.type().hasTricks() && STATE.type() != SmokeType.PUSTEBLASEN) break;
                sound(player, SoundEvents.NOTE_BLOCK_HAT.value(), 0.35f, 1.8f);
                Component trick = STATE.type() == SmokeType.PUSTEBLASEN ? Component.translatable("rauchen.trick.riesenblase") : Look.title(Smoker.LOCAL.look.trick());
                mc.gui.hud.setOverlayMessage(Component.translatable("rauchen.ring", trick), false);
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
            case ROLL_STEP -> {
                sound(player, state.rollStep() == 1 ? SoundEvents.GRASS_PLACE : SoundEvents.BOOK_PAGE_TURN, 0.5f, 1.4f);
                if (state.rollStep() == 1) {
                    Vec3 paper = player.getEyePosition().add(player.getViewVector(1f).scale(0.6)).add(0, -0.25, 0);
                    for (int i = 0; i < 6; i++) SmokeParticles.crumb(mc.level, paper, 0.01, 0x6E9A3C);
                }
            }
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
            case EXHALE -> {
                if (type.isSnack()) finishBite(mc, smoker, player, random);
                else sound(player, SoundEvents.PLAYER_BREATH, 0.25f, 0.7f);
            }
            default -> {}
        }
        WorldProps.tickHookah(smoker, player);
        if (smoker.emote.isPlaying()) {
            if (smoker.emote.current() == Emote.PINKELN) stream(mc, player, smoker.emote.time(), random);
            else EmoteEffects.tick(mc.level, player, smoker.emote);
        }

        if (state.isDragging() && state.dragTicks() % 7 == 1) {
            switch (type) {
                case PUSTEBLASEN, KAUGUMMI -> sound(player, SoundEvents.PLAYER_BREATH, 0.05f, 1.8f);
                case LOLLI -> sound(player, SoundEvents.SLIME_SQUISH_SMALL, 0.12f, 1.9f);
                case KAFFEE, ENERGY -> sound(player, SoundEvents.GENERIC_DRINK.value(), 0.35f, type == SmokeType.KAFFEE ? 0.9f : 1.2f);
                case CHIPS -> {
                    sound(player, SoundEvents.GENERIC_EAT.value(), 0.4f, 1.3f + random.nextFloat() * 0.3f);
                    for (int i = 0; i < 4; i++) SmokeParticles.crumb(mc.level, mouth(player), 0.03, type.smokeColor);
                }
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
        if (type == SmokeType.LOLLI && state.isDragging() && state.dragTicks() % 5 == 0) {
            Vec3 around = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.08);
            SmokeParticles.sparkle(mc.level, mouth(player).add(around), snackColor(smoker));
        }
        if (type == SmokeType.SEIFENBLASEN && state.isBlowing() || type == SmokeType.PUSTEBLASEN && state.dragTicks() > 4) {
            bubbles(mc, smoker, player, random);
        }
        if (!type.hasTricks()) return;
        if (state.isExhaling()) exhale(mc, smoker, player, random);
        if (state.isRing() && state.isBlowing()) trick(mc, smoker, player, random);
    }

    // Was die anderen zuletzt von einem selbst erfahren haben
    private static boolean sentSmoking, sentDragging, sentRolling;
    private static Look sentLook;
    private static Emote sentEmote;

    /** Schickt Änderungen an die Mitspieler: über die Mod auf dem Server oder sonst über den {@link SkinChannel}. */
    private static void announce(Minecraft mc, LocalPlayer player) {
        boolean smoking = STATE.isSmoking(), dragging = STATE.isDragging();
        Emote emote = Smoker.LOCAL.emote.isPlaying() ? Smoker.LOCAL.emote.current() : null;
        if (!ClientPlayNetworking.canSend(SmokeSignal.TYPE)) {
            sentSmoking = sentDragging = sentRolling = false;
            sentEmote = null;
            if (RauchenConfig.shareWithoutServer) {
                Look look = Smoker.LOCAL.look;
                int smoke = smoking && !STATE.isRolling() ? STATE.type().ordinal() : SkinChannel.NOTHING;
                int pose = STATE.isRolling() ? SkinChannel.ROLLING_POSE : emote == null ? SkinChannel.NOTHING : emote.ordinal();
                HiddenSync.send(mc, player, smoke, look.code() * SmokeType.COLOR_COUNT + look.color(), dragging, STATE.isRing(), pose);
            } else {
                HiddenSync.silence(mc);
            }
            return;
        }
        HiddenSync.silence(mc);
        if (smoking && (!sentSmoking || sentRolling && !STATE.isRolling())) {
            int value = STATE.isRolling() ? SmokeSignal.ROLLING
                : STATE.isFriendsLighter() ? SmokeSignal.FRIENDS_LIGHTER
                : STATE.phase() == SmokeState.Phase.LIGHTING || !STATE.type().needsLighter ? 0
                : SmokeSignal.LIT + STATE.stage();
            send(player, SmokeSignal.Kind.START, value);
        } else if (smoking && !Smoker.LOCAL.look.equals(sentLook)) {
            send(player, SmokeSignal.Kind.LOOK, 0);
        }
        if (!smoking && sentSmoking) send(player, SmokeSignal.Kind.END, 0);
        if (smoking && dragging && !sentDragging) send(player, SmokeSignal.Kind.DRAG, 0);
        if (smoking && !dragging && sentDragging) send(player, SmokeSignal.Kind.RELEASE, STATE.isRing() ? SmokeSignal.RING : 0);
        if (emote != sentEmote) {
            send(player, emote == null ? SmokeSignal.Kind.EMOTE_END : SmokeSignal.Kind.EMOTE, emote == null ? 0 : emote.ordinal());
        }
        sentSmoking = smoking;
        sentRolling = STATE.isRolling();
        sentLook = Smoker.LOCAL.look;
        sentDragging = smoking && dragging;
        sentEmote = emote;
    }

    private static void send(LocalPlayer player, SmokeSignal.Kind kind, int value) {
        ClientPlayNetworking.send(SmokeSignal.of(player.getUUID(), kind, STATE.type(), Smoker.LOCAL.look, value));
    }

    /** Einmalige Nachricht zum Teilen, auf dem Weg, den der Server hergibt. */
    static void send(LocalPlayer player, SmokeSignal.Kind kind) {
        if (ClientPlayNetworking.canSend(SmokeSignal.TYPE)) {
            send(player, kind, 0);
        } else if (RauchenConfig.shareWithoutServer) {
            HiddenSync.event(switch (kind) {
                case OFFER -> SkinChannel.OFFER;
                case OFFER_FIRE -> SkinChannel.OFFER_FIRE;
                case ACCEPT -> SkinChannel.ACCEPT;
                case HANDED -> SkinChannel.HANDED;
                default -> throw new IllegalArgumentException(kind.name());
            });
        }
    }

    private static void pee() {
        EmotePlayer emote = Smoker.LOCAL.emote;
        if (emote.isPlaying() && emote.current() == Emote.PINKELN) emote.stop();
        else emote.play(Emote.PINKELN);
    }

    /** Gelber Strahl in Blickrichtung. Wer höher schaut, kommt weiter. */
    private static void stream(Minecraft mc, AbstractClientPlayer player, int time, RandomSource random) {
        if (time < 8 || time > 150 && time % 7 > 1) return;
        // Zum Ende hin lässt der Druck nach.
        double power = time > 150 ? 0.45 : Math.min(1.0, Math.min((time - 6) / 10.0, (165 - time) / 40.0));
        Vec3 forward = Vec3.directionFromRotation(0f, player.getYRot());
        Vec3 from = player.position().add(forward.scale(0.32)).add(0, player.isCrouching() ? 0.6 : 0.72, 0);
        double up = Math.clamp(0.13 - player.getXRot() * 0.0035, -0.05, 0.3);
        for (int i = 0; i < 4; i++) {
            Vec3 jitter = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.004);
            Vec3 speed = forward.scale(0.17 * power).add(0, up * power, 0).add(jitter);
            SmokeParticles.drop(mc.level, from.add(speed.scale(i / 4.0)), speed, 0xF4D83C);
        }
        if (time % 3 == 0) sound(player, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, 0.5f, 1.3f + random.nextFloat() * 0.5f);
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

    /** Wie steil die Kamera das Emote von der Seite zeigt, oder 0. Nur wenn sie extra für das Emote umgestellt wurde. */
    public static float sideView() {
        EmotePlayer emote = Smoker.LOCAL.emote;
        if (previousCamera == null || !previousCamera.isFirstPerson() || !emote.isPlaying()) return 0f;
        return switch (emote.current()) {
            case WURM, LACHEN, SCHLAFEN, LIEGESTUETZE -> 25f;
            case ANTRAG -> 8f;
            default -> emote.isPaired() ? 8f : 0f;
        };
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
            int color = RauchenConfig.smokeColor(type, smoker.look, player.tickCount + i * 2);
            SmokeParticles.puff(mc.level, mouth(player), speed, size, 45 + random.nextInt(30), 0.55f, color);
            if (type == SmokeType.DRACHENPFEIFE) SmokeParticles.spark(mc.level, mouth(player).add(speed.scale(3)), 0.03);
        }
        if (type == SmokeType.VAPE && smoker.look.flavor() != Look.Flavor.NEUTRAL && random.nextInt(2) == 0) {
            Vec3 drift = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.03);
            SmokeParticles.aroma(mc.level, mouth(player).add(look.scale(0.3)), look.scale(0.1).add(drift).add(walk), smoker.look.flavor());
        }
    }

    /** Der gewählte Rauchtrick, läuft über mehrere Ticks nach dem Loslassen im richtigen Moment. */
    private static void trick(Minecraft mc, Smoker smoker, AbstractClientPlayer player, RandomSource random) {
        int left = smoker.state.blowTicks();
        switch (smoker.look.trick()) {
            case RINGE -> {
                if (smoker.state.isRingTick()) ring(mc, smoker, player, 0f, 0.12, 0.2f);
            }
            case DOPPELRINGE -> {
                if (!smoker.state.isRingTick()) return;
                ring(mc, smoker, player, -11f, 0.12, 0.15f);
                ring(mc, smoker, player, 11f, 0.12, 0.15f);
            }
            case RING_DURCH_RING -> {
                // Erst ein großer langsamer, dann fliegt ein kleiner schneller hindurch.
                if (left == 30) ring(mc, smoker, player, 0f, 0.07, 0.36f);
                if (left == 14) ring(mc, smoker, player, 0f, 0.2, 0.1f);
            }
            case DRACHE -> {
                if (left > 6) dragon(mc, smoker, player, random);
            }
        }
    }

    private static void ring(Minecraft mc, Smoker smoker, AbstractClientPlayer player, float sideways, double speed, float size) {
        Vec3 direction = Vec3.directionFromRotation(player.getXRot(), player.getYRot() + sideways);
        Quaternionf facing = new Quaternionf().rotationYXZ(
            (float) Math.toRadians(180f - player.getYRot() - sideways), (float) Math.toRadians(-player.getXRot()), 0f);
        int color = RauchenConfig.smokeColor(smoker.state.type(), smoker.look, player.tickCount * 2);
        SmokeParticles.ring(mc.level, mouth(player).add(0, 0.05, 0), direction.scale(speed), facing, size, color);
        sound(player, SoundEvents.BUBBLE_POP, 0.3f, 0.5f);
    }

    /** Zwei Rauchstrahlen aus der Nase, schräg nach unten und außen. */
    private static void dragon(Minecraft mc, Smoker smoker, AbstractClientPlayer player, RandomSource random) {
        SmokeType type = smoker.state.type();
        Vec3 look = player.getViewVector(1f), right = Vec3.directionFromRotation(0f, player.getYRot() + 90f);
        int color = RauchenConfig.smokeColor(type, smoker.look, player.tickCount * 2);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 nose = player.getEyePosition().add(look.scale(0.42)).add(right.scale(side * 0.05)).add(0, -0.08, 0);
            Vec3 speed = look.scale(0.1).add(right.scale(side * 0.055)).add(0, -0.06, 0)
                .add(new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.006));
            SmokeParticles.puff(mc.level, nose, speed, 0.07f, 26 + random.nextInt(12), 0.7f, color);
            if (type == SmokeType.DRACHENPFEIFE || random.nextInt(5) == 0) SmokeParticles.spark(mc.level, nose.add(speed.scale(2)), 0.02);
        }
        if (smoker.state.blowTicks() == 30) sound(player, SoundEvents.FIRECHARGE_USE, 0.15f, 1.5f);
    }

    private static int snackColor(Smoker smoker) {
        return smoker.look.color() == RauchenConfig.NATURAL ? smoker.state.type().smokeColor : RauchenConfig.deviceColor(smoker.look.color());
    }

    /** Was passiert, wenn man einen Snack wieder absetzt. */
    private static void finishBite(Minecraft mc, Smoker smoker, AbstractClientPlayer player, RandomSource random) {
        SmokeState state = smoker.state;
        switch (state.type()) {
            case KAUGUMMI -> {
                sound(player, SoundEvents.BUBBLE_POP, 0.6f, 1.4f - 0.6f * state.strength());
                for (int i = 0; i < 6 + 20 * state.strength(); i++) SmokeParticles.crumb(mc.level, mouth(player), 0.02 + 0.03 * state.strength(), snackColor(smoker));
            }
            case ENERGY -> {
                // Nach einem großen Schluck kribbelt es.
                if (state.isRing()) sound(player, SoundEvents.PLAYER_BURP, 0.3f, 1.2f);
                for (int i = 0; i < 4 + 14 * state.strength(); i++) {
                    Vec3 around = new Vec3(random.nextGaussian() * 0.5, random.nextGaussian() * 0.5 - 0.5, random.nextGaussian() * 0.5);
                    SmokeParticles.sparkle(mc.level, player.getEyePosition().add(player.getViewVector(1f)).add(around), 0xE8FF5A);
                }
            }
            case KAFFEE -> sound(player, SoundEvents.PLAYER_BREATH, 0.15f, 0.8f);
            case PUSTEBLASEN -> {
                if (!state.isRing()) return;
                SmokeParticles.bubble(mc.level, mouth(player).add(player.getViewVector(1f).scale(0.4)), player.getViewVector(1f).scale(0.06), 0.42f, bubbleColor(smoker, random));
                sound(player, SoundEvents.BUBBLE_POP, 0.4f, 0.6f);
            }
            default -> {}
        }
    }

    private static int bubbleColor(Smoker smoker, RandomSource random) {
        // Ohne gewählte Farbe schillert jede Blase anders.
        return smoker.look.color() == RauchenConfig.NATURAL
            ? RauchenConfig.rainbow(random.nextInt(90))
            : RauchenConfig.smokeColor(SmokeType.SEIFENBLASEN, smoker.look, random.nextInt(90));
    }

    private static void bubbles(Minecraft mc, Smoker smoker, AbstractClientPlayer player, RandomSource random) {
        Vec3 look = player.getViewVector(1f);
        Vec3 spread = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.025);
        SmokeParticles.bubble(mc.level, mouth(player), look.scale(0.08 + random.nextDouble() * 0.1).add(spread), 0.04f + random.nextFloat() * 0.09f, bubbleColor(smoker, random));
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

    static void sound(AbstractClientPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playLocalSound(player, sound, SoundSource.PLAYERS, volume, pitch);
    }

    static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    /** Kurzer Hinweis zur Bedienung, sobald man etwas in der Hand hat. */
    static void hint(Minecraft mc, SmokeType type) {
        message(mc, type.isSnack() ? "rauchen.an.snack" : type.disposable ? "rauchen.an.wegwerfen" : "rauchen.an.einstecken", type);
    }

    private static void message(Minecraft mc, String text, SmokeType type) {
        Component keyName = key.getTranslatedKeyMessage();
        mc.gui.hud.setOverlayMessage(Component.translatable(text, keyName, keyName), false);
    }
}
