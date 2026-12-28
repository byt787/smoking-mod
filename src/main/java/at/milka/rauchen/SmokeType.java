package at.milka.rauchen;

import net.minecraft.network.chat.Component;

/** Alles, was man rauchen kann, mit seinen Eigenschaften. */
public enum SmokeType {
    //           Brenndauer  Feuerzeug  Asche  wegwerfbar  im Mund  Wolken  Größe  Farbe
    ZIGARETTE(     4800,     true,      true,  true,       true,    2,      1.0f,  0xD9D6D2),
    ZIGARRE(      12000,     true,      true,  true,       true,    3,      1.25f, 0xC4BBB0),
    PFEIFE(        9600,     true,      false, false,      true,    2,      1.1f,  0xCDC8C0),
    VAPE(             0,     false,     false, false,      false,   5,      1.7f,  0xF4F6FA),
    SHISHA(           0,     false,     false, false,      false,   5,      1.9f,  0xF0F0F0),
    JOINT(         7200,     true,      true,  true,       true,    3,      1.3f,  0xD3DCCB),
    BONG(             0,     false,     false, false,      false,   6,      1.8f,  0xDCE6D6),
    DRACHENPFEIFE(    0,     false,     false, false,      true,    4,      1.3f,  0xA45CF0),
    SEIFENBLASEN(     0,     false,     false, false,      true,    1,      1.0f,  0xDDF4FF);

    // Neue Sorten immer hinten anhängen: Die Reihenfolge ist Teil der Übertragung zwischen Spielern.

    /** Anzahl der Farben im Schachtel-Menü. */
    static final int COLOR_COUNT = 9;

    /** Dauer in Ticks ohne Ziehen, 0 = brennt nie ab. */
    public final int burnTicks;
    public final boolean needsLighter, ash, disposable, staysInMouth;
    public final int puffs;
    public final float puffSize;
    public final int smokeColor;

    SmokeType(int burnTicks, boolean needsLighter, boolean ash, boolean disposable, boolean staysInMouth, int puffs, float puffSize, int smokeColor) {
        this.burnTicks = burnTicks;
        this.needsLighter = needsLighter;
        this.ash = ash;
        this.disposable = disposable;
        this.staysInMouth = staysInMouth;
        this.puffs = puffs;
        this.puffSize = puffSize;
        this.smokeColor = smokeColor;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Hat rein optische Effekte auf das Bild. */
    public boolean isWeed() {
        return this == JOINT || this == BONG;
    }

    /** Wird aufrecht gehalten und zum Ziehen gekippt. */
    boolean isUpright() {
        return this == VAPE || this == BONG;
    }

    public Component title() {
        return Component.translatable("rauchen.sorte." + id());
    }

    /** Glut-Position im Modell (in 1/16), oder null wenn nichts glimmt. */
    float[] tip(int stage) {
        float burned = stage / (float) (SmokeState.STAGES - 1);
        return switch (this) {
            case ZIGARETTE -> new float[] {8f, 8f, 1f + 6.4f * burned};
            case ZIGARRE -> new float[] {8f, 8f, -1f + 8f * burned};
            case JOINT -> new float[] {8f, 8f, 8f * burned};
            case DRACHENPFEIFE -> new float[] {8f, 12f, 3f};
            case PFEIFE -> new float[] {8f, 12f, 3.5f};
            case VAPE, SHISHA, BONG, SEIFENBLASEN -> null;
        };
    }
}
