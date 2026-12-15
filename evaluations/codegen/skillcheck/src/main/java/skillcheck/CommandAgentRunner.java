package skillcheck;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Runs any command-line coding agent through a shell command.
 * The command reads the task from $SKILLCHECK_PROMPT (and $SKILLCHECK_SKILL, $SKILLCHECK_BUDGET_USD),
 * so no quoting of the prompt is needed. Example:
 *   --agent command --agent-name codex --agent-cmd 'codex exec "$SKILLCHECK_PROMPT"'
 *
 * Skill use is known only when the agent's output mentions the installed skill folder.
 */
final class CommandAgentRunner implements AgentRunner {

    private final String name;
    private final String command;

    CommandAgentRunner(String name, String command) {
        this.name = name;
        this.command = command;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public AgentRun run(Path ws, String prompt, String skill, int timeoutMinutes,
                        double maxBudgetUsd, Path logFile) throws Exception {
        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
        List<String> shell = windows ? List.of("cmd", "/c", command) : List.of("sh", "-c", command);

        Files.createDirectories(logFile.getParent());
        ProcessBuilder pb = new ProcessBuilder(shell)
                .directory(ws.toFile())
                .redirectInput(ProcessBuilder.Redirect.from(new java.io.File(windows ? "NUL" : "/dev/null")))
                .redirectOutput(logFile.toFile())
                .redirectError(ProcessBuilder.Redirect.appendTo(
                        logFile.resolveSibling(logFile.getFileName() + ".stderr").toFile()));
        pb.environment().put("SKILLCHECK_PROMPT", prompt);
        pb.environment().put("SKILLCHECK_SKILL", skill);
        pb.environment().put("SKILLCHECK_BUDGET_USD", String.valueOf(maxBudgetUsd));

        long start = System.currentTimeMillis();
        Process process = pb.start();
        boolean finished = process.waitFor(timeoutMinutes, TimeUnit.MINUTES);
        if (!finished) {
            process.destroyForcibly();
        }
        long wallMs = System.currentTimeMillis() - start;
        int exit = finished ? process.exitValue() : -1;

        String output = Files.readString(logFile);
        boolean mentioned = output.contains(".agents/skills/" + skill) || output.contains(".claude/skills/" + skill);

        // 126/127: the shell could not find or start the agent, so nothing was tested.
        String error = (exit == 126 || exit == 127)
                ? "agent command could not start (exit " + exit + "): " + command
                : null;
        return new AgentRun(exit, !finished, mentioned, 0, wallMs, error, mentioned);
    }
}
