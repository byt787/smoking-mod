package at.milka.rauchen;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Mth;

/** Gewählte Sorte und Farbe, gespeichert in config/rauchen.properties. */
public final class RauchenConfig {
    /** Farben für Rauch und Gerät. Die erste steht für den natürlichen Rauch, die letzte für Regenbogen. */
    public static final int[] COLORS = {0xE8E6E2, 0xF25C5C, 0xF59A3C, 0xF5D94A, 0x6CD36A, 0x4FB8F0, 0x9A6CF0, 0xF27CC0, 0xFFFFFF};
    public static final int NATURAL = 0, RAINBOW = SmokeType.COLOR_COUNT - 1;

    public static SmokeType type = SmokeType.ZIGARETTE;
    public static int color = NATURAL;
    static Look.Design design = Look.Design.SCHLICHT;
    static Look.Flavor flavor = Look.Flavor.NEUTRAL;
    static Look.Trick trick = Look.Trick.RINGE;
    static High.Trip trip = High.Trip.ZUFALL;
    /** Joints erst selbst drehen. */
    public static boolean roll = true;
    /** Mitspieler auch auf Servern ohne die Mod informieren, siehe {@link SkinChannel}. */
    public static boolean shareWithoutServer = true;

    /** Musikordner fürs Radio und seine Lautstärke in Prozent. */
    static final List<String> radioFolders = new ArrayList<>();
    static int radioVolume = 70;
    static boolean radioShuffle;
    /** Die Tastenbelegung stammt noch von Version 5.0 oder älter. */
    static boolean oldKeys = true;

    private RauchenConfig() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("rauchen.properties");
    }

    static void load() {
        if (!Files.exists(file())) return;
        try (Reader reader = Files.newBufferedReader(file())) {
            Properties p = new Properties();
            p.load(reader);
            type = SmokeType.valueOf(p.getProperty("sorte", type.name()));
            color = Math.clamp(Integer.parseInt(p.getProperty("farbe", "0")), 0, RAINBOW);
            design = Look.Design.valueOf(p.getProperty("design", design.name()));
            flavor = Look.Flavor.valueOf(p.getProperty("geschmack", flavor.name()));
            trick = Look.Trick.valueOf(p.getProperty("trick", trick.name()));
            trip = High.Trip.valueOf(p.getProperty("trip", trip.name()));
            roll = Boolean.parseBoolean(p.getProperty("selbst_drehen", "true"));
            shareWithoutServer = Boolean.parseBoolean(p.getProperty("ohne_server_teilen", "true"));
            oldKeys = !p.getProperty("tasten", "").equals("2");
            radioVolume = Math.clamp(Integer.parseInt(p.getProperty("radio_lautstaerke", "70")), 0, 100);
            radioShuffle = Boolean.parseBoolean(p.getProperty("radio_zufall", "false"));
            p.getProperty("radio_ordner", "").lines().filter(line -> !line.isBlank()).forEach(radioFolders::add);
        } catch (IOException | IllegalArgumentException e) {
            RauchenClient.LOGGER.warn("Einstellungen konnten nicht gelesen werden, nehme Standardwerte", e);
        }
    }

    static void save() {
        Properties p = new Properties();
        p.setProperty("sorte", type.name());
        p.setProperty("farbe", Integer.toString(color));
        p.setProperty("design", design.name());
        p.setProperty("geschmack", flavor.name());
        p.setProperty("trick", trick.name());
        p.setProperty("trip", trip.name());
        p.setProperty("selbst_drehen", Boolean.toString(roll));
        p.setProperty("ohne_server_teilen", Boolean.toString(shareWithoutServer));
        if (!oldKeys) p.setProperty("tasten", "2");
        p.setProperty("radio_ordner", String.join("\n", radioFolders));
        p.setProperty("radio_lautstaerke", Integer.toString(radioVolume));
        p.setProperty("radio_zufall", Boolean.toString(radioShuffle));
        try (Writer writer = Files.newBufferedWriter(file())) {
            p.store(writer, "Rauchen");
        } catch (IOException e) {
            RauchenClient.LOGGER.warn("Einstellungen konnten nicht gespeichert werden", e);
        }
    }

    static Look look() {
        return new Look(color, design, flavor, trick);
    }

    static int rainbow(float time) {
        return Mth.hsvToRgb(Mth.frac(time * 0.012f), 0.55f, 1f) & 0xFFFFFF;
    }

    /** Farbe einer neuen Rauchwolke. */
    static int smokeColor(SmokeType type, Look look, float time) {
        if (type == SmokeType.VAPE && look.flavor() != Look.Flavor.NEUTRAL) return look.flavor().rgb;
        int color = look.color();
        return color == NATURAL ? type.smokeColor : color == RAINBOW ? rainbow(time) : COLORS[color];
    }

    /** Farbe von Feuerzeug, Vape und Shisha-Glas. */
    static int deviceColor(int color) {
        return color == NATURAL ? 0xC8323A : color == RAINBOW ? 0xB060FF : COLORS[color];
    }
}
