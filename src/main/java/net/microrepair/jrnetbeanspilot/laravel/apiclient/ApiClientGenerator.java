// JR NetBeans Pilot (jrnetbeanspilot)
// Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo - https://microrepair.net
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
package net.microrepair.jrnetbeanspilot.laravel.apiclient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.CrudGenerator;
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;

/**
 * 0.13.0: all the code a Laravel application needs to call an API (on the company network or on the internet), made
 * from an {@link ApiSpec} by rules (no AI):
 * <ul>
 * <li>the settings: config/services.php, .env and .env.example (secrets only in .env);</li>
 * <li>app/Services/NAMEApi: the client (Laravel's Http client with the base URL, sign-in, timeout, retries, the
 * certificate and proxy settings and logging, one method per endpoint), its exception, the data classes made from
 * the sample JSON, and the class that saves what comes back into models;</li>
 * <li>the pages: a controller, form requests with rules from the samples, routes and Blade forms to send data and
 * see what comes back, a page to send a record of a model, and buttons to save results into models;</li>
 * <li>an artisan command for each "save into a model" (to run by hand or on a schedule), and feature tests with
 * Http::fake.</li>
 * </ul>
 */
public final class ApiClientGenerator {

    private final LaravelProfile p;
    private final ApiSpec s;
    private final List<Change> changes = new ArrayList<>();
    public final List<String> notes = new ArrayList<>();
    private final ApiDtoWriter dtos;
    /** Endpoint name -> its payload class, its record class. */
    final Map<String, String> payloadOf = new LinkedHashMap<>();
    final Map<String, String> recordOf = new LinkedHashMap<>();

    public ApiClientGenerator(LaravelProfile p, ApiSpec s) {
        this.p = p;
        this.s = s;
        this.dtos = new ApiDtoWriter(s);
    }

    /** The changes to review. */
    public List<Change> generate() {
        classes();
        config();
        env(".env", true);
        env(".env.example", false);
        put(s.folder() + "/" + s.exceptionClass() + ".php", exception(), "The exception the client throws (connection or answer)");
        put(s.folder() + "/" + s.clientClass() + ".php", client(), "The client: one method for each endpoint");
        for (Map.Entry<String, String> f : dtos.files().entrySet()) {
            put(f.getKey(), f.getValue(), "A data class made from the sample JSON");
        }
        if (hasReceive()) {
            put(s.folder() + "/" + s.syncClass() + ".php", sync(), "Saves what the API gives into the models");
            if (s.sync) {
                commands();
            }
        }
        if (s.pages) {
            new ApiViewWriter(p, s, this).write();
            put("app/Http/Controllers/" + s.controllerClass() + ".php", controller(), "The pages that call the API");
            requests();
            routes();
        }
        if (s.tests) {
            put("tests/Feature/" + s.name + "ApiTest.php", tests(), "Feature tests with Http::fake (no real call)");
        }
        put(ApiSpec.file(s.name), s.toJson(), "The API's description (no secrets), to open it again in the wizard");
        if (!p.read(".gitignore").contains(".env")) {
            notes.add("Keep .env out of git: it holds the API's secrets (.gitignore has no .env line).");
        }
        return changes;
    }

    /** A project file as it is (line endings kept), "" when it is not there. */
    String raw(String rel) {
        java.nio.file.Path f = p.root.resolve(rel);
        try {
            return java.nio.file.Files.isRegularFile(f) ? java.nio.file.Files.readString(f, java.nio.charset.StandardCharsets.UTF_8) : "";
        } catch (java.io.IOException | RuntimeException ex) {
            return p.read(rel);
        }
    }

    void put(String path, String made, String why) {
        String before = raw(path);
        // a file made before keeps its line endings (CRLF from git or the editor)
        String text = before.contains("\r\n") ? made.replace("\r\n", "\n").replace("\n", "\r\n") : made;
        if (p.exists(path)) {
            if (!before.equals(text)) {
                changes.add(Change.edit(path, before, text, why + " (made again: the review shows what changes)"));
            }
        } else {
            changes.add(Change.create(path, text, why));
        }
    }

    // ---------------------------------------------------------------- names

    /** The data classes of every endpoint and the models linked to them. */
    private void classes() {
        for (ApiSpec.Endpoint e : s.endpoints) {
            JsonShape.Node req = e.request();
            if (e.hasBody() && req != null && req.isObject()) {
                String n = dtos.add(e.studly() + "Payload", req, true);
                payloadOf.put(e.name, n);
            }
            JsonShape.Node rec = e.record();
            if (rec != null && rec.isObject()) {
                String n = dtos.add(e.resource() + "Data", rec, false);
                recordOf.put(e.name, n);
            }
        }
        for (ApiSpec.Endpoint e : s.endpoints) {
            for (ApiSpec.Mapping m : e.mappings) {
                if (m.model.isEmpty()) {
                    continue;
                }
                if (m.sends() && payloadOf.containsKey(e.name)) {
                    dtos.classes.get(payloadOf.get(e.name)).sendModels.put(m.model, m);
                }
                if (m.receives() && recordOf.containsKey(e.name)) {
                    dtos.classes.get(recordOf.get(e.name)).receiveModels.put(m.model, m);
                }
            }
        }
    }

    boolean hasReceive() {
        for (ApiSpec.Endpoint e : s.endpoints) {
            for (ApiSpec.Mapping m : e.mappings) {
                if (!m.model.isEmpty() && m.receives() && recordOf.containsKey(e.name)) {
                    return true;
                }
            }
        }
        return false;
    }

    String flash() {
        return p.flashInLayout.isEmpty() ? "success" : p.flashInLayout;
    }

    /** The PHP parameters of an endpoint's client method. */
    String params(ApiSpec.Endpoint e, boolean types) {
        List<String> out = new ArrayList<>();
        for (String pp : e.pathParams()) {
            out.add("$" + Inflector.camel(pp));
        }
        if (e.hasBody()) {
            String pl = payloadOf.get(e.name);
            out.add(pl != null ? (types ? pl + " " : "") + "$payload" : (types ? "array " : "") + "$payload" + (types ? " = []" : ""));
        }
        out.add((types ? "array " : "") + "$query" + (types ? " = []" : ""));
        return String.join(", ", out);
    }

    /** The PHP return type of an endpoint's client method. */
    String returns(ApiSpec.Endpoint e) {
        String rec = recordOf.get(e.name);
        if (rec == null) {
            return "array";
        }
        return e.returnsList() ? "array" : rec;
    }

    // ---------------------------------------------------------------- settings

    private boolean secretKey(String k) {
        return k.endsWith("_TOKEN") || k.endsWith("_PASSWORD") || k.endsWith("_KEY") || k.endsWith("_CLIENT_SECRET");
    }

