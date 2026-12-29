package streetlife.client;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.jetbrains.annotations.Nullable;

/**
 * Unpacks the map the player downloaded: the world into {@code saves}, resource packs that came with it into
 * {@code resourcepacks}. The map belongs to the Greenfield team and is not part of the modpack.
 */
final class MapInstall {
    /** What is wrong with the file, as a translation key. */
    static final class Problem extends IOException {
        final String key;

        Problem(String key) {
            super(key);
            this.key = key;
        }
    }

    record Result(String world, List<String> packs) {}

    private final Path game;
    volatile long done, total;

    MapInstall(Path game) {
        this.game = game;
    }

    /** The folder of an installed Greenfield world. */
    static @Nullable String installed(Path game) {
        Path saves = game.resolve("saves");
        if (!Files.isDirectory(saves)) return null;
        try (var s = Files.list(saves)) {
            return s.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).contains("greenfield") && Files.exists(p.resolve("level.dat")))
                    .map(p -> p.getFileName().toString()).sorted().findFirst().orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    Result unpack(Path file) throws IOException {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            String level = null;
            List<String> packRoots = new ArrayList<>();
            Map<String, ZipEntry> packZips = new LinkedHashMap<>();
            for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements(); ) {
                ZipEntry z = e.nextElement();
                String n = z.getName().replace('\\', '/');
                String base = n.substring(n.lastIndexOf('/') + 1);
                if (base.equals("level.dat") && (level == null || depth(n) < depth(level))) level = n;
                else if (base.equals("pack.mcmeta")) packRoots.add(n.substring(0, n.length() - base.length()));
                else if (base.toLowerCase(Locale.ROOT).endsWith(".zip")) packZips.put(n, z);
            }
            if (level == null) throw new Problem("streetlife.map.problem.no_world");
            String root = level.substring(0, level.length() - "level.dat".length());
            // A data pack inside the world stays there.
            packRoots.removeIf(r -> r.isEmpty() || r.startsWith(root));
            packZips.keySet().removeIf(r -> r.startsWith(root));

            total = zip.stream().filter(e -> !e.isDirectory()).mapToLong(e -> Math.max(0, e.getSize())).sum();
            if (Files.getFileStore(game).getUsableSpace() < total + (1L << 30)) throw new Problem("streetlife.map.problem.space");

            Path saves = Files.createDirectories(game.resolve("saves"));
            String name = leaf(root).isEmpty() ? "Greenfield" : leaf(root);
            if (!name.toLowerCase(Locale.ROOT).contains("greenfield")) name = "Greenfield " + name;
            name = free(saves, name.replaceAll("[^A-Za-z0-9 ._-]", "_").strip());
            Path temp = saves.resolve(name + ".part");
            delete(temp);
            copy(zip, root, temp);
            Files.move(temp, saves.resolve(name));

            List<String> packs = new ArrayList<>();
            Path into = Files.createDirectories(game.resolve("resourcepacks"));
            for (String r : packRoots) {
                String pack = leaf(r).replaceAll("[^A-Za-z0-9 ._-]", "_").strip();
                if (Files.exists(into.resolve(pack))) continue;
                copy(zip, r, into.resolve(pack));
                packs.add(pack);
            }
            for (String z : packZips.keySet()) {
                String pack = z.substring(z.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9 ._-]", "_").strip();
                if (Files.exists(into.resolve(pack))) continue;
                try (InputStream in = zip.getInputStream(packZips.get(z))) {
                    Files.copy(in, into.resolve(pack));
                }
                packs.add(pack);
            }
            return new Result(name, packs);
        }
    }

    private void copy(ZipFile zip, String root, Path to) throws IOException {
        Path base = Files.createDirectories(to).toAbsolutePath().normalize();
        for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements(); ) {
            ZipEntry z = e.nextElement();
            String n = z.getName().replace('\\', '/');
            if (!n.startsWith(root) || n.length() == root.length()) continue;
            Path out = base.resolve(n.substring(root.length())).normalize();
            if (!out.startsWith(base)) throw new Problem("streetlife.map.problem.broken");
            if (z.isDirectory() || n.endsWith("/")) {
                Files.createDirectories(out);
                continue;
            }
            if (out.getFileName().toString().equals("session.lock")) continue;
            Files.createDirectories(out.getParent());
            try (InputStream in = zip.getInputStream(z)) {
                Files.copy(in, out);
            }
            done += Math.max(0, z.getSize());
        }
    }

    private static int depth(String path) {
        return (int) path.chars().filter(c -> c == '/').count();
    }

    private static String leaf(String folder) {
        String f = folder.endsWith("/") ? folder.substring(0, folder.length() - 1) : folder;
        return f.substring(f.lastIndexOf('/') + 1);
    }

    private static String free(Path dir, String name) {
        String n = name;
        for (int i = 2; Files.exists(dir.resolve(n)); i++) n = name + " (" + i + ")";
        return n;
    }

    /** Only ever called for our own unfinished {@code .part} folder. */
    private static void delete(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (var s = Files.walk(dir)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
