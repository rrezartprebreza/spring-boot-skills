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
 * skillcheck run     --cases cases/ [--runs 5] [--agent claude|command] [--out results/] [--budget 2.0]
 *                    [--claude-bin path] [--skills a,b] [--review] [--review-model m]
 *                    [--agent-cmd 'cmd using $SKILLCHECK_PROMPT'] [--agent-name codex]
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
        AgentRunner agent = agent(o.getOrDefault("agent", "claude"), o);
        AiReviewer reviewer = o.containsKey("review")
                ? new AiReviewer(claudeBin(o), o.get("review-model"))
                : null;
        String stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC).format(Instant.now());
        Path out = Path.of(o.getOrDefault("out", "results")).resolve(stamp + "-" + agent.name());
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
        Path runsFile = out.resolve("runs.jsonl");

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
            Path skillDir = base.resolve(tc.skillDir()).normalize();
            String version = Workspace.version(skillDir);

            for (int i = 1; i <= runs; i++) {
                System.out.printf("%s / %s  run %d/%d ... ", tc.skill(), tc.id(), i, runs);
                Path ws = Workspace.prepare(fixture, skillDir, tc.skill());
                try {
                    Map<String, String> before = Workspace.snapshot(ws);
                    Path logs = out.resolve("logs").resolve(tc.skill()).resolve(tc.id() + "-" + i);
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
                        ar = new AgentRunner.AgentRun(0, false, true, 0, 0, null, false);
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
                    boolean build = !ar.timedOut() && Checks.build(ws, tc.build(), tc.timeout(), logs.resolve("build.log"));
                    // 2. Rules on the files the agent added or changed.
                    Map<String, Boolean> rules = Checks.rules(tc.rulesOrEmpty(), before, after, ws);
                    // 3. Optional AI review, before overlays change the project. Never decides pass/fail.
                    Double review = null;
                    if (reviewer != null && tc.review() != null && tc.review().rubric() != null && !ar.timedOut()) {
                        review = reviewer.review(tc.prompt(), tc.review().rubric(),
                                AiReviewer.changes(ws, before, after), logs.resolve("review.json"));
                    }
                    // 4. Commands: hidden tests, static analysis, mutation tests, any tool.
                    Map<String, Boolean> checks = new java.util.LinkedHashMap<>();
                    for (TestCase.Check check : tc.checksOrEmpty()) {
                        checks.put(check.id(), !ar.timedOut() && Checks.command(ws, base, check, tc.timeout(),
                                logs.resolve("check-" + check.id() + ".log")));
                    }
                    boolean skillOk = !tc.skillUseRequired() || !ar.skillUseKnown() || ar.skillUsed();
                    boolean passed = build && !rules.containsValue(false) && !checks.containsValue(false) && skillOk;

                    var r = new Report.RunResult(tc.id(), tc.skill(), version, agent.name(), i, passed, build,
                            ar.skillUsed(), rules, checks, review, ar.costUsd(), ar.durationMs(), ar.timedOut(),
                            Instant.now().toString());
                    results.add(r);
                    Files.writeString(runsFile, JSONL.writeValueAsString(r) + "\n",
                            java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
                    System.out.println((passed ? "PASS" : "FAIL" + failReason(r))
                            + (review == null ? "" : "  [AI review " + review + "%]"));
                } finally {
                    Workspace.delete(ws);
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
            case "claude" -> new ClaudeCodeRunner(claudeBin(o));
            // Any other agent (Codex, Gemini, Copilot CLI, ...): a shell command that reads $SKILLCHECK_PROMPT.
            case "command" -> new CommandAgentRunner(o.getOrDefault("agent-name", "command"), require(o, "agent-cmd"));
            // Self-checks for the test cases, no AI: a known-good solution must pass, no change must fail.
            case "reference" -> new SelfCheck("reference", true);
            case "none" -> new SelfCheck("none", false);
            default -> throw new IllegalArgumentException("Unknown agent: " + name + " (use claude, command, reference or none)");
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

    private static String failReason(Report.RunResult r) {
        List<String> why = new ArrayList<>();
        if (r.timedOut()) why.add("timeout");
        if (!r.build()) why.add("build");
        if (!r.skillUsed()) why.add("skill under test not used");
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
                skillcheck run     --cases <dir> [--runs 5] [--agent claude|command|reference|none] [--out results] [--budget 2.0]
                                   [--claude-bin <path>] [--skills a,b] [--review] [--review-model <model>]
                                   [--agent-cmd '<command using $SKILLCHECK_PROMPT>'] [--agent-name <name>] [--expect pass|fail]
                skillcheck compare --baseline <summary.json> --current <summary.json> [--threshold 15]""");
    }
}
