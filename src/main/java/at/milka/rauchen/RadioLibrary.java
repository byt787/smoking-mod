package at.milka.rauchen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/** Die Musik auf diesem Computer. Jeder Ordner mit Songs darin ist ein Album. */
final class RadioLibrary {
    private static final int MAX_SONGS = 5000;

    record Song(Path file, String title) {
        static Song of(Path file) {
            String name = file.getFileName().toString();
            return new Song(file, name.substring(0, name.lastIndexOf('.')));
        }
    }

    /** @param root der Ordner, den man hinzugefügt hat */
    record Album(Path folder, Path root, String title, List<Song> songs) {}

    static volatile List<Album> albums = List.of();
    static volatile boolean scanning;

    private RadioLibrary() {}

    static void rescan() {
        List<String> folders = List.copyOf(RauchenConfig.radioFolders);
        scanning = true;
        Thread thread = new Thread(() -> {
            List<Album> found = new ArrayList<>();
            for (String folder : folders) {
                try {
                    scan(Path.of(folder), found);
                } catch (IOException | RuntimeException e) {
                    RauchenClient.LOGGER.warn("Das Radio kann einen Musikordner nicht lesen: {}", e.toString());
                }
            }
            albums = List.copyOf(found);
            scanning = false;
        }, "Rauchen Musiksuche");
        thread.setDaemon(true);
        thread.start();
    }

    private static void scan(Path root, List<Album> found) throws IOException {
        Map<Path, List<Song>> byFolder = new TreeMap<>();
        try (Stream<Path> files = Files.walk(root, 4)) {
            files.filter(RadioAudio::isSupported).filter(Files::isRegularFile).limit(MAX_SONGS)
                .forEach(file -> byFolder.computeIfAbsent(file.getParent(), key -> new ArrayList<>()).add(Song.of(file)));
        }
        if (byFolder.isEmpty()) byFolder.put(root, new ArrayList<>());
        byFolder.forEach((folder, songs) -> {
            songs.sort(Comparator.comparing(Song::title, String.CASE_INSENSITIVE_ORDER));
            Path name = folder.getFileName();
            found.add(new Album(folder, root, name == null ? folder.toString() : name.toString(), List.copyOf(songs)));
        });
    }

    static boolean add(Path folder) {
        try {
            Path path = Files.isDirectory(folder) ? folder.toAbsolutePath().normalize() : null;
            if (path == null || RauchenConfig.radioFolders.contains(path.toString())) return false;
            RauchenConfig.radioFolders.add(path.toString());
        } catch (InvalidPathException e) {
            return false;
        }
        RauchenConfig.save();
        rescan();
        return true;
    }

    static void remove(Album album) {
        RauchenConfig.radioFolders.remove(album.root().toString());
        RauchenConfig.save();
        rescan();
    }
}
