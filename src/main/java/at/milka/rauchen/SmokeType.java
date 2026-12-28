package at.milka.rauchen;

import net.minecraft.network.chat.Component;

/** Alles, was man rauchen kann, mit seinen Eigenschaften. */
public enum SmokeType {
    //           Brenndauer  Feuerzeug  Asche  wegwerfbar  im Mund  Wolken  Größe  Farbe
    ZIGARETTE(     4800,     true,      true,  true,       true,    2,      1.0f,  0xD9D6D2),
    ZIGARRE(      12000,     true,      true,  true,       true,    3,      1.25f, 0xC4BBB0),
    PFEIFE(        9600,     true,      false, false,      true,    2,      1.1f,  0xCDC8C0),
    VAPE(             0,     false,     false, false,      false,   5,      1.7f,  0xF4F6FA),
    SHISHA(           0,     false,     false, false,      false,   5,      1.9f,  0xF0F0F0);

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

    public Component title() {
        return Component.translatable("rauchen.sorte." + id());
    }

    /** Glut-Position im Modell (in 1/16), oder null wenn nichts glimmt. */
    float[] tip(int stage) {
        float burned = stage / (float) (SmokeState.STAGES - 1);
        return switch (this) {
            case ZIGARETTE -> new float[] {8f, 8f, 1f + 6.4f * burned};
            case ZIGARRE -> new float[] {8f, 8f, -1f + 8f * burned};
            case PFEIFE -> new float[] {8f, 12f, 3.5f};
            case VAPE, SHISHA -> null;
        };
    }
}
