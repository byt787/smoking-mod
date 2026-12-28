package at.milka.rauchen;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Ein rauchender Spieler: man selbst oder ein Mitspieler, der die Mod auch hat. */
public final class Smoker {
    public static final Smoker LOCAL = new Smoker();
    static final Map<UUID, Smoker> OTHERS = new HashMap<>();

    public final SmokeState state = new SmokeState();
    public final EmotePlayer emote = new EmotePlayer();
    Look look = Look.PLAIN;
    /** Aussehen eines geschenkten Joints und so weiter, solange er in der Hand ist. Sonst null. */
    Look borrowed;
    /** Standort der Shisha, oder null. */
    Vec3 hookah;
    float hookahYaw;
    int hookahAge;
    /** Wem die Shisha gehört, an der man mitraucht. Bei der eigenen null. */
    Smoker hookahHost;
    /** So viele Ticks ist der Mitspieler schon nicht mehr da. */
    int missing;

    // Nur für Mitspieler: was sie zuletzt geschickt haben.
    private boolean dragging, ring;

    private Smoker() {}

    /** Der Raucher zu einer Spielfigur, oder null wenn sie gerade nichts macht. */
    static Smoker of(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        if (mc.player.getId() == entityId) return LOCAL;
        if (OTHERS.isEmpty()) return null;
        Entity entity = mc.level.getEntity(entityId);
        return entity == null ? null : OTHERS.get(entity.getUUID());
    }

    static void receive(SmokeSignal signal) {
        Minecraft mc = Minecraft.getInstance();
        if (!signal.isValid() || mc.player == null || signal.player().equals(mc.player.getUUID())) return;
        Smoker smoker = OTHERS.computeIfAbsent(signal.player(), id -> new Smoker());
        smoker.look = signal.look();
        switch (signal.kind()) {
            case START -> {
                smoker.dragging = false;
                SmokeType type = signal.smokeType();
                switch (signal.value()) {
                    case 0 -> smoker.state.begin(type);
                    case SmokeSignal.ROLLING -> smoker.state.roll();
                    case SmokeSignal.FRIENDS_LIGHTER -> smoker.state.beginWithFriendsLighter(type);
                    default -> smoker.state.resume(type, Math.min(signal.value() - SmokeSignal.LIT, SmokeState.STAGES - 1));
                }
            }
            case DRAG -> smoker.dragging = true;
            case RELEASE -> {
                smoker.dragging = false;
                smoker.ring = signal.value() == SmokeSignal.RING;
            }
            case END -> {
                smoker.dragging = false;
                smoker.state.finish();
            }
            case EMOTE -> {
                if (signal.value() < Emote.values().length) smoker.emote.play(Emote.values()[signal.value()]);
            }
            case EMOTE_END -> smoker.emote.stop();
            case LOOK -> {}
            case OFFER -> smoker.state.offer(SmokeState.OFFER_TICKS);
            case OFFER_FIRE -> smoker.state.offerFire(SmokeState.OFFER_TICKS);
            case ACCEPT -> {}
            case HANDED -> {
                if (smoker.state.phase() != SmokeState.Phase.FIRE) smoker.state.handOver();
                else if (smoker.state.isOfferingFire()) smoker.state.acceptFire();
            }
        }
        Sharing.receive(mc, signal.player(), signal.kind());
    }

    /** Spielt die Eingaben eines Mitspielers nach, damit seine Animation genauso läuft wie bei ihm. */
    SmokeState.Event tickRemote(AbstractClientPlayer player) {
        state.rollAutomatically();
        boolean key = dragging && state.phase() == SmokeState.Phase.SMOKING;
        SmokeState.Event event = state.tick(key, false, CigaretteRenderer.handFree(player), state.type());
        if (event == SmokeState.Event.EXHALE) state.setRing(ring);
        return event;
    }

    boolean isIdle() {
        return !state.isActive() && !emote.isActive() && hookah == null;
    }

    void clear() {
        state.reset();
        emote.reset();
        hookah = null;
        hookahHost = null;
        borrowed = null;
        dragging = false;
    }
}
