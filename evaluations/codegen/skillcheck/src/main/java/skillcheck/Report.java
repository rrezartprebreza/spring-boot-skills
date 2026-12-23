package skillcheck;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Results of runs, the summary per skill, and the comparison with a baseline. */
final class Report {

    private Report() {
    }

    /** One run of one task. Saved one per line in runs.jsonl. */
    record RunResult(String caseId, String skill, String skillVersion, String agent, String model, int boot, int run,
                     boolean passed, boolean build, boolean skillUsed, boolean skillUseKnown, Map<String, Boolean> rules,
                     Map<String, Boolean> checks, Double reviewScore,
                     double costUsd, long durationMs, boolean timedOut, String timestamp) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SkillSummary(String skill, String skillVersion, String agent, String model, int boot, int runs, int passed,
                        double passRate, double costUsd, Map<String, Double> passRateByCase,
                        Double reviewScore) {
    }

    enum Verdict { BETTER, SAME, WORSE, NEW }

    record Comparison(String skill, Double baseline, double current, Double changePoints, Verdict verdict) {
    }

    /**
     * One case run with and without the skill. excluded: "without" runs where the agent still reached
     * the skill (for example a user-level copy), so they cannot show what happens without it.
     */
    record Uplift(String caseName, int withPassed, int withRuns, int withoutPassed, int withoutRuns,
                  int excluded, int skillUsed, int skillUseKnown,
                  double withCost, double withoutCost, long withMs, long withoutMs) {
    }

    /** Judges the code alone, the same way on both sides. Skill use is reported, not required. */
    static boolean codePassed(RunResult r) {
        return !r.timedOut() && r.build() && !r.rules().containsValue(false) && !r.checks().containsValue(false);
    }

    static List<Uplift> uplift(List<RunResult> with, List<RunResult> without) {
        Map<String, List<RunResult>> withByCase = byCaseName(with);
        Map<String, List<RunResult>> withoutByCase = byCaseName(without);
        List<Uplift> out = new ArrayList<>();
        withByCase.forEach((name, on) -> {
            List<RunResult> all = withoutByCase.getOrDefault(name, List.of());
            List<RunResult> off = all.stream().filter(r -> !r.skillUsed()).toList();
            out.add(new Uplift(name,
                    (int) on.stream().filter(Report::codePassed).count(), on.size(),
                    (int) off.stream().filter(Report::codePassed).count(), off.size(),
                    all.size() - off.size(),
                    (int) on.stream().filter(RunResult::skillUsed).count(),
                    (int) on.stream().filter(RunResult::skillUseKnown).count(),
                    mean(on, true), mean(off, true),
                    Math.round(mean(on, false)), Math.round(mean(off, false))));
        });
        return out;
    }

    static String upliftTable(List<Uplift> rows) {
        StringBuilder sb = new StringBuilder("### With and without the skill\n\n")
                .append("| Case | With | Without | Change (points) | Skill used | Cost per run, with / without | Time per run, with / without |\n")
                .append("| --- | ---: | ---: | ---: | ---: | ---: | ---: |\n");
        for (Uplift u : rows) {
            String change = "-";
            if (u.withoutRuns() > 0) {
                double points = round(rate(u.withPassed(), u.withRuns()) - rate(u.withoutPassed(), u.withoutRuns()));
                change = (points > 0 ? "+" : "") + fmt(points);
            }
            sb.append("| ").append(u.caseName())
                    .append(" | ").append(u.withPassed()).append('/').append(u.withRuns())
                    .append(" | ").append(u.withoutPassed()).append('/').append(u.withoutRuns())
                    .append(" | ").append(change)
                    .append(" | ").append(u.skillUseKnown() == 0 ? "unknown" : u.skillUsed() + "/" + u.withRuns())
                    .append(" | ").append(u.withCost() == 0 && u.withoutCost() == 0 ? "n/a"
                            : round(u.withCost()) + " / " + round(u.withoutCost()) + " USD")
                    .append(" | ").append(u.withMs() / 1000).append("s / ").append(u.withoutMs() / 1000).append("s |\n");
        }
        int excluded = rows.stream().mapToInt(Uplift::excluded).sum();
        if (excluded > 0) {
            sb.append("\n**").append(excluded).append(" run(s) without the skill were left out because the agent ")
                    .append("still reached it. Remove other installed copies and run again.**\n");
        }
        return sb.append("\nA pass means the build, rules and checks passed; skill use is not required on either side. ")
                .append("With few runs per case, small differences are noise.\n").toString();
    }

    private static Map<String, List<RunResult>> byCaseName(List<RunResult> runs) {
        Map<String, List<RunResult>> map = new TreeMap<>();
        runs.forEach(r -> map.computeIfAbsent(r.skill() + "/" + r.caseId(), k -> new ArrayList<>()).add(r));
        return map;
    }

    private static double mean(List<RunResult> runs, boolean cost) {
        return runs.stream().mapToDouble(r -> cost ? r.costUsd() : r.durationMs()).average().orElse(0);
    }

