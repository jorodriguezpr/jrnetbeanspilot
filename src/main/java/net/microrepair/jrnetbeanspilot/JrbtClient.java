// JR NetBeans Pilot (jrnetbeanspilot)
// Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo - https://microrepair.net
// Website: https://microrepair.net | GitHub: https://github.com/jorodriguezpr
// Project: https://github.com/jorodriguezpr/jrnetbeanspilot
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//     http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.
//
// SPDX-License-Identifier: Apache-2.0
package net.microrepair.jrnetbeanspilot;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Talks to the jrbtbrain bridge (an OpenAI-compatible endpoint on this PC, default
 * http://127.0.0.1:11435/v1) instead of the Copilot app. The bridge holds no conversation, so this
 * class keeps the messages of the current chat. No NetBeans API here (tested with a local server).
 */
public final class JrbtClient {

    static final String SYSTEM = "You are an expert software engineer helping a developer inside the NetBeans IDE."
            + " Follow the answer format the developer gives exactly. Put code in fenced code blocks."
            + " Words like __EMAIL_1__ or __PRIVATE_2__ are placeholders for private data that was removed before"
            + " sending: keep them exactly as they are and never invent real values for them.";

    private final List<Map<String, Object>> messages = new ArrayList<>();
    private final int maxHistoryChars;

    public JrbtClient(int maxHistoryChars) {
        this.maxHistoryChars = Math.max(10_000, maxHistoryChars);
    }

    /** Forget the conversation (new chat). */
    public synchronized void reset() {
        messages.clear();
    }

    public synchronized int size() {
        return messages.size();
    }

    /** The base URL with /v1 (accepts "http://host:port", ".../v1" or ".../v1/chat/completions"). */
    static String v1(String url) {
        String u = url == null || url.isBlank() ? "http://127.0.0.1:11435" : url.trim();
        u = u.replaceAll("/+$", "");
        if (u.endsWith("/chat/completions")) {
            u = u.substring(0, u.length() - "/chat/completions".length());
        }
        return u.endsWith("/v1") ? u : u + "/v1";
    }

    /**
     * Send {@code prompt} as the next user message and return the answer text (streamed).
     *
     * @param onProgress short progress messages (may be null)
     * @param handle     cancel (may be null)
     */
    public String ask(String url, String model, String prompt, int timeoutSec, Consumer<String> onProgress,
            Bridge.Handle handle) throws Bridge.BridgeException {
        List<Map<String, Object>> send;
        synchronized (this) {
            trim(prompt.length());
            send = new ArrayList<>();
            send.add(msg("system", SYSTEM));
            send.addAll(messages);
            send.add(msg("user", prompt));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", send);
        body.put("stream", true);
        String answer = post(v1(url) + "/chat/completions", Json.write(body), timeoutSec, onProgress, handle);
        synchronized (this) {
            messages.add(msg("user", prompt));
            messages.add(msg("assistant", answer));
        }
        return answer;
    }

    /** Drop old turns (keeping the first question, which carries the project) so the chat stays under the limit. */
    private void trim(int incoming) {
        int total = incoming;
        for (Map<String, Object> m : messages) {
            total += String.valueOf(m.get("content")).length();
        }
        while (total > maxHistoryChars && messages.size() > 4) {
            total -= String.valueOf(messages.remove(2).get("content")).length();
            total -= String.valueOf(messages.remove(2).get("content")).length();
        }
    }

    private static Map<String, Object> msg(String role, String content) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("role", role);
        m.put("content", content);
        return m;
    }

    /** The model ids the bridge offers (GET /v1/models). */
    @SuppressWarnings("unchecked")
    public static List<String> models(String url) throws Bridge.BridgeException {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        HttpRequest req = HttpRequest.newBuilder(URI.create(v1(url) + "/models")).timeout(Duration.ofSeconds(20)).GET().build();
        try {
            HttpResponse<String> r = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (r.statusCode() != 200) {
                throw new Bridge.BridgeException("HTTP_" + r.statusCode(), "jrbtbrain answered " + r.statusCode() + ": " + cut(r.body()));
            }
            List<String> out = new ArrayList<>();
            Object o = Json.parse(r.body());
            Object data = o instanceof Map ? ((Map<String, Object>) o).get("data") : null;
            if (data instanceof List) {
                for (Object m : (List<Object>) data) {
                    if (m instanceof Map && ((Map<String, Object>) m).get("id") != null) {
                        out.add(String.valueOf(((Map<String, Object>) m).get("id")));
                    }
                }
            }
            return out;
        } catch (IOException e) {
            throw unreachable(url, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Bridge.BridgeException("CANCELLED", "Cancelled.");
        } catch (IllegalArgumentException e) {
            throw new Bridge.BridgeException("BAD_ANSWER", "jrbtbrain sent something that is not JSON.");
        }
    }

    @SuppressWarnings("unchecked")
    private static String post(String endpoint, String json, int timeoutSec, Consumer<String> onProgress,
            Bridge.Handle handle) throws Bridge.BridgeException {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        HttpRequest req = HttpRequest.newBuilder(URI.create(endpoint))
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .header("Authorization", "Bearer jrbtbrain") // the phone adds the real key; the bridge ignores this
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        if (onProgress != null) {
            onProgress.accept("Sending " + json.length() + " characters to jrbtbrain");
        }
        long started = System.currentTimeMillis();
        final InputStream[] stream = {null};
        final boolean[] timedOut = {false};
        final long[] lastData = {System.currentTimeMillis()};
        final java.util.concurrent.atomic.AtomicReference<java.util.concurrent.Future<?>> pending =
                new java.util.concurrent.atomic.AtomicReference<>();
        Thread watchdog = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    return;
                }
                if (System.currentTimeMillis() - lastData[0] > timeoutSec * 1000L) {
                    timedOut[0] = true;
                    java.util.concurrent.Future<?> f = pending.get();
                    if (f != null) {
                        f.cancel(true);
                    }
                    closeQuietly(stream[0]);
                    return;
                }
            }
        }, "jrnetbeanspilot-jrbt-watchdog");
        watchdog.setDaemon(true);
        StringBuilder answer = new StringBuilder();
        try {
            java.util.concurrent.CompletableFuture<HttpResponse<InputStream>> fut =
                    http.sendAsync(req, HttpResponse.BodyHandlers.ofInputStream());
            pending.set(fut);
            if (handle != null) {
                handle.onCancel(() -> {
                    fut.cancel(true);
                    closeQuietly(stream[0]);
                });
            }
            watchdog.start();
            HttpResponse<InputStream> r = fut.get();
            stream[0] = r.body();
            if (handle != null && handle.isCancelled()) {
                closeQuietly(stream[0]);
            }
            if (r.statusCode() != 200) {
                String err;
                try (InputStream in = r.body()) {
                    err = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                }
                throw new Bridge.BridgeException("HTTP_" + r.statusCode(), "jrbtbrain answered " + r.statusCode() + ": " + cut(err));
            }
            long lastNote = 0;
            try (BufferedReader rd = new BufferedReader(new InputStreamReader(r.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = rd.readLine()) != null) {
                    lastData[0] = System.currentTimeMillis();
                    String t = line.trim();
                    if (!t.startsWith("data:")) {
                        continue;
                    }
                    String data = t.substring(5).trim();
                    if (data.equals("[DONE]")) {
                        break;
                    }
                    Object o;
                    try {
                        o = Json.parse(data);
                    } catch (IllegalArgumentException e) {
                        continue;
                    }
                    if (!(o instanceof Map)) {
                        continue;
                    }
                    Map<String, Object> m = (Map<String, Object>) o;
                    if (m.get("error") != null) {
                        Object e = m.get("error");
                        Object em = e instanceof Map ? ((Map<String, Object>) e).get("message") : e;
                        throw new Bridge.BridgeException("MODEL_ERROR", "the model answered with an error: " + em);
                    }
                    Object choices = m.get("choices");
                    if (choices instanceof List && !((List<Object>) choices).isEmpty()
                            && ((List<Object>) choices).get(0) instanceof Map) {
                        Map<String, Object> c = (Map<String, Object>) ((List<Object>) choices).get(0);
                        Object delta = c.get("delta");
                        if (!(delta instanceof Map)) {
                            delta = c.get("message");
                        }
                        if (delta instanceof Map) {
                            Object content = ((Map<String, Object>) delta).get("content");
                            if (content instanceof String) {
                                answer.append((String) content);
                            }
                        }
                    }
                    long now = System.currentTimeMillis();
                    if (onProgress != null && now - lastNote > 1500) {
                        lastNote = now;
                        onProgress.accept(answer.length() == 0 ? "jrbtbrain is thinking..."
                                : "Receiving the answer (" + answer.length() + " characters)");
                    }
                }
            }
        } catch (java.util.concurrent.ExecutionException e) {
            Throwable c = e.getCause() == null ? e : e.getCause();
            if (handle != null && handle.isCancelled()) {
                throw new Bridge.BridgeException("CANCELLED", "Cancelled.");
            }
            throw unreachable(endpoint, c);
        } catch (java.util.concurrent.CancellationException e) {
            if (timedOut[0]) {
                throw new Bridge.BridgeException("TIMEOUT", "jrbtbrain sent nothing for " + timeoutSec + " s.");
            }
            throw new Bridge.BridgeException("CANCELLED", "Cancelled.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Bridge.BridgeException("CANCELLED", "Cancelled.");
        } catch (IOException e) {
            if (handle != null && handle.isCancelled()) {
                throw new Bridge.BridgeException("CANCELLED", "Cancelled.");
            }
            if (timedOut[0]) {
                throw new Bridge.BridgeException("TIMEOUT", "jrbtbrain sent nothing for " + timeoutSec + " s.");
            }
            throw new Bridge.BridgeException("STREAM_ERROR", "The connection to jrbtbrain broke: " + e.getMessage());
        } finally {
            watchdog.interrupt();
        }
        if (handle != null && handle.isCancelled()) {
            throw new Bridge.BridgeException("CANCELLED", "Cancelled.");
        }
        if (timedOut[0]) {
            throw new Bridge.BridgeException("TIMEOUT", "jrbtbrain sent nothing for " + timeoutSec + " s.");
        }
        if (answer.length() == 0) {
            throw new Bridge.BridgeException("EMPTY", "jrbtbrain returned an empty answer.");
        }
        if (onProgress != null) {
            onProgress.accept(String.format("Answer received in %.1f s", (System.currentTimeMillis() - started) / 1000.0));
        }
        return answer.toString();
    }

    private static Bridge.BridgeException unreachable(String url, Throwable e) {
        if (e instanceof ConnectException || e instanceof HttpConnectTimeoutException
                || (e.getCause() instanceof ConnectException)) {
            return new Bridge.BridgeException("JRBT_DOWN", "The jrbtbrain bridge is not running at " + v1(url)
                    + ".\nStart it (start-bridge.cmd) and check that the phone's gateway is on.");
        }
        return new Bridge.BridgeException("JRBT_ERROR", "could not reach the bridge: " + e);
    }

    private static void closeQuietly(InputStream in) {
        if (in != null) {
            try {
                in.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static String cut(String s) {
        String t = s == null ? "" : s.strip();
        return t.length() > 400 ? t.substring(0, 400) + "..." : t;
    }
}
