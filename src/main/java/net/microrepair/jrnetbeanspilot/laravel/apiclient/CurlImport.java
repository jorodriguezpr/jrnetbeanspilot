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

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 0.13.0: a cURL command (as API documentation, Postman or a browser's "Copy as cURL" give it) read into an
 * endpoint: method, URL, query, headers, sign-in (Bearer, Basic, an API key header) and the JSON body. Works with
 * bash quoting and with the Windows cmd form (^ and \" escapes).
 */
public final class CurlImport {

    /** What a command says. */
    public static final class Result {
        public String method = "GET";
        /** scheme://host[:port] plus the path before the endpoint's own (as far as it can be told: the whole path). */
        public String url = "";
        public String query = "";
        public String body = "";
        public final Map<String, String> headers = new LinkedHashMap<>();
        /** bearer, basic, header, query or none, and the secret it carried. */
        public String authType = "none";
        public String authKeyName = "";
        public String token = "";
        public String user = "";
        public String password = "";
    }

    private CurlImport() {
    }

    /** Reads a command; throws IllegalArgumentException when it is not a curl command with a URL. */
    public static Result parse(String command) {
        String cmd = command == null ? "" : command.strip();
        // Windows cmd: ^ continues lines and escapes; \" is a quote inside "..."
        if (cmd.contains("^\n") || cmd.contains("^\r\n") || cmd.contains("^\"")) {
            cmd = cmd.replace("^\r\n", " ").replace("^\n", " ").replace("^\"", "\u0002").replace("^", "").replace("\u0002", "\\\"");
        }
        cmd = cmd.replace("\\\r\n", " ").replace("\\\n", " ");
        List<String> a = words(cmd);
        if (a.isEmpty() || !a.get(0).toLowerCase(Locale.ROOT).replaceFirst("\\.exe$", "").endsWith("curl")) {
            throw new IllegalArgumentException("This is not a curl command (it must start with curl).");
        }
        Result r = new Result();
        String url = null;
        boolean forceGet = false;
        List<String> data = new ArrayList<>();
        for (int i = 1; i < a.size(); i++) {
            String w = a.get(i);
            String next = i + 1 < a.size() ? a.get(i + 1) : "";
            switch (w) {
                case "-X":
                case "--request":
                    r.method = next.toUpperCase(Locale.ROOT);
                    i++;
                    break;
                case "-H":
                case "--header":
                    int colon = next.indexOf(':');
                    if (colon > 0) {
                        r.headers.put(next.substring(0, colon).strip(), next.substring(colon + 1).strip());
                    }
                    i++;
                    break;
                case "-d":
                case "--data":
                case "--data-raw":
                case "--data-binary":
                case "--data-ascii":
                case "--json":
                    data.add(next);
                    if (w.equals("--json")) {
                        r.headers.putIfAbsent("Content-Type", "application/json");
                    }
                    i++;
                    break;
                case "--data-urlencode":
                    data.add(next);
                    i++;
                    break;
                case "-u":
                case "--user":
                    int c = next.indexOf(':');
                    r.authType = "basic";
                    r.user = c < 0 ? next : next.substring(0, c);
                    r.password = c < 0 ? "" : next.substring(c + 1);
                    i++;
                    break;
                case "-G":
                case "--get":
                    forceGet = true;
                    break;
                case "--url":
                    url = next;
                    i++;
                    break;
                case "-A":
                case "--user-agent":
                case "-e":
                case "--referer":
                case "-b":
                case "--cookie":
                case "-o":
                case "--output":
                case "-m":
                case "--max-time":
                case "--connect-timeout":
                case "-x":
                case "--proxy":
                case "-w":
                case "--write-out":
                case "--cacert":
                case "--cert":
                case "-F":
                case "--form":
                    i++;
                    break;
                default:
                    if (!w.startsWith("-") && url == null) {
                        url = w;
                    }
            }
        }
        if (url == null || !url.matches("(?i)https?://.+")) {
            throw new IllegalArgumentException("The curl command has no http:// or https:// URL.");
        }
        String body = String.join("&", data);
        if (forceGet) {
            r.method = "GET";
            url = url + (url.contains("?") ? "&" : "?") + body;
            body = "";
        } else if (!body.isEmpty() && r.method.equals("GET")) {
            r.method = "POST";
        }
        int q = url.indexOf('?');
        r.url = q < 0 ? url : url.substring(0, q);
        r.query = q < 0 ? "" : url.substring(q + 1).replaceFirst("#.*$", "");
        String trimmed = body.strip();
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            try {
                r.body = JsonShape.pretty(trimmed);
            } catch (IllegalArgumentException ex) {
                r.body = trimmed;
            }
        } else {
            r.body = trimmed.isEmpty() ? "" : formToJson(trimmed);
        }
        // the sign-in
        for (Map.Entry<String, String> h : new ArrayList<>(r.headers.entrySet())) {
            String k = h.getKey().toLowerCase(Locale.ROOT);
            String v = h.getValue();
            if (k.equals("authorization") && v.regionMatches(true, 0, "Bearer ", 0, 7)) {
                r.authType = "bearer";
                r.token = v.substring(7).strip();
                r.headers.remove(h.getKey());
            } else if (k.equals("authorization") && v.regionMatches(true, 0, "Basic ", 0, 6)) {
                try {
                    String up = new String(Base64.getDecoder().decode(v.substring(6).strip()), StandardCharsets.UTF_8);
                    int c = up.indexOf(':');
                    r.authType = "basic";
                    r.user = c < 0 ? up : up.substring(0, c);
                    r.password = c < 0 ? "" : up.substring(c + 1);
                    r.headers.remove(h.getKey());
                } catch (IllegalArgumentException ex) {
                    // not base64: kept as a header
                }
            } else if (k.matches("x-api-key|api-key|apikey|x-auth-token|x-access-token|x-token|ocp-apim-subscription-key")) {
                r.authType = "header";
                r.authKeyName = h.getKey();
                r.token = v;
                r.headers.remove(h.getKey());
            } else if (k.matches("content-type|accept|content-length|user-agent|host|connection|accept-encoding|cookie|origin"
                    + "|referer|sec-.*|cache-control|pragma")) {
                r.headers.remove(h.getKey());
            }
        }
        if (r.authType.equals("none")) {
            for (String key : new String[] {"api_key", "apikey", "apiKey", "key", "token", "access_token"}) {
                Map<String, String> qv = query(r.query);
                if (qv.containsKey(key)) {
                    r.authType = "query";
                    r.authKeyName = key;
                    r.token = qv.get(key);
                    StringBuilder rest = new StringBuilder();
                    for (Map.Entry<String, String> e : qv.entrySet()) {
                        if (!e.getKey().equals(key)) {
                            rest.append(rest.length() == 0 ? "" : "&").append(e.getKey()).append('=').append(e.getValue());
                        }
                    }
                    r.query = rest.toString();
                    break;
                }
            }
        }
        return r;
    }

    /** The base URL (scheme, host, port) of a full URL. */
    public static String origin(String url) {
        try {
            URI u = URI.create(url);
            return u.getScheme() + "://" + u.getRawAuthority();
        } catch (IllegalArgumentException ex) {
            return url;
        }
    }

    /** The path of a URL after a base URL ("" when the URL is not under it). */
    public static String pathAfter(String url, String base) {
        String b = base.replaceAll("/+$", "");
        if (!b.isEmpty() && url.startsWith(b)) {
            String rest = url.substring(b.length());
            return rest.isEmpty() ? "/" : rest.startsWith("/") ? rest : "/" + rest;
        }
        try {
            String p = URI.create(url).getRawPath();
            return p == null || p.isEmpty() ? "/" : p;
        } catch (IllegalArgumentException ex) {
            return "/";
        }
    }

    /** a=1&b=two -> {"a": "1", "b": "two"} (pretty). */
    static String formToJson(String form) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : query(form).entrySet()) {
            m.put(e.getKey(), e.getValue());
        }
        return JsonShape.pretty(net.microrepair.jrnetbeanspilot.laravel.Json.write(m));
    }

    static Map<String, String> query(String q) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String part : q.split("&")) {
            if (part.isEmpty()) {
                continue;
            }
            int eq = part.indexOf('=');
            String k = eq < 0 ? part : part.substring(0, eq);
            String v = eq < 0 ? "" : part.substring(eq + 1);
            try {
                out.put(java.net.URLDecoder.decode(k, StandardCharsets.UTF_8), java.net.URLDecoder.decode(v, StandardCharsets.UTF_8));
            } catch (IllegalArgumentException ex) {
                out.put(k, v);
            }
        }
        return out;
    }

    /** Shell words: '...' kept as is, "..." with \ escapes, $'...' with C escapes. */
    static List<String> words(String s) {
        List<String> out = new ArrayList<>();
        StringBuilder w = new StringBuilder();
        boolean in = false;
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) {
                if (in) {
                    out.add(w.toString());
                    w.setLength(0);
                    in = false;
                }
                i++;
            } else if (c == '\'' || c == '$' && i + 1 < s.length() && s.charAt(i + 1) == '\'') {
                boolean ansi = c == '$';
                i += ansi ? 2 : 1;
                in = true;
                while (i < s.length() && s.charAt(i) != '\'') {
                    if (ansi && s.charAt(i) == '\\' && i + 1 < s.length()) {
                        char e = s.charAt(i + 1);
                        w.append(e == 'n' ? '\n' : e == 't' ? '\t' : e);
                        i += 2;
                    } else {
                        w.append(s.charAt(i++));
                    }
                }
                i++;
            } else if (c == '"') {
                i++;
                in = true;
                while (i < s.length() && s.charAt(i) != '"') {
                    if (s.charAt(i) == '\\' && i + 1 < s.length() && "\"\\$`".indexOf(s.charAt(i + 1)) >= 0) {
                        w.append(s.charAt(i + 1));
                        i += 2;
                    } else {
                        w.append(s.charAt(i++));
                    }
                }
                i++;
            } else if (c == '\\' && i + 1 < s.length()) {
                w.append(s.charAt(i + 1));
                in = true;
                i += 2;
            } else {
                w.append(c);
                in = true;
                i++;
            }
        }
        if (in) {
            out.add(w.toString());
        }
        return out;
    }
}
