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
    void dropOf15PointsIsWorse() {
        var base = List.of(summary("flyway-migrations", 86), summary("rest-api-conventions", 88));
        var now = List.of(summary("flyway-migrations", 64), summary("rest-api-conventions", 92),
                summary("testing-pyramid", 80));

        var c = Report.compare(base, now, 15);
        assertEquals(Report.Verdict.WORSE, c.get(0).verdict());
        assertEquals(Report.Verdict.SAME, c.get(1).verdict());
        assertEquals(Report.Verdict.NEW, c.get(2).verdict());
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
        return new Report.SkillSummary(skill, "abc", "claude", 25, 0, rate, 0, Map.of());
    }

    private static void write(Path root, String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
    }
}