    /** The .env lines of the API: key -> value (secrets as typed in the wizard). */
    Map<String, String> envValues() {
        String pre = s.envPrefix();
        Map<String, String> m = new LinkedHashMap<>();
        m.put(pre + "_URL", s.baseUrl.replaceAll("/+$", ""));
        switch (s.auth.type) {
            case "bearer":
                m.put(pre + "_TOKEN", s.auth.token);
                break;
            case "basic":
                m.put(pre + "_USERNAME", s.auth.user);
                m.put(pre + "_PASSWORD", s.auth.password);
                break;
            case "header":
            case "query":
                m.put(pre + "_KEY", s.auth.token);
                break;
            case "oauth2":
                m.put(pre + "_TOKEN_URL", s.auth.tokenUrl);
                m.put(pre + "_CLIENT_ID", s.auth.clientId);
                m.put(pre + "_CLIENT_SECRET", s.auth.clientSecret);
                m.put(pre + "_SCOPE", s.auth.scope);
                break;
            default:
        }
        m.put(pre + "_TIMEOUT", String.valueOf(s.timeout));
        m.put(pre + "_RETRIES", String.valueOf(s.retries));
        m.put(pre + "_VERIFY_SSL", s.allowSelfSigned ? "false" : "true");
        if (!s.proxy.isBlank()) {
            m.put(pre + "_PROXY", s.proxy.strip());
        }
        m.put(pre + "_LOG", "false");
        return m;
    }

    private void env(String file, boolean real) {
        if (!p.exists(file)) {
            if (real) {
                notes.add("The project has no .env: add the " + s.envPrefix() + "_* lines of .env.example to it.");
            }
            return;
        }
        String before = raw(file);
        String nl = before.contains("\r\n") ? "\r\n" : "\n";
        StringBuilder add = new StringBuilder();
        String after = before;
        for (Map.Entry<String, String> e : envValues().entrySet()) {
            String v = real || !secretKey(e.getKey()) && !e.getKey().endsWith("_CLIENT_ID") && !e.getKey().endsWith("_USERNAME")
                    ? e.getValue() : "";
            String line = e.getKey() + "=" + envQuote(v);
            Matcher has = Pattern.compile("(?m)^" + Pattern.quote(e.getKey()) + "=.*$").matcher(after);
            if (has.find()) {
                // a value typed in the wizard replaces the old one; an empty one keeps it
                if (real && !v.isEmpty() && !has.group().equals(line)) {
                    after = after.substring(0, has.start()) + line + after.substring(has.end());
                }
            } else {
                add.append(line).append(nl);
            }
        }
        if (add.length() > 0) {
            after = after.replaceAll("[\\r\\n]*$", "") + nl + nl + add;
        }
        if (!after.equals(before)) {
            changes.add(Change.edit(file, before, after, real ? "The " + s.name + " API settings (with the secrets you typed)"
                    : "The " + s.name + " API settings, without secrets"));
        }
    }

    static String envQuote(String v) {
        return v.matches("[^\\s#\"'$`\\\\]*") ? v : "\"" + v.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    String configBlock(String in) {
        String pre = s.envPrefix();
        String i2 = in + "    ";
        StringBuilder b = new StringBuilder();
        b.append(in).append("'").append(s.configKey()).append("' => [\n");
        b.append(i2).append("'base_url' => env('").append(pre).append("_URL'),\n");
        switch (s.auth.type) {
            case "bearer":
                b.append(i2).append("'token' => env('").append(pre).append("_TOKEN'),\n");
                break;
            case "basic":
                b.append(i2).append("'username' => env('").append(pre).append("_USERNAME'),\n");
                b.append(i2).append("'password' => env('").append(pre).append("_PASSWORD'),\n");
                break;
            case "header":
            case "query":
                b.append(i2).append("'key' => env('").append(pre).append("_KEY'),\n");
                b.append(i2).append("'key_name' => ").append(JsonShape.phpString(s.auth.keyName.isBlank() ? (s.auth.type.equals("header")
                        ? "X-API-Key" : "api_key") : s.auth.keyName.strip())).append(",\n");
                break;
            case "oauth2":
                b.append(i2).append("'token_url' => env('").append(pre).append("_TOKEN_URL'),\n");
                b.append(i2).append("'client_id' => env('").append(pre).append("_CLIENT_ID'),\n");
                b.append(i2).append("'client_secret' => env('").append(pre).append("_CLIENT_SECRET'),\n");
                b.append(i2).append("'scope' => env('").append(pre).append("_SCOPE'),\n");
                break;
            default:
        }
        b.append(i2).append("'timeout' => (int) env('").append(pre).append("_TIMEOUT', ").append(s.timeout).append("),\n");
        b.append(i2).append("'retries' => (int) env('").append(pre).append("_RETRIES', ").append(s.retries).append("),\n");
        b.append(i2).append("'verify_ssl' => env('").append(pre).append("_VERIFY_SSL', true),\n");
        b.append(i2).append("'proxy' => env('").append(pre).append("_PROXY'),\n");
        b.append(i2).append("'log' => env('").append(pre).append("_LOG', false),\n");
        if (!s.headers.isEmpty()) {
            b.append(i2).append("'headers' => [\n");
            for (Map.Entry<String, String> h : s.headers.entrySet()) {
                b.append(i2).append("    ").append(JsonShape.phpString(h.getKey())).append(" => ").append(JsonShape.phpString(h.getValue()))
                        .append(",\n");
            }
            b.append(i2).append("],\n");
        }
        b.append(in).append("],\n");
        return b.toString();
    }

    private void config() {
        String file = "config/services.php";
        if (!p.exists(file)) {
            changes.add(Change.create(file, "<?php\n\nreturn [\n\n" + configBlock("    ") + "\n];\n",
                    "The " + s.name + " API settings (read from .env)"));
            return;
        }
        String before = raw(file);
        String nl = before.contains("\r\n") ? "\r\n" : "\n";
        String block = configBlock("    ").replace("\n", nl);
        String after;
        Matcher old = Pattern.compile("(?m)^([ \\t]*)['\"]" + Pattern.quote(s.configKey()) + "['\"]\\s*=>\\s*\\[").matcher(before);
        if (old.find()) {
            int open = old.end() - 1;
            int close = matching(before, open);
            int end = close + 1;
            if (end < before.length() && before.charAt(end) == ',') {
                end++;
            }
            int eol = before.indexOf('\n', end);
            end = eol < 0 ? before.length() : eol + 1;
            after = before.substring(0, old.start()) + block + before.substring(end);
        } else {
            int last = before.lastIndexOf("];");
            if (last < 0) {
                notes.add("Add the '" + s.configKey() + "' settings to config/services.php by hand.");
                return;
            }
            String head = before.substring(0, last).replaceAll("[ \\t\\r\\n]*$", "");
            if (!head.endsWith(",") && !head.endsWith("[")) {
                head += ",";
            }
            after = head + nl + nl + block + before.substring(last);
        }
        if (!after.equals(before)) {
            changes.add(Change.edit(file, before, after, "The " + s.name + " API settings (read from .env)"));
        }
    }

    static int matching(String s, int open) {
        char o = s.charAt(open);
        char c = o == '[' ? ']' : o == '(' ? ')' : '}';
        int depth = 0;
        for (int i = open; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\'' || ch == '"') {
                char q = ch;
                for (i++; i < s.length() && s.charAt(i) != q; i++) {
                    if (s.charAt(i) == '\\') {
                        i++;
                    }
                }
            } else if (ch == o) {
                depth++;
            } else if (ch == c && --depth == 0) {
                return i;
            }
        }
        return s.length() - 1;
    }

    // ---------------------------------------------------------------- the client

