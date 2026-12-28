package at.milka.rauchen;

/** Zustand und Animation der Zigarette. Kennt Minecraft nicht, läuft einmal pro Tick (20x pro Sekunde). */
public final class SmokeState {
    /** So viele Längenstufen hat das Modell beim Abbrennen. */
    public static final int STAGES = 10;
    /** Ein Zug dauert höchstens 3 Sekunden, danach wird automatisch ausgeatmet. */
    static final int MAX_DRAG = 60;
    static final int MIN_DRAG = 6;
    /** Beim Ziehen brennt es so viel schneller ab. */
    static final int DRAG_BURN = 10;
    /** Wer in diesem Zeitfenster loslässt, bläst Rauchringe. */
    static final int RING_FROM = 36, RING_TO = 46;
    static final int TAP_LENGTH = 12;

    // Zeitplan beim Anzünden (in Ticks)
    static final int IN_MOUTH = 11, LIGHTER_UP = 17, FLAME_ON = 25, EMBER = 31, FLAME_OFF = 36, LIGHTER_DOWN = 38, SMOKE = 44;
    // Zeitplan beim Wegschnippen
    static final int WIND_UP = 6, RELEASE = 9, FLICK_END = 18;

    public enum Phase { OFF, LIGHTING, SMOKING, FLICK, PUT_AWAY }
    public enum Event { NONE, START, FLAME, LIT, READY, RING_READY, EXHALE, ASH, FLICK, THROW, PUT_AWAY, BURNED_OUT }

    /** Werte zwischen 0 und 1, die der Renderer zwischen zwei Ticks weich überblendet. */
    public enum Anim {
        /** Hand von unten ins Bild. */ RAISE,
        /** Hand von der Ruhehaltung zum Mund. */ MOUTH,
        /** Hand hält das Feuerzeug vor die Zigarette. */ LIGHTER,
        /** Ausholen (negativ) und Schnippen (positiv). */ FLICK,
        /** Asche abklopfen. */ TAP
    }

    private final float[] now = new float[Anim.values().length];
    private final float[] last = new float[now.length];

    private Phase phase = Phase.OFF;
    private SmokeType type = SmokeType.ZIGARETTE;
    private int time;
    private int tap;
    private boolean ring;
    private float remaining;
    private int drag;
    private int exhale;
    private float strength;
    private float flickFrom, flickRaise;
    /** Nach dem Anzünden oder einem vollen Zug muss die Taste erst losgelassen werden. */
    private boolean waitForRelease;

    /** @param handFree ob die Hand die Zigarette dauerhaft halten kann, sonst bleibt sie im Mund */
    public Event tick(boolean keyDown, boolean sneaking, boolean handFree, SmokeType selected) {
        System.arraycopy(now, 0, last, 0, now.length);
        if (exhale > 0) exhale--;
        if (!keyDown) waitForRelease = false;
        boolean pressed = keyDown && !waitForRelease;
        time++;

        return switch (phase) {
            case OFF -> {
                if (!pressed || sneaking) yield Event.NONE;
                waitForRelease = true;
                remaining = 1f;
                drag = tap = 0;
                type = selected;
                enter(type.needsLighter ? Phase.LIGHTING : Phase.SMOKING);
                yield Event.START;
            }
            case LIGHTING -> tickLighting(keyDown);
            case SMOKING -> tickSmoking(keyDown, pressed, sneaking, handFree);
            case FLICK -> {
                set(Anim.MOUTH, flickFrom * (1f - ramp(0, WIND_UP)));
                set(Anim.RAISE, Math.max(flickRaise, ramp(0, WIND_UP - 2)) * (1f - ramp(RELEASE + 3, FLICK_END)));
                set(Anim.FLICK, time <= WIND_UP ? -ramp(1, WIND_UP) : -1f + 2f * ramp(WIND_UP, RELEASE));
                if (time >= FLICK_END) reset();
                yield time == RELEASE ? Event.THROW : Event.NONE;
            }
            case PUT_AWAY -> {
                set(Anim.RAISE, flickRaise * (1f - ramp(0, 9)));
                set(Anim.MOUTH, flickFrom * (1f - ramp(0, 7)));
                if (time >= 9) reset();
                yield Event.NONE;
            }
        };
    }

