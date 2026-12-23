package skillcheck;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

/** A clean, temporary copy of the starting code with the skill installed. */
final class Workspace {

    /** Folders that are never copied or compared. */
    private static final Set<String> SKIP = Set.of(".git", "target", "build", ".idea", "node_modules");

    private Workspace() {
    }

    static Path prepare(Path fixture, Path skillDir, String skillName) throws IOException {
        Path ws = Files.createTempDirectory("skillcheck-");
        copyTree(fixture, ws);
        if (skillDir == null) return ws; // the "without skill" side of --with-without
        // Claude Code loads project skills from .claude/skills/<name>/SKILL.md;
        // Codex and other agents that follow the open skills layout use .agents/skills/<name>/.
        copyTree(skillDir, ws.resolve(".claude").resolve("skills").resolve(skillName));
        copyTree(skillDir, ws.resolve(".agents").resolve("skills").resolve(skillName));
        return ws;
    }

    static void copyTree(Path src, Path dst) throws IOException {
        try (Stream<Path> files = Files.walk(src)) {
            for (Path p : (Iterable<Path>) files::iterator) {
                if (Files.isSymbolicLink(p)) throw new IOException("Unexpected source symlink: " + p);
                Path rel = src.relativize(p);
                if (skipped(rel)) {
                    continue;
                }
                Path target = dst.resolve(rel.toString());
                if (Files.isDirectory(p)) {
                    Files.createDirectories(target);
                } else {
                    Files.createDirectories(target.getParent());
                    Files.copy(p, target, REPLACE_EXISTING);
                }
            }
        }
    }

    /** Generated files and overlay parents must stay inside the disposable project. */
    static void rejectLinks(Path root) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            if (paths.anyMatch(Files::isSymbolicLink)) throw new IOException("Unexpected symlink in " + root);
        }
    }

    /** Relative path to SHA-256 of every file, excluding the installed skill and build output. */
    static Map<String, String> snapshot(Path root) throws IOException {
        rejectLinks(root);
        Map<String, String> result = new TreeMap<>();
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(Files::isRegularFile).forEach(p -> {
                Path rel = root.relativize(p);
                if (skipped(rel) || rel.startsWith(".claude") || rel.startsWith(".agents")) {
                    return;
                }
                result.put(rel.toString().replace('\\', '/'), sha256(p));
            });
        }
        return result;
    }

    /** Short hash of all files in a skill folder: changes whenever the skill changes. */
    static String version(Path skillDir) throws IOException {
        StringBuilder all = new StringBuilder();
        snapshot(skillDir).forEach((k, v) -> all.append(k).append('=').append(v).append('\n'));
        return sha256(all.toString().getBytes()).substring(0, 10);
    }

    static void delete(Path root) {
        try (Stream<Path> files = Files.walk(root)) {
            files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException e) {
            // best effort: temp folders are cleaned by the OS eventually
        }
    }

    private static boolean skipped(Path rel) {
        return rel.getNameCount() > 0 && SKIP.contains(rel.getName(0).toString());
    }

    private static String sha256(Path file) {
        try {
            return sha256(Files.readAllBytes(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