    private String exception() {
        return "<?php\n\nnamespace " + s.namespace() + ";\n\n"
                + "use Illuminate\\Http\\Client\\Response;\nuse RuntimeException;\nuse Throwable;\n\n"
                + "/**\n * The " + s.name + " API could not be reached, or it answered with an error.\n */\n"
                + "class " + s.exceptionClass() + " extends RuntimeException\n{\n"
                + "    /** The HTTP status of the answer (null when the API could not be reached). */\n"
                + "    public ?int $status = null;\n\n"
                + "    /** The answer's JSON (or its text under 'body'). */\n"
                + "    public array $body = [];\n\n"
                + "    public static function connection(string $method, string $uri, Throwable $previous): self\n    {\n"
                + "        return new self('The " + s.name + " API could not be reached (' . $method . ' ' . $uri . '): ' . $previous->getMessage(), 0, "
                + "$previous);\n    }\n\n"
                + "    public static function fromResponse(string $method, string $uri, Response $response): self\n    {\n"
                + "        $body = $response->json();\n"
                + "        if (!is_array($body)) {\n            $body = ['body' => mb_substr($response->body(), 0, 2000)];\n        }\n"
                + "        $detail = $body['message'] ?? $body['error_description'] ?? $body['error'] ?? $body['detail'] ?? $body['title'] ?? null;\n"
                + "        if (is_array($detail)) {\n            $detail = $detail['message'] ?? json_encode($detail);\n        }\n"
                + "        $error = new self('The " + s.name + " API answered ' . $response->status() . ' to ' . $method . ' ' . $uri\n"
                + "            . ($detail ? ': ' . $detail : '.'));\n"
                + "        $error->status = $response->status();\n        $error->body = $body;\n\n        return $error;\n    }\n\n"
                + "    /** The field errors of a 422 answer (field => messages), as Laravel APIs give them. */\n"
                + "    public function errors(): array\n    {\n        return (array) ($this->body['errors'] ?? []);\n    }\n}\n";
    }

    private String client() {
        Set<String> uses = new LinkedHashSet<>();
        for (String c : recordOf.values()) {
            uses.add(s.namespace() + "\\Data\\" + c);
        }
        for (String c : payloadOf.values()) {
            uses.add(s.namespace() + "\\Data\\" + c);
        }
        if (s.auth.type.equals("oauth2")) {
            uses.add("Illuminate\\Support\\Facades\\Cache");
        }
        uses.add("Illuminate\\Http\\Client\\ConnectionException");
        uses.add("Illuminate\\Http\\Client\\PendingRequest");
        uses.add("Illuminate\\Http\\Client\\RequestException");
        uses.add("Illuminate\\Http\\Client\\Response");
        uses.add("Illuminate\\Support\\Facades\\Http");
        uses.add("Illuminate\\Support\\Facades\\Log");
        List<String> sorted = new ArrayList<>(uses);
        sorted.sort(String::compareTo);
        StringBuilder b = new StringBuilder("<?php\n\nnamespace " + s.namespace() + ";\n\n");
        for (String u : sorted) {
            b.append("use ").append(u).append(";\n");
        }
        b.append("\n/**\n * The ").append(s.name).append(" API (").append(s.internal ? "on the company network" : "on the internet")
                .append(").\n * Its settings: config/services.php ('").append(s.configKey()).append("'), read from the ")
                .append(s.envPrefix()).append("_* lines of .env.\n */\n");
        b.append("class ").append(s.clientClass()).append("\n{\n    protected array $config;\n\n");
        b.append("    public function __construct()\n    {\n        $this->config = (array) config('services.").append(s.configKey())
                .append("', []);\n    }\n\n");
        for (ApiSpec.Endpoint e : s.endpoints) {
            b.append(endpointMethod(e));
        }
        // http()
        b.append("    /** A request with the base URL, the sign-in and the connection settings. */\n");
        b.append("    protected function http(): PendingRequest\n    {\n");
        b.append("        $request = Http::baseUrl(rtrim((string) ($this->config['base_url'] ?? ''), '/'))\n");
        b.append("            ->acceptJson()\n            ->timeout((int) ($this->config['timeout'] ?? ").append(s.timeout).append("));\n");
        b.append("        $retries = (int) ($this->config['retries'] ?? ").append(s.retries).append(");\n");
        b.append("        if ($retries > 0) {\n            // only when the API cannot be reached: an answer with an error is not sent again\n");
        b.append("            $request = $request->retry($retries + 1, 300, fn ($exception) => $exception instanceof ConnectionException);\n        }\n");
        b.append("        if (!filter_var($this->config['verify_ssl'] ?? true, FILTER_VALIDATE_BOOLEAN)) {\n");
        b.append("            $request = $request->withoutVerifying();\n        }\n");
        b.append("        if (!empty($this->config['proxy'])) {\n            $request = $request->withOptions(['proxy' => $this->config['proxy']]);\n        }\n");
        b.append("        if (!empty($this->config['headers'])) {\n            $request = $request->withHeaders((array) $this->config['headers']);\n        }\n");
        switch (s.auth.type) {
            case "bearer":
                b.append("\n        return $request->withToken((string) ($this->config['token'] ?? ''));\n");
                break;
            case "basic":
                b.append("\n        return $request->withBasicAuth((string) ($this->config['username'] ?? ''), (string) ($this->config['password'] ?? ''));\n");
                break;
            case "header":
                b.append("\n        return $request->withHeaders([(string) ($this->config['key_name'] ?? 'X-API-Key') => (string) ($this->config['key'] ?? '')]);\n");
                break;
            case "oauth2":
                b.append("\n        return $request->withToken($this->accessToken());\n");
                break;
            default:
                b.append("\n        return $request;\n");
        }
        b.append("    }\n\n");
        if (s.auth.type.equals("oauth2")) {
            b.append("    /** The OAuth2 access token (client credentials), kept in the cache until shortly before it ends. */\n");
            b.append("    protected function accessToken(): string\n    {\n        $key = '").append(s.configKey()).append("-api-token';\n");
            b.append("        $token = Cache::get($key);\n        if ($token) {\n            return $token;\n        }\n");
            b.append("        $url = (string) ($this->config['token_url'] ?? '');\n");
            b.append("        try {\n            $response = Http::asForm()->acceptJson()->timeout((int) ($this->config['timeout'] ?? ").append(s.timeout)
                    .append("))\n                ->post($url, array_filter([\n");
            b.append("                    'grant_type' => 'client_credentials',\n                    'client_id' => $this->config['client_id'] ?? null,\n");
            b.append("                    'client_secret' => $this->config['client_secret'] ?? null,\n                    'scope' => $this->config['scope'] ?? null,\n");
            b.append("                ]));\n        } catch (ConnectionException $e) {\n            throw ").append(s.exceptionClass())
                    .append("::connection('POST', $url, $e);\n        }\n");
            b.append("        if ($response->failed() || !$response->json('access_token')) {\n            throw ").append(s.exceptionClass())
                    .append("::fromResponse('POST', $url, $response);\n        }\n");
            b.append("        $token = (string) $response->json('access_token');\n");
            b.append("        Cache::put($key, $token, max(30, (int) $response->json('expires_in', 3600) - 60));\n\n        return $token;\n    }\n\n");
        }
        // send()
        b.append("    /** Sends a request; throws ").append(s.exceptionClass()).append(" when the API cannot be reached or answers with an error. */\n");
        b.append("    protected function send(string $method, string $uri, array $options = []): Response\n    {\n");
        if (s.auth.type.equals("query")) {
            b.append("        $options['query'] = array_merge((array) ($options['query'] ?? []), [(string) ($this->config['key_name'] ?? 'api_key') => "
                    + "(string) ($this->config['key'] ?? '')]);\n");
        }
        b.append("        $started = microtime(true);\n");
        b.append("        try {\n            $response = $this->http()->send($method, $uri, $options);\n");
        b.append("        } catch (ConnectionException $e) {\n            Log::warning('").append(s.name)
                .append(" API: no connection', ['method' => $method, 'uri' => $uri, 'error' => $e->getMessage()]);\n");
        b.append("            throw ").append(s.exceptionClass()).append("::connection($method, $uri, $e);\n");
        b.append("        } catch (RequestException $e) {\n            $response = $e->response;\n        }\n");
        b.append("        $ms = (int) round((microtime(true) - $started) * 1000);\n");
        b.append("        if ($response->failed()) {\n            Log::warning('").append(s.name).append(" API: error answer', ['method' => $method, 'uri' => $uri, "
                + "'status' => $response->status(), 'ms' => $ms, 'body' => mb_substr($response->body(), 0, 500)]);\n\n");
        b.append("            throw ").append(s.exceptionClass()).append("::fromResponse($method, $uri, $response);\n        }\n");
        b.append("        if (filter_var($this->config['log'] ?? false, FILTER_VALIDATE_BOOLEAN)) {\n            Log::info('").append(s.name)
                .append(" API', ['method' => $method, 'uri' => $uri, 'status' => $response->status(), 'ms' => $ms]);\n        }\n\n");
        b.append("        return $response;\n    }\n}\n");
        return b.toString();
    }

