package at.milka.rauchen;

import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * Überträgt auf Servern ohne die Mod, was ein Spieler raucht. Jeder Minecraft-Server gibt die Skin-Einstellungen
 * (Hut, Jacke, Ärmel ...) an alle in Sichtweite weiter. Von den 8 Bits nutzt Minecraft nur 7, das achte ist
 * unsichtbar. Dieses eine Bit schalten wir wie eine Morsetaste an und aus. Kennt Minecraft nicht.
 *
 * <p>Kurze und lange Abstände zwischen zwei Wechseln stehen für 0 und 1. Ein Zug ist einfach "länger an, als es
 * in einer Nachricht je vorkommt". Ein kurzer Puls direkt nach dem Zug bedeutet Rauchringe.
 */
public final class SkinChannel {
    public static final int BIT = 0x80;

    // Längen beim Senden (in Ticks)
    static final int SHORT = 3, LONG = 8, GAP = 14, MIN_DRAG = 15;
    // Grenzen beim Empfangen (in Millisekunden)
    private static final int SPLIT = 275, SILENCE = 560, DRAG = 580;
    /** Das Aussehen braucht 1 + 11 + 5 Wechsel, alles andere 1 + 5 + 3. Beides ist ungerade, danach ist das Bit wieder aus. */
    private static final int LONG_MESSAGE = 17, SHORT_MESSAGE = 9;

    /** ROLLING_POSE steht beim Senden da, wo sonst die Nummer des Emotes steht. */
    static final int NOTHING = -1, ROLLING_POSE = -2;
    // Kurze Nachrichten: 0 bis 14 sind die Sorten, 15 ist Pinkeln, 16 bis 23 die Emotes, dann alles andere.
    private static final int PEE = 15, PEE_EMOTE = 8, EMOTES = 16;
    static final int ROLLING = 24, OFFER = 25, OFFER_FIRE = 26, ACCEPT = 27, HANDED = 28;
    /** Selten und nicht eilig, deshalb als lange Nachrichten: Zahlen, die es beim Aussehen nicht gibt. */
    static final int RADIO_ON = 32, RADIO_OFF = 33;
    private static final int LONG_EVENTS = 1500;
    private static final int EMOTE_END = 30, END = 31;
    /** Emotes nach dem Pinkeln kamen später dazu und passen nur noch in lange Nachrichten. Dafür die Zahlen, die am schnellsten gesendet sind. */
    private static final int FIRST_LONG_EMOTE = PEE_EMOTE + 1, LONG_EMOTES = 1536;
    private static final int[] EMOTE_CODES = IntStream.range(LONG_EMOTES, 2048).boxed()
        .sorted(Comparator.comparingInt((Integer code) -> Integer.bitCount(code << 5 | check(false, code))).thenComparing(Comparator.naturalOrder()))
        .limit(64).mapToInt(Integer::intValue).toArray();

    private SkinChannel() {}

    /** Prüfziffer, damit gestörte Nachrichten nicht als falsche Sorte ankommen. */
    private static int check(int value, int bits, int polynomial, int checkBits) {
        int rest = value << checkBits;
        for (int i = bits - 1; i >= 0; i--) {
            if ((rest >> i + checkBits & 1) != 0) rest ^= polynomial << i;
        }
        // Verschoben, damit auch lauter Nullen eine Prüfziffer ungleich Null haben.
        return (rest ^ 1) & (1 << checkBits) - 1;
    }

    private static int check(boolean isShort, int value) {
        return isShort ? check(value, 5, 0b1011, 3) : check(value, 11, 0b100101, 5);
    }

    /** Bekommt jeden Tick den gewünschten Zustand und sagt, ob das Bit an sein soll. */
    public static final class Sender {
        private final java.util.ArrayDeque<Integer> runs = new java.util.ArrayDeque<>();
        private boolean level;
        private int left, lowFor;

        private int sentSmoke = NOTHING, sentLook, sentEmote = NOTHING;
        private boolean lookDue, sendingLook, lookCut;
        private int lookPause;
        private final java.util.ArrayDeque<Integer> events = new java.util.ArrayDeque<>();
        /** Letztes Ereignis, das bei Gelegenheit zur Sicherheit wiederholt wird, und wie lange das noch sinnvoll ist. */
        private int again = NOTHING, againFor;
        /** Ticks bis zur nächsten Wiederholung, bei 0 ist sie fällig. NOTHING heißt: keine geplant. */
        private int repeatIn = NOTHING;
        private int smokeRepeats, emoteRepeats;
        /** Emote, das noch nicht gesendet ist. Geht auch dann noch raus, wenn es inzwischen vorbei ist. */
        private int emoteDue = NOTHING;
        private boolean refreshing;
        private boolean dragWanted, dragSending, ring, wasDragging;
        private int dragFor;

