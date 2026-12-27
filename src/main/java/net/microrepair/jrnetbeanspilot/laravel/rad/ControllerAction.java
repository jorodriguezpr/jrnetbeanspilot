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
package net.microrepair.jrnetbeanspilot.laravel.rad;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.12.0: what a controller method does, read from its code (no AI): the request values it reads, the role and
 * permission checks, the database work (in the method and in the methods of the same class it calls, two levels),
 * the views it renders and what it answers (JSON, a file, a view, a redirect, DataTables data).
 */
public final class ControllerAction {

    /** One thing the method does, with its line in the controller file. */
    public static final class Fact {
        /** input, check, db, view, answer, call */
        public final String kind;
        public final String text;
        public final String file;
        public final int line;

        Fact(String kind, String text, String file, int line) {
            this.kind = kind;
            this.text = text;
            this.file = file;
            this.line = line;
        }
    }

    public final String file;
    public final String controller;
    public final String method;
    /** The method's line; 0 when the controller or the method was not found. */
    public final int line;
    public final List<Fact> facts = new ArrayList<>();
    public final List<QueryScanner.Use> uses = new ArrayList<>();
    public final List<String> views = new ArrayList<>();

    private ControllerAction(String file, String controller, String method, int line) {
        this.file = file;
        this.controller = controller;
        this.method = method;
        this.line = line;
    }

    private static final Pattern INPUT = Pattern.compile("\\$request\\s*->\\s*(?:input|get|query|post|string|integer|boolean"
            + "|date|file|has|filled|boolean)\\(\\s*['\"]([\\w.\\-\\[\\]]+)['\"]|\\$request\\s*->\\s*(?!input\\b|get\\b|query\\b|"
            + "post\\b|all\\b|has\\b|file\\b|user\\b|only\\b|except\\b|validate\\b|ajax\\b|method\\b|isMethod\\b|route\\b|ip\\b|"
            + "header\\b|session\\b|merge\\b|filled\\b|wantsJson\\b|expectsJson\\b|string\\b|integer\\b|boolean\\b|date\\b|"
            + "hasFile\\b|url\\b|path\\b|fullUrl\\b|is\\b|cookie\\b|server\\b|bearerToken\\b|keys\\b|collect\\b|safe\\b|"
            + "validated\\b|query\\b|missing\\b)(\\w+)\\b(?!\\s*\\()|(?<![\\w$>])request\\(\\s*['\"]([\\w.\\-]+)['\"]"
            + "|\\$request\\s*->\\s*hasFile\\(\\s*['\"]([\\w.\\-]+)['\"]");
    private static final Pattern VALIDATE = Pattern.compile("(?:->|::)\\s*(?:validate|make)\\s*\\(");
    private static final Pattern CHECK = Pattern.compile("(?:->\\s*)(hasRole|hasAnyRole|hasAllRoles|hasPermissionTo|can|cannot|"
            + "isAdmin)\\s*\\(([^)]*)\\)|\\$this\\s*->\\s*(authorize)\\s*\\(([^)]*)\\)|Gate\\s*::\\s*(allows|denies|authorize)\\s*"
            + "\\(([^)]*)\\)|\\b(abort_unless|abort_if)\\s*\\(|\\babort\\s*\\(\\s*(403|401)");
    private static final Pattern VIEW = Pattern.compile("(?<![\\w$>])view\\s*\\(\\s*['\"]([\\w.:-]+)['\"]|View\\s*::\\s*make\\s*\\("
            + "\\s*['\"]([\\w.:-]+)['\"]|->\\s*view\\s*\\(\\s*['\"]([\\w.:-]+)['\"]|->\\s*loadView\\s*\\(\\s*['\"]([\\w.:-]+)['\"]");
    private static final Pattern ANSWER = Pattern.compile("(response\\s*\\(\\s*\\)\\s*->\\s*json|Response\\s*::\\s*json|->\\s*json\\s*\\()"
            + "|(->\\s*download\\s*\\(|Storage\\s*::\\s*(?:disk\\([^)]*\\)\\s*->\\s*)?download\\s*\\(|response\\s*\\(\\s*\\)\\s*->\\s*"
            + "(?:download|file|streamDownload)\\s*\\()|((?<![\\w$>])redirect\\s*\\(|Redirect\\s*::|(?<![\\w$>])back\\s*\\(\\s*\\))"
            + "|((?:DataTables|Datatables)\\s*::\\s*(?:of|eloquent|query|collection)|datatables\\s*\\(\\s*\\)\\s*->\\s*(?:of|eloquent))"
            + "|(echo\\s+json_encode|return\\s+json_encode)");
    private static final Pattern THIS_CALL = Pattern.compile("\\$this\\s*->\\s*(\\w+)\\s*\\(|(?:self|static)\\s*::\\s*(\\w+)\\s*\\(");

