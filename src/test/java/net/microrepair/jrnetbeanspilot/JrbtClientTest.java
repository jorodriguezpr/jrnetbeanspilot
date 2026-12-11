// JR NetBeans Pilot (jrnetbeanspilot)
// Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo - https://microrepair.net
// Licensed under the Apache License, Version 2.0. SPDX-License-Identifier: Apache-2.0
package net.microrepair.jrnetbeanspilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** JrbtClient against a local server that answers like the jrbtbrain bridge (OpenAI SSE). */
class JrbtClientTest {

    private HttpServer server;
    private String url;
    private final List<String> bodies = new ArrayList<>();
    private volatile int sleepMs;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/models", ex -> {
            byte[] b = "{\"object\":\"list\",\"data\":[{\"id\":\"glm-5.3-flash\"},{\"id\":\"qwen3-coder\"}]}".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            try (OutputStream o = ex.getResponseBody()) {
                o.write(b);
            }
        });
        server.createContext("/v1/chat/completions", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            synchronized (bodies) {
                bodies.add(body);
            }
            if (body.contains("\"model\":\"missing\"")) {
                byte[] b = "{\"error\":\"model not found\"}".getBytes(StandardCharsets.UTF_8);
                ex.sendResponseHeaders(404, b.length);
                try (OutputStream o = ex.getResponseBody()) {
                    o.write(b);
                }
                return;
            }
            ex.getResponseHeaders().add("Content-Type", "text/event-stream");
            ex.sendResponseHeaders(200, 0);
            try (OutputStream o = ex.getResponseBody()) {
                if (sleepMs > 0) {
                    Thread.sleep(sleepMs);
                }
                for (String part : new String[]{"Here is it:\\n", "```php\\n// FILE: a.php\\n", "<?php echo 1;\\n```"}) {
                    o.write(("data: {\"choices\":[{\"delta\":{\"content\":\"" + part + "\"}}]}\n\n").getBytes(StandardCharsets.UTF_8));
                    o.flush();
                }
                o.write("data: {\"choices\":[{\"delta\":{\"reasoning\":\"hidden\"}}]}\n\n".getBytes(StandardCharsets.UTF_8));
                o.write("data: [DONE]\n\n".getBytes(StandardCharsets.UTF_8));
            } catch (InterruptedException | java.io.IOException ignored) {
                // client went away
            }
        });
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void v1Normalises() {
        assertEquals("http://h:1/v1", JrbtClient.v1("http://h:1"));
        assertEquals("http://h:1/v1", JrbtClient.v1("http://h:1/v1/"));
        assertEquals("http://h:1/v1", JrbtClient.v1("http://h:1/v1/chat/completions"));
    }

    @Test
    void listsModels() throws Exception {
        assertEquals(List.of("glm-5.3-flash", "qwen3-coder"), JrbtClient.models(url));
    }

    @Test
    void streamsAnswerAndKeepsHistory() throws Exception {
        JrbtClient c = new JrbtClient(100_000);
        String a = c.ask(url + "/v1", "glm-5.3-flash", "first question", 30, null, null);
        assertEquals("Here is it:\n```php\n// FILE: a.php\n<?php echo 1;\n```", a);
        assertEquals(1, CodeText.extractFencedBlocks(a).size());
        c.ask(url, "glm-5.3-flash", "second question", 30, null, null);
        String second = bodies.get(1);
        assertTrue(second.contains("first question") && second.contains("second question"), "history sent");
        assertTrue(second.contains("\"stream\":true"));
        assertTrue(second.contains("\"role\":\"system\""));
        assertEquals(4, c.size());
        c.reset();
        c.ask(url, "glm-5.3-flash", "third", 30, null, null);
        assertTrue(!bodies.get(2).contains("first question"), "reset forgets");
    }

    @Test
    void oldTurnsAreDroppedButFirstKept() throws Exception {
        JrbtClient c = new JrbtClient(10_000);
        c.ask(url, "m", "FIRST " + "x".repeat(3000), 30, null, null);
        for (int k = 0; k < 4; k++) {
            c.ask(url, "m", "turn" + k + " " + "y".repeat(3000), 30, null, null);
        }
        String last = bodies.get(bodies.size() - 1);
        assertTrue(last.contains("FIRST "), "the first question (project) stays");
        assertTrue(!last.contains("turn0 "), "old turns go");
    }

    @Test
    void errorsAreClear() {
        JrbtClient c = new JrbtClient(100_000);
        Bridge.BridgeException e = assertThrows(Bridge.BridgeException.class,
                () -> c.ask(url, "missing", "q", 30, null, null));
        assertEquals("HTTP_404", e.code);
        Bridge.BridgeException down = assertThrows(Bridge.BridgeException.class,
                () -> c.ask("http://127.0.0.1:9", "m", "q", 30, null, null));
        assertEquals("JRBT_DOWN", down.code);
    }

    @Test
    void cancelStopsTheWait() throws Exception {
        sleepMs = 5000;
        JrbtClient c = new JrbtClient(100_000);
        Bridge.Handle h = new Bridge.Handle();
        new Thread(() -> {
            try {
                Thread.sleep(400);
            } catch (InterruptedException ignored) {
            }
            h.cancel();
        }).start();
        long t0 = System.currentTimeMillis();
        Bridge.BridgeException e = assertThrows(Bridge.BridgeException.class,
                () -> c.ask(url, "m", "q", 30, null, h));
        assertEquals("CANCELLED", e.code);
        assertTrue(System.currentTimeMillis() - t0 < 4000);
    }

    @Test
    void timeoutWhenNothingComes() {
        sleepMs = 5000;
        JrbtClient c = new JrbtClient(100_000);
        Bridge.BridgeException e = assertThrows(Bridge.BridgeException.class,
                () -> c.ask(url, "m", "q", 1, null, null));
        assertEquals("TIMEOUT", e.code);
    }

    @SuppressWarnings("unused")
    private static Map<String, Object> unused() {
        return Map.of();
    }
}