        /** @param smoke Nummer der Sorte oder NOTHING, @param look Farbe und Aussehen, @param emoteNow Nummer, ROLLING_POSE oder NOTHING */
        public boolean tick(int smoke, int look, boolean dragging, boolean ringNow, int emoteNow) {
            if (emoteNow != NOTHING) emoteDue = emoteNow != sentEmote && emoteNow != ROLLING_POSE ? emoteNow : NOTHING;
            int emote = emoteDue != NOTHING ? emoteDue : emoteNow;
            if (repeatIn > 0) repeatIn--;
            if (lookPause > 0) lookPause--;
            if (againFor > 0 && --againFor == 0) again = NOTHING;
            if (smoke == NOTHING) dragWanted = false;
            else if (dragging && !wasDragging) dragWanted = true;
            if (!dragging && wasDragging) ring = ringNow;
            wasDragging = dragging;

            // Alles Neue ist wichtiger als eine Wiederholung.
            if (refreshing && (dragWanted || !events.isEmpty() || smoke != sentSmoke || emote != sentEmote)) {
                refreshing = false;
                if (sendingLook) {
                    lookDue = lookCut = true;
                    lookPause = 0;
                } else {
                    repeatIn = 20;
                }
                sendingLook = false;
                runs.clear();
                left = 0;
                level = false;
            }
            if (dragSending) {
                if (++dragFor < MIN_DRAG || dragging) return level;
                dragSending = level = false;
                left = GAP;
                if (ring) {
                    left = SHORT;
                    runs.add(SHORT);
                    runs.add(GAP);
                }
                lowFor = 0;
            }
            if (left > 0 && --left == 0 && !runs.isEmpty()) {
                level = !level;
                left = runs.poll();
            }
            if (left > 0) {
                lowFor = level ? 0 : lowFor + 1;
                return level;
            }
            refreshing = sendingLook = level = false;
            if (++lowFor < GAP) return false;

            if (!events.isEmpty()) {
                again = events.poll();
                againFor = 160;
                sendEvent(again);
            } else if (smoke != sentSmoke) {
                sentSmoke = smoke;
                sendSmoke(smoke);
                smokeRepeats = 0;
                repeatIn = 20;
            } else if (emote != sentEmote) {
                sentEmote = emote;
                emoteDue = NOTHING;
                emoteRepeats = 1;
                sendEmote(emote);
            } else if (emoteRepeats > 0 && !dragWanted) {
                emoteRepeats--;
                sendEmote(emote);
            } else if (again != NOTHING && !dragWanted) {
                sendEvent(again);
                again = NOTHING;
            } else if (dragWanted) {
                dragWanted = false;
                dragSending = level = true;
                dragFor = 1;
                if (dragging) ring = false;
            } else if (repeatIn == 0 && (lookCut || !lookDue && look == sentLook)) {
                // Wurde das Aussehen gerade unterbrochen, ist erst die Wiederholung dran. Sonst käme sie bei vielen Zügen nie.
                lookCut = false;
                refreshing = true;
                sendSmoke(smoke);
                // Das Ende wird nur zweimal wiederholt, danach ist Ruhe.
                boolean first = smokeRepeats++ == 0;
                if (smokeRepeats == 2 && smoke != NOTHING) lookDue = look != 0;
                repeatIn = first ? 100 : smoke == NOTHING ? NOTHING : 400;
            } else if ((lookDue || look != sentLook) && (smoke != NOTHING || lookPause == 0)) {
                // Dauert am längsten und darf deshalb unterbrochen werden. Wer nicht raucht, schickt es nur selten.
                lookPause = 600;
                refreshing = sendingLook = true;
                sentLook = look;
                lookDue = lookCut = false;
                send(false, look);
            }
            return level;
        }

        /** Jemand Neues ist in Sicht und soll bald erfahren, was hier los ist. */
        public void refresh() {
            if (sentSmoke != NOTHING && repeatIn > 20) repeatIn = 20;
            lookDue = sentLook != 0;
        }

