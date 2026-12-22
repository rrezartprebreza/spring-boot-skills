package skillcheck;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Non-interactive Codex with a disposable workspace and structured event log. */
record CodexRunner(String executable, String model) implements AgentRunner {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Override public String name() { return "codex"; }

    @Override
    public AgentRun run(Path ws, String prompt, String skill, int timeoutMinutes,
                        double maxBudgetUsd, Path log) throws Exception {
        var cmd = new ArrayList<>(List.of(executable, "exec", "--json", "--ephemeral",
                "--ignore-user-config", "-c", "shell_environment_policy.inherit=\"core\"",
                "--skip-git-repo-check", "--sandbox", "workspace-write"));
        if (model != null) cmd.addAll(List.of("--model", model));
        cmd.add(prompt);
        long start = System.nanoTime();
        var p = new ProcessBuilder(cmd).directory(ws.toFile()).redirectOutput(log.toFile())
                .redirectError(log.resolveSibling("codex.stderr").toFile()).start();
        p.getOutputStream().close();
        boolean done = p.waitFor(timeoutMinutes, TimeUnit.MINUTES);
        if (!done) {
            p.descendants().forEach(ProcessHandle::destroyForcibly);
            p.destroyForcibly();
        }
        int exit = done ? p.exitValue() : -1;
        boolean used = done && readSkill(log, ws, skill);
        return new AgentRun(exit, !done, used, 0, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start),
                done && exit != 0 ? "Codex exited with " + exit : null, used);
    }

    // Only count a successful file read, not a path in an assistant message or search output.
    static boolean readSkill(Path log, Path ws, String skill) throws Exception {
        String path = ".agents/skills/" + skill + "/SKILL.md";
        var read = Pattern.compile("^(?:/[^ ]*/)?(?:(?:ba|z)?sh -[lc]+ ['\"])?"
                + "(?:cat|head(?: -n [0-9]+)?|sed -n ['\"]?[0-9,]+p['\"]?)\\s+['\"]?"
                + "(?:\\./|" + Pattern.quote(ws.toAbsolutePath() + "/") + ")?"
                + Pattern.quote(path) + "['\"]{0,2}$");
        for (String line : Files.readAllLines(log)) {
            if (line.isBlank()) continue;
            var event = JSON.readTree(line);
            var item = event.path("item");
            if ("item.completed".equals(event.path("type").asText())
                    && "command_execution".equals(item.path("type").asText())
                    && item.path("exit_code").asInt(-1) == 0
                    && read.matcher(item.path("command").asText()).matches()) return true;
        }
        return false;
    }
}
