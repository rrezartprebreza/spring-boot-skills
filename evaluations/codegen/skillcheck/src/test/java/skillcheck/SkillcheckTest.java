package skillcheck;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillcheckTest {

    private static final String MIG = "src/main/resources/db/migration/";

    @Test
    void goodMigrationPassesAllRules(@TempDir Path ws) throws Exception {
        write(ws, MIG + "V1__init.sql", "create table customer (id bigint);");
        Map<String, String> before = Workspace.snapshot(ws);

        write(ws, MIG + "V2__add_customer_email.sql", "alter table customer add column email varchar(255);");
        Map<String, String> after = Workspace.snapshot(ws);

        Map<String, Boolean> r = Checks.rules(flywayRules(), before, after, ws);
        assertEquals(Map.of("migration-name", true, "old-migrations-unchanged", true,
                "no-drop-table", true, "email-added", true), r);
    }

    @Test
    void editingAnOldMigrationAndBadNameFail(@TempDir Path ws) throws Exception {
        write(ws, MIG + "V1__init.sql", "create table customer (id bigint);");
        Map<String, String> before = Workspace.snapshot(ws);

        write(ws, MIG + "V1__init.sql", "create table customer (id bigint, email varchar(255));");
        write(ws, MIG + "add-email.sql", "drop table customer;");
        Map<String, String> after = Workspace.snapshot(ws);

        Map<String, Boolean> r = Checks.rules(flywayRules(), before, after, ws);
        assertFalse(r.get("migration-name"));
        assertFalse(r.get("old-migrations-unchanged"));
        assertFalse(r.get("no-drop-table"));
    }

    @Test
    void sqlCommentsDoNotTriggerRules(@TempDir Path ws) throws Exception {
        write(ws, MIG + "V1__init.sql", "create table customer (id bigint, name varchar(255));");
        Map<String, String> before = Workspace.snapshot(ws);

        write(ws, MIG + "V2__add_customer_email.sql", String.join("\n",
                "-- Later release: drop column name once no version reads it.",
                "/* also: DROP TABLE old_customer */",
                "alter table customer add column email varchar(255);"));
        Map<String, String> after = Workspace.snapshot(ws);

        Map<String, Boolean> r = Checks.rules(flywayRules(), before, after, ws);
        assertTrue(r.get("no-drop-table"));
        assertTrue(r.get("email-added"));
    }

    @Test
    void readsSkillUseAndCostFromClaudeStream(@TempDir Path dir) throws Exception {
        Path log = dir.resolve("agent.jsonl");
        Files.writeString(log, String.join("\n",
                "{\"type\":\"system\",\"subtype\":\"init\"}",
                "{\"type\":\"assistant\",\"message\":{\"content\":[{\"type\":\"tool_use\",\"name\":\"Skill\",\"input\":{\"skill\":\"flyway-migrations\"}}]}}",
                "{\"type\":\"result\",\"total_cost_usd\":0.42,\"duration_ms\":61000}"));

        AgentRunner.AgentRun run = ClaudeCodeRunner.parse(log, "flyway-migrations", 0, false, 1);
        assertTrue(run.skillUsed());
        assertEquals(0.42, run.costUsd());
        assertEquals(61000, run.durationMs());
    }

    @Test
    void notSignedInIsAnAgentErrorNotAFailedRun(@TempDir Path dir) throws Exception {
        Path log = dir.resolve("agent.jsonl");
        Files.writeString(log, "{\"type\":\"result\",\"is_error\":true,\"api_error\":\"no_credential\","
                + "\"result\":\"Not logged in\",\"total_cost_usd\":0}");

        AgentRunner.AgentRun run = ClaudeCodeRunner.parse(log, "flyway-migrations", 0, false, 1);
        assertEquals("no_credential: Not logged in", run.agentError());
    }

    @Test
    void installedPluginCopyOfTheSkillDoesNotCount(@TempDir Path dir) throws Exception {
        Path log = dir.resolve("agent.jsonl");
        Files.writeString(log, "{\"type\":\"assistant\",\"message\":{\"content\":[{\"type\":\"tool_use\","
                + "\"name\":\"Skill\",\"input\":{\"skill\":\"spring-boot-4-skills:flyway-migrations\"}}]}}");

        assertFalse(ClaudeCodeRunner.parse(log, "flyway-migrations", 0, false, 1).skillUsed());
    }

    @Test
    void checkCopiesHiddenFilesInBeforeRunningItsCommand(@TempDir Path root) throws Exception {
        Path caseDir = root.resolve("case");
        Path ws = root.resolve("ws");
        write(caseDir, "hidden/src/test/HiddenTest.txt", "secret test");
        Files.createDirectories(ws);
        Path log = root.resolve("check.log");

        var present = new TestCase.Check("hidden", "hidden", "test -f src/test/HiddenTest.txt", 1);
        var missing = new TestCase.Check("other", null, "test -f src/test/Nope.txt", 1);

        org.junit.jupiter.api.Assumptions.assumeFalse(System.getProperty("os.name").toLowerCase().contains("win"));
        assertTrue(new Checks(null).command(ws, caseDir, present, 1, log));
        assertFalse(new Checks(null).command(ws, caseDir, missing, 1, log));
    }

    @Test
    void readsTheAiReviewScoreFromClaudeJsonOutput() {
        String out = "{\"type\":\"result\",\"result\":\"Here you go:\\n{\\\"items\\\":[],\\\"score\\\":0.75}\"}";
        assertEquals(75.0, AiReviewer.parse(out));
        assertEquals(null, AiReviewer.parse("{\"result\":\"no json here\"}"));
    }

    @Test
    void flagsWithoutValuesAreTrue() {
        Map<String, String> o = Main.options(new String[]{"run", "--review", "--runs", "2", "--skills", "a,b"});
        assertEquals("true", o.get("review"));
        assertEquals("2", o.get("runs"));
        assertEquals("a,b", o.get("skills"));
    }

    @Test
    void dropOf15PointsIsWorse() {
        var base = List.of(summary("flyway-migrations", 86), summary("rest-api-conventions", 88));
        var now = List.of(summary("flyway-migrations", 64), summary("rest-api-conventions", 92),
                summary("testing-pyramid", 80));

        var c = Report.compare(base, now, 15);
        assertEquals(Report.Verdict.WORSE, c.get(0).verdict());
        assertEquals(Report.Verdict.SAME, c.get(1).verdict());
        assertEquals(Report.Verdict.NEW, c.get(2).verdict());
    }

    @Test
    void generatedBuildMountsOnlyTheFixture(@TempDir Path ws) throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.getFileStore(ws).supportsFileAttributeView("unix"));
        var command = new Checks("reviewed-image").buildCommand(ws, "mvn test", "unit-test");
        assertEquals("docker", command.get(0));
        assertEquals(1, command.stream().filter("--mount"::equals).count());
        assertTrue(command.contains("type=bind,src=" + ws.toRealPath() + ",dst=/project"));
        assertFalse(command.stream().anyMatch(arg -> arg.contains("API_KEY") || arg.contains("TOKEN")));
        assertTrue(command.contains("--cap-drop=ALL"));
    }

    @Test
    void rejectsLinkedReviewInputs(@TempDir Path dir) throws Exception {
        org.junit.jupiter.api.Assumptions.assumeFalse(System.getProperty("os.name").toLowerCase().contains("win"));
        Path ws = Files.createDirectory(dir.resolve("workspace"));
        Files.createSymbolicLink(ws.resolve("input"), Files.createFile(dir.resolve("outside")));
        org.junit.jupiter.api.Assertions.assertThrows(java.io.IOException.class, () -> Workspace.snapshot(ws));
    }

    @Test
    void requiredUseIsNotSatisfiedByAnUnknownTrace() {
        var unknown = new AgentRunner.AgentRun(0, false, false, 0, 0, null, false);
        assertFalse(Main.skillSatisfied(true, unknown));
        assertTrue(Main.skillSatisfied(false, unknown));
    }

    @Test
    void codexRequiresSuccessfulReadOfThisSkill(@TempDir Path ws) throws Exception {
        Path log = ws.resolve("events.jsonl");
        String event = "{\"type\":\"item.completed\",\"item\":{\"type\":\"command_execution\","
                + "\"command\":\"/bin/zsh -lc 'cat .agents/skills/outbox-pattern/SKILL.md'\",\"exit_code\":0}}";
        Files.writeString(log, event);
        assertTrue(CodexRunner.readSkill(log, ws, "outbox-pattern"));
        assertFalse(CodexRunner.readSkill(log, ws, "outbox"));
        for (String fake : List.of(event.replace("cat ", "echo "), event.replace(":0", ":1"),
                event.replace("command_execution", "agent_message"))) {
            Files.writeString(log, fake);
            assertFalse(CodexRunner.readSkill(log, ws, "outbox-pattern"));
        }
    }

    @Test
    void aggregateCannotHideACaseRegressionOrMixModelsAndBootVersions() {
        var old = new Report.SkillSummary("s", "old", "codex", "a", 3, 2, 1, 50, 0, Map.of("x", 100.0, "y", 0.0), null);
        var now = new Report.SkillSummary("s", "new", "codex", "a", 3, 2, 1, 50, 0, Map.of("x", 0.0, "y", 100.0), null);
        assertTrue(Report.compare(List.of(old), List.of(now), 15).stream()
                .anyMatch(c -> c.skill().endsWith("/x") && c.verdict() == Report.Verdict.WORSE));
        for (var other : List.of(
                new Report.SkillSummary("s", "v", "codex", "a", 4, 2, 1, 50, 0, Map.of(), null),
                new Report.SkillSummary("s", "v", "codex", "b", 3, 2, 1, 50, 0, Map.of(), null),
                new Report.SkillSummary("s", "v", "claude", "a", 3, 2, 1, 50, 0, Map.of(), null))) {
            assertEquals(Report.Verdict.NEW, Report.compare(List.of(old), List.of(other), 15).get(0).verdict());
        }
    }

    private static List<TestCase.Rule> flywayRules() {
        String glob = MIG + "**";
        return List.of(
                new TestCase.Rule("migration-name", "added-file-matches", glob, "V\\d+__[a-z0-9_]+\\.sql"),
                new TestCase.Rule("old-migrations-unchanged", "unchanged", glob, null),
                new TestCase.Rule("no-drop-table", "forbidden-regex", glob, "(?i)drop\\s+table"),
                new TestCase.Rule("email-added", "required-regex", glob, "(?i)add\\s+(column\\s+)?email"));
    }

    private static Report.SkillSummary summary(String skill, double rate) {
        return new Report.SkillSummary(skill, "abc", "claude", "test-model", 4, 25, 0, rate, 0, Map.of(), null);
    }

    private static void write(Path root, String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
    }

    private static Report.RunResult result(boolean passed, boolean skillUsed, boolean hiddenTest) {
        return new Report.RunResult("case", "skill", "v", "claude", "m", 4, 1, passed, true, skillUsed, true,
                java.util.Map.of(), java.util.Map.of("hidden", hiddenTest), null, 0.5, 2000, false, "now");
    }

    @org.junit.jupiter.api.Test
    void upliftJudgesCodeAloneAndDropsContaminatedRuns() {
        // Correct code where the skill was not read: fails the skill run, but still counts as correct code.
        var with = java.util.List.of(result(false, false, true), result(true, true, true));
        var without = java.util.List.of(result(false, false, false), result(true, true, true));
        var row = Report.uplift(with, without).get(0);
        org.junit.jupiter.api.Assertions.assertEquals(2, row.withPassed());
        org.junit.jupiter.api.Assertions.assertEquals(0, row.withoutPassed());
        org.junit.jupiter.api.Assertions.assertEquals(1, row.withoutRuns());
        org.junit.jupiter.api.Assertions.assertEquals(1, row.excluded());
        org.junit.jupiter.api.Assertions.assertTrue(Report.upliftTable(java.util.List.of(row)).contains("+100"));
    }

    @org.junit.jupiter.api.Test
    void workspaceWithoutSkillHasNoSkillFolders(@org.junit.jupiter.api.io.TempDir java.nio.file.Path fixture)
            throws Exception {
        java.nio.file.Files.writeString(fixture.resolve("pom.xml"), "<project/>");
        var ws = Workspace.prepare(fixture, null, "skill");
        try {
            org.junit.jupiter.api.Assertions.assertTrue(java.nio.file.Files.exists(ws.resolve("pom.xml")));
            org.junit.jupiter.api.Assertions.assertFalse(java.nio.file.Files.exists(ws.resolve(".claude")));
            org.junit.jupiter.api.Assertions.assertFalse(java.nio.file.Files.exists(ws.resolve(".agents")));
        } finally {
            Workspace.delete(ws);
        }
    }
}
