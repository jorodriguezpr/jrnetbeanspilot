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
package net.microrepair.jrnetbeanspilot.laravel.expert;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 0.17.0: who may open each page, as config/jraccess.php keeps it: the roles, the super role (opens every page), the
 * default role of a user without one, what a page without a rule does (allow, auth = logged in, deny = super only),
 * the roles that see every record of the models kept per user, and the rules: a route name or pattern (orders.*), or
 * a URL pattern starting with /, and the roles that may open it ("guest" = not logged in).
 */
public final class AccessConfig {

    public static final String FILE = "config/jraccess.php";
    public static final List<String> OPEN = List.of("login", "logout", "register", "password.*", "verification.*", "livewire.*",
            "sanctum.*", "storage.*", "ignition.*", "debugbar.*", "jrlang.*");

    public final Map<String, String> roles = new LinkedHashMap<>();
    public String superRole = "admin";
    public String defaultRole = "";
    /** allow | auth | deny */
    public String policy = "allow";
    public String column = "role";
    public boolean everywhere = true;
    public final List<String> seeAll = new ArrayList<>();
    public final List<String> open = new ArrayList<>(OPEN);
    /** pattern -> roles; insertion order is kept. */
    public final Map<String, List<String>> pages = new LinkedHashMap<>();

    /** A first set of roles for an app without config/jraccess.php. */
    public static AccessConfig defaults() {
        AccessConfig c = new AccessConfig();
        c.roles.put("admin", "Administrator");
        c.roles.put("editor", "Editor");
        c.roles.put("viewer", "Viewer");
        c.defaultRole = "viewer";
        c.pages.put("jraccess.*", new ArrayList<>());
        return c;
    }

    /** The config the file holds; null when the file is not one this can read. */
    public static AccessConfig parse(String php) {
        Object o = AppKit.phpReturn(php);
        if (!(o instanceof Map)) {
            return null;
        }
        Map<String, Object> m = AppKit.map(o);
        AccessConfig c = new AccessConfig();
        for (Map.Entry<String, Object> e : AppKit.map(m.get("roles")).entrySet()) {
            c.roles.put(e.getKey(), AppKit.str(e.getValue(), e.getKey()));
        }
        if (m.get("roles") instanceof List) {
            for (Object r : AppKit.list(m.get("roles"))) {
                c.roles.put(String.valueOf(r), String.valueOf(r));
            }
        }
        c.superRole = AppKit.str(m.get("super"), "");
        c.defaultRole = AppKit.str(m.get("default_role"), "");
        c.policy = AppKit.str(m.get("default"), "allow");
        c.column = AppKit.str(m.get("column"), "role");
        c.everywhere = !Boolean.FALSE.equals(m.get("everywhere"));
        for (Object x : AppKit.list(m.get("see_all"))) {
            c.seeAll.add(String.valueOf(x));
        }
        if (m.containsKey("open")) {
            c.open.clear();
            for (Object x : AppKit.list(m.get("open"))) {
                c.open.add(String.valueOf(x));
            }
        }
        for (Map.Entry<String, Object> e : AppKit.map(m.get("pages")).entrySet()) {
            List<String> rs = new ArrayList<>();
            for (Object x : AppKit.list(e.getValue())) {
                rs.add(String.valueOf(x));
            }
            c.pages.put(e.getKey(), rs);
        }
        return c;
    }

    /** What is wrong with it ("" when nothing). */
    public String problem() {
        if (roles.isEmpty()) {
            return "Add at least one role.";
        }
        for (String r : roles.keySet()) {
            if (!r.matches("[a-z][a-z0-9_-]{0,39}")) {
                return "A role's key must be lowercase letters, digits, - or _ (for example sales-manager): \"" + r + "\"";
            }
            if (r.equals("guest")) {
                return "\"guest\" is kept for people who are not logged in: give the role another key.";
            }
        }
        if (!superRole.isEmpty() && !roles.containsKey(superRole)) {
            return "The super role \"" + superRole + "\" is not one of the roles.";
        }
        if (!defaultRole.isEmpty() && !roles.containsKey(defaultRole)) {
            return "The default role \"" + defaultRole + "\" is not one of the roles.";
        }
        if (!List.of("allow", "auth", "deny").contains(policy)) {
            return "A page without a rule must allow, need a login (auth) or deny.";
        }
        if (!column.matches("[A-Za-z_]\\w*")) {
            return "The users' role column must be a column name.";
        }
        for (Map.Entry<String, List<String>> e : pages.entrySet()) {
            if (e.getKey().isBlank() || e.getKey().contains("'") || e.getKey().contains("\\")) {
                return "A page rule must be a route name, a pattern such as orders.* or a URL such as /reports/*: \"" + e.getKey() + "\"";
            }
            for (String r : e.getValue()) {
                if (!r.equals("guest") && !roles.containsKey(r)) {
                    return "The page " + e.getKey() + " names the role \"" + r + "\", which is not one of the roles.";
                }
            }
        }
        return "";
    }

