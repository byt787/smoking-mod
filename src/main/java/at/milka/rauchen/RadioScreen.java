package at.milka.rauchen;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/** Bedienung des Radios: links die Alben, rechts die Songs, unten die Knöpfe. */
public final class RadioScreen extends Screen {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(RauchenClient.ID, "textures/gui/radio.png");
    private static final int WIDTH = 300, HEIGHT = 206;
    private static final int LIST_Y = 41, ROW = 12, ROWS = 10;
    private static final int ALBUM_X = 10, ALBUM_W = 95, SONG_X = 112, SONG_W = 178;
    private static final int BUTTON_Y = 175, BUTTON_H = 18;
    private static final int GOLD = 0xFFE9C46A, CREAM = 0xFFF1E3CF, LED = 0xFF7CFFCE, DIM = 0xFF8A8FA0;

    private enum Button {
        BACK(10, 20), PLAY(33, 34), NEXT(70, 20), SHUFFLE(94, 46), HERE(143, 58), VOLUME(204, 86);

        final int x, w;

        Button(int x, int w) {
            this.x = x;
            this.w = w;
        }
    }

    private static Path openAlbum;
    private static volatile boolean choosing;

    private int left, top, albumScroll, songScroll;
    private boolean draggingVolume;

    public RadioScreen() {
        super(Component.translatable("rauchen.radio"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
    }

    private static RadioLibrary.Album album() {
        List<RadioLibrary.Album> albums = RadioLibrary.albums;
        for (RadioLibrary.Album album : albums) if (album.folder().equals(openAlbum)) return album;
        return albums.isEmpty() ? null : albums.getFirst();
    }

    private static List<RadioLibrary.Song> songs() {
        RadioLibrary.Album album = album();
        return album == null ? List.of() : album.songs();
    }

    private boolean over(double mx, double my, int x, int y, int w, int h) {
        return mx >= left + x && mx < left + x + w && my >= top + y && my < top + y + h;
    }

    private boolean over(double mx, double my, Button button) {
        return over(mx, my, button.x, BUTTON_Y, button.w, BUTTON_H);
    }

    /** Zeile einer Liste unter der Maus, oder -1. */
    private int row(double mx, double my, int x, int w, int scroll, int size, int rows) {
        if (!over(mx, my, x, LIST_Y, w, rows * ROW)) return -1;
        int i = (int) (my - top - LIST_Y) / ROW + scroll;
        return i < size ? i : -1;
    }

    // Die letzte Zeile links ist der Knopf für neue Ordner.
    private static int albumRows() {
        return ROWS - 1;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, top, 0f, 0f, WIDTH, HEIGHT, 512, 256);
    }

    private void line(GuiGraphicsExtractor g, String text, int x, int y, int maxWidth, int color) {
        String shown = font.width(text) <= maxWidth ? text : font.plainSubstrByWidth(text, maxWidth - font.width("...")) + "...";
        g.text(font, shown, left + x, top + y, color, false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        display(g);

        List<RadioLibrary.Album> albums = RadioLibrary.albums;
        RadioLibrary.Album open = album();
        int hovered = row(mouseX, mouseY, ALBUM_X, ALBUM_W, albumScroll, albums.size(), albumRows());
        for (int i = 0; i < albumRows() && i + albumScroll < albums.size(); i++) {
            RadioLibrary.Album album = albums.get(i + albumScroll);
            int y = LIST_Y + i * ROW;
            boolean over = hovered == i + albumScroll;
            if (album == open) g.fill(left + ALBUM_X, top + y, left + ALBUM_X + ALBUM_W, top + y + ROW, 0xFF8E1E28);
            else if (over) g.fill(left + ALBUM_X, top + y, left + ALBUM_X + ALBUM_W, top + y + ROW, 0x30FFFFFF);
            line(g, album.title(), ALBUM_X + 3, y + 2, ALBUM_W - (over ? 17 : 6), album == open ? GOLD : CREAM);
            if (over) line(g, "x", ALBUM_X + ALBUM_W - 10, y + 2, 10, overRemove(mouseX) ? 0xFFFF6A6A : DIM);
        }
        int addY = LIST_Y + albumRows() * ROW;
        line(g, Component.translatable("rauchen.radio.ordner_neu").getString(), ALBUM_X + 3, addY + 2, ALBUM_W - 4, over(mouseX, mouseY, ALBUM_X, addY, ALBUM_W, ROW) ? 0xFFFFFFFF : GOLD);

        List<RadioLibrary.Song> songs = songs();
        if (RadioLibrary.scanning && songs.isEmpty()) {
            line(g, Component.translatable("rauchen.radio.sucht").getString(), SONG_X + 4, LIST_Y + 4, SONG_W - 8, DIM);
        } else if (open == null) {
            for (int i = 1; i <= 4; i++) line(g, Component.translatable("rauchen.radio.leer." + i).getString(), SONG_X + 4, LIST_Y + 4 + (i - 1) * 13, SONG_W - 6, i == 1 ? CREAM : DIM);
        } else if (songs.isEmpty()) {
            line(g, Component.translatable("rauchen.radio.keine_songs").getString(), SONG_X + 4, LIST_Y + 4, SONG_W - 8, DIM);
        }
        Path playing = Radio.playing();
        hovered = row(mouseX, mouseY, SONG_X, SONG_W, songScroll, songs.size(), ROWS);
        for (int i = 0; i < ROWS && i + songScroll < songs.size(); i++) {
            RadioLibrary.Song song = songs.get(i + songScroll);
            int y = LIST_Y + i * ROW;
            boolean active = song.file().equals(playing);
            if (hovered == i + songScroll) g.fill(left + SONG_X, top + y, left + SONG_X + SONG_W - 5, top + y + ROW, 0x30FFFFFF);
            line(g, (active ? "♪ " : "") + song.title(), SONG_X + 4, y + 2, SONG_W - 14, active ? LED : CREAM);
        }
        if (songs.size() > ROWS) {
            int track = ROWS * ROW, bar = Math.max(8, track * ROWS / songs.size());
            int y = top + LIST_Y + (track - bar) * songScroll / (songs.size() - ROWS);
            g.fill(left + SONG_X + SONG_W - 4, y, left + SONG_X + SONG_W - 1, y + bar, DIM);
        }
        for (Button button : Button.values()) button(g, button, over(mouseX, mouseY, button));
    }

    private boolean overRemove(double mx) {
        return mx >= left + ALBUM_X + ALBUM_W - 13;
    }

    private void display(GuiGraphicsExtractor g) {
        if (!Radio.isOn()) {
            line(g, Component.translatable("rauchen.radio.aus").getString(), 18, 16, 262, 0xFF4FA98A);
            return;
        }
        long seconds = Math.max(0, Radio.LOCAL.source.running ? Radio.LOCAL.source.positionMs() / 1000 : 0);
        int length = Radio.LOCAL.source.track.length;
        String time = clock(seconds) + (length > 0 ? " / " + clock(length / 4) : "");
        line(g, Radio.LOCAL.title, 18, 16, 258 - font.width(time), LED);
        g.text(font, time, left + WIDTH - 18 - font.width(time), top + 16, LED, false);
        if (length > 0) g.fill(left + 13, top + 27, left + 13 + (int) Math.min(274, 274 * seconds * 4 / length), top + 29, 0xFF3FB890);
    }

    private static String clock(long seconds) {
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    private void button(GuiGraphicsExtractor g, Button button, boolean over) {
        int x = left + button.x, y = top + BUTTON_Y;
        boolean lit = button == Button.SHUFFLE && RauchenConfig.radioShuffle;
        g.fill(x, y, x + button.w, y + BUTTON_H, 0xFF1C1D23);
        g.fill(x + 1, y + 1, x + button.w - 1, y + BUTTON_H - 1, over ? 0xFFB43A44 : lit ? 0xFF8E1E28 : 0xFF3A3C47);
        g.fill(x + 1, y + 1, x + button.w - 1, y + 2, over ? GOLD : 0xFF6A6E7E);
        if (button == Button.VOLUME) {
            g.fill(x + 1, y + 2, x + 1 + (button.w - 2) * RauchenConfig.radioVolume / 100, y + BUTTON_H - 1, 0xFF8E1E28);
        }
        Component text = switch (button) {
            case BACK -> Component.literal("<<");
            case PLAY -> Radio.isOn() ? Component.translatable("rauchen.radio.stop") : Component.literal(">");
            case NEXT -> Component.literal(">>");
            case SHUFFLE -> Component.translatable("rauchen.radio.zufall");
            case HERE -> Component.translatable("rauchen.radio.herstellen");
            case VOLUME -> Component.translatable("rauchen.radio.laut", RauchenConfig.radioVolume);
        };
        g.text(font, text, x + (button.w - font.width(text)) / 2, y + 5, lit || over ? 0xFFFFFFFF : CREAM);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double x = event.x(), y = event.y();
        int i = row(x, y, ALBUM_X, ALBUM_W, albumScroll, RadioLibrary.albums.size(), albumRows());
        if (i >= 0) {
            RadioLibrary.Album album = RadioLibrary.albums.get(i);
            if (overRemove(x)) RadioLibrary.remove(album);
            else openAlbum = album.folder();
            songScroll = 0;
            RauchenClient.click();
            return true;
        }
        if (over(x, y, ALBUM_X, LIST_Y + albumRows() * ROW, ALBUM_W, ROW)) {
            RauchenClient.click();
            chooseFolder();
            return true;
        }
        i = row(x, y, SONG_X, SONG_W, songScroll, songs().size(), ROWS);
        if (i >= 0) {
            Radio.play(minecraft, songs(), i);
            return true;
        }
        for (Button button : Button.values()) {
            if (!over(x, y, button)) continue;
            if (button != Button.VOLUME) RauchenClient.click();
            press(button, x);
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    private void press(Button button, double mouseX) {
        switch (button) {
            case BACK -> Radio.skip(-1);
            case NEXT -> Radio.skip(1);
            case PLAY -> {
                if (Radio.isOn()) Radio.stop();
                else Radio.play(minecraft, songs(), RauchenConfig.radioShuffle && !songs().isEmpty() ? (int) (Math.random() * songs().size()) : 0);
            }
            case SHUFFLE -> {
                RauchenConfig.radioShuffle = !RauchenConfig.radioShuffle;
                RauchenConfig.save();
            }
            case HERE -> {
                if (Radio.isOn()) Radio.place(minecraft.player);
            }
            case VOLUME -> {
                draggingVolume = true;
                volume(mouseX);
            }
        }
    }

    private void volume(double mouseX) {
        RauchenConfig.radioVolume = (int) Math.clamp((mouseX - left - Button.VOLUME.x) * 100 / Button.VOLUME.w, 0, 100);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!draggingVolume) return super.mouseDragged(event, dx, dy);
        volume(event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingVolume) RauchenConfig.save();
        draggingVolume = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sideways, double amount) {
        int step = amount > 0 ? -2 : 2;
        if (over(x, y, SONG_X, LIST_Y, SONG_W, ROWS * ROW)) songScroll = Math.clamp(songScroll + step, 0, Math.max(0, songs().size() - ROWS));
        else albumScroll = Math.clamp(albumScroll + step, 0, Math.max(0, RadioLibrary.albums.size() - albumRows()));
        return true;
    }

    /** Öffnet das Auswahlfenster des Betriebssystems. */
    private static void chooseFolder() {
        if (choosing) return;
        choosing = true;
        String title = Component.translatable("rauchen.radio.waehlen").getString();
        Runnable dialog = () -> {
            try {
                String folder = TinyFileDialogs.tinyfd_selectFolderDialog(title, System.getProperty("user.home"));
                if (folder != null) added(Path.of(folder));
            } finally {
                choosing = false;
            }
        };
        // Auf dem Mac darf nur der Haupt-Thread Fenster öffnen. Sonst läuft das Spiel währenddessen weiter.
        if (Util.getPlatform() == Util.OS.OSX) {
            dialog.run();
            return;
        }
        Thread thread = new Thread(dialog, "Rauchen Ordnerauswahl");
        thread.setDaemon(true);
        thread.start();
    }

    private static void added(Path folder) {
        Minecraft.getInstance().execute(() -> {
            if (RadioLibrary.add(folder)) openAlbum = folder.toAbsolutePath().normalize();
        });
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        for (Path file : files) {
            Path folder = Files.isDirectory(file) ? file : file.getParent();
            if (folder != null && RadioLibrary.add(folder)) openAlbum = folder.toAbsolutePath().normalize();
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (RauchenClient.radioKey.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