    /** Reads {@code method} of the controller (short name, full name when known). */
    public static ControllerAction of(RadProject p, String controller, String controllerClass, String method) {
        String file = p.classFile(controllerClass, controller);
        if (file.isEmpty()) {
            return new ControllerAction("", controller, method, 0);
        }
        String php = p.text(file);
        List<PhpSource.Method> methods = PhpSource.methods(php);
        PhpSource.Method m = PhpSource.method(methods, method);
        if (m == null) {
            return new ControllerAction(file, controller, method, 0);
        }
        ControllerAction a = new ControllerAction(file, controller, method, m.line);
        String code = PhpSource.code(php);
        Set<String> done = new LinkedHashSet<>();
        a.read(p, file, php, code, methods, m, 0, done);
        return a;
    }

    private void read(RadProject p, String file, String php, String code, List<PhpSource.Method> methods, PhpSource.Method m,
            int depth, Set<String> done) {
        if (!done.add(m.name.toLowerCase()) || depth > 2) {
            return;
        }
        String via = depth == 0 ? "" : " (in " + m.name + "())";
        int from = m.bodyStart;
        int to = m.bodyEnd;
        String body = code.substring(from, to);
        if (depth == 0) {
            Set<String> inputs = new LinkedHashSet<>();
            Matcher in = INPUT.matcher(body);
            while (in.find()) {
                for (int g = 1; g <= 4; g++) {
                    if (in.group(g) != null) {
                        inputs.add(in.group(g));
                    }
                }
            }
            Matcher v = VALIDATE.matcher(body);
            while (v.find()) {
                List<String> args = PhpSource.args(body, v.end() - 1);
                for (String arg : args) {
                    List<String[]> rules = PhpSource.arrayEntries(arg);
                    if (rules != null && !rules.isEmpty() && !rules.get(0)[0].isEmpty()) {
                        for (String[] r : rules) {
                            String k = PhpSource.literal(r[0]);
                            if (k != null) {
                                inputs.add(k);
                            }
                        }
                        break;
                    }
                }
            }
            if (!inputs.isEmpty()) {
                facts.add(new Fact("input", "Reads from the request: " + String.join(", ", inputs), file, m.line));
            }
        }
        Matcher c = CHECK.matcher(body);
        while (c.find()) {
            String what;
            if (c.group(1) != null) {
                what = c.group(1) + "(" + c.group(2).strip() + ")";
            } else if (c.group(3) != null) {
                what = "authorize(" + c.group(4).strip() + ")";
            } else if (c.group(5) != null) {
                what = "Gate::" + c.group(5) + "(" + c.group(6).strip() + ")";
            } else if (c.group(7) != null) {
                int open = from + c.end() - 1;
                List<String> args = PhpSource.args(code, open);
                what = c.group(7) + "(" + (args.isEmpty() ? "" : args.get(0)) + ")";
            } else {
                what = "abort(" + c.group(8) + ")";
            }
            facts.add(new Fact("check", "Checks " + what + via, file, PhpSource.lineOf(php, from + c.start())));
        }
        for (QueryScanner.Use u : QueryScanner.scan(file, php, p.models(), from, to)) {
            uses.add(u);
            StringBuilder t = new StringBuilder();
            t.append(cap(u.access())).append(" ");
            List<String> names = u.knownTables();
            t.append(names.isEmpty() ? "a table named at run time" : String.join(", ", names));
            t.append(u.connection == null ? " (connection chosen at run time)" : u.connection.isEmpty() ? "" : " (connection '"
                    + u.connection + "')");
            Set<String> written = new LinkedHashSet<>();
            for (QueryScanner.Col col : u.columns) {
                if (col.how.equals("set") || col.how.equals("insert")) {
                    written.add(col.name);
                }
            }
            if (!written.isEmpty()) {
                t.append(": ").append(String.join(", ", written));
            }
            t.append(" [").append(u.kind).append("]").append(via);
            facts.add(new Fact("db", t.toString(), file, u.line));
        }
        Matcher vw = VIEW.matcher(body);
        while (vw.find()) {
            String view = vw.group(1) != null ? vw.group(1) : vw.group(2) != null ? vw.group(2) : vw.group(3) != null
                    ? vw.group(3) : vw.group(4);
            if (!views.contains(view)) {
                views.add(view);
            }
            facts.add(new Fact("view", "Renders the view " + view + via, file, PhpSource.lineOf(php, from + vw.start())));
        }
        if (depth == 0) {
            Matcher an = ANSWER.matcher(body);
            Set<String> answers = new LinkedHashSet<>();
            while (an.find()) {
                String what = an.group(1) != null || an.group(5) != null ? "JSON" : an.group(2) != null ? "a file download"
                        : an.group(3) != null ? "a redirect" : "data for a DataTables grid";
                if (answers.add(what)) {
                    facts.add(new Fact("answer", "Answers with " + what, file, PhpSource.lineOf(php, from + an.start())));
                }
            }
        }
        Matcher tc = THIS_CALL.matcher(body);
        Set<String> called = new LinkedHashSet<>();
        while (tc.find()) {
            String name = tc.group(1) != null ? tc.group(1) : tc.group(2);
            PhpSource.Method target = PhpSource.method(methods, name);
            if (target != null && !target.name.equalsIgnoreCase(m.name) && called.add(name)) {
                if (depth == 0) {
                    facts.add(new Fact("call", "Calls " + target.name + "()", file, target.line));
                }
                read(p, file, php, code, methods, target, depth + 1, done);
            }
        }
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1) + "s";
    }
}
