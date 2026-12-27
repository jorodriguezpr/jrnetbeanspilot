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
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.laravel.expert.CrudGenerator;
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.expert.Ui;

/**
 * 0.13.0: the Blade pages of an API, in the project's layout and CSS (Tailwind, Bootstrap or plain): a list of the
 * endpoints; for each GET endpoint a form with its parameters and the answer (a table for a list, the fields of a
 * record) with "Save to ..." buttons for linked models; for each endpoint that sends data a form made from the
 * request sample (objects as fieldsets, lists as rows with "Add a row"), the API's errors at the fields, and the
 * answer.
 */
final class ApiViewWriter {

    private final LaravelProfile p;
    private final ApiSpec s;
    private final ApiClientGenerator g;
    private final Ui ui;
    private boolean repeaters;

    ApiViewWriter(LaravelProfile p, ApiSpec s, ApiClientGenerator g) {
        this.p = p;
        this.s = s;
        this.g = g;
        this.ui = Ui.of(p.css);
    }

    private String dir() {
        return "resources/views/" + s.slug() + "/";
    }

    void write() {
        if (p.layout.equals("none") && !p.exists("resources/views/layouts/app.blade.php")) {
            List<String> n = new ArrayList<>();
            g.put("resources/views/layouts/app.blade.php", CrudGenerator.layoutChange(p, n).after, "A simple layout for the pages");
            g.notes.addAll(n);
        }
        g.put(dir() + "index.blade.php", CrudGenerator.wrapPage(p, s.name + " API", index()), "The list of the API's pages");
        g.put(dir() + "_value.blade.php", valuePartial(), "Shows any value of an answer (records, lists, nested fields)");
        for (ApiSpec.Endpoint e : s.endpoints) {
            repeaters = false;
            String body = e.hasBody() ? sendPage(e) : getPage(e);
            g.put(dir() + e.slug() + ".blade.php", CrudGenerator.wrapPage(p, title(e), body), "The page of " + e.method + " " + e.path);
        }
    }

    static String title(ApiSpec.Endpoint e) {
        return Inflector.label(Inflector.snake(e.name));
    }