        /** Einmalige Nachricht. */
        public void event(int code) {
            events.add(code);
        }

        private void sendEvent(int code) {
            if (code < RADIO_ON) send(true, code);
            else send(false, LONG_EVENTS + code);
        }

        private void sendSmoke(int smoke) {
            send(true, smoke == NOTHING ? END : smoke);
        }

        private void sendEmote(int emote) {
            if (emote == NOTHING) send(true, EMOTE_END);
            else if (emote == ROLLING_POSE) send(true, ROLLING);
            else if (emote == PEE_EMOTE) send(true, PEE);
            else if (emote < PEE_EMOTE) send(true, EMOTES + emote);
            else send(false, EMOTE_CODES[emote - FIRST_LONG_EMOTE]);
        }

        private void send(boolean isShort, int value) {
            int data = isShort ? 5 : 11, checks = isShort ? 3 : 5;
            int bits = ((isShort ? 0 : 1) << data | value) << checks | check(isShort, value);
            for (int i = data + checks; i >= 0; i--) runs.add((bits >> i & 1) != 0 ? LONG : SHORT);
            level = true;
            left = runs.poll();
            lowFor = 0;
        }
    }

    public interface Listener {
        void smoke(int type);
        void look(int code);
        void end();
        void drag();
        void release(boolean ring);
        void emote(int id);
        void emoteEnd();
        /** ROLLING, OFFER, OFFER_FIRE, ACCEPT, HANDED, RADIO_ON oder RADIO_OFF. */
        void event(int code);
    }

    /** Liest das Bit eines Mitspielers. Alle Zeiten in Millisekunden. */
    public static final class Receiver {
        private final Listener listener;
        private boolean level, receiving, dragging, afterDrag;
        /** Bereit für die nächste Nachricht. Nach einer Störung erst wieder nach einer Pause. */
        private boolean ready;
        private long since;
        private int bits, count;

        public Receiver(Listener listener, boolean level, long now) {
            this.listener = listener;
            this.level = level;
            this.since = now;
        }

        public void level(boolean next, long now) {
            if (next == level) return;
            poll(now);
            int width = (int) (now - since);
            level = next;
            since = now;
            if (dragging) {
                dragging = false;
                afterDrag = true;
            } else if (afterDrag) {
                // Nur der kurze Puls für Rauchringe kommt so früh.
                if (!next) {
                    afterDrag = false;
                    ready = true;
                    listener.release(width < SPLIT);
                }
            } else if (next && (ready || width >= SILENCE)) {
                receiving = true;
                ready = false;
                bits = count = 0;
            } else if (receiving) {
                symbol(width);
            }
        }

        private void symbol(int width) {
            bits = bits << 1 | (width >= SPLIT ? 1 : 0);
            count++;
            boolean isShort = (bits >> count - 1 & 1) == 0;
            if (count < (isShort ? SHORT_MESSAGE : LONG_MESSAGE)) return;
            receiving = false;
            int checks = isShort ? 3 : 5;
            int value = bits >> checks & (isShort ? 0x1F : 0x7FF);
            if ((bits & (1 << checks) - 1) != check(isShort, value)) return;
            ready = true;
            if (!isShort && value >= LONG_EMOTES) {
                for (int i = 0; i < EMOTE_CODES.length; i++) if (EMOTE_CODES[i] == value) listener.emote(FIRST_LONG_EMOTE + i);
            } else if (!isShort && value >= LONG_EVENTS) listener.event(value - LONG_EVENTS);
            else if (!isShort) listener.look(value);
            else if (value == PEE) listener.emote(PEE_EMOTE);
            else if (value < EMOTES) listener.smoke(value);
            else if (value == END) listener.end();
            else if (value == EMOTE_END) listener.emoteEnd();
            else if (value < ROLLING) listener.emote(value - EMOTES);
            else listener.event(value);
        }

        /** Jeden Tick: erkennt, was sich nur durch Abwarten zeigt. */
        public void poll(long now) {
            long width = now - since;
            if (level && width >= DRAG && receiving) {
                receiving = false;
                if (count == 0) {
                    dragging = true;
                    listener.drag();
                }
            }
            if (!level && afterDrag && width >= DRAG) {
                afterDrag = false;
                ready = true;
                listener.release(false);
            }
        }
    }
}
