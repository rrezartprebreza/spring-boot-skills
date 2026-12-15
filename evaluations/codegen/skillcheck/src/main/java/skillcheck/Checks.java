package skillcheck;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Deterministic checks: build, tests and rules. No LLM involved. */
final class Checks {

    private Checks() {
    }

    /** Runs the build command (for example "./mvnw -q verify") and passes on exit code 0. */
    static boolean build(Path ws, String command, int timeoutMinutes, Path logFile) throws Exception {
        if (command == null || command.isBlank()) {
            return true;
        }
        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
        List<String> shell = windows ? List.of("cmd", "/c", command) : List.of("sh", "-c", command);
        Process p = new ProcessBuilder(shell)
                .directory(ws.toFile())
                .redirectErrorStream(true)
                .redirectOutput(logFile.toFile())
                .start();
        if (!p.waitFor(timeoutMinutes, TimeUnit.MINUTES)) {
            p.destroyForcibly();
            return false;
        }
        return p.exitValue() == 0;
    }

    /**
     * Copies the check's overlay (for example hidden tests) into the project, then runs its command.
     * Passes on exit code 0. Overlays stay in place, so later checks see them too.
     */
    static boolean command(Path ws, Path caseDir, TestCase.Check check, int defaultTimeout, Path logFile)
            throws Exception {
        if (check.overlay() != null && !check.overlay().isBlank()) {
            Path overlay = caseDir.resolve(check.overlay()).normalize();
            if (!Files.isDirectory(overlay)) {
                throw new IllegalArgumentException("Overlay folder not found for check " + check.id() + ": " + overlay);
            }
            Workspace.copyTree(overlay, ws);
        }
        int timeout = check.timeoutMinutes() == null ? defaultTimeout : check.timeoutMinutes();
        return build(ws, check.command(), timeout, logFile);
    }

    /** Rule id to passed, in the order the rules are written. */
    static Map<String, Boolean> rules(List<TestCase.Rule> rules, Map<String, String> before,
                                      Map<String, String> after, Path ws) throws IOException {
        List<String> added = new ArrayList<>();
        List<String> touched = new ArrayList<>(); // added or changed
        for (var e : after.entrySet()) {
            String old = before.get(e.getKey());
            if (old == null) {
                added.add(e.getKey());
                touched.add(e.getKey());
            } else if (!old.equals(e.getValue())) {
                touched.add(e.getKey());
            }
        }

        Map<String, Boolean> results = new LinkedHashMap<>();
        for (TestCase.Rule rule : rules) {
            PathMatcher glob = FileSystems.getDefault().getPathMatcher("glob:" + rule.glob());
            Pattern regex = rule.regex() == null ? null : Pattern.compile(rule.regex());

            boolean passed = switch (rule.type()) {
                case "added-file-matches" -> {
                    List<String> inGlob = added.stream().filter(f -> glob.matches(Path.of(f))).toList();
                    yield !inGlob.isEmpty() && inGlob.stream()
                            .allMatch(f -> regex.matcher(Path.of(f).getFileName().toString()).matches());
                }
                case "unchanged" -> before.entrySet().stream()
                        .filter(e -> glob.matches(Path.of(e.getKey())))
                        .allMatch(e -> e.getValue().equals(after.get(e.getKey())));
                case "forbidden-regex" -> {
                    boolean found = false;
                    for (String f : touched) {
                        if (glob.matches(Path.of(f)) && regex.matcher(code(ws, f)).find()) {
                            found = true;
                            break;
                        }
                    }
                    yield !found;
                }
                case "required-regex" -> {
                    boolean found = false;
                    for (String f : touched) {
                        if (glob.matches(Path.of(f)) && regex.matcher(code(ws, f)).find()) {
                            found = true;
                            break;
                        }
                    }
                    yield found;
                }
                default -> throw new IllegalArgumentException("Unknown rule type: " + rule.type());
            };
            results.put(rule.id(), passed);
        }
        return results;
    }

    /**
     * File text with comments removed, so a rule matches what runs, not what is described.
     * SQL: -- line and /* block *\/ comments. Java: // line and /* block *\/ comments.
     * Other files are checked as they are.
     */
    static String code(Path ws, String file) throws IOException {
        String text = Files.readString(ws.resolve(file));
        String lower = file.toLowerCase();
        if (lower.endsWith(".sql")) {
            return text.replaceAll("(?s)/\\*.*?\\*/", " ").replaceAll("--[^\\n]*", " ");
        }
        if (lower.endsWith(".java")) {
            return text.replaceAll("(?s)/\\*.*?\\*/", " ").replaceAll("(?m)//[^\\n]*", " ");
        }
        return text;
    }
}
