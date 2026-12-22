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

    private final String image;

    Checks(String image) {
        this.image = image;
    }

    /** Only trusted reference/no-change self-checks run directly on the host. */
    List<String> buildCommand(Path ws, String command, String name) throws IOException {
        if (image == null) {
            boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
            return windows ? List.of("cmd", "/c", command) : List.of("sh", "-c", command);
        }
        String user = Files.getAttribute(ws, "unix:uid") + ":" + Files.getAttribute(ws, "unix:gid");
        return List.of("docker", "run", "--rm", "--name", name, "--user", user, "--cap-drop=ALL",
                "--security-opt=no-new-privileges", "--pids-limit=512", "--memory=3g",
                "--mount", "type=bind,src=" + ws.toRealPath() + ",dst=/project", "-w", "/project",
                "-e", "HOME=/tmp", "-e", "MAVEN_CONFIG=/tmp/.m2",
                "-e", "MAVEN_OPTS=-Duser.home=/tmp", "--entrypoint", "sh", image, "-c", command);
    }

    /** Runs the build command (for example "./mvnw -q verify") and passes on exit code 0. */
    boolean build(Path ws, String command, int timeoutMinutes, Path logFile) throws Exception {
        if (command == null || command.isBlank()) {
            return true;
        }
        String name = "skillcheck-" + java.util.UUID.randomUUID();
        ProcessBuilder builder = new ProcessBuilder(buildCommand(ws, command, name))
                .directory(ws.toFile())
                .redirectErrorStream(true)
                .redirectOutput(logFile.toFile());
        // Give builds a small allowlist, never the agent's credential environment.
        builder.environment().keySet().retainAll(java.util.Set.of(
                "PATH", "JAVA_HOME", "HOME", "LANG", "TMPDIR", "TEMP", "TMP", "SystemRoot", "USERPROFILE"));
        Process p = builder.start();
        if (!p.waitFor(timeoutMinutes, TimeUnit.MINUTES)) {
            if (image != null) {
                var stop = new ProcessBuilder("docker", "stop", "--time", "2", name);
                stop.environment().clear();
                stop.environment().putAll(builder.environment());
                stop.start().waitFor(10, TimeUnit.SECONDS);
            }
            p.destroyForcibly();
            return false;
        }
        if (image != null && p.exitValue() >= 125 && p.exitValue() <= 127)
            throw new IOException("Container could not run the build; see " + logFile);
        return p.exitValue() == 0;
    }

    /**
     * Copies the check's overlay (for example hidden tests) into the project, then runs its command.
     * Passes on exit code 0. Overlays stay in place, so later checks see them too.
     */
    boolean command(Path ws, Path caseDir, TestCase.Check check, int defaultTimeout, Path logFile)
            throws Exception {
        if (check.overlay() != null && !check.overlay().isBlank()) {
            Path overlay = caseDir.resolve(check.overlay()).normalize();
            if (!Files.isDirectory(overlay)) {
                throw new IllegalArgumentException("Overlay folder not found for check " + check.id() + ": " + overlay);
            }
            Workspace.rejectLinks(ws);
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
