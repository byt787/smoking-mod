package at.milka.rauchen;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Aussehen und Eigenheiten: Farbe, Muster, Vape-Geschmack und Rauchtrick. */
record Look(int color, Design design, Flavor flavor, Trick trick) {
    // Bei allen drei Listen gilt: neue Einträge hinten anhängen, die Reihenfolge ist Teil der Übertragung.

    /** Muster für Feuerzeug, Vape und Bong. */
    enum Design { SCHLICHT, CREEPER, ENDERMAN, FLAMMEN, HERZEN, GALAXIE }

    /** Vape-Geschmack mit eigener Dampffarbe und eigenen Partikeln. */
    enum Flavor {
        NEUTRAL(0), ERDBEERE(0xFF7D9C), MINZE(0x9FF5DC), BLAUBEERE(0x8492FF), ZITRONE(0xFFE972), MELONE(0x9BE86B);

        final int rgb;

        Flavor(int rgb) {
            this.rgb = rgb;
        }
    }

    enum Trick { RINGE, DOPPELRINGE, RING_DURCH_RING, DRACHE }

    private static final int FLAVORS = Flavor.values().length, TRICKS = Trick.values().length;
    static final int CODES = Design.values().length * FLAVORS * TRICKS;
    static final Look PLAIN = new Look(0, Design.SCHLICHT, Flavor.NEUTRAL, Trick.RINGE);

    static Component title(Enum<?> value) {
        return Component.translatable("rauchen." + value.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT) + "." + value.name().toLowerCase(Locale.ROOT));
    }

    /** Alles außer der Farbe als eine Zahl. */
    int code() {
        return (design.ordinal() * FLAVORS + flavor.ordinal()) * TRICKS + trick.ordinal();
    }

    static Look of(int color, int code) {
        return new Look(color, Design.values()[code / TRICKS / FLAVORS], Flavor.values()[code / TRICKS % FLAVORS], Trick.values()[code % TRICKS]);
    }
}
