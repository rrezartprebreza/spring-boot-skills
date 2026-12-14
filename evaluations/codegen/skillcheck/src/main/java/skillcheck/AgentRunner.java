package skillcheck;

import java.nio.file.Path;

/** Runs one coding agent on one task. Add an implementation per agent (Claude Code, Codex, ...). */
interface AgentRunner {

    String name();

    AgentRun run(Path workspace, String prompt, String skill, int timeoutMinutes,
                 double maxBudgetUsd, Path logFile) throws Exception;

    record AgentRun(int exitCode, boolean timedOut, boolean skillUsed, double costUsd, long durationMs) {
    }
}
