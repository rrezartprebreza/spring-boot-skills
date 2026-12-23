package skillcheck;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * skillcheck run     --cases cases/ [--runs 5] [--agent claude|codex|command] [--out results/] [--budget 2.0]
 *                    [--claude-bin path] [--skills a,b] [--review] [--review-model m]
 *                    [--agent-cmd 'cmd using $SKILLCHECK_PROMPT'] [--agent-name codex] [--with-without]
 * skillcheck compare --baseline baselines/claude.json --current results/<run>/summary.json [--threshold 15]
 *
 * compare exits with code 1 when any skill is Worse, so a pipeline can fail on it.
 */
public final class Main {

    private static final ObjectMapper YAML = new ObjectMapper(new YAMLFactory());
    private static final ObjectMapper JSON = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    private static final ObjectMapper JSONL = new ObjectMapper();

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            usage();
            System.exit(2);
        }
        Map<String, String> opts = options(args);
        int code = switch (args[0]) {
            case "run" -> run(opts);
            case "compare" -> compare(opts);
            default -> {
                usage();
                yield 2;
            }
        };
        System.exit(code);
    }

    private static int run(Map<String, String> o) throws Exception {
        Path casesDir = Path.of(require(o, "cases"));
        int runs = Integer.parseInt(o.getOrDefault("runs", "5"));
        double budget = Double.parseDouble(o.getOrDefault("budget", "2.0"));
        int boot = Integer.parseInt(o.getOrDefault("boot", "4"));
        if (boot != 3 && boot != 4) throw new IllegalArgumentException("--boot must be 3 or 4");
        if (runs < 1) throw new IllegalArgumentException("--runs must be positive");
        String model = o.getOrDefault("model", "unspecified");
        AgentRunner agent = agent(o.getOrDefault("agent", "claude"), o);
        // --with-without runs every case a second time with no skill installed, to see whether the skill helps.
        boolean[] sides = o.containsKey("with-without") ? new boolean[] {true, false} : new boolean[] {true};
        String image = agent instanceof SelfCheck ? null : System.getenv("SKILLCHECK_BUILD_IMAGE");
        if (!(agent instanceof SelfCheck)) {
            if (image == null || !image.matches("[a-zA-Z0-9][a-zA-Z0-9./_:-]*@sha256:[a-f0-9]{64}"))
                throw new IllegalArgumentException("Set SKILLCHECK_BUILD_IMAGE to a reviewed Maven JDK image pinned by digest");
            ProcessBuilder docker = new ProcessBuilder("docker", "image", "inspect", image)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD);
            docker.environment().keySet().retainAll(java.util.Set.of("HOME", "PATH"));
            if (docker.start().waitFor() != 0) throw new IllegalStateException("Start Docker and pull the pinned image first");
        }
        Checks verifier = new Checks(image);
        AiReviewer reviewer = o.containsKey("review")
                ? new AiReviewer(claudeBin(o), o.get("review-model"))
                : null;
        String stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC).format(Instant.now());
        Path out = Path.of(o.getOrDefault("out", "results")).resolve(stamp + "-boot" + boot + "-" + agent.name());
        Files.createDirectories(out);

        List<Path> caseFiles;
        try (Stream<Path> s = Files.walk(casesDir)) {
            caseFiles = s.filter(p -> p.toString().endsWith(".yaml") || p.toString().endsWith(".yml")).sorted().toList();
        }
        if (caseFiles.isEmpty()) {
            System.err.println("No test cases found in " + casesDir);
            return 2;
        }

        // --skills a,b runs only those skills (used by CI to test only the skills a change touches).
        java.util.Set<String> onlySkills = o.containsKey("skills")
                ? new java.util.HashSet<>(List.of(o.get("skills").split(",")))
                : null;

        List<Report.RunResult> results = new ArrayList<>();
        List<Report.RunResult> without = new ArrayList<>(); // kept apart: summary.json stays "with skill" only

        for (Path file : caseFiles) {
            // Overlays and reference solutions can contain YAML files of their own (application.yml):
            // only files that look like a test case are cases.
            var node = YAML.readTree(file.toFile());
            if (node == null || !node.isObject() || !node.hasNonNull("prompt") || !node.hasNonNull("fixture")) {
                continue;
            }
            TestCase tc = YAML.treeToValue(node, TestCase.class);
            if (onlySkills != null && !onlySkills.contains(tc.skill())) {
                continue;
            }
            Path base = file.getParent();
            Path fixture = base.resolve(tc.fixture()).normalize();
            Path skillDir = base.resolve(tc.skillDir().replace("{boot}", Integer.toString(boot))).normalize();
            String version = Workspace.version(skillDir);

            for (int i = 1; i <= runs; i++) {
              // The two sides alternate, so a slow or changed model service affects both alike.
              for (boolean withSkill : sides) {
                System.out.printf("%s / %s  run %d/%d%s ... ", tc.skill(), tc.id(), i, runs,
                        withSkill ? "" : " (without skill)");
                Path ws = Workspace.prepare(fixture, withSkill ? skillDir : null, tc.skill());
                try {
                    if (boot == 3) Workspace.copyTree(fixture.resolveSibling("boot3"), ws);
                    Map<String, String> before = Workspace.snapshot(ws);
                    Path logs = out.resolve("logs").resolve(tc.skill()).resolve(tc.id() + "-" + i + (withSkill ? "" : "-without"));
                    Files.createDirectories(logs);

                    AgentRunner.AgentRun ar;
                    if (agent instanceof SelfCheck self) {
                        // Validate the case itself: a known-good solution must pass, no change must fail.
                        if (self.applyReference()) {
                            if (tc.reference() == null) {
                                throw new IllegalArgumentException("Case " + tc.id() + " has no reference solution");
                            }
                            Workspace.copyTree(base.resolve(tc.reference()).normalize(), ws);
                        }
                        ar = new AgentRunner.AgentRun(0, false, false, 0, 0, null, false);
                    } else {
                        ar = agent.run(ws, tc.prompt(), tc.skill(), tc.timeout(), budget, logs.resolve("agent.jsonl"));
                    }
                    if (ar.agentError() != null) {
                        System.out.println("STOPPED");
                        System.err.println("\nThe agent could not run: " + ar.agentError()
                                + "\nFix this first (for Claude Code: run `claude`, then /login). No results were saved for this run."
                                + "\nLog: " + logs.resolve("agent.jsonl"));
                        return 3;
                    }
                    Map<String, String> after = Workspace.snapshot(ws);

                    // 1. The agent's own result must build and pass its tests.
                    boolean build = !ar.timedOut() && verifier.build(ws, tc.build(), tc.timeout(), logs.resolve("build.log"));
                    // 2. Rules on the files the agent added or changed.
                    Map<String, Boolean> rules = Checks.rules(tc.rulesOrEmpty().stream()
                            .filter(rule -> rule.boot() == null || rule.boot() == boot).toList(), before, after, ws);
                    Workspace.rejectLinks(ws);
                    // 3. Optional AI review, before overlays change the project. Never decides pass/fail.
                    Double review = null;
                    if (reviewer != null && tc.review() != null && tc.review().rubric() != null && !ar.timedOut()) {
                        review = reviewer.review(tc.prompt(), tc.review().rubric(),
                                AiReviewer.changes(ws, before, after), logs.resolve("review.json"));
                    }
                    // 4. Commands: hidden tests, static analysis, mutation tests, any tool.
                    Map<String, Boolean> checks = new java.util.LinkedHashMap<>();
                    for (TestCase.Check check : tc.checksOrEmpty()) {
                        checks.put(check.id(), !ar.timedOut() && verifier.command(ws, base, check, tc.timeout(),
                                logs.resolve("check-" + check.id() + ".log")));
                    }
                    boolean skillOk = !withSkill || agent instanceof SelfCheck || skillSatisfied(tc.skillUseRequired(), ar);
                    boolean passed = ar.exitCode() == 0 && build && skillOk
                            && !rules.containsValue(false) && !checks.containsValue(false);
                    if (agent instanceof SelfCheck && !build)
                        throw new IllegalStateException("Fixture build failed; not a valid negative control: " + logs);

                    var r = new Report.RunResult(tc.id(), tc.skill(), version, agent.name(), model, boot, i, passed, build,
                            ar.skillUsed(), ar.skillUseKnown(), rules, checks, review, ar.costUsd(), ar.durationMs(), ar.timedOut(),
                            Instant.now().toString());
                    (withSkill ? results : without).add(r);
                    Files.writeString(out.resolve(withSkill ? "runs.jsonl" : "runs-without-skill.jsonl"), JSONL.writeValueAsString(r) + "\n",
                            java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
                    System.out.println((passed ? "PASS" : "FAIL" + failReason(r, withSkill))
                            + (review == null ? "" : "  [AI review " + review + "%]"));
                } finally {
                    Workspace.delete(ws);
                }
              }
            }
        }

        if (results.isEmpty()) {
            System.err.println("No test cases matched" + (onlySkills == null ? "" : " --skills " + onlySkills));
            return 2;
        }
        List<Report.SkillSummary> summary = Report.summarize(results);
        JSON.writeValue(out.resolve("summary.json").toFile(), summary);
        String table = Report.summaryTable(summary);
        Files.writeString(out.resolve("summary.md"), table);
        System.out.println();
        System.out.println(table);
        if (!without.isEmpty()) {
            String uplift = Report.upliftTable(Report.uplift(results, without));
            Files.writeString(out.resolve("uplift.md"), uplift);
            System.out.println(uplift);
        }
        System.out.println("Results: " + out.toAbsolutePath());

        // --expect pass|fail: for self-checks in CI. A reference solution must pass every run;
        // no change must fail every run. Exit 4 when a run does not match.
        String expect = o.get("expect");
        if (expect != null) {
            boolean wantPass = expect.equals("pass");
            List<String> wrong = results.stream().filter(r -> r.passed() != wantPass)
                    .map(r -> r.skill() + "/" + r.caseId()).toList();
            if (!wrong.isEmpty()) {
                System.err.println("Expected every run to " + expect + ", but these did not: " + wrong);
                return 4;
            }
            System.out.println("All runs " + (wantPass ? "passed" : "failed") + " as expected.");
        }
        return 0;
    }

    static boolean skillSatisfied(boolean required, AgentRunner.AgentRun run) {
        return !required || (run.skillUseKnown() && run.skillUsed());
    }

    private static int compare(Map<String, String> o) throws Exception {
        TypeReference<List<Report.SkillSummary>> type = new TypeReference<>() {
        };
        List<Report.SkillSummary> baseline = JSON.readValue(Path.of(require(o, "baseline")).toFile(), type);
        Path currentFile = Path.of(require(o, "current"));
        List<Report.SkillSummary> current = JSON.readValue(currentFile.toFile(), type);
        double threshold = Double.parseDouble(o.getOrDefault("threshold", "15"));

        List<Report.Comparison> comparisons = Report.compare(baseline, current, threshold);
        String md = Report.comparisonTable(comparisons, threshold);
        Files.writeString(currentFile.resolveSibling("compare.md"), md);
        System.out.println(md);

        boolean worse = comparisons.stream().anyMatch(c -> c.verdict() == Report.Verdict.WORSE);
        return worse ? 1 : 0;
    }

    private static AgentRunner agent(String name, Map<String, String> o) {
        return switch (name) {
            case "claude" -> new ClaudeCodeRunner(claudeBin(o), o.get("model"));
            case "codex" -> new CodexRunner(o.getOrDefault("codex-bin", "codex"), o.get("model"));
            // Any other agent (Codex, Gemini, Copilot CLI, ...): a shell command that reads $SKILLCHECK_PROMPT.
            case "command" -> new CommandAgentRunner(o.getOrDefault("agent-name", "command"), require(o, "agent-cmd"));
            // Self-checks for the test cases, no AI: a known-good solution must pass, no change must fail.
            case "reference" -> new SelfCheck("reference", true);
            case "none" -> new SelfCheck("none", false);
            default -> throw new IllegalArgumentException("Unknown agent: " + name + " (use claude, codex, command, reference or none)");
        };
    }

    /** Not an agent: applies the case's reference solution, or nothing, to check the case itself. */
    record SelfCheck(String name, boolean applyReference) implements AgentRunner {
        @Override
        public AgentRun run(Path ws, String prompt, String skill, int timeoutMinutes, double maxBudgetUsd, Path logFile) {
            throw new UnsupportedOperationException("handled in Main.run");
        }
    }

    private static String claudeBin(Map<String, String> o) {
        return o.getOrDefault("claude-bin", System.getenv().getOrDefault("SKILLCHECK_CLAUDE", "claude"));
    }

    private static String failReason(Report.RunResult r, boolean withSkill) {
        List<String> why = new ArrayList<>();
        if (r.timedOut()) why.add("timeout");
        if (!r.build()) why.add("build");
        if (withSkill && !r.skillUsed() && !List.of("none", "reference").contains(r.agent()))
            why.add(r.skillUseKnown() ? "skill under test not used" : "skill use unverified");
        r.rules().forEach((id, ok) -> {
            if (!ok) why.add(id);
        });
        r.checks().forEach((id, ok) -> {
            if (!ok) why.add(id);
        });
        return why.isEmpty() ? "" : "  (" + String.join(", ", why) + ")";
    }

    /** --key value pairs; a --flag with no value (for example --review) is stored as "true". */
    static Map<String, String> options(String[] args) {
        Map<String, String> o = new HashMap<>();
        for (int i = 1; i < args.length; i++) {
            if (args[i].startsWith("--")) {
                boolean hasValue = i + 1 < args.length && !args[i + 1].startsWith("--");
                o.put(args[i].substring(2), hasValue ? args[++i] : "true");
            }
        }
        return o;
    }

    private static String require(Map<String, String> o, String key) {
        String v = o.get(key);
        if (v == null) {
            throw new IllegalArgumentException("Missing --" + key);
        }
        return v;
    }

    private static void usage() {
        System.err.println("""
                skillcheck run     --cases <dir> [--runs 5] [--agent claude|codex|command|reference|none] [--out results] [--budget 2.0]
                                   [--boot 3|4] [--model <id>] [--codex-bin <path>] [--claude-bin <path>] [--skills a,b] [--review] [--review-model <model>]
                                   [--agent-cmd '<command using $SKILLCHECK_PROMPT>'] [--agent-name <name>] [--expect pass|fail] [--with-without]
                skillcheck compare --baseline <summary.json> --current <summary.json> [--threshold 15]""");
    }
}