    /** The roles of the most exact rule for the route (as Access::rule does); null when no rule matches. */
    public List<String> rule(String name, String uri) {
        String path = "/" + (uri == null ? "" : uri.replaceAll("^/+", ""));
        List<String> best = null;
        int score = -1;
        for (Map.Entry<String, List<String>> e : pages.entrySet()) {
            String pattern = e.getKey();
            String subject = pattern.startsWith("/") ? path : name;
            if (subject == null || subject.isEmpty() || !AppKit.strIs(pattern, subject)) {
                continue;
            }
            int s = pattern.contains("*") ? pattern.replace("*", "").length() : 100000 + pattern.length();
            if (s > score) {
                best = e.getValue();
                score = s;
            }
        }
        return best;
    }

    /** True when the page is always open (login, password reset ...). */
    public boolean isOpen(String name) {
        return name != null && !name.isEmpty() && open.stream().anyMatch(o -> AppKit.strIs(o, name));
    }

    /** Who opens the route, in words: "everyone", "logged-in users", "admin, editor", "admin only" ... */
    public String who(String name, String uri) {
        if (isOpen(name)) {
            return "everyone (always open)";
        }
        List<String> r = rule(name, uri);
        String sup = superRole.isEmpty() ? "" : superRole;
        if (r == null) {
            switch (policy) {
                case "auth": return "logged-in users (no rule)";
                case "deny": return sup.isEmpty() ? "nobody (no rule)" : sup + " only (no rule)";
                default: return "everyone (no rule)";
            }
        }
        List<String> all = new ArrayList<>();
        if (!sup.isEmpty()) {
            all.add(sup);
        }
        for (String x : r) {
            if (!all.contains(x)) {
                all.add(x);
            }
        }
        if (all.isEmpty()) {
            return "nobody";
        }
        return all.size() == 1 && all.get(0).equals(sup) ? sup + " only" : String.join(", ", all);
    }

    /** True when a guest may open it. */
    public boolean guestOpens(String name, String uri) {
        if (isOpen(name)) {
            return true;
        }
        List<String> r = rule(name, uri);
        return r == null ? policy.equals("allow") : r.contains("guest");
    }

    /** The file's text. */
    public String php() {
        StringBuilder b = new StringBuilder();
        b.append("<?php\n\n");
        b.append("// Who may open each page (Routes & Access, made by JR NetBeans Pilot; change it here or with the plugin).\n");
        b.append("// pages: a route name, a pattern such as orders.* or a URL such as /reports/* => the roles that may open it.\n");
        b.append("// 'guest' = not logged in. The most exact rule wins. The super role opens every page.\n");
        b.append("// A page without a rule follows 'default': allow (everyone), auth (logged-in users) or deny (the super role only).\n");
        b.append("return [\n");
        b.append("    'roles' => [\n");
        for (Map.Entry<String, String> e : roles.entrySet()) {
            b.append("        ").append(AppKit.q(e.getKey())).append(" => ").append(AppKit.q(e.getValue())).append(",\n");
        }
        b.append("    ],\n");
        b.append("    'super' => ").append(AppKit.q(superRole)).append(",\n");
        b.append("    'default_role' => ").append(AppKit.q(defaultRole)).append(",\n");
        b.append("    'default' => ").append(AppKit.q(policy)).append(",\n");
        b.append("    // the users' column with the role (several roles: separated by commas)\n");
        b.append("    'column' => ").append(AppKit.q(column)).append(",\n");
        b.append("    // check every web page (false: only the routes with the jraccess middleware)\n");
        b.append("    'everywhere' => ").append(everywhere ? "true" : "false").append(",\n");
        b.append("    // roles that see every record of the models kept per user (OwnedByUser); the super role always does\n");
        b.append("    'see_all' => ").append(list(seeAll)).append(",\n");
        b.append("    // pages that are always open\n");
        b.append("    'open' => ").append(list(open)).append(",\n");
        b.append("    'pages' => [\n");
        for (Map.Entry<String, List<String>> e : pages.entrySet()) {
            b.append("        ").append(AppKit.q(e.getKey())).append(" => ").append(list(e.getValue())).append(",\n");
        }
        b.append("    ],\n");
        b.append("];\n");
        return b.toString();
    }

    private static String list(List<String> xs) {
        List<String> q = new ArrayList<>();
        for (String x : xs) {
            q.add(AppKit.q(x));
        }
        return "[" + String.join(", ", q) + "]";
    }

    public AccessConfig copy() {
        AccessConfig c = parse(php());
        return c == null ? new AccessConfig() : c;
    }
}