    private static String esc(String t) {
        return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private String errorBox() {
        return p.css.equals("bootstrap") ? "alert alert-danger" : p.css.equals("tailwind")
                ? "rounded-md border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800" : "";
    }

    private String badge() {
        return p.css.equals("bootstrap") ? "badge text-bg-secondary me-2" : p.css.equals("tailwind")
                ? "mr-2 rounded bg-gray-100 px-2 py-0.5 font-mono text-xs text-gray-700" : "";
    }

    private String flashBlock() {
        if (!p.flashInLayout.isEmpty()) {
            return "";
        }
        return "@if (session('success'))\n    <div" + Ui.cls(ui.alert) + ">{{ session('success') }}</div>\n@endif\n";
    }

    private String header(String title, boolean back) {
        return "<div" + Ui.cls(ui.header) + ">\n    <h1" + Ui.cls(ui.h1) + ">" + esc(title) + "</h1>\n"
                + (back ? "    <a href=\"{{ route('" + g.route("index") + "') }}\"" + Ui.cls(ui.secondary) + ">All " + esc(s.name) + " API pages</a>\n" : "")
                + "</div>\n";
    }

    private String index() {
        StringBuilder b = new StringBuilder();
        b.append("<div").append(Ui.cls(ui.page)).append(">\n");
        b.append(indent(header(s.name + " API", false), 4));
        b.append("    <p").append(Ui.cls(ui.muted)).append(">{{ config('services.").append(s.configKey()).append(".base_url') }}</p>\n");
        b.append("    <div").append(Ui.cls(ui.tableWrap)).append(">\n        <table").append(Ui.cls(ui.table)).append(">\n");
        b.append("            <thead>\n                <tr>\n                    <th").append(Ui.cls(ui.th)).append(">Page</th>\n                    <th")
                .append(Ui.cls(ui.th)).append(">Call</th>\n                </tr>\n            </thead>\n            <tbody>\n");
        for (ApiSpec.Endpoint e : s.endpoints) {
            b.append("                <tr>\n                    <td").append(Ui.cls(ui.td)).append("><a href=\"{{ route('").append(g.route(e.slug()))
                    .append("') }}\"").append(Ui.cls(ui.link)).append(">").append(esc(title(e))).append("</a></td>\n");
            b.append("                    <td").append(Ui.cls(ui.td)).append("><span").append(Ui.cls(badge())).append(">").append(e.method)
                    .append("</span>").append(esc(e.path.isEmpty() ? "/" : e.path)).append("</td>\n                </tr>\n");
        }
        b.append("            </tbody>\n        </table>\n    </div>\n</div>\n");
        return b.toString();
    }

    private static String indent(String text, int n) {
        return ApiClientGenerator.CrudIndent.indent(text, n);
    }

    // ---------------------------------------------------------------- a GET page

    private String getPage(ApiSpec.Endpoint e) {
        StringBuilder b = new StringBuilder();
        b.append("<div").append(Ui.cls(ui.page)).append(">\n");
        b.append(indent(header(title(e), true), 4));
        b.append("    <p").append(Ui.cls(ui.muted)).append("><span").append(Ui.cls(badge())).append(">").append(e.method).append("</span>")
                .append(esc(e.path.isEmpty() ? "/" : e.path)).append("</p>\n");
        b.append(indent(flashBlock(), 4));
        b.append("    @error('api')\n        <div").append(Ui.cls(errorBox())).append(">{{ $message }}</div>\n    @enderror\n");
        List<String> inputs = new ArrayList<>(e.pathParams());
        Map<String, String> sample = e.queryValues();
        for (String q : e.queryParams()) {
            if (!inputs.contains(q)) {
                inputs.add(q);
            }
        }
        boolean post = !e.method.equals("GET");
        if (!inputs.isEmpty() || post) {
            b.append("    <form method=\"").append(post ? "POST" : "GET").append("\" action=\"{{ route('").append(g.route(e.slug())).append("') }}\"")
                    .append(Ui.cls(ui.card)).append(">\n");
            b.append(post ? "        @csrf\n" : "        <input type=\"hidden\" name=\"run\" value=\"1\">\n");
            for (String in : inputs) {
                boolean req = e.pathParams().contains(in);
                String id = "q-" + in.replaceAll("[^\\w-]", "-");
                b.append("        <div").append(Ui.cls(ui.field)).append(">\n");
                b.append("            <label for=\"").append(id).append("\"").append(Ui.cls(ui.label)).append(">")
                        .append(esc(Inflector.label(Inflector.snake(in)))).append(req ? " *" : "").append("</label>\n");
                b.append("            <input id=\"").append(id).append("\" type=\"text\" name=\"").append(in).append("\" value=\"{{ request('").append(in)
                        .append("'") .append(sample.containsKey(in) && !sample.get(in).isEmpty() && !req ? ", " + JsonShape.phpString(sample.get(in)) : "")
                        .append(") }}\"").append(req ? " required" : "").append(ui.inputClass(ui.input, in)).append(">\n");
                b.append("            @error('").append(in).append("')\n                <p").append(Ui.cls(ui.error)).append(">{{ $message }}</p>\n")
                        .append("            @enderror\n        </div>\n");
            }
            b.append("        <div").append(Ui.cls(ui.buttons)).append(">\n            <button type=\"submit\"").append(Ui.cls(e.method.equals("DELETE") ? primaryOrDanger() : ui.primary)).append(">").append(post ? "Send " + e.method : "Call the API")
                    .append("</button>\n        </div>\n    </form>\n");
        }
        b.append("    @if ($error)\n        <div").append(Ui.cls(errorBox())).append(">{{ $error }}</div>\n    @endif\n");
        b.append("    @if ($result !== null)\n");
        String rec = g.recordOf.get(e.name);
        if (rec != null && e.returnsList()) {
            List<JsonShape.Field> cols = new ArrayList<>();
            for (JsonShape.Field f : JsonShape.leaves(e.record(), 1)) {
                if (!f.path.contains("*") && f.node.isScalar() && cols.size() < 8) {
                    cols.add(f);
                }
            }
            b.append("        <p").append(Ui.cls(ui.muted)).append(">{{ count($result) }} records</p>\n");
            b.append("        <div").append(Ui.cls(ui.tableWrap)).append(">\n            <table").append(Ui.cls(ui.table)).append(">\n");
            b.append("                <thead>\n                    <tr>\n");
            for (JsonShape.Field f : cols) {
                b.append("                        <th").append(Ui.cls(ui.th)).append(">").append(esc(Inflector.label(Inflector.snake(f.path.replace('.', '_')))))
                        .append("</th>\n");
            }
            b.append("                    </tr>\n                </thead>\n                <tbody>\n");
            b.append("                    @forelse ($result as $row)\n                        <tr>\n");
            for (JsonShape.Field f : cols) {
                String v = "data_get($row, " + JsonShape.phpString(f.path) + ")";
                b.append("                            <td").append(Ui.cls(ui.td)).append(">").append(f.node.type.equals("boolean")
                        ? "{{ " + v + " ? 'Yes' : 'No' }}" : "{{ " + v + " }}").append("</td>\n");
            }
            b.append("                        </tr>\n                    @empty\n                        <tr>\n                            <td colspan=\"")
                    .append(Math.max(1, cols.size())).append("\"").append(Ui.cls(ui.td)).append(">No records.</td>\n                        </tr>\n")
                    .append("                    @endforelse\n                </tbody>\n            </table>\n        </div>\n");
        } else {
            b.append("        <div").append(Ui.cls(ui.card)).append(">\n            @include('").append(s.slug()).append("._value', ['value' => $result])\n")
                    .append("        </div>\n");
        }
        for (ApiSpec.Mapping m : e.mappings) {
            if (m.model.isEmpty() || !m.receives() || rec == null) {
                continue;
            }
            String plural = Inflector.plural(Inflector.snake(m.model));
            b.append("        <form method=\"POST\" action=\"{{ route('").append(g.route(e.slug() + ".save-to-" + plural.replace('_', '-')))
                    .append("') }}\">\n            @csrf\n");
            b.append("            @foreach (request()->except('run') as $name => $value)\n                @if (!is_array($value))\n");
            b.append("                    <input type=\"hidden\" name=\"{{ $name }}\" value=\"{{ $value }}\">\n                @endif\n            @endforeach\n");
            b.append("            <button type=\"submit\"").append(Ui.cls(ui.primary)).append(">Save to ").append(esc(Inflector.label(plural).toLowerCase()))
                    .append("</button>\n        </form>\n");
        }
        b.append("    @endif\n</div>\n");
        return b.toString();
    }

    private String primaryOrDanger() {
        return p.css.equals("bootstrap") ? "btn btn-danger" : p.css.equals("tailwind")
                ? "inline-flex items-center rounded-md bg-red-600 px-4 py-2 text-sm font-medium text-white hover:bg-red-500" : "";
    }

    // ---------------------------------------------------------------- a page that sends data

    private String sendPage(ApiSpec.Endpoint e) {
        StringBuilder b = new StringBuilder();
        b.append("<div").append(Ui.cls(ui.page)).append(">\n");
        b.append(indent(header(title(e), true), 4));
        b.append("    <p").append(Ui.cls(ui.muted)).append("><span").append(Ui.cls(badge())).append(">").append(e.method).append("</span>")
                .append(esc(e.path)).append("</p>\n");
        b.append(indent(flashBlock(), 4));
        b.append("    @error('api')\n        <div").append(Ui.cls(errorBox())).append(">{{ $message }}</div>\n    @enderror\n");
        b.append("    <form method=\"POST\" action=\"{{ route('").append(g.route(e.slug() + ".send")).append("') }}\"").append(Ui.cls(ui.card)).append(">\n");
        b.append("        @csrf\n");
        StringBuilder fields = new StringBuilder();
        for (String pp : e.pathParams()) {
            fields.append(scalar(pp, pp, new JsonShape.Node("string"), true));
        }
        JsonShape.Node req = e.request();
        if (req != null && req.isObject()) {
            object(req, "", "", fields);
        } else if (req != null) {
            g.notes.add(title(e) + ": the request sample is not an object, so its page has no fields; send it from code with $client->"
                    + e.name + "([...]).");
        }
        b.append(indent(fields.toString(), 8));
        b.append("        <div").append(Ui.cls(ui.buttons)).append(">\n            <button type=\"submit\"").append(Ui.cls(ui.primary)).append(">Send to the ")
                .append(esc(s.name)).append(" API</button>\n        </div>\n    </form>\n");
        b.append("    @if ($result)\n        <div").append(Ui.cls(ui.card)).append(">\n            <h2").append(Ui.cls(p.css.equals("tailwind")
                ? "text-lg font-semibold" : p.css.equals("bootstrap") ? "h5" : "")).append(">The API's answer</h2>\n            @include('")
                .append(s.slug()).append("._value', ['value' => $result])\n        </div>\n    @endif\n");
        b.append("</div>\n");
        if (repeaters) {
            b.append("\n<script>\n    document.addEventListener('click', function (event) {\n");
            b.append("        var add = event.target.closest('[data-add-row]');\n        if (!add) {\n            return;\n        }\n");
            b.append("        var name = add.getAttribute('data-add-row');\n");
            b.append("        var body = document.querySelector('table[data-rows=\"' + name + '\"] tbody');\n");
            b.append("        var template = document.querySelector('template[data-row-for=\"' + name + '\"]');\n");
            b.append("        body.insertAdjacentHTML('beforeend', template.innerHTML.replace(/__i__/g, String(Date.now())));\n    });\n</script>\n");
        }
        return b.toString();
    }

    /** The fields of an object: scalars as inputs, objects as fieldsets, lists as rows. */
    private void object(JsonShape.Node n, String path, String name, StringBuilder out) {
        for (Map.Entry<String, JsonShape.Node> f : n.fields.entrySet()) {
            String fp = path.isEmpty() ? f.getKey() : path + "." + f.getKey();
            String fn = name.isEmpty() ? f.getKey() : name + "[" + f.getKey() + "]";
            JsonShape.Node v = f.getValue();
            if (v.isObject()) {
                out.append("<fieldset").append(Ui.cls(ui.card)).append(">\n    <legend").append(Ui.cls(ui.label)).append(">")
                        .append(esc(Inflector.label(Inflector.snake(f.getKey())))).append("</legend>\n");
                StringBuilder inner = new StringBuilder();
                object(v, fp, fn, inner);
                out.append(indent(inner.toString(), 4)).append("</fieldset>\n");
            } else if (v.isArray()) {
                out.append(rows(fp, fn, v));
            } else {
                out.append(scalar(fp, fn, v, s.requiredFromSample && !v.nullable && !v.optional && !v.type.equals("unknown") && !path.contains("*")));
            }
        }
    }

    private String inputType(JsonShape.Node v) {
        switch (v.type) {
            case "integer":
                return "number\" step=\"1";
            case "number":
                return "number\" step=\"any";
            default:
                return v.format.equals("email") ? "email" : v.format.equals("url") ? "url" : v.format.equals("date") ? "date" : "text";
        }
    }

    private String scalar(String path, String name, JsonShape.Node v, boolean required) {
        String id = "f-" + path.replaceAll("[^\\w]+", "-");
        String value = "old('" + path + "', data_get($data, '" + path + "'))";
        StringBuilder b = new StringBuilder();
        if (v.type.equals("boolean")) {
            b.append("<div").append(Ui.cls(ui.checkRow)).append(">\n");
            b.append("    <input type=\"hidden\" name=\"").append(name).append("\" value=\"0\">\n");
            b.append("    <input id=\"").append(id).append("\" type=\"checkbox\" name=\"").append(name).append("\" value=\"1\"").append(Ui.cls(ui.checkbox))
                    .append(" {{ ").append(value).append(" ? 'checked' : '' }}>\n");
            b.append("    <label for=\"").append(id).append("\"").append(Ui.cls(ui.label)).append(">").append(esc(label(path))).append("</label>\n</div>\n");
            return b.toString();
        }
        b.append("<div").append(Ui.cls(ui.field)).append(">\n");
        b.append("    <label for=\"").append(id).append("\"").append(Ui.cls(ui.label)).append(">").append(esc(label(path))).append(required ? " *" : "")
                .append("</label>\n");
        if (v.type.equals("string") && v.maxLength > 120) {
            b.append("    <textarea id=\"").append(id).append("\" name=\"").append(name).append("\" rows=\"4\"").append(required ? " required" : "")
                    .append(ui.inputClass(ui.textarea, path)).append(">{{ ").append(value).append(" }}</textarea>\n");
        } else {
            b.append("    <input id=\"").append(id).append("\" type=\"").append(inputType(v)).append("\" name=\"").append(name).append("\" value=\"{{ ")
                    .append(value).append(" }}\"").append(required ? " required" : "").append(ui.inputClass(ui.input, path)).append(">\n");
        }
        b.append("    @error('").append(path).append("')\n        <p").append(Ui.cls(ui.error)).append(">{{ $message }}</p>\n    @enderror\n</div>\n");
        return b.toString();
    }

    private static String label(String path) {
        String[] parts = path.split("\\.");
        return Inflector.label(Inflector.snake(parts[parts.length - 1]));
    }

    /** A list as rows of inputs, with "Add a row" (a template row copied by a small script). */
    private String rows(String path, String name, JsonShape.Node list) {
        repeaters = true;
        List<String[]> cols = new ArrayList<>(); // {sub path, header, type node index}
        List<JsonShape.Node> nodes = new ArrayList<>();
        if (list.item != null && list.item.isObject()) {
            for (JsonShape.Field f : JsonShape.leaves(list.item, 1)) {
                if (f.path.contains("*") || !f.node.isScalar()) {
                    continue;
                }
                cols.add(new String[] {f.path, Inflector.label(Inflector.snake(f.path.replace('.', '_')))});
                nodes.add(f.node);
            }
            for (Map.Entry<String, JsonShape.Node> f : list.item.fields.entrySet()) {
                if (f.getValue().isArray() || f.getValue().isObject() && JsonShape.leaves(f.getValue(), 0).isEmpty()) {
                    g.notes.add(label(path) + ": the field " + f.getKey() + " of each row is a list; the page leaves it out (send it from code).");
                }
            }
        } else {
            cols.add(new String[] {"", label(path)});
            nodes.add(list.item == null ? new JsonShape.Node("string") : list.item);
        }
        StringBuilder b = new StringBuilder();
        b.append("<div").append(Ui.cls(ui.field)).append(">\n    <label").append(Ui.cls(ui.label)).append(">").append(esc(label(path))).append("</label>\n");
        b.append("    <div").append(Ui.cls(ui.tableWrap)).append(">\n        <table data-rows=\"").append(path).append("\"").append(Ui.cls(ui.table)).append(">\n");
        b.append("            <thead>\n                <tr>\n");
        for (String[] c : cols) {
            b.append("                    <th").append(Ui.cls(ui.th)).append(">").append(esc(c[1])).append("</th>\n");
        }
        b.append("                    <th").append(Ui.cls(ui.th)).append("></th>\n                </tr>\n            </thead>\n            <tbody>\n");
        b.append("                @foreach (old('").append(path).append("', data_get($data, '").append(path).append("')) ?: [").append(cols.get(0)[0].isEmpty()
                ? "''" : "[]").append("] as $i => $row)\n                    <tr>\n");
        for (int k = 0; k < cols.size(); k++) {
            b.append("                        <td").append(Ui.cls(ui.td)).append(">").append(cell(name, cols.get(k)[0], nodes.get(k), "{{ $i }}", true))
                    .append("</td>\n");
        }
        b.append("                        <td").append(Ui.cls(ui.actions)).append("><button type=\"button\"").append(Ui.cls(ui.danger))
                .append(" onclick=\"this.closest('tr').remove()\">Remove</button></td>\n                    </tr>\n                @endforeach\n");
        b.append("            </tbody>\n        </table>\n    </div>\n");
        b.append("    <template data-row-for=\"").append(path).append("\">\n        <tr>\n");
        for (int k = 0; k < cols.size(); k++) {
            b.append("            <td").append(Ui.cls(ui.td)).append(">").append(cell(name, cols.get(k)[0], nodes.get(k), "__i__", false)).append("</td>\n");
        }
        b.append("            <td").append(Ui.cls(ui.actions)).append("><button type=\"button\"").append(Ui.cls(ui.danger))
                .append(" onclick=\"this.closest('tr').remove()\">Remove</button></td>\n        </tr>\n    </template>\n");
        b.append("    <button type=\"button\" data-add-row=\"").append(path).append("\"").append(Ui.cls(ui.secondary)).append(">Add a row</button>\n");
        b.append("    @error('").append(path).append("')\n        <p").append(Ui.cls(ui.error)).append(">{{ $message }}</p>\n    @enderror\n</div>\n");
        return b.toString();
    }

    /** One input of a row: name lines[0][qty] (or tags[0] for a list of values). */
    private String cell(String name, String sub, JsonShape.Node v, String index, boolean filled) {
        StringBuilder n = new StringBuilder(name).append("[").append(index).append("]");
        if (!sub.isEmpty()) {
            for (String part : sub.split("\\.")) {
                n.append("[").append(part).append("]");
            }
        }
        String value = !filled ? "" : sub.isEmpty() ? "{{ is_array($row) ? '' : $row }}" : "{{ data_get($row, " + JsonShape.phpString(sub) + ") }}";
        if (v.type.equals("boolean")) {
            return "<input type=\"hidden\" name=\"" + n + "\" value=\"0\"><input type=\"checkbox\" name=\"" + n + "\" value=\"1\""
                    + Ui.cls(ui.checkbox) + (filled ? " {{ data_get($row, " + JsonShape.phpString(sub) + ") ? 'checked' : '' }}" : "") + ">";
        }
        return "<input type=\"" + inputType(v) + "\" name=\"" + n + "\" value=\"" + value + "\"" + Ui.cls(ui.input) + ">";
    }

    // ---------------------------------------------------------------- any value

    private String valuePartial() {
        String table = Ui.cls(ui.table);
        return "{{-- Shows a value of an API answer: a record as a list of its fields, a list of records as a table. --}}\n"
                + "@if (is_array($value) && $value !== [] && array_keys($value) === range(0, count($value) - 1) && is_array(reset($value)))\n"
                + "    @php($columns = array_keys(array_filter((array) reset($value), fn ($v) => !is_array($v))))\n"
                + "    <div" + Ui.cls(ui.tableWrap) + ">\n        <table" + table + ">\n            <thead>\n                <tr>\n"
                + "                    @foreach ($columns as $column)\n                        <th" + Ui.cls(ui.th) + ">{{ $column }}</th>\n"
                + "                    @endforeach\n                </tr>\n            </thead>\n            <tbody>\n"
                + "                @foreach ($value as $row)\n                    <tr>\n                        @foreach ($columns as $column)\n"
                + "                            <td" + Ui.cls(ui.td) + ">{{ is_bool($row[$column] ?? null) ? (($row[$column] ?? false) ? 'Yes' : 'No') : "
                + "($row[$column] ?? '') }}</td>\n                        @endforeach\n                    </tr>\n                @endforeach\n"
                + "            </tbody>\n        </table>\n    </div>\n"
                + "@elseif (is_array($value))\n    <dl" + Ui.cls(ui.dl) + ">\n        @foreach ($value as $name => $item)\n"
                + "            <dt" + Ui.cls(ui.dt) + ">{{ $name }}</dt>\n            <dd" + Ui.cls(ui.dd) + ">\n"
                + "                @if (is_array($item))\n                    @include('" + s.slug() + "._value', ['value' => $item])\n"
                + "                @else\n                    {{ is_bool($item) ? ($item ? 'Yes' : 'No') : $item }}\n                @endif\n"
                + "            </dd>\n        @endforeach\n    </dl>\n"
                + "@else\n    {{ is_bool($value) ? ($value ? 'Yes' : 'No') : $value }}\n@endif\n";
    }
}
