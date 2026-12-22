package skillcheck;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Runs Claude Code headless: claude -p "..." --output-format stream-json --verbose
 * The stream is saved to logFile and read afterwards for skill use, cost and time.
 *
 * Not --bare: bare mode does not give Claude the list of skills, and the skill is what we test.
 * --setting-sources project,local skips the user's own settings, where installed plugins are
 * enabled, so the run sees the skill copy under test and not a globally installed one.
 * Sign-in is not a setting and still works.
 */
final class ClaudeCodeRunner implements AgentRunner {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final String executable;
    private final String model;

    /** executable: the claude command, or a full path to it (--claude-bin or SKILLCHECK_CLAUDE). */
    ClaudeCodeRunner(String executable, String model) {
        this.model = model;
        this.executable = executable;
    }

    @Override
    public String name() {
        return "claude";
    }

    @Override
    public AgentRun run(Path ws, String prompt, String skill, int timeoutMinutes,
                        double maxBudgetUsd, Path logFile) throws Exception {
        List<String> cmd = new java.util.ArrayList<>(List.of(
                executable, "-p", prompt,
                "--output-format", "stream-json", "--verbose",
                "--setting-sources", "project,local",
                "--permission-mode", "acceptEdits",
                "--disallowedTools", "Bash",
                "--max-budget-usd", String.valueOf(maxBudgetUsd)));
        if (model != null) cmd.addAll(List.of("--model", model));

        Files.createDirectories(logFile.getParent());
        Process process;
        try {
            process = new ProcessBuilder(cmd)
                    .directory(ws.toFile())
                    .redirectInput(ProcessBuilder.Redirect.from(new java.io.File(
                            System.getProperty("os.name").toLowerCase().contains("win") ? "NUL" : "/dev/null")))
                    .redirectOutput(logFile.toFile())
                    .redirectError(ProcessBuilder.Redirect.appendTo(
                            logFile.resolveSibling(logFile.getFileName() + ".stderr").toFile()))
                    .start();
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot start Claude Code with '" + executable + "'. "
                    + "Install it and sign in, or pass its full path: --claude-bin \"$(which claude)\"", e);
        }

        long start = System.currentTimeMillis();
        boolean finished = process.waitFor(timeoutMinutes, TimeUnit.MINUTES);
        if (!finished) {
            process.destroyForcibly();
        }
        long wallMs = System.currentTimeMillis() - start;

        return parse(logFile, skill, finished ? process.exitValue() : -1, !finished, wallMs);
    }

    /** Reads the stream-json log. Package-private so it can be unit tested. */
    static AgentRun parse(Path logFile, String skill, int exitCode, boolean timedOut, long wallMs)
            throws Exception {
        boolean skillUsed = false;
        double cost = 0;
        long durationMs = wallMs;
        String agentError = null;
        String skillPath = ".claude/skills/" + skill + "/SKILL.md";

        for (String line : Files.readAllLines(logFile)) {
            if (line.isBlank() || !line.startsWith("{")) {
                continue;
            }
            JsonNode event = JSON.readTree(line);
            String type = event.path("type").asText();

            if ("assistant".equals(type)) {
                for (JsonNode block : event.path("message").path("content")) {
                    if (!"tool_use".equals(block.path("type").asText())) {
                        continue;
                    }
                    String tool = block.path("name").asText();
                    JsonNode input = block.path("input");
                    // Only the copy under test counts: the project skill by its exact name, or its files.
                    // A plugin copy such as "spring-boot-4-skills:flyway-migrations" does not.
                    if (("Skill".equals(tool) && skill.equals(input.path("skill").asText()))
                            || ("Read".equals(tool) && Path.of(input.path("file_path").asText()).endsWith(skillPath))) {
                        skillUsed = true;
                    }
                }
            } else if ("result".equals(type)) {
                cost = event.path("total_cost_usd").asDouble(cost);
                durationMs = event.path("duration_ms").asLong(durationMs);
                // An API error (not signed in, no credit, model unavailable) means the agent never worked.
                if (event.path("is_error").asBoolean(false) && event.hasNonNull("api_error")) {
                    agentError = event.path("api_error").asText() + ": " + event.path("result").asText();
                }
            }
        }
        return new AgentRun(exitCode, timedOut, skillUsed, cost, durationMs, agentError, true);
    }
}
