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
package net.microrepair.jrnetbeanspilot.laravel.builder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.laravel.Json;
import net.microrepair.jrnetbeanspilot.laravel.ProjectInfo;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.20.0: the jrui components of the Visual Builder (smart fields, sections, display parts, calendar, files). */
class BuilderComponentsTest {

    @TempDir
    Path dir;

    private LaravelProfile profile(boolean bootstrap, String livewire) throws Exception {
        TestProject t = new TestProject(dir).laravel(11);
        if (bootstrap) {
            t.file("package.json", "{\"devDependencies\": {\"bootstrap\": \"^5.3\", \"vite\": \"^6\"}}");
        }
        if (livewire != null) {
            t.file("composer.json", "{\"require\": {\"php\": \"^8.2\", \"laravel/framework\": \"^11.0\", \"livewire/livewire\": \""
                    + livewire + "\"}}");
            t.file("composer.lock", "{\"packages\": [{\"name\": \"laravel/framework\", \"version\": \"v11.5.0\"}, "
                    + "{\"name\": \"livewire/livewire\", \"version\": \"v3.5.2\"}]}");
        }
        return LaravelProfile.of(dir, ProjectInfo.detect(dir, ""));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> design(String json) {
        return (Map<String, Object>) Json.parse(json);
    }

    private static String text(PageWriter.Result r, String path) {
        for (Change c : r.changes) {
            if (c.path.equals(path)) {
                return c.after;
            }
        }
        throw new AssertionError(path + " not in " + r.changes.stream().map(c -> c.path).toList());
    }

    /** A form with every smart field, the sections, a collapsible card and the display parts. */
    static final String SURVEY = "{\"title\": \"Survey\", \"name\": \"survey\", \"save\": \"new\", \"model\": \"Answer\", \"items\": ["
            + "{\"type\": \"form\", \"children\": ["
            + "{\"type\": \"tabs\", \"look\": \"steps\", \"children\": ["
            + "  {\"type\": \"tab\", \"title\": \"About you\", \"children\": ["
            + "    {\"type\": \"text\", \"label\": \"Name\", \"required\": true},"
            + "    {\"type\": \"tel\", \"label\": \"Phone\", \"ui\": \"mask\", \"mask\": \"(999) 999-9999\"},"
            + "    {\"type\": \"password\", \"label\": \"Secret\", \"ui\": \"strength\"}]},"
            + "  {\"type\": \"tab\", \"title\": \"Opinion\", \"children\": ["
            + "    {\"type\": \"number\", \"label\": \"Score\", \"ui\": \"rating\", \"required\": true},"
            + "    {\"type\": \"number\", \"label\": \"Volume\", \"ui\": \"slider\", \"min\": \"0\", \"max\": \"50\", \"suffix\": \"%\"},"
            + "    {\"type\": \"number\", \"label\": \"Budget\", \"ui\": \"money\", \"currency\": \"\u20ac\"},"
            + "    {\"type\": \"text\", \"label\": \"Tags\", \"ui\": \"tags\"},"
            + "    {\"type\": \"select\", \"label\": \"Fruit\", \"ui\": \"search\", \"options\": [\"Apple\", \"Banana\"]},"
            + "    {\"type\": \"multiselect\", \"label\": \"Colors\", \"ui\": \"search\", \"options\": [\"Red\", \"Blue\"]},"
            + "    {\"type\": \"file\", \"label\": \"Photo\", \"ui\": \"dropzone\", \"accept\": \"image/*\"},"
            + "    {\"type\": \"textarea\", \"label\": \"Comments\", \"ui\": \"markdown\"},"
            + "    {\"type\": \"textarea\", \"label\": \"Signature\", \"ui\": \"signature\"}]}]},"
            + "{\"type\": \"submit\", \"text\": \"Send\"}]},"
            + "{\"type\": \"card\", \"title\": \"More\", \"collapsible\": true, \"open\": false, \"children\": ["
            + "  {\"type\": \"paragraph\", \"text\": \"Hidden at first\"}]},"
            + "{\"type\": \"tabs\", \"look\": \"accordion\", \"children\": [{\"type\": \"tab\", \"title\": \"FAQ\", \"children\": ["
            + "  {\"type\": \"paragraph\", \"text\": \"Answer\"}]}]},"
            + "{\"type\": \"stat\", \"label\": \"Answers\", \"model\": \"Answer\", \"icon\": \"#\", \"link\": \"survey\"},"
            + "{\"type\": \"stat\", \"label\": \"Budget total\", \"model\": \"Answer\", \"measure\": \"sum\", \"column\": \"budget\", \"prefix\": \"$\", \"decimals\": 2},"
            + "{\"type\": \"progress\", \"label\": \"Done\", \"value\": 70, \"style\": \"success\"},"
            + "{\"type\": \"image\", \"src\": \"images/logo.png\", \"alt\": \"Logo\", \"width\": 120, \"caption\": \"Our logo\"},"
            + "{\"type\": \"table\", \"title\": \"Latest\", \"model\": \"Answer\", \"columns\": [\"name\", \"score\"], \"per_page\": 0, \"interactive\": true, \"page_size\": 5},"
            + "{\"type\": \"calendar\", \"title\": \"Visits\", \"model\": \"Visit\", \"date\": \"visited_at\", \"label\": \"reason\", \"route\": \"visits.show\", \"monday\": true},"
            + "{\"type\": \"files\", \"title\": \"Documents\", \"folder\": \"docs\", \"accept\": \"pdf, .DOCX, ex!e\", \"max_kb\": 2048}"
            + "]}";

    @Test
    void normalizeKeepsComponentsWhereTheyFit() {
        Map<String, Object> d = design("{\"items\": [{\"type\": \"form\", \"children\": ["
                + "{\"type\": \"number\", \"label\": \"Score\", \"ui\": \"rating\", \"max\": \"40\"},"
                + "{\"type\": \"text\", \"label\": \"Bad\", \"ui\": \"rating\"},"
                + "{\"type\": \"number\", \"label\": \"Odd\", \"ui\": \"slider\", \"min\": \"10\", \"max\": \"5\", \"suffix\": \"<b>kg\"},"
                + "{\"type\": \"number\", \"label\": \"Price\", \"ui\": \"money\"},"
                + "{\"type\": \"text\", \"label\": \"Code\", \"ui\": \"mask\", \"mask\": \"<x>99-AA\"},"
                + "{\"type\": \"repeater\", \"label\": \"Lines\", \"children\": [{\"type\": \"number\", \"label\": \"Qty\", \"ui\": \"rating\"}]}]},"
                + "{\"type\": \"image\", \"src\": \"javascript:alert(1)\"}, {\"type\": \"image\", \"src\": \"../secret.png\"},"
                + "{\"type\": \"stat\", \"measure\": \"sum\"}, {\"type\": \"tabs\", \"look\": \"marquee\", \"children\": []},"
                + "{\"type\": \"files\", \"folder\": \"Docs\"}, {\"type\": \"files\", \"folder\": \"docs\"}]}");
        List<String> w = Design.normalize(d);
        Map<String, Map<String, Object>> f = new java.util.HashMap<>();
        Design.all(d).forEach(n -> f.put(Json.str(n, "name", Json.str(n, "id", "")), n));
        assertEquals("rating", Json.str(f.get("score"), "ui", ""));
        assertEquals("10", Json.str(f.get("score"), "max", ""), "a rating has 1 to 10 stars");
        assertEquals("1", Json.str(f.get("score"), "min", ""));
        assertFalse(f.get("bad").containsKey("ui"), "a rating needs a number field");
        assertTrue(w.stream().anyMatch(x -> x.contains("'bad' cannot show as rating")));
        assertEquals("110", Json.str(f.get("odd"), "max", ""), "a slider's max is above its min");
        assertEquals("bkg", Json.str(f.get("odd"), "suffix", ""), "no HTML in the suffix");
        assertEquals("0.01", Json.str(f.get("price"), "step", ""));
        assertEquals("$", Json.str(f.get("price"), "currency", ""));
        assertEquals("99-AA", Json.str(f.get("code"), "mask", ""), "a mask keeps only its own characters");
        assertFalse(f.get("qty").containsKey("ui"), "line items keep plain inputs");
        List<Map<String, Object>> images = Design.all(d).stream().filter(n -> Design.type(n).equals("image")).toList();
        assertEquals("", Json.str(images.get(0), "src", ""), "no javascript: address");
        assertEquals("", Json.str(images.get(1), "src", ""), "no .. in a path");
        Map<String, Object> stat = Design.all(d).stream().filter(n -> Design.type(n).equals("stat")).findFirst().get();
        assertEquals("count", Json.str(stat, "measure", ""), "a sum needs a column");
        assertFalse(Design.all(d).stream().anyMatch(n -> n.containsKey("look")), "unknown looks are plain tabs");
        List<Map<String, Object>> fms = Design.fileManagers(d);
        assertEquals("docs", Json.str(fms.get(0), "folder", ""));
        assertEquals("docs_2", Json.str(fms.get(1), "folder", ""), "each file manager has its own folder");
        assertTrue(Design.usesJrui(d));
    }

    @Test
    void fileManagerOnlyOnBladePages() {
        Map<String, Object> m = design("{\"kind\": \"module\", \"save\": \"new\", \"model\": \"Doc\", \"items\": [{\"type\": \"form\","
                + " \"children\": [{\"type\": \"text\", \"label\": \"Name\"}]}, {\"type\": \"files\"}]}");
        List<String> w = Design.normalize(m);
        assertTrue(Design.fileManagers(m).isEmpty());
        assertTrue(w.stream().anyMatch(x -> x.startsWith("The file manager needs a page made with Blade")));
        Map<String, Object> lw = design("{\"stack\": \"livewire\", \"items\": [{\"type\": \"files\"}]}");
        Design.normalize(lw);
        assertTrue(Design.fileManagers(lw).isEmpty());
        Map<String, Object> modal = design("{\"kind\": \"modal\", \"items\": [{\"type\": \"calendar\", \"model\": \"Visit\"}]}");
        Design.normalize(modal);
        assertTrue(Design.all(modal).isEmpty(), "a modal has no controller for the calendar");
    }

    @Test
    void tailwindPageWithEveryComponent() throws Exception {
        LaravelProfile p = profile(false, null);
        PageWriter.Result r = new PageWriter(p).build(design(SURVEY), "");
        assertFalse(r.blocked, r.message);
        String v = text(r, "resources/views/pages/survey.blade.php");
        // fields keep their type and get data-jrui
        assertTrue(v.contains("type=\"number\" id=\"score\" name=\"score\""), v);
        assertTrue(v.contains("min=\"1\" max=\"5\" data-jrui=\"rating\""), v);
        assertTrue(v.contains("data-jrui=\"slider\" data-jrui-suffix=\"%\""), v);
        assertTrue(v.contains("step=\"0.01\" data-jrui=\"money\" data-jrui-currency=\"\u20ac\""), v);
        assertTrue(v.contains("data-jrui=\"mask\" data-jrui-mask=\"(999) 999-9999\""), v);
        assertTrue(v.contains("type=\"password\"") && v.contains("data-jrui=\"strength\""));
        assertTrue(v.contains("name=\"fruit\"") && v.contains("data-jrui=\"search\">"), v);
        assertTrue(v.contains("name=\"colors[]\"") && v.contains("data-jrui=\"search\" multiple"), v);
        assertTrue(v.contains("type=\"file\" id=\"photo\"") && v.contains("accept=\"image/*\" data-jrui=\"dropzone\""), v);
        assertTrue(v.contains("data-jrui=\"markdown\"") && v.contains("data-jrui=\"signature\""));
        // steps and accordion: sections that all show without the script
        assertTrue(v.contains("<div class=\"jrui-steps\" data-jrui=\"steps\" data-jrui-errors=\"{{ $errors->any() ? "
                + "implode(',', $errors->keys()) : '' }}\">"), v);
        assertTrue(v.contains("<h3 class=\"jrui-section-title\">About you</h3>"));
        assertTrue(v.contains("data-jrui=\"accordion\""));
        assertTrue(v.contains("<details class=\"jrui-card rounded-lg") && !v.contains("<details class=\"jrui-card rounded-lg border "
                + "border-gray-200 bg-white p-6 shadow-sm\" open>"), "closed at first");
        // display parts
        assertTrue(v.contains("<a class=\"jrui-stat\" href=\"{{ route('survey') }}\">"), v);
        assertTrue(v.contains("{{ number_format((float) $answerCount, 0) }}"), v);
        assertTrue(v.contains("$&#36;") || v.contains("$<") || v.contains(">$"), "the prefix");
        assertTrue(v.contains("{{ number_format((float) $answerSum, 2) }}"));
        assertTrue(v.contains("class=\"jrui-progress success\"") && v.contains("aria-valuenow=\"70\"")
                && v.contains("width: 70%"));
        assertTrue(v.contains("<img src=\"{{ asset('images/logo.png') }}\" alt=\"Logo\" width=\"120\" loading=\"lazy\">"));
        assertTrue(v.contains("<div data-jrui=\"table\" data-jrui-page=\"5\" data-jrui-csv=\"latest\">"), v);
        assertTrue(v.contains("<div data-jrui=\"calendar\" data-jrui-start=\"monday\">")
                && v.contains("<script type=\"application/json\">@json($visitEvents)</script>"), v);
        assertTrue(v.contains("data-jrui-url=\"{{ route('survey.files', 'docs') }}\" data-jrui-token=\"{{ csrf_token() }}\""), v);
        assertTrue(v.contains("data-jrui-accept=\".pdf,.docx\" data-jrui-max=\"2048\""), v);
        // the script and look once, with the version
        assertTrue(v.replaceAll("(?m)^\\s+", "").contains("@once\n<link rel=\"stylesheet\" href=\"{{ asset('vendor/jrpilot/jrui.css') }}?v="
                + BladeWriter.JRUI_VERSION + "\">\n<script src=\"{{ asset('vendor/jrpilot/jrui.js') }}?v="
                + BladeWriter.JRUI_VERSION + "\" defer></script>\n@endonce"), v);
        assertEquals(1, v.split("jrui.js").length - 1);
        // the library is copied into the app
        assertTrue(text(r, "public/vendor/jrpilot/jrui.js").contains("window.JrUI"));
        assertTrue(text(r, "public/vendor/jrpilot/jrui.css").contains(".jrui-rating"));
        assertTrue(r.notes.stream().anyMatch(n -> n.contains("ANYONE who opens the page")), "no login: warned");
    }

    @Test
    void controllerRoutesAndTable() throws Exception {
        LaravelProfile p = profile(false, null);
        PageWriter.Result r = new PageWriter(p).build(design(SURVEY), "");
        String c = text(r, "app/Http/Controllers/SurveyController.php");
        assertTrue(c.contains("'answerCount' => Answer::query()->count(),"), c);
        assertTrue(c.contains("'answerSum' => Answer::query()->sum('budget'),"), c);
        assertTrue(c.contains("'visitEvents' => Visit::query()") && c.contains("->whereBetween('visited_at', [now()->subMonths(12)")
                && c.contains("'title' => (string) $row->reason,") && c.contains("'url' => route('visits.show', $row),")
                && c.contains("format('Y-m-d\\TH:i')"), c);
        assertTrue(c.contains("use App\\Models\\Visit;"));
        // rules: the field types rule, plus the components' own
        assertTrue(c.contains("'phone' => ['nullable', 'string', 'max:255', 'regex:/^\\\\(\\\\d\\\\d\\\\d\\\\) \\\\d\\\\d\\\\d\\\\-\\\\d\\\\d\\\\d\\\\d$/'],"), c);
        assertTrue(c.contains("'score' => ['required', 'integer', 'min:1', 'max:5'],"), c);
        assertTrue(c.contains("'budget' => ['nullable', 'numeric', 'min:0'],"), c);
        assertTrue(c.contains("'signature' => ['nullable', 'string', 'max:500000', 'starts_with:data:image/png;base64'],"), c);
        assertTrue(c.contains("'comments' => ['nullable', 'string', 'max:65000'],"), c);
        // file manager: fixed folders, safe names, private disk
        assertTrue(c.contains("private const FILE_FOLDERS = [\n        'docs' => ['upload' => true, 'delete' => true, 'types' => "
                + "['pdf', 'docx'], 'max_kb' => 2048],\n    ];"), c);
        assertTrue(c.contains("public function files(string $folder): JsonResponse"));
        assertTrue(c.contains("public function uploadFiles(Request $request, string $folder): JsonResponse"));
        assertTrue(c.contains("'files.*' => array_merge(['file', 'max:' . $rules['max_kb']], $rules['types'] ? ['mimes:'"));
        assertTrue(c.contains("$name = basename(str_replace('\\\\', '/', $name));"), c);
        assertTrue(c.contains("return 'jrfiles/' . $folder;"));
        assertTrue(c.contains("'php', 'phtml', 'phar'") && c.contains("$name .= '.txt';"));
        assertTrue(c.contains("use Illuminate\\Support\\Facades\\Storage;") && c.contains("use Symfony\\Component\\HttpFoundation\\StreamedResponse;"));
        String routes = text(r, "routes/web.php");
        assertTrue(routes.contains("Route::get('/pages/survey/files/{folder}', [SurveyController::class, 'files'])->where('folder', "
                + "'docs')->name('survey.files');"), routes);
        assertTrue(routes.contains("Route::post('/pages/survey/files/{folder}', [SurveyController::class, 'uploadFiles'])"));
        assertTrue(routes.contains("Route::get('/pages/survey/files/{folder}/download', [SurveyController::class, 'downloadFile'])"));
        assertTrue(routes.contains("Route::delete('/pages/survey/files/{folder}', [SurveyController::class, 'deleteFile'])"
                + "->where('folder', 'docs')->name('survey.files.delete');"));
        // building again keeps one block of routes
        new TestProject(dir).file("routes/web.php", routes);
        PageWriter.Result again = new PageWriter(LaravelProfile.of(dir, ProjectInfo.detect(dir, ""))).build(design(SURVEY), "");
        assertTrue(again.changes.stream().noneMatch(ch -> ch.path.equals("routes/web.php")), "the routes are already there");
        // the new table: a long text for the signature, a decimal for the money
        String mig = r.changes.stream().filter(ch -> ch.path.startsWith("database/migrations/")).findFirst().get().after;
        assertTrue(mig.contains("$table->longText('signature')->nullable();"), mig);
        assertTrue(mig.contains("$table->decimal('budget', 10, 2)->nullable();"), mig);
        assertTrue(mig.contains("$table->integer('score');"), mig);
    }

    @Test
    void bootstrapLooksAndModuleDisplay() throws Exception {
        LaravelProfile p = profile(true, null);
        PageWriter.Result r = new PageWriter(p).build(design(SURVEY), "");
        String v = text(r, "resources/views/pages/survey.blade.php");
        assertTrue(v.contains("<details class=\"jrui-card card mb-3\">") && v.contains("<summary class=\"card-header\">More</summary>"), v);
        Map<String, Object> mod = design("{\"kind\": \"module\", \"title\": \"Reviews\", \"name\": \"reviews\", \"save\": \"new\", "
                + "\"model\": \"Review\", \"items\": [{\"type\": \"form\", \"children\": ["
                + "{\"type\": \"text\", \"label\": \"Title\"}, {\"type\": \"number\", \"label\": \"Stars\", \"ui\": \"rating\"},"
                + "{\"type\": \"number\", \"label\": \"Price\", \"ui\": \"money\", \"currency\": \"$\"},"
                + "{\"type\": \"textarea\", \"label\": \"Body\", \"ui\": \"markdown\"},"
                + "{\"type\": \"textarea\", \"label\": \"Signed\", \"ui\": \"signature\"}]}], "
                + "\"list\": {\"columns\": [\"title\", \"stars\", \"price\"]}}");
        PageWriter.Result m = new PageWriter(p).build(mod, "");
        String show = text(m, "resources/views/pages/reviews/show.blade.php");
        assertTrue(show.contains("{{ str_repeat('\u2605', (int) $record->stars) }}"), show);
        assertTrue(show.contains("{{ $record->price === null ? '' : '$' . number_format((float) $record->price, 2) }}"), show);
        assertTrue(show.contains("{!! \\Illuminate\\Support\\Str::markdown((string) $record->body, ['html_input' => 'escape', "
                + "'allow_unsafe_links' => false]) !!}"), show);
        assertTrue(show.contains("@if (is_string($record->signed) && str_starts_with($record->signed, 'data:image/png;base64,'))"
                + "<img src=\"{{ $record->signed }}\""), show);
        assertTrue(show.contains("vendor/jrpilot/jrui.css"), "the markdown view uses the look");
        String index = text(m, "resources/views/pages/reviews/index.blade.php");
        assertTrue(index.contains("str_repeat('\u2605'"), "the list shows the stars too");
        String create = text(m, "resources/views/pages/reviews/create.blade.php");
        assertTrue(create.contains("data-jrui=\"rating\"") && create.contains("jrui.js"));
    }

    @Test
    void livewireKeepsTheComponentsDrawn() throws Exception {
        LaravelProfile p = profile(false, "^3.5");
        Map<String, Object> d = design("{\"title\": \"Rate\", \"name\": \"rate\", \"stack\": \"livewire\", \"save\": \"new\", "
                + "\"model\": \"Rating\", \"items\": [{\"type\": \"form\", \"children\": ["
                + "{\"type\": \"number\", \"label\": \"Score\", \"ui\": \"rating\"},"
                + "{\"type\": \"select\", \"label\": \"Kind\", \"ui\": \"search\", \"options\": [\"A\", \"B\"]},"
                + "{\"type\": \"text\", \"label\": \"Plain\"}, {\"type\": \"submit\", \"text\": \"Save\"}]}]}");
        PageWriter.Result r = new PageWriter(p).build(d, "");
        String v = r.changes.stream().filter(c -> c.path.startsWith("resources/views/livewire/")).findFirst().get().after;
        String flat = v.replaceAll("(?m)^\\s+", "");
        assertTrue(flat.contains("<div wire:ignore>\n<input type=\"number\" id=\"score\""), v);
        assertTrue(flat.contains("data-jrui=\"rating\">\n</div>\n@error('form.score')"), "the error stays outside");
        assertTrue(flat.contains("<div wire:ignore>\n<select id=\"kind\"") && flat.contains("</select>\n</div>"), v);
        assertFalse(flat.contains("<div wire:ignore>\n<input type=\"text\" id=\"plain\""), "plain fields as before");
        assertTrue(v.contains("@once") && v.trim().endsWith("@endonce\n</div>".trim()), "inside the one root element: " + v);
        assertTrue(r.changes.stream().anyMatch(c -> c.path.equals("public/vendor/jrpilot/jrui.js")));
    }

    @Test
    void pageWithoutComponentsIsUnchanged() throws Exception {
        LaravelProfile p = profile(false, null);
        PageWriter.Result r = new PageWriter(p).build(design("{\"title\": \"Plain\", \"name\": \"plain\", \"items\": ["
                + "{\"type\": \"form\", \"children\": [{\"type\": \"text\", \"label\": \"Name\"}]}]}"), "");
        assertFalse(text(r, "resources/views/pages/plain.blade.php").contains("jrui"));
        assertTrue(r.changes.stream().noneMatch(c -> c.path.contains("jrpilot/jrui")));
        assertFalse(text(r, "app/Http/Controllers/PlainController.php").contains("FILE_FOLDERS"));
    }

    @Test
    void theViewIsReadBack() throws Exception {
        LaravelProfile p = profile(false, null);
        PageWriter.Result r = new PageWriter(p).build(design(SURVEY), "");
        new TestProject(dir).file("resources/views/pages/survey-copy.blade.php", text(r, "resources/views/pages/survey.blade.php")
                .replaceFirst("\\{\\{-- Made with the Visual Builder[^\\n]*\\n", ""));
        Map<String, Object> d = new BladeImporter(LaravelProfile.of(dir, ProjectInfo.detect(dir, ""))).read(
                "pages/survey-copy.blade.php").design;
        Map<String, String> ui = new java.util.HashMap<>();
        for (Map<String, Object> f : Design.fields(d)) {
            ui.put(Json.str(f, "name", ""), Json.str(f, "ui", ""));
        }
        assertEquals("rating", ui.get("score"), ui.toString());
        assertEquals("mask", ui.get("phone"));
        assertEquals("search", ui.get("fruit"));
        assertEquals("search", ui.get("colors"));
        assertEquals("dropzone", ui.get("photo"));
        assertEquals("signature", ui.get("signature"));
        assertEquals("", ui.get("name"));
        List<Map<String, Object>> all = Design.all(d);
        assertTrue(all.stream().anyMatch(n -> Json.str(n, "look", "").equals("steps")), "steps read back");
        assertTrue(all.stream().anyMatch(n -> Json.str(n, "look", "").equals("accordion")));
        assertTrue(all.stream().anyMatch(n -> Design.type(n).equals("card") && Json.bool(n, "collapsible", false)
                && !Json.bool(n, "open", true)));
        assertFalse(all.stream().anyMatch(n -> Json.str(n, "html", "").contains("jrui.js")), "the script is not kept as code");
        assertTrue(all.stream().anyMatch(n -> Design.type(n).equals("stat") && Json.str(n, "label", "").equals("Answers")
                && Json.str(n, "link", "").equals("survey")));
        assertTrue(all.stream().anyMatch(n -> Design.type(n).equals("progress") && Json.num(n, "value", 0) == 70
                && Json.str(n, "style", "").equals("success")));
        assertTrue(all.stream().anyMatch(n -> Design.type(n).equals("image") && Json.str(n, "src", "").equals("images/logo.png")
                && Json.num(n, "width", 0) == 120 && Json.str(n, "caption", "").equals("Our logo")));
        assertTrue(all.stream().anyMatch(n -> Design.type(n).equals("calendar") && Json.bool(n, "monday", false)));
        assertTrue(Design.fileManagers(d).isEmpty(), "a page read from a file is only its view: no file manager");
        // the code of one part, changed in the code window
        List<Map<String, Object>> fm = new BladeImporter(LaravelProfile.of(dir, ProjectInfo.detect(dir, ""))).fragment(
                "<div data-jrui=\"files\" data-jrui-url=\"{{ route('survey.files', 'docs') }}\" data-jrui-upload=\"0\" "
                + "data-jrui-accept=\".pdf,.docx\" data-jrui-max=\"2048\"></div>", false);
        assertEquals("files", Design.type(fm.get(0)));
        assertEquals("docs", Json.str(fm.get(0), "folder", ""));
        assertFalse(Json.bool(fm.get(0), "upload", true));
        assertEquals("pdf,docx", Json.str(fm.get(0), "accept", ""));
        assertEquals(2048, Json.num(fm.get(0), "max_kb", 0));
    }

    @Test
    void editCodeKeepsWhatTheCodeDoesNotShow() throws Exception {
        LaravelProfile p = profile(false, null);
        Map<String, Object> d = design(SURVEY);
        Design.normalize(d);
        Map<String, Object> stat = Design.all(d).stream().filter(n -> Design.type(n).equals("stat")).findFirst().get();
        String id = Json.str(stat, "id", "");
        PartCode pc = new PartCode(p, d, "");
        String code = pc.code(pc.find(id));
        assertTrue(code.contains("jrui-stat-label\">Answers"), code);
        pc.apply(pc.find(id), code.replace(">Answers<", ">Replies<"));
        Design.normalize(d);
        Map<String, Object> now = Design.all(d).stream().filter(n -> Json.str(n, "id", "").equals(id)).findFirst().get();
        assertEquals("stat", Design.type(now));
        assertEquals("Replies", Json.str(now, "label", ""));
        assertEquals("Answer", Json.str(now, "model", ""), "the model is not in the code: kept");
        Map<String, Object> cal = Design.all(d).stream().filter(n -> Design.type(n).equals("calendar")).findFirst().get();
        String cid = Json.str(cal, "id", "");
        String ccode = pc.code(pc.find(cid));
        pc.apply(pc.find(cid), ccode.replace("data-jrui-start=\"monday\"", ""));
        Design.normalize(d);
        Map<String, Object> c2 = Design.all(d).stream().filter(n -> Design.type(n).equals("calendar")).findFirst().get();
        assertFalse(Json.bool(c2, "monday", true), "the change is read");
        assertEquals("visited_at", Json.str(c2, "date", ""), "the columns are kept");
        assertEquals("Visit", Json.str(c2, "model", ""));
        assertEquals("visits.show", Json.str(c2, "route", ""));
    }
}