    /** 'invoices/' . rawurlencode((string) $id) for /invoices/{id}. */
    static String uriExpr(ApiSpec.Endpoint e) {
        String path = e.path.replaceAll("^/+", "");
        Matcher m = Pattern.compile("\\{(\\w+)\\??\\}").matcher(path);
        StringBuilder b = new StringBuilder();
        int last = 0;
        List<String> parts = new ArrayList<>();
        while (m.find()) {
            String lit = path.substring(last, m.start());
            if (!lit.isEmpty()) {
                parts.add(JsonShape.phpString(lit));
            }
            parts.add("rawurlencode((string) $" + Inflector.camel(m.group(1)) + ")");
            last = m.end();
        }
        String tail = path.substring(last);
        if (!tail.isEmpty() || parts.isEmpty()) {
            parts.add(JsonShape.phpString(tail));
        }
        for (String part : parts) {
            b.append(b.length() == 0 ? "" : " . ").append(part);
        }
        return b.toString();
    }

    private String endpointMethod(ApiSpec.Endpoint e) {
        String rec = recordOf.get(e.name);
        String pl = payloadOf.get(e.name);
        StringBuilder b = new StringBuilder();
        b.append("    /**\n     * ").append(e.method).append(" ").append(e.path.isEmpty() ? "/" : e.path).append("\n");
        if (e.returnsList() && rec != null) {
            b.append("     *\n     * @return ").append(rec).append("[]\n");
        }
        b.append("     */\n");
        b.append("    public function ").append(e.name).append("(").append(params(e, true)).append("): ").append(returns(e)).append("\n    {\n");
        String opts;
        if (e.hasBody()) {
            opts = "['json' => " + (pl != null ? "$payload->toArray()" : "$payload") + ", 'query' => $query]";
        } else {
            opts = "['query' => $query]";
        }
        b.append("        $response = $this->send('").append(e.method).append("', ").append(uriExpr(e)).append(", ").append(opts).append(");\n");
        if (rec == null) {
            b.append("\n        return (array) $response->json();\n");
        } else if (e.returnsList()) {
            String at = e.listPath.isEmpty() ? "$response->json()" : "$response->json(" + JsonShape.phpString(e.listPath) + ")";
            b.append("\n        return array_map(fn ($row) => ").append(rec).append("::fromArray((array) $row), (array) (").append(at)
                    .append(" ?? []));\n");
        } else {
            b.append("\n        return ").append(rec).append("::fromArray((array) $response->json());\n");
        }
        b.append("    }\n\n");
        return b.toString();
    }

    // ---------------------------------------------------------------- saving into models

    /** saveListInvoicesToOrders */
    static String saveMethod(ApiSpec.Endpoint e, ApiSpec.Mapping m) {
        return "save" + e.studly() + "To" + Inflector.studly(Inflector.plural(Inflector.snake(m.model)));
    }

    /** The key value of a record (record->id, record->customer->id), or null when the mapping has no key. */
    static String keyExpr(String var, String apiKey) {
        if (apiKey == null || apiKey.isBlank() || apiKey.contains("*")) {
            return null;
        }
        StringBuilder b = new StringBuilder(var);
        for (String part : apiKey.split("\\.")) {
            b.append("->").append(ApiDtoWriter.prop(part));
        }
        return b.toString();
    }

    private String sync() {
        Set<String> uses = new LinkedHashSet<>();
        uses.add("Illuminate\\Support\\Facades\\DB");
        StringBuilder methods = new StringBuilder();
        for (ApiSpec.Endpoint e : s.endpoints) {
            String rec = recordOf.get(e.name);
            for (ApiSpec.Mapping m : e.mappings) {
                if (m.model.isEmpty() || !m.receives() || rec == null) {
                    continue;
                }
                uses.add("App\\Models\\" + m.model);
                String call = "$this->client->" + e.name + "(" + params(e, false) + ")";
                String key = keyExpr("$record", m.apiKey);
                String save = key != null && !m.modelKey.isBlank()
                        ? m.model + "::updateOrCreate([" + JsonShape.phpString(m.modelKey) + " => " + key + "], $record->to" + m.model + "Attributes())"
                        : m.model + "::create($record->to" + m.model + "Attributes())";
                List<String> sig = new ArrayList<>();
                for (String pp : e.pathParams()) {
                    sig.add("$" + Inflector.camel(pp));
                }
                if (e.hasBody()) {
                    sig.add((payloadOf.containsKey(e.name) ? payloadOf.get(e.name) + " " : "array ") + "$payload");
                    if (payloadOf.containsKey(e.name)) {
                        uses.add(s.namespace() + "\\Data\\" + payloadOf.get(e.name));
                    }
                }
                sig.add("array $query = []");
                if (e.returnsList()) {
                    methods.append("    /** Saves the records of ").append(e.method).append(" ").append(e.path).append(" as ").append(m.model)
                            .append(" rows; returns how many. */\n");
                    methods.append("    public function ").append(saveMethod(e, m)).append("(").append(String.join(", ", sig)).append("): int\n    {\n");
                    methods.append("        $records = ").append(call).append(";\n\n");
                    methods.append("        return DB::transaction(function () use ($records) {\n            foreach ($records as $record) {\n");
                    methods.append("                ").append(save).append(";\n            }\n\n            return count($records);\n        });\n    }\n\n");
                } else {
                    methods.append("    /** Saves the record of ").append(e.method).append(" ").append(e.path).append(" as a ").append(m.model).append(" row. */\n");
                    methods.append("    public function ").append(saveMethod(e, m)).append("(").append(String.join(", ", sig)).append("): ")
                            .append(m.model).append("\n    {\n");
                    methods.append("        $record = ").append(call).append(";\n\n        return ").append(save).append(";\n    }\n\n");
                }
                if (key == null || m.modelKey.isBlank()) {
                    notes.add(saveMethod(e, m) + "() adds new " + m.model + " rows every time: choose a key (API field and column) in the "
                            + "wizard to update the rows that are there instead.");
                }
            }
        }
        StringBuilder b = new StringBuilder("<?php\n\nnamespace " + s.namespace() + ";\n\n");
        List<String> sorted = new ArrayList<>(uses);
        sorted.sort(String::compareTo);
        for (String u : sorted) {
            b.append("use ").append(u).append(";\n");
        }
        b.append("\n/**\n * Saves what the ").append(s.name).append(" API gives into the application's models.\n */\n");
        b.append("class ").append(s.syncClass()).append("\n{\n    protected ").append(s.clientClass()).append(" $client;\n\n");
        b.append("    public function __construct(").append(s.clientClass()).append(" $client)\n    {\n        $this->client = $client;\n    }\n\n");
        b.append(methods.toString().replaceAll("\\n\\n$", "\n"));
        b.append("}\n");
        return b.toString();
    }

