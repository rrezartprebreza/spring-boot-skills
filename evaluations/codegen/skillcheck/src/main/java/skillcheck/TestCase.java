package skillcheck;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * One task for one skill, read from a YAML file.
 * Paths (skillDir, fixture) are relative to the YAML file.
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
        List<Rule> rules) {

    public int timeout() {
        return timeoutMinutes == null ? 15 : timeoutMinutes;
    }

    public boolean skillUseRequired() {
        return requireSkillUse == null || requireSkillUse;
    }

    public List<Rule> rulesOrEmpty() {
        return rules == null ? List.of() : rules;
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
    public record Rule(String id, String type, String glob, String regex) {
    }
}
