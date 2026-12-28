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

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/**
 * 0.13.0: "Try it" in the wizard: one call of an endpoint from the IDE, with the API's sign-in, so its real answer can
 * become the sample. The call goes straight from this computer to the API (nothing goes through Copilot). Certificates
 * that are not public are accepted only when the API is set to allow them.
 */
public final class ApiTry {

    /** The answer of a call. */
    public static final class Answer {
        public final int status;
        public final String body;
        public final String contentType;
        public final long ms;
        /** 0.14.0: the answer's headers. */
        public java.util.Map<String, java.util.List<String>> headers = java.util.Map.of();

        Answer(int status, String body, String contentType, long ms) {
            this.status = status;
            this.body = body;
            this.contentType = contentType;
            this.ms = ms;
        }

        public boolean json() {
            String b = body.strip();
            return contentType.toLowerCase(Locale.ROOT).contains("json") || b.startsWith("{") || b.startsWith("[");
        }
    }

    private ApiTry() {
    }

    /** The URL of a call: the base URL, the path with its parameters filled in, the query (and an API key). */
    public static String url(ApiSpec s, ApiSpec.Endpoint e, Map<String, String> pathValues) {
        String path = e.path;
        for (String pp : e.pathParams()) {
            String v = pathValues == null ? null : pathValues.get(pp);
            path = path.replaceAll("\\{" + pp + "\\??\\}", v == null ? "1" : URLEncoder.encode(v, StandardCharsets.UTF_8).replace("+", "%20"));
        }
        String base = s.baseUrl.replaceAll("/+$", "");
        StringBuilder q = new StringBuilder(e.query.replaceFirst("^\\?", ""));
        if (s.auth.type.equals("query") && !s.auth.token.isEmpty()) {
            q.append(q.length() == 0 ? "" : "&").append(URLEncoder.encode(s.auth.keyName.isBlank() ? "api_key" : s.auth.keyName,
                    StandardCharsets.UTF_8)).append('=').append(URLEncoder.encode(s.auth.token, StandardCharsets.UTF_8));
        }
        return base + (path.startsWith("/") || path.isEmpty() ? "" : "/") + path + (q.length() == 0 ? "" : "?" + q);
    }

    /** Calls the endpoint now; throws IOException when the API cannot be reached. */
    public static Answer call(ApiSpec s, ApiSpec.Endpoint e, Map<String, String> pathValues) throws IOException, InterruptedException {
        HttpClient http = client(s);
        HttpRequest.Builder r = HttpRequest.newBuilder(URI.create(url(s, e, pathValues)))
                .timeout(Duration.ofSeconds(Math.max(1, s.timeout)))
                .header("Accept", "application/json");
        for (Map.Entry<String, String> h : s.headers.entrySet()) {
            r.header(h.getKey(), h.getValue());
        }
        switch (s.auth.type) {
            case "bearer":
                r.header("Authorization", "Bearer " + s.auth.token);
                break;
            case "basic":
                r.header("Authorization", "Basic " + Base64.getEncoder().encodeToString((s.auth.user + ":" + s.auth.password)
                        .getBytes(StandardCharsets.UTF_8)));
                break;
            case "header":
                r.header(s.auth.keyName.isBlank() ? "X-API-Key" : s.auth.keyName.strip(), s.auth.token);
                break;
            case "oauth2":
                r.header("Authorization", "Bearer " + token(http, s));
                break;
            default:
        }
        String body = e.hasBody() ? (e.requestSample.isBlank() ? "{}" : e.requestSample) : null;
        if (body != null) {
            r.header("Content-Type", "application/json");
            r.method(e.method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        } else {
            r.method(e.method, HttpRequest.BodyPublishers.noBody());
        }
        long t0 = System.currentTimeMillis();
        HttpResponse<String> res = http.send(r.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        Answer a = new Answer(res.statusCode(), res.body(), res.headers().firstValue("Content-Type").orElse(""), System.currentTimeMillis() - t0);
        a.headers = res.headers().map();
        return a;
    }

    /** The OAuth2 client-credentials token. */
    private static String token(HttpClient http, ApiSpec s) throws IOException, InterruptedException {
        StringBuilder form = new StringBuilder("grant_type=client_credentials");
        form.append("&client_id=").append(URLEncoder.encode(s.auth.clientId, StandardCharsets.UTF_8));
        form.append("&client_secret=").append(URLEncoder.encode(s.auth.clientSecret, StandardCharsets.UTF_8));
        if (!s.auth.scope.isBlank()) {
            form.append("&scope=").append(URLEncoder.encode(s.auth.scope, StandardCharsets.UTF_8));
        }
        HttpRequest r = HttpRequest.newBuilder(URI.create(s.auth.tokenUrl)).timeout(Duration.ofSeconds(Math.max(1, s.timeout)))
                .header("Content-Type", "application/x-www-form-urlencoded").header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(form.toString())).build();
        HttpResponse<String> res = http.send(r, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        Object v = res.statusCode() < 300 ? JsonShape.read(res.body()) : null;
        if (v instanceof Map && ((Map<?, ?>) v).get("access_token") != null) {
            return String.valueOf(((Map<?, ?>) v).get("access_token"));
        }
        throw new IOException("The token URL answered " + res.statusCode() + " without an access_token: "
                + res.body().substring(0, Math.min(300, res.body().length())));
    }

    private static HttpClient client(ApiSpec s) throws IOException {
        HttpClient.Builder b = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(Math.max(1, Math.min(s.timeout, 20))))
                .followRedirects(HttpClient.Redirect.NORMAL);
        if (!s.proxy.isBlank()) {
            URI p = URI.create(s.proxy.contains("://") ? s.proxy.strip() : "http://" + s.proxy.strip());
            b.proxy(ProxySelector.of(new InetSocketAddress(p.getHost(), p.getPort() < 0 ? 8080 : p.getPort())));
        }
        if (s.allowSelfSigned) {
            try {
                TrustManager[] all = {new X509TrustManager() {
                    @Override
                    public void checkClientTrusted(X509Certificate[] chain, String authType) {
                    }

                    @Override
                    public void checkServerTrusted(X509Certificate[] chain, String authType) {
                    }

                    @Override
                    public X509Certificate[] getAcceptedIssuers() {
                        return new X509Certificate[0];
                    }
                }};
                SSLContext ctx = SSLContext.getInstance("TLS");
                ctx.init(null, all, new SecureRandom());
                SSLParameters params = new SSLParameters();
                params.setEndpointIdentificationAlgorithm(null);
                b.sslContext(ctx).sslParameters(params);
            } catch (java.security.GeneralSecurityException ex) {
                throw new IOException("The certificate setting could not be made: " + ex.getMessage(), ex);
            }
        }
        return b.build();
    }
}
