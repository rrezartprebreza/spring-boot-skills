package skillcheck;

import java.nio.file.Path;

/** Runs one coding agent on one task. Add an implementation per agent (Claude Code, Codex, ...). */
interface AgentRunner {

    String name();

    AgentRun run(Path workspace, String prompt, String skill, int timeoutMinutes,
                 double maxBudgetUsd, Path logFile) throws Exception;

    /**
     * agentError: set when the agent could not work at all (for example not signed in).
     * skillUseKnown: false when the agent's output cannot show whether it used the skill.
     */
    record AgentRun(int exitCode, boolean timedOut, boolean skillUsed, double costUsd, long durationMs,
                    String agentError, boolean skillUseKnown) {
    }
}
