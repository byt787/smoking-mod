package at.milka.rauchen;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Alle Emotes. Die Reihenfolge ist Teil der Übertragung, Neues kommt deshalb immer ans Ende. */
public enum Emote {
    WINKEN(70), DAB(35), JUBELN(80), FACEPALM(70), TANZEN(0), SITZEN(0), SALUTIEREN(60), CHILLEN(0),
    /** Hat eine eigene Taste und steht deshalb nicht im Auswahlrad. */
    PINKELN(170),
    FLOSS(0), ROBOTER(0), DISCO(0), KASATSCHOK(0), HUHN(0), HEADBANGEN(0), WURM(0), LUFTGITARRE(0),
    LACHEN(110), WEINEN(0), WUETEND(90), ZITTERN(0), DENKEN(0), ACHSELZUCKEN(45), KLATSCHEN(90), SCHLAFEN(0),
    ZEIGEN(60), VERBEUGEN(56), ANGEBEN(130), LUFTKUSS(48), HERZ(90), ZOMBIE(0), MEDITIEREN(0), BOXEN(0),
    LIEGESTUETZE(0), HAMPELMANN(0), SALTO(36), HANDSTAND(0),
    /** Zu zweit: Einer wartet, bis der andere mitmacht. */
    HIGH_FIVE(Together.WAIT, 28), UMARMEN(Together.WAIT, 64), ANTRAG(Together.WAIT + 60, 110),
    /** Die Antwort auf einen Antrag, nur über die Teilen-Taste. */
    JA(90, 110);

    /** Seiten im Auswahlrad. */
    public static final Emote[][] PAGES = {
        {WINKEN, DAB, JUBELN, FACEPALM, TANZEN, SITZEN, SALUTIEREN, CHILLEN},
        {FLOSS, ROBOTER, DISCO, KASATSCHOK, HUHN, HEADBANGEN, WURM, LUFTGITARRE},
        {LACHEN, WEINEN, WUETEND, ZITTERN, DENKEN, ACHSELZUCKEN, KLATSCHEN, SCHLAFEN},
        {ZEIGEN, VERBEUGEN, ANGEBEN, LUFTKUSS, HERZ, ZOMBIE, MEDITIEREN, BOXEN},
        {HIGH_FIVE, UMARMEN, ANTRAG, LIEGESTUETZE, HAMPELMANN, SALTO, HANDSTAND},
    };

    /** Dauer in Ticks, 0 = läuft bis zur nächsten Bewegung. */
    final int duration;
    /** Dauer ab dem Moment, in dem beide mitmachen. 0 = nichts für zwei. */
    final int pairDuration;

    Emote(int duration) {
        this(duration, 0);
    }

    Emote(int duration, int pairDuration) {
        this.duration = duration;
        this.pairDuration = pairDuration;
    }

    boolean isForTwo() {
        return pairDuration > 0;
    }

    /** Was der andere machen muss, damit es zu zweit weitergeht, oder null. */
    Emote answer() {
        return switch (this) {
            case HIGH_FIVE, UMARMEN -> this;
            case ANTRAG -> JA;
            default -> null;
        };
    }

    public Component title() {
        return Component.translatable("rauchen.emote." + name().toLowerCase(Locale.ROOT));
    }
}