    private Event tickLighting(boolean keyDown) {
        if (time <= IN_MOUTH) {
            set(Anim.RAISE, ramp(0, 7));
            set(Anim.MOUTH, ramp(3, IN_MOUTH));
        } else if (time <= LIGHTER_UP) {
            set(Anim.RAISE, 1f - ramp(IN_MOUTH, LIGHTER_UP));
        } else {
            // Unten im Verborgenen wird aus der leeren Hand die Hand mit Feuerzeug.
            if (time == LIGHTER_UP + 1) setBoth(Anim.LIGHTER, 1f);
            set(Anim.RAISE, ramp(LIGHTER_UP, FLAME_ON - 2) * (1f - ramp(LIGHTER_DOWN, SMOKE)));
        }
        if (time >= SMOKE) {
            setBoth(Anim.LIGHTER, 0f);
            waitForRelease = keyDown;
            enter(Phase.SMOKING);
        }
        return time == FLAME_ON ? Event.FLAME : time == EMBER ? Event.LIT : Event.NONE;
    }

    private Event tickSmoking(boolean keyDown, boolean pressed, boolean sneaking, boolean handFree) {
        if (pressed && sneaking && drag == 0) {
            waitForRelease = true;
            finish();
            return type.disposable ? Event.FLICK : Event.PUT_AWAY;
        }
        Event event = !type.needsLighter && time == 1 ? Event.READY : Event.NONE;
        if (pressed) {
            drag++;
            tap = 0;
            if (drag == RING_FROM) event = Event.RING_READY;
        }
        if (drag > 0 && (!pressed || drag >= MAX_DRAG)) {
            if (drag >= MIN_DRAG) {
                strength = drag / (float) MAX_DRAG;
                ring = drag >= RING_FROM && drag <= RING_TO;
                exhale = ring ? 34 : 14 + (int) (25 * strength);
                if (type.ash) tap = -exhale - 8;
                event = Event.EXHALE;
            }
            drag = 0;
            waitForRelease = keyDown;
        }
        if (type.burnTicks > 0) remaining -= (drag > 0 ? DRAG_BURN : 1f) / type.burnTicks;
        if (remaining <= 0f) {
            waitForRelease = keyDown;
            finish();
            return Event.BURNED_OUT;
        }

        // Kurz nach dem Ausatmen wird die Asche abgeklopft.
        if (tap != 0 && drag == 0) {
            tap++;
            if (tap == 0) tap = 1;
            if (tap == TAP_LENGTH / 2) event = Event.ASH;
            if (tap >= TAP_LENGTH) tap = 0;
        }
        float t = tap > 0 ? tap / (float) TAP_LENGTH : 0f;
        set(Anim.TAP, (float) Math.sin(t * Math.PI) * (0.6f + 0.4f * (float) Math.sin(t * Math.PI * 4)));

        // Erst greift die Hand die Zigarette am Mund, dann nimmt sie sie herunter.
        boolean needHand = drag > 0 || handFree;
        float raise = get(Anim.RAISE);
        set(Anim.RAISE, approach(raise, needHand ? 1f : 0f, 0.35f));
        boolean atMouth = drag > 0 || !handFree || raise < 0.95f && get(Anim.MOUTH) > 0.95f;
        set(Anim.MOUTH, approach(get(Anim.MOUTH), atMouth ? 1f : 0f, drag > 0 ? 0.32f : 0.22f));
        return event;
    }

    /** Beendet das Rauchen: wegschnippen oder einstecken, je nach Sorte. */
    public void finish() {
        if (phase == Phase.OFF || phase == Phase.FLICK || phase == Phase.PUT_AWAY) return;
        flickFrom = get(Anim.MOUTH);
        flickRaise = phase == Phase.LIGHTING ? 0f : get(Anim.RAISE);
        setBoth(Anim.LIGHTER, 0f);
        setBoth(Anim.TAP, 0f);
        drag = tap = 0;
        enter(type.disposable ? Phase.FLICK : Phase.PUT_AWAY);
    }

