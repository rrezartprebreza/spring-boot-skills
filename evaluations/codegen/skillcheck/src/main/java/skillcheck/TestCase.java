package skillcheck;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * One task for one skill, read from a YAML file.
 * Paths (skillDir, fixture, reference, check overlays) are relative to the YAML file.
 * reference: a folder with a known-good solution, copied over the project by --agent reference
 * to prove that the case's checks pass on correct work.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TestCase(
        String id,
        String skill,
        String skillDir,
        String fixture,
        String prompt,
        String build,
        Integer timeoutMinutes,
        Boolean requireSkillUse,
        List<Rule> rules,
        List<Check> checks,
        Review review,
        String reference) {

    public int timeout() {
        return timeoutMinutes == null ? 15 : timeoutMinutes;
    }

    public boolean skillUseRequired() {
        return requireSkillUse == null || requireSkillUse;
    }

    public List<Rule> rulesOrEmpty() {
        return rules == null ? List.of() : rules;
    }

    public List<Check> checksOrEmpty() {
        return checks == null ? List.of() : checks;
    }

    /**
     * A check on the files the agent added or changed.
     *
     * Types:
     *  added-file-matches  at least one file was added under glob, and every added file name matches regex
     *  unchanged           every file that existed under glob is still identical
     *  forbidden-regex     no added or changed file under glob contains regex
     *  required-regex      at least one added or changed file under glob contains regex
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Rule(String id, String type, String glob, String regex, Integer boot) {
        Rule(String id, String type, String glob, String regex) {
            this(id, type, glob, regex, null);
        }
    }

    /**
     * A command that must exit with 0 after the agent's work, in any language or build tool.
     * overlay: a folder (relative to the YAML file) copied into the project first, for example
     * hidden tests the agent never saw, or ArchUnit rules. Examples of command:
     * "mvn -q test -Dtest='Hidden*'", "dotnet test", "npm test", "mvn -q checkstyle:check".
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Check(String id, String overlay, String command, Integer timeoutMinutes) {
    }

    /** Optional AI review: each rubric item is scored 0 to 1. Reported separately; never fails a run. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Review(List<String> rubric) {
    }
}
