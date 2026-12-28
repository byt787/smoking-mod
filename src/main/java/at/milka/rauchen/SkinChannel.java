package at.milka.rauchen;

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
    /** Eine Sorte braucht 1 + 8 + 4 Wechsel, alles andere 1 + 4 + 2. Beides ist ungerade, danach ist das Bit wieder aus. */
    private static final int LONG_MESSAGE = 13, SHORT_MESSAGE = 7;

    static final int NOTHING = -1;
    private static final int EMOTE_END = 14, END = 15;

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
        return isShort ? check(value, 4, 0b111, 2) : check(value, 8, 0b10011, 4);
    }

    /** Sorte und Farbe als eine Zahl. */
    public static int smokeCode(int type, int color, int colors) {
        return type * colors + color;
    }

    /** Bekommt jeden Tick den gewünschten Zustand und sagt, ob das Bit an sein soll. */
    public static final class Sender {
        private final java.util.ArrayDeque<Integer> runs = new java.util.ArrayDeque<>();
        private boolean level;
        private int left, lowFor;

        private int sentSmoke = NOTHING, sentEmote = NOTHING;
        private int smokingFor;
        /** Ticks bis zur nächsten Wiederholung, bei 0 ist sie fällig. NOTHING heißt: keine geplant. */
        private int repeatIn = NOTHING;
        private int smokeRepeats, emoteRepeats;
        private boolean refreshing;
        private boolean dragWanted, dragSending, ring, wasDragging;
        private int dragFor;

        /** @param smoke {@link #smokeCode} oder NOTHING, @param emote Nummer oder NOTHING */
        public boolean tick(int smoke, boolean dragging, boolean ringNow, int emote) {
            smokingFor = smoke == NOTHING ? 0 : smokingFor + 1;
            if (repeatIn > 0) repeatIn--;
            if (smoke == NOTHING) dragWanted = false;
            else if (dragging && !wasDragging) dragWanted = true;
            if (!dragging && wasDragging) ring = ringNow;
            wasDragging = dragging;

            // Ein echter Zug ist wichtiger als eine Wiederholung.
            if (refreshing && dragWanted) {
                refreshing = false;
                repeatIn = 20;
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
            refreshing = level = false;
            if (++lowFor < GAP) return false;

            if (smoke != sentSmoke) {
                sentSmoke = smoke;
                sendSmoke(smoke);
                smokeRepeats = 0;
                repeatIn = 20;
            } else if (emote != sentEmote) {
                sentEmote = emote;
                emoteRepeats = 1;
                sendEmote(emote);
            } else if (emoteRepeats > 0 && !dragWanted) {
                emoteRepeats--;
                sendEmote(emote);
            } else if (dragWanted) {
                dragWanted = false;
                dragSending = level = true;
                dragFor = 1;
                if (dragging) ring = false;
            } else if (repeatIn == 0) {
                refreshing = true;
                sendSmoke(smoke);
                // Das Ende wird nur zweimal wiederholt, danach ist Ruhe.
                boolean first = smokeRepeats++ == 0;
                repeatIn = first ? 100 : smoke == NOTHING ? NOTHING : 400;
            }
            return level;
        }

        /** Jemand Neues ist in Sicht und soll bald erfahren, was hier los ist. */
        public void refresh() {
            if (sentSmoke != NOTHING && repeatIn > 20) repeatIn = 20;
        }

        private void sendSmoke(int smoke) {
            if (smoke == NOTHING) send(true, END);
            else send(false, smoke * 2 + (smokingFor > 60 ? 1 : 0));
        }

        private void sendEmote(int emote) {
            send(true, emote == NOTHING ? EMOTE_END : emote);
        }

        private void send(boolean isShort, int value) {
            int data = isShort ? 4 : 8, checks = isShort ? 2 : 4;
            int bits = ((isShort ? 1 : 0) << data | value) << checks | check(isShort, value);
            for (int i = data + checks; i >= 0; i--) runs.add((bits >> i & 1) != 0 ? LONG : SHORT);
            level = true;
            left = runs.poll();
            lowFor = 0;
        }
    }

    public interface Listener {
        void smoke(int code, boolean alreadyLit);
        void end();
        void drag();
        void release(boolean ring);
        void emote(int id);
        void emoteEnd();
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
            boolean isShort = (bits >> count - 1 & 1) != 0;
            if (count < (isShort ? SHORT_MESSAGE : LONG_MESSAGE)) return;
            receiving = false;
            int checks = isShort ? 2 : 4;
            int value = bits >> checks & (isShort ? 0xF : 0xFF);
            if ((bits & (1 << checks) - 1) != check(isShort, value)) return;
            ready = true;
            if (!isShort) listener.smoke(value >> 1, (value & 1) != 0);
            else if (value == END) listener.end();
            else if (value == EMOTE_END) listener.emoteEnd();
            else listener.emote(value);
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