    private void commands() {
        for (ApiSpec.Endpoint e : s.endpoints) {
            for (ApiSpec.Mapping m : e.mappings) {
                if (m.model.isEmpty() || !m.receives() || !recordOf.containsKey(e.name) || e.hasBody()) {
                    continue;
                }
                String cls = s.name + Inflector.studly(saveMethod(e, m));
                String sig = s.configKey().replace('_', '-') + ":" + Inflector.kebab(saveMethod(e, m));
                StringBuilder args = new StringBuilder();
                List<String> call = new ArrayList<>();
                for (String pp : e.pathParams()) {
                    args.append(" {").append(Inflector.snake(pp)).append("}");
                    call.add("$this->argument('" + Inflector.snake(pp) + "')");
                }
                call.add("$query");
                String text = "<?php\n\nnamespace App\\Console\\Commands;\n\n"
                        + "use " + s.namespace() + "\\" + s.exceptionClass() + ";\n"
                        + "use " + s.namespace() + "\\" + s.syncClass() + ";\n"
                        + "use Illuminate\\Console\\Command;\n\n"
                        + "class " + cls + " extends Command\n{\n"
                        + "    protected $signature = '" + sig + args + " {--query=* : name=value pairs sent to the API}';\n\n"
                        + "    protected $description = 'Saves " + (e.returnsList() ? "the records" : "the record") + " of the " + s.name + " API ("
                        + e.method + " " + e.path + ") as " + m.model + " rows';\n\n"
                        + "    public function handle(" + s.syncClass() + " $sync): int\n    {\n"
                        + "        $query = [];\n        foreach ((array) $this->option('query') as $pair) {\n"
                        + "            [$name, $value] = array_pad(explode('=', (string) $pair, 2), 2, '');\n"
                        + "            $query[$name] = $value;\n        }\n"
                        + "        try {\n            $result = $sync->" + saveMethod(e, m) + "(" + String.join(", ", call) + ");\n"
                        + "        } catch (" + s.exceptionClass() + " $e) {\n            $this->error($e->getMessage());\n\n"
                        + "            return self::FAILURE;\n        }\n"
                        + "        $this->info(" + (e.returnsList() ? "$result . ' " + m.model + " rows saved.'" : "'The " + m.model + " row was saved.'")
                        + ");\n\n        return self::SUCCESS;\n    }\n}\n";
                put("app/Console/Commands/" + cls + ".php", text, "php artisan " + sig + " (by hand or on a schedule)");
                notes.add("To save on a schedule, add $schedule->command('" + sig + "')->hourly(); to "
                        + (p.slim ? "routes/console.php (Schedule::command(...))" : "app/Console/Kernel.php") + ".");
            }
        }
    }

    // ---------------------------------------------------------------- pages

    /** Names the pages use: route names (billing-api.list-invoices) and view names. */
    String route(String name) {
        return s.slug() + "." + name;
    }

    String view(ApiSpec.Endpoint e) {
        return s.slug() + "." + e.slug();
    }