    /** Steigt mitten im Rauchen ein, ohne Anzünden. Für Mitspieler, die schon rauchen. */
    void resume(SmokeType selected) {
        reset();
        type = selected;
        remaining = 1f;
        enter(Phase.SMOKING);
        time = 1;
    }

    /** Übernimmt vom Mitspieler, ob es Rauchringe werden. */
    void setRing(boolean value) {
        ring = value;
        if (ring) exhale = 34;
    }

    public void reset() {
        enter(Phase.OFF);
        drag = exhale = tap = 0;
        java.util.Arrays.fill(now, 0f);
        java.util.Arrays.fill(last, 0f);
    }

    private void enter(Phase next) {
        phase = next;
        time = 0;
    }

    /** Weicher Übergang von 0 auf 1 zwischen zwei Zeitpunkten. */
    private float ramp(int from, int to) {
        float t = Math.clamp((time - from) / (float) (to - from), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float approach(float value, float target, float speed) {
        float next = value + (target - value) * speed;
        return Math.abs(target - next) < 0.004f ? target : next;
    }

    private float get(Anim anim) { return now[anim.ordinal()]; }
    private void set(Anim anim, float value) { now[anim.ordinal()] = value; }
    private void setBoth(Anim anim, float value) { now[anim.ordinal()] = last[anim.ordinal()] = value; }

    public float anim(Anim anim, float partialTick) {
        int i = anim.ordinal();
        return last[i] + (now[i] - last[i]) * partialTick;
    }

    public Phase phase() { return phase; }
    /** Raucht noch und ist nicht schon beim Wegwerfen oder Einstecken. */
    boolean isSmoking() { return phase == Phase.LIGHTING || phase == Phase.SMOKING; }
    boolean isRing() { return ring; }
    public boolean isActive() { return phase != Phase.OFF; }
    /** Es glimmt und qualmt. */
    public boolean isLit() { return phase == Phase.SMOKING || phase == Phase.LIGHTING && time >= EMBER; }
    public boolean isFlameOn() { return phase == Phase.LIGHTING && time >= FLAME_ON && time < FLAME_OFF; }
    public boolean hasLighter() { return get(Anim.LIGHTER) > 0f; }
    /** Zigarette steckt im Mund, die Hand hält sie gerade nicht. */
    public boolean isLoose() { return phase == Phase.LIGHTING ? time > IN_MOUTH : phase == Phase.SMOKING && type.staysInMouth; }
    /** Schon weggeworfen, die Hand ist leer. */
    public boolean isThrown() { return phase == Phase.FLICK && time >= RELEASE; }
    public SmokeType type() { return type; }
    public boolean isDragging() { return drag > 0; }
    /** Kurze Pause nach dem Zug, damit die Hand erst aus dem Weg ist. */
    public boolean isExhaling() { return exhale > 0 && !ring && exhale < 10 + (int) (25 * strength); }
    /** Atmet gerade aus, egal ob Wolke oder Ringe. */
    public boolean isBlowing() { return exhale > 0; }
    /** In diesem Tick fliegt ein neuer Rauchring los. */
    public boolean isRingTick() { return ring && (exhale == 30 || exhale == 18 || exhale == 6); }
    public boolean isRingWindow() { return drag >= RING_FROM && drag <= RING_TO; }
    /** Stärkeres Glühen beim Ziehen und beim Anzünden. */
    public boolean isGlowing() { return drag > 4 || phase == Phase.LIGHTING && time >= EMBER; }
    public int dragTicks() { return drag; }
    public float strength() { return strength; }
    /** 0 = ganz neu, STAGES - 1 = fast nur noch Filter. */
    public int stage() { return Math.clamp((int) ((1f - remaining) * STAGES), 0, STAGES - 1); }
}
