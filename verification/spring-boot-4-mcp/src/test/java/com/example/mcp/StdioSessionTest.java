package com.example.mcp;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

class StdioSessionTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import(OrderMcpTools.class)
    static class Server {
        @Bean
        OrderService orders() {
            return id -> new Order(id, "READY", List.of("book"), Instant.EPOCH);
        }

        public static void main(String[] args) {
            SpringApplication.run(Server.class, "--spring.main.banner-mode=off",
                    "--logging.level.root=OFF", "--spring.ai.mcp.server.stdio=true",
                    "--spring.main.keep-alive=true");
        }
    }

    @Test
    void discoversAndCallsTheShippedTool() throws Exception {
        Process server = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), Server.class.getName())
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        // Bound blocking reads even if the server never responds.
        var deadline = java.util.concurrent.Executors.newSingleThreadScheduledExecutor();
        deadline.schedule(server::destroyForcibly, 45, TimeUnit.SECONDS);
        try (var in = server.inputReader(); var out = server.outputWriter()) {
            var init = request(in, out, 1, "initialize", Map.of("protocolVersion", "2025-11-25",
                    "capabilities", Map.of(), "clientInfo", Map.of("name", "fixture", "version", "1")));
            assertTrue(init.path("capabilities").has("tools"));
            out.write("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}\n");
            out.flush();
            var tools = request(in, out, 2, "tools/list", Map.of()).path("tools");
            assertEquals("get_order", tools.get(0).path("name").asString());
            String id = "d91c32ab-7652-4bc7-bfa2-9d3230aa5851";
            var order = request(in, out, 3, "tools/call", Map.of("name", "get_order",
                    "arguments", Map.of("orderId", id))).path("structuredContent");
            assertEquals(id, order.path("id").asString());
            assertEquals("READY", order.path("status").asString());
        } finally {
            deadline.shutdownNow();
            server.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
        }
    }

    private JsonNode request(BufferedReader in, BufferedWriter out, int id, String method,
                             Map<String, ?> params) throws Exception {
        out.write(JSON.writeValueAsString(Map.of("jsonrpc", "2.0", "id", id,
                "method", method, "params", params)) + "\n");
        out.flush();
        String line;
        while ((line = in.readLine()) != null) {
            JsonNode response = JSON.readTree(line);
            if (!response.has("id") && response.has("method")) continue;
            assertEquals(id, response.path("id").asInt(), line);
            assertTrue(response.has("result"), line);
            return response.get("result");
        }
        throw new AssertionError("Server terminated before responding to " + method);
    }
}