    static List<SkillSummary> summarize(List<RunResult> runs) {
        Map<String, List<RunResult>> bySkill = new TreeMap<>();
        runs.forEach(r -> bySkill.computeIfAbsent(r.skill(), k -> new ArrayList<>()).add(r));

        List<SkillSummary> out = new ArrayList<>();
        bySkill.forEach((skill, list) -> {
            int passed = (int) list.stream().filter(RunResult::passed).count();
            double cost = list.stream().mapToDouble(RunResult::costUsd).sum();
            Map<String, List<RunResult>> byCase = new TreeMap<>();
            list.forEach(r -> byCase.computeIfAbsent(r.caseId(), k -> new ArrayList<>()).add(r));
            Map<String, Double> rates = new LinkedHashMap<>();
            byCase.forEach((id, rs) -> rates.put(id, rate(rs.stream().filter(RunResult::passed).count(), rs.size())));
            var reviews = list.stream().map(RunResult::reviewScore).filter(java.util.Objects::nonNull).toList();
            Double review = reviews.isEmpty() ? null
                    : round(reviews.stream().mapToDouble(Double::doubleValue).average().orElse(0));
            out.add(new SkillSummary(skill, list.get(0).skillVersion(), list.get(0).agent(),
                    list.get(0).model(), list.get(0).boot(), list.size(),
                    passed, rate(passed, list.size()), round(cost), rates, review));
        });
        return out;
    }

    /**
     * Pilot rule: a drop of `threshold` percentage points or more is WORSE, a rise of that much is BETTER.
     * Later: replace with Fisher's exact test once there are enough runs.
     */
    static List<Comparison> compare(List<SkillSummary> baseline, List<SkillSummary> current, double threshold) {
        Map<String, SkillSummary> base = new LinkedHashMap<>();
        baseline.forEach(s -> base.put(label(s), s));
        List<Comparison> out = new ArrayList<>();
        for (SkillSummary cur : current) {
            String key = label(cur);
            SkillSummary b = base.get(key);
            if (b == null || cur.model() == null || cur.model().equals("unspecified")) {
                out.add(new Comparison(key, null, cur.passRate(), null, Verdict.NEW));
                continue;
            }
            out.add(compareRate(key, b.passRate(), cur.passRate(), threshold));
            if (b.passRateByCase() != null && !b.passRateByCase().isEmpty()) {
                if (!cur.passRateByCase().keySet().containsAll(b.passRateByCase().keySet()))
                    throw new IllegalArgumentException("Missing baseline cases for " + key);
                cur.passRateByCase().forEach((id, rate) -> out.add(compareRate(
                        key + "/" + id, b.passRateByCase().get(id), rate, threshold)));
            }
        }
        return out;
    }

    private static String label(SkillSummary s) {
        return s.skill() + " (Boot " + s.boot() + ", " + s.agent() + ", " + s.model() + ")";
    }

    private static Comparison compareRate(String name, Double base, double current, double threshold) {
        if (base == null) return new Comparison(name, null, current, null, Verdict.NEW);
        double change = round(current - base);
        Verdict verdict = change <= -threshold ? Verdict.WORSE : change >= threshold ? Verdict.BETTER : Verdict.SAME;
        return new Comparison(name, base, current, change, verdict);
    }

    static String summaryTable(List<SkillSummary> summaries) {
        StringBuilder sb = new StringBuilder("| Skill | Version | Agent | Runs | Pass rate | AI review | Cost (USD) |\n")
                .append("| --- | --- | --- | ---: | ---: | ---: | ---: |\n");
        for (SkillSummary s : summaries) {
            sb.append("| ").append(label(s)).append(" | ").append(s.skillVersion()).append(" | ")
                    .append(s.agent()).append(" | ").append(s.runs()).append(" | ")
                    .append(fmt(s.passRate())).append("% | ")
                    .append(s.reviewScore() == null ? "-" : fmt(s.reviewScore()) + "%").append(" | ")
                    .append(s.agent().equals("claude") ? s.costUsd() : "n/a").append(" |\n");
            s.passRateByCase().forEach((id, r) ->
                    sb.append("|  - ").append(id).append(" | | | | ").append(fmt(r)).append("% | | |\n"));
        }
        return sb.toString();
    }

    /** Markdown table, ready to post as a pull request comment. */
    static String comparisonTable(List<Comparison> comparisons, double threshold) {
        StringBuilder sb = new StringBuilder("### Skill quality vs baseline\n\n")
                .append("| Skill | Baseline | Now | Change | Result |\n| --- | ---: | ---: | ---: | --- |\n");
        for (Comparison c : comparisons) {
            sb.append("| ").append(c.skill()).append(" | ")
                    .append(c.baseline() == null ? "-" : fmt(c.baseline()) + "%").append(" | ")
                    .append(fmt(c.current())).append("% | ")
                    .append(c.changePoints() == null ? "-" : (c.changePoints() > 0 ? "+" : "") + fmt(c.changePoints()))
                    .append(" | ").append(label(c.verdict())).append(" |\n");
        }
        return sb.append("\nA drop of ").append(fmt(threshold)).append(" points or more is marked Worse.\n").toString();
    }

    private static String label(Verdict v) {
        return switch (v) {
            case BETTER -> "Better";
            case SAME -> "Same";
            case WORSE -> "**Worse**";
            case NEW -> "New (no baseline)";
        };
    }

    static double rate(long passed, long total) {
        return total == 0 ? 0 : round(100.0 * passed / total);
    }

    private static double round(double v) {
        return Math.round(v * 100) / 100.0;
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