    /** Methods of the controller for an endpoint. */
    private String controller() {
        Set<String> uses = new LinkedHashSet<>();
        uses.add("Illuminate\\Http\\Request");
        uses.add(s.namespace() + "\\" + s.exceptionClass());
        uses.add(s.namespace() + "\\" + s.clientClass());
        StringBuilder m = new StringBuilder();
        m.append("    public function index()\n    {\n        return view('").append(s.slug()).append(".index');\n    }\n\n");
        boolean needSync = false;
        for (ApiSpec.Endpoint e : s.endpoints) {
            List<String> path = e.pathParams();
            String pl = payloadOf.get(e.name);
            if (!e.hasBody()) {
                // a page with the parameters; the API is called when the form is sent (or at once when there is nothing to fill)
                m.append("    public function ").append(e.name).append("(Request $request)\n    {\n");
                m.append("        $result = null;\n        $error = null;\n");
                boolean inputs = !path.isEmpty() || !e.queryParams().isEmpty();
                // the API is called when the form is sent, or at once when the page has nothing to fill in
                String when = !e.method.equals("GET") ? "$request->isMethod('post')" : inputs ? "$request->has('run')" : "";
                String in = when.isEmpty() ? "        " : "            ";
                if (!when.isEmpty()) {
                    m.append("        if (").append(when).append(") {\n");
                }
                if (!path.isEmpty()) {
                    m.append(in).append("$request->validate([");
                    List<String> r = new ArrayList<>();
                    for (String pp : path) {
                        r.add("'" + pp + "' => ['required']");
                    }
                    m.append(String.join(", ", r)).append("]);\n");
                }
                m.append(in).append("try {\n").append(in).append("    $result = $this->plain($this->client->").append(e.name).append("(")
                        .append(controllerArgs(e, "$request")).append("));\n");
                m.append(in).append("} catch (").append(s.exceptionClass()).append(" $e) {\n").append(in).append("    $error = $e->getMessage();\n")
                        .append(in).append("}\n");
                m.append(when.isEmpty() ? "\n" : "        }\n\n");
                m.append("        return view('").append(view(e)).append("', ['result' => $result, 'error' => $error]);\n    }\n\n");
            } else {
                m.append("    public function ").append(e.name).append("Form(Request $request)\n    {\n        $data = [];\n");
                for (ApiSpec.Mapping mp : e.mappings) {
                    if (!mp.model.isEmpty() && mp.sends() && pl != null) {
                        uses.add("App\\Models\\" + mp.model);
                        String q = Inflector.snake(mp.model);
                        m.append("        if ($request->filled('").append(q).append("')) {\n            $data = ").append(pl).append("::from").append(mp.model)
                                .append("(").append(mp.model).append("::findOrFail($request->input('").append(q).append("')))->toArray();\n        }\n");
                    }
                }
                m.append("\n        return view('").append(view(e)).append("', ['data' => $data, 'result' => session('api_result')]);\n    }\n\n");
                String req = e.studly() + "Request";
                uses.add("App\\Http\\Requests\\" + s.name + "Api\\" + req);
                if (pl != null) {
                    uses.add(s.namespace() + "\\Data\\" + pl);
                }
                m.append("    public function ").append(e.name).append("(").append(req).append(" $request)\n    {\n");
                m.append("        try {\n            $result = $this->client->").append(e.name).append("(").append(controllerArgs(e, "$request")).append(");\n");
                m.append("        } catch (").append(s.exceptionClass()).append(" $e) {\n");
                m.append("            return back()->withInput()->withErrors(array_merge(['api' => $e->getMessage()], array_map(fn ($messages) => "
                        + "implode(' ', (array) $messages), $e->errors())));\n        }\n\n");
                m.append("        return redirect()->route('").append(route(e.slug())).append("')\n            ->with('").append(flash())
                        .append("', 'The ").append(s.name).append(" API accepted the data.')\n            ->with('api_result', $this->plain($result));\n    }\n\n");
                for (ApiSpec.Mapping mp : e.mappings) {
                    if (mp.model.isEmpty() || !mp.sends() || pl == null) {
                        continue;
                    }
                    String var = "$" + Inflector.camel(Inflector.snake(mp.model));
                    m.append("    /** Sends a ").append(mp.model).append(" record (for a button of a list or a page of the record). */\n");
                    m.append("    public function ").append(e.name).append("From").append(mp.model).append("($id)\n    {\n");
                    m.append("        ").append(var).append(" = ").append(mp.model).append("::findOrFail($id);\n");
                    m.append("        try {\n            $result = $this->client->").append(e.name).append("(");
                    List<String> a = new ArrayList<>();
                    for (String pp : path) {
                        a.add(var + "->" + mapped(mp, pp, pp));
                    }
                    a.add(pl + "::from" + mp.model + "(" + var + ")");
                    m.append(String.join(", ", a)).append(");\n");
                    m.append("        } catch (").append(s.exceptionClass()).append(" $e) {\n            if (request()->expectsJson()) {\n");
                    m.append("                return response()->json(['message' => $e->getMessage()], $e->status && $e->status >= 400 ? $e->status : 502);\n");
                    m.append("            }\n\n            return back()->withErrors(['api' => $e->getMessage()]);\n        }\n");
                    m.append("        if (request()->expectsJson()) {\n            return response()->json(['message' => 'Sent to the ").append(s.name)
                            .append(" API.', 'result' => $this->plain($result)]);\n        }\n\n");
                    m.append("        return back()->with('").append(flash()).append("', 'The ").append(mp.model).append(" record was sent to the ")
                            .append(s.name).append(" API.');\n    }\n\n");
                }
            }
            for (ApiSpec.Mapping mp : e.mappings) {
                if (mp.model.isEmpty() || !mp.receives() || !recordOf.containsKey(e.name) || e.hasBody()) {
                    continue;
                }
                needSync = true;
                m.append("    /** Saves what ").append(e.method).append(" ").append(e.path).append(" gives as ").append(mp.model).append(" rows. */\n");
                m.append("    public function ").append(e.name).append("SaveTo").append(Inflector.studly(Inflector.plural(Inflector.snake(mp.model))))
                        .append("(Request $request, ").append(s.syncClass()).append(" $sync)\n    {\n");
                m.append("        try {\n            $result = $sync->").append(saveMethod(e, mp)).append("(").append(controllerArgs(e, "$request")).append(");\n");
                m.append("        } catch (").append(s.exceptionClass()).append(" $e) {\n            return back()->withInput()->withErrors(['api' => $e->getMessage()]);\n        }\n\n");
                m.append("        return back()->withInput()->with('").append(flash()).append("', ").append(e.returnsList()
                        ? "$result . ' " + mp.model + " rows saved.'" : "'The " + mp.model + " row was saved.'").append(");\n    }\n\n");
            }
        }
        if (needSync) {
            uses.add(s.namespace() + "\\" + s.syncClass());
        }
        m.append("    /** Data classes as arrays, for the pages. */\n    protected function plain($result)\n    {\n");
        m.append("        if (is_object($result) && method_exists($result, 'toArray')) {\n            return $result->toArray();\n        }\n");
        m.append("        if (is_array($result)) {\n            return array_map(fn ($row) => is_object($row) && method_exists($row, 'toArray') ? "
                + "$row->toArray() : $row, $result);\n        }\n\n        return $result;\n    }\n");
        StringBuilder b = new StringBuilder("<?php\n\nnamespace App\\Http\\Controllers;\n\n");
        List<String> sorted = new ArrayList<>(uses);
        sorted.sort(String::compareTo);
        for (String u : sorted) {
            b.append("use ").append(u).append(";\n");
        }
        b.append("\n/**\n * Pages that call the ").append(s.name).append(" API.\n */\n");
        b.append("class ").append(s.controllerClass()).append(" extends Controller\n{\n    protected ").append(s.clientClass()).append(" $client;\n\n");
        b.append("    public function __construct(").append(s.clientClass()).append(" $client)\n    {\n        $this->client = $client;\n    }\n\n");
        b.append(m).append("}\n");
        return b.toString();
    }

    /** The model column a mapping gives to an API field (for a path parameter), else the field name. */
    private static String mapped(ApiSpec.Mapping m, String field, String fallback) {
        String c = m.fields.get(field);
        return c == null || c.isBlank() ? fallback : c;
    }

    /** The client call's arguments from a request: path params, the payload, the query. */
    private String controllerArgs(ApiSpec.Endpoint e, String req) {
        List<String> a = new ArrayList<>();
        for (String pp : e.pathParams()) {
            a.add(req + "->input('" + pp + "')");
        }
        if (e.hasBody()) {
            String pl = payloadOf.get(e.name);
            a.add(pl != null ? pl + "::fromArray(" + req + "->validated())" : req + "->validated()");
        }
        List<String> q = e.queryParams();
        a.add(q.isEmpty() ? "[]" : "array_filter(" + req + "->only([" + String.join(", ", q.stream().map(JsonShape::phpString)
                .toArray(String[]::new)) + "]), fn ($value) => $value !== null && $value !== '')");
        return String.join(", ", a);
    }

