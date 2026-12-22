package skillcheck;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Optional AI review of the agent's change against a written rubric.
 * The reviewer sees only the task, the rubric and the changed files, in an empty folder.
 * Its score is reported separately and never decides whether a run passed.
 */
final class AiReviewer {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int MAX_DIFF_CHARS = 60_000;

    private final String claudeBin;
    private final String model;

    AiReviewer(String claudeBin, String model) {
        this.claudeBin = claudeBin;
        this.model = model;
    }

    /** Score from 0 to 100, or null when the review could not be read. */
    Double review(String task, List<String> rubric, String changes, Path logFile) throws Exception {
        String prompt = prompt(task, rubric, changes);
        List<String> cmd = new ArrayList<>(List.of(claudeBin, "-p", prompt,
                "--output-format", "json", "--tools", "",
                "--setting-sources", "project,local",
                "--max-budget-usd", "0.5"));
        if (model != null) {
            cmd.add("--model");
            cmd.add(model);
        }
        Path empty = Files.createTempDirectory("skillcheck-review-");
        try {
            Process p = new ProcessBuilder(cmd)
                    .directory(empty.toFile())
                    .redirectInput(ProcessBuilder.Redirect.from(new java.io.File(
                            System.getProperty("os.name").toLowerCase().contains("win") ? "NUL" : "/dev/null")))
                    .redirectOutput(logFile.toFile())
                    .redirectError(ProcessBuilder.Redirect.appendTo(
                            logFile.resolveSibling(logFile.getFileName() + ".stderr").toFile()))
                    .start();
            if (!p.waitFor(5, TimeUnit.MINUTES)) {
                p.destroyForcibly();
                return null;
            }
            return parse(Files.readString(logFile));
        } finally {
            Workspace.delete(empty);
        }
    }

    static String prompt(String task, List<String> rubric, String changes) {
        StringBuilder sb = new StringBuilder()
                .append("You review a code change made by a coding agent. Do not use any tools.\n\n")
                .append("Task given to the agent:\n").append(task.strip()).append("\n\n")
                .append("Score the change against each rubric item from 0 (not met) to 1 (fully met):\n");
        for (int i = 0; i < rubric.size(); i++) {
            sb.append(i + 1).append(". ").append(rubric.get(i)).append('\n');
        }
        sb.append("\nReply with only this JSON, nothing else:\n")
                .append("{\"items\":[{\"item\":1,\"score\":0.0,\"reason\":\"one sentence\"}],\"score\":0.0}\n")
                .append("where \"score\" is the average of the item scores.\n\n")
                .append("The changed files (content after the change):\n\n")
                .append(changes.length() > MAX_DIFF_CHARS ? changes.substring(0, MAX_DIFF_CHARS) + "\n[truncated]" : changes);
        return sb.toString();
    }

    /** Reads Claude Code's JSON output and the JSON object inside its result text. */
    static Double parse(String output) {
        try {
            JsonNode root = JSON.readTree(output.strip());
            String text = root.path("result").asText("");
            int from = text.indexOf('{');
            int to = text.lastIndexOf('}');
            if (from < 0 || to <= from) {
                return null;
            }
            JsonNode review = JSON.readTree(text.substring(from, to + 1));
            if (!review.has("score")) {
                return null;
            }
            double score = Math.max(0, Math.min(1, review.path("score").asDouble()));
            return Math.round(score * 1000) / 10.0;
        } catch (Exception e) {
            return null;
        }
    }

    /** The added and changed files with their new content, for the reviewer. */
    static String changes(Path ws, Map<String, String> before, Map<String, String> after) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (var e : after.entrySet()) {
            String old = before.get(e.getKey());
            if (old != null && old.equals(e.getValue())) {
                continue;
            }
            String content;
            try {
                content = Files.readString(ws.resolve(e.getKey()));
            } catch (java.nio.charset.MalformedInputException binary) {
                content = "(binary file)";
            }
            sb.append("=== ").append(e.getKey()).append(old == null ? " (added)" : " (changed)").append(" ===\n")
                    .append(content).append("\n\n");
        }
        for (String removed : before.keySet()) {
            if (!after.containsKey(removed)) {
                sb.append("=== ").append(removed).append(" (deleted) ===\n\n");
            }
        }
        return sb.isEmpty() ? "(no files changed)" : sb.toString();
    }
}