    /** The validation rules of a request sample (dot paths), with the path parameters. */
    Map<String, List<String>> rules(ApiSpec.Endpoint e) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (String pp : e.pathParams()) {
            out.put(pp, new ArrayList<>(List.of("required")));
        }
        JsonShape.Node req = e.request();
        if (req != null && req.isObject()) {
            rules(req, "", true, out);
        }
        return out;
    }

    private void rules(JsonShape.Node n, String prefix, boolean parentRequired, Map<String, List<String>> out) {
        for (Map.Entry<String, JsonShape.Node> f : n.fields.entrySet()) {
            String path = prefix.isEmpty() ? f.getKey() : prefix + "." + f.getKey();
            JsonShape.Node v = f.getValue();
            boolean required = s.requiredFromSample && parentRequired && !v.nullable && !v.optional && !v.type.equals("unknown");
            List<String> r = new ArrayList<>();
            r.add(required ? "required" : "nullable");
            if (v.isObject()) {
                r.add("array");
                out.put(path, r);
                rules(v, path, required, out);
            } else if (v.isArray()) {
                r.add("array");
                out.put(path, r);
                if (v.item != null && v.item.isObject()) {
                    rules(v.item, path + ".*", true, out);
                } else if (v.item != null) {
                    List<String> ir = new ArrayList<>();
                    ir.add("nullable");
                    ir.addAll(typeRules(v.item));
                    out.put(path + ".*", ir);
                }
            } else {
                r.addAll(typeRules(v));
                out.put(path, r);
            }
        }
    }

    static List<String> typeRules(JsonShape.Node v) {
        List<String> r = new ArrayList<>();
        switch (v.type) {
            case "integer":
                r.add("integer");
                break;
            case "number":
                r.add("numeric");
                break;
            case "boolean":
                r.add("boolean");
                break;
            case "string":
                r.add("string");
                switch (v.format) {
                    case "email":
                        r.add("email");
                        break;
                    case "url":
                        r.add("url");
                        break;
                    case "date":
                    case "datetime":
                        r.add("date");
                        break;
                    case "uuid":
                        r.add("uuid");
                        break;
                    default:
                        if (v.maxLength <= 255) {
                            r.add("max:255");
                        }
                }
                break;
            default:
        }
        return r;
    }

    private void requests() {
        for (ApiSpec.Endpoint e : s.endpoints) {
            if (!e.hasBody()) {
                continue;
            }
            StringBuilder b = new StringBuilder("<?php\n\nnamespace App\\Http\\Requests\\" + s.name + "Api;\n\nuse Illuminate\\Foundation\\Http\\FormRequest;\n\n");
            b.append("class ").append(e.studly()).append("Request extends FormRequest\n{\n");
            b.append("    public function authorize(): bool\n    {\n        return true;\n    }\n\n");
            b.append("    public function rules(): array\n    {\n        return [\n");
            for (Map.Entry<String, List<String>> r : rules(e).entrySet()) {
                b.append("            ").append(JsonShape.phpString(r.getKey())).append(" => [");
                List<String> q = new ArrayList<>();
                for (String x : r.getValue()) {
                    q.add(JsonShape.phpString(x));
                }
                b.append(String.join(", ", q)).append("],\n");
            }
            b.append("        ];\n    }\n}\n");
            put("app/Http/Requests/" + s.name + "Api/" + e.studly() + "Request.php", b.toString(), "The rules of the form, from the sample JSON");
        }
    }

    /** The routes of the pages, as one group (replaced when the wizard runs again). */
    String routeGroup() {
        String c = s.controllerClass();
        StringBuilder b = new StringBuilder();
        String mw = s.middleware == null ? "" : s.middleware.strip();
        List<String> mws = new ArrayList<>();
        for (String x : mw.split(",")) {
            if (!x.isBlank()) {
                mws.add(JsonShape.phpString(x.strip()));
            }
        }
        b.append(mws.isEmpty() ? "Route::prefix('" + s.slug() + "')" : "Route::middleware([" + String.join(", ", mws) + "])->prefix('"
                + s.slug() + "')").append("->name('").append(s.slug()).append(".')->group(function () {\n");
        b.append("    Route::get('/', [").append(c).append("::class, 'index'])->name('index');\n");
        for (ApiSpec.Endpoint e : s.endpoints) {
            if (!e.hasBody()) {
                if (e.method.equals("GET")) {
                    b.append("    Route::get('/").append(e.slug()).append("', [").append(c).append("::class, '").append(e.name).append("'])->name('")
                            .append(e.slug()).append("');\n");
                } else {
                    b.append("    Route::match(['get', 'post'], '/").append(e.slug()).append("', [").append(c).append("::class, '").append(e.name)
                            .append("'])->name('").append(e.slug()).append("');\n");
                }
            } else {
                b.append("    Route::get('/").append(e.slug()).append("', [").append(c).append("::class, '").append(e.name).append("Form'])->name('")
                        .append(e.slug()).append("');\n");
                b.append("    Route::post('/").append(e.slug()).append("', [").append(c).append("::class, '").append(e.name).append("'])->name('")
                        .append(e.slug()).append(".send');\n");
                for (ApiSpec.Mapping mp : e.mappings) {
                    if (!mp.model.isEmpty() && mp.sends() && payloadOf.containsKey(e.name)) {
                        String k = Inflector.kebab(mp.model);
                        b.append("    Route::post('/").append(e.slug()).append("/").append(k).append("/{id}', [").append(c).append("::class, '")
                                .append(e.name).append("From").append(mp.model).append("'])->name('").append(e.slug()).append(".from-").append(k)
                                .append("');\n");
                    }
                }
            }
            for (ApiSpec.Mapping mp : e.mappings) {
                if (!mp.model.isEmpty() && mp.receives() && recordOf.containsKey(e.name) && !e.hasBody()) {
                    String plural = Inflector.plural(Inflector.snake(mp.model));
                    b.append("    Route::post('/").append(e.slug()).append("/save-to-").append(plural.replace('_', '-')).append("', [").append(c)
                            .append("::class, '").append(e.name).append("SaveTo").append(Inflector.studly(plural)).append("'])->name('")
                            .append(e.slug()).append(".save-to-").append(plural.replace('_', '-')).append("');\n");
                }
            }
        }
        b.append("});\n");
        return b.toString();
    }

    private void routes() {
        String file = "routes/web.php";
        String before = raw(file);
        if (before.isEmpty()) {
            notes.add("Add the routes by hand (routes/web.php was not found):\n" + routeGroup());
            return;
        }
        String nl = before.contains("\r\n") ? "\r\n" : "\n";
        String group = routeGroup().replace("\n", nl);
        String after;
        Matcher old = Pattern.compile("(?m)^Route::(?:middleware\\([^\\n]*?\\)->)?prefix\\('" + Pattern.quote(s.slug()) + "'\\)[^\\n]*->group\\(function \\(\\) \\{")
                .matcher(before);
        if (old.find()) {
            int open = before.indexOf('{', old.end() - 1);
            int close = matching(before, open);
            int end = before.indexOf(';', close);
            end = end < 0 ? before.length() : end + 1;
            int eol = before.indexOf('\n', end);
            end = eol < 0 ? before.length() : eol + 1;
            after = before.substring(0, old.start()) + group + before.substring(end);
        } else {
            after = before.replaceAll("[\\r\\n]*$", "") + nl + nl + group;
        }
        after = CrudGenerator.withUse(after, "App\\Http\\Controllers\\" + s.controllerClass());
        if (nl.equals("\r\n")) {
            after = after.replaceAll("(?<!\\r)\\n", "\r\n");
        }
        if (!after.equals(before)) {
            changes.add(Change.edit(file, before, after, "The routes of the " + s.name + " API pages (/" + s.slug() + ")"));
        }
    }

    // ---------------------------------------------------------------- tests

    private String tests() {
        String host = s.configKey().replace('_', '-') + ".test";
        String cfg = "'services." + s.configKey() + ".base_url' => 'https://" + host + "', 'services." + s.configKey() + ".retries' => 0"
                + (s.auth.type.equals("oauth2") ? ", 'services." + s.configKey() + ".token_url' => 'https://" + host + "/oauth/token'" : "");
        // with OAuth2 the token request is answered first (patterns are tried in order)
        String token = s.auth.type.equals("oauth2") ? "'" + host + "/oauth/token' => Http::response(['access_token' => 'test-token', "
                + "'expires_in' => 3600]), " : "";
        List<String[]> cases = new ArrayList<>();
        Set<String> uses = new LinkedHashSet<>();
        uses.add(s.namespace() + "\\" + s.clientClass());
        uses.add(s.namespace() + "\\" + s.exceptionClass());
        uses.add("Illuminate\\Support\\Facades\\Http");
        for (ApiSpec.Endpoint e : s.endpoints) {
            String rec = recordOf.get(e.name);
            String pl = payloadOf.get(e.name);
            StringBuilder body = new StringBuilder();
            Object answer = e.responseSample.isBlank() ? new LinkedHashMap<>() : JsonShape.read(e.responseSample);
            body.append("Http::fake([").append(token).append("'*' => Http::response(").append(JsonShape.php(answer, "", "    ")).append(", 200)]);\n\n");
            List<String> args = new ArrayList<>();
            for (int k = 0; k < e.pathParams().size(); k++) {
                args.add("'1'");
            }
            if (e.hasBody()) {
                Object sample = e.requestSample.isBlank() ? new LinkedHashMap<>() : JsonShape.read(e.requestSample);
                String arr = JsonShape.php(sample, "", "    ");
                if (pl != null) {
                    uses.add(s.namespace() + "\\Data\\" + pl);
                    body.append("$payload = ").append(pl).append("::fromArray(").append(arr).append(");\n");
                    args.add("$payload");
                } else {
                    body.append("$payload = ").append(arr).append(";\n");
                    args.add("$payload");
                }
            }
            body.append("$result = app(").append(s.clientClass()).append("::class)->").append(e.name).append("(").append(String.join(", ", args))
                    .append(");\n\n");
            String fixed = e.path.replaceAll("\\{\\w+\\??\\}", "1");
            String check = "Http::assertSent(fn ($request) => $request->method() === '" + e.method + "' && str_contains($request->url(), "
                    + JsonShape.phpString(fixed.isEmpty() ? "/" : fixed) + ")" + (s.auth.type.equals("oauth2")
                    ? " && $request->hasHeader('Authorization', 'Bearer test-token')" : "") + ");";
            String expect;
            if (rec != null && e.returnsList()) {
                uses.add(s.namespace() + "\\Data\\" + rec);
                JsonShape.Node r = e.response();
                JsonShape.Node list = e.listPath.isEmpty() ? r : JsonShape.at(r, e.listPath);
                Object raw = JsonShape.read(e.responseSample);
                int n = countAt(raw, e.listPath);
                expect = p.pest ? "expect($result)->toHaveCount(" + n + ");\n" + (n > 0 ? "expect($result[0])->toBeInstanceOf(" + rec + "::class);\n" : "")
                        : "$this->assertCount(" + n + ", $result);\n" + (n > 0 ? "$this->assertInstanceOf(" + rec + "::class, $result[0]);\n" : "");
                if (list == null) {
                    expect = "";
                }
            } else if (rec != null) {
                uses.add(s.namespace() + "\\Data\\" + rec);
                expect = p.pest ? "expect($result)->toBeInstanceOf(" + rec + "::class);\n" : "$this->assertInstanceOf(" + rec + "::class, $result);\n";
            } else {
                expect = p.pest ? "expect($result)->toBeArray();\n" : "$this->assertIsArray($result);\n";
            }
            body.append(expect).append(check).append("\n");
            if (e.hasBody() && e.requestSample.strip().startsWith("{")) {
                Object sample = JsonShape.read(e.requestSample);
                if (sample instanceof Map && !((Map<?, ?>) sample).isEmpty()) {
                    Map.Entry<?, ?> first = ((Map<?, ?>) sample).entrySet().iterator().next();
                    if (first.getValue() != null && !(first.getValue() instanceof Map) && !(first.getValue() instanceof List)) {
                        body.append("Http::assertSent(fn ($request) => ($request->data()[").append(JsonShape.phpString(String.valueOf(first.getKey())))
                                .append("] ?? null) == ")
                                .append(JsonShape.php(first.getValue(), "", "")).append(");\n");
                    }
                }
            }
            cases.add(new String[] {e.name, body.toString()});
        }
        String first = s.endpoints.isEmpty() ? null : s.endpoints.get(0).name;
        StringBuilder b = new StringBuilder("<?php\n\n");
        List<String> sorted = new ArrayList<>(uses);
        sorted.sort(String::compareTo);
        if (p.pest) {
            for (String u : sorted) {
                b.append("use ").append(u).append(";\n");
            }
            b.append("\nbeforeEach(function () {\n    config([").append(cfg).append("]);\n});\n");
            for (String[] c : cases) {
                b.append("\nit('calls ").append(Inflector.snake(c[0]).replace('_', ' ')).append("', function () {\n").append(CrudIndent.indent(c[1], 4))
                        .append("});\n");
            }
            if (first != null) {
                b.append("\nit('turns an error answer into an exception', function () {\n");
                b.append("    Http::fake([").append(token).append("'*' => Http::response(['message' => 'Not valid'], 422)]);\n\n");
                b.append("    expect(fn () => ").append(errorCall()).append(")->toThrow(").append(s.exceptionClass()).append("::class);\n});\n");
            }
        } else {
            b.append("namespace Tests\\Feature;\n\n");
            for (String u : sorted) {
                b.append("use ").append(u).append(";\n");
            }
            b.append("use Tests\\TestCase;\n\nclass ").append(s.name).append("ApiTest extends TestCase\n{\n");
            b.append("    protected function setUp(): void\n    {\n        parent::setUp();\n        config([").append(cfg).append("]);\n    }\n");
            for (String[] c : cases) {
                b.append("\n    public function test_").append(Inflector.snake(c[0])).append("(): void\n    {\n").append(CrudIndent.indent(c[1], 8))
                        .append("    }\n");
            }
            if (first != null) {
                b.append("\n    public function test_an_error_answer_becomes_an_exception(): void\n    {\n");
                b.append("        Http::fake([").append(token).append("'*' => Http::response(['message' => 'Not valid'], 422)]);\n\n");
                b.append("        $this->expectException(").append(s.exceptionClass()).append("::class);\n        ").append(errorCall()).append(";\n    }\n");
            }
            b.append("}\n");
        }
        return b.toString();
    }

    /** A call of the first endpoint for the error test. */
    private String errorCall() {
        ApiSpec.Endpoint e = s.endpoints.get(0);
        List<String> args = new ArrayList<>();
        for (int k = 0; k < e.pathParams().size(); k++) {
            args.add("'1'");
        }
        if (e.hasBody()) {
            String pl = payloadOf.get(e.name);
            args.add(pl != null ? "new " + pl + "()" : "[]");
        }
        return "app(" + s.clientClass() + "::class)->" + e.name + "(" + String.join(", ", args) + ")";
    }

    @SuppressWarnings("unchecked")
    private static int countAt(Object raw, String path) {
        Object v = raw;
        if (path != null && !path.isEmpty()) {
            for (String part : path.split("\\.")) {
                v = v instanceof Map ? ((Map<String, Object>) v).get(part) : null;
            }
        }
        return v instanceof List ? ((List<Object>) v).size() : 0;
    }

    /** Indentation of a block of lines. */
    static final class CrudIndent {
        private CrudIndent() {
        }

        static String indent(String text, int n) {
            String pad = " ".repeat(n);
            StringBuilder b = new StringBuilder();
            for (String l : text.split("\n", -1)) {
                b.append(l.isBlank() ? "" : pad + l).append('\n');
            }
            return b.toString().replaceAll("\\n+$", "\n");
        }
    }

    static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}
