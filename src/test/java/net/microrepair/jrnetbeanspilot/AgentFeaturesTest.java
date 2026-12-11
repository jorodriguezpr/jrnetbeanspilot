// JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com> - https://microrepair.net
// Licensed under the Apache License, Version 2.0. SPDX-License-Identifier: Apache-2.0
package net.microrepair.jrnetbeanspilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.AgentProtocol.Edit;
import net.microrepair.jrnetbeanspilot.AgentProtocol.FileChange;
import net.microrepair.jrnetbeanspilot.AgentProtocol.PlanStep;
import net.microrepair.jrnetbeanspilot.AgentProtocol.Reply;
import net.microrepair.jrnetbeanspilot.CodeText.Block;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.3.0: EDIT blocks, plans, REMEMBER, @mentions, error paths, Laravel facts, checks, chats. */
class AgentFeaturesTest {

    @TempDir
    Path root;

    private void write(String rel, String text) throws IOException {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, text);
    }

    // ---------------------------------------------------------------- EDIT blocks

    @Test
    void editBlocksAreParsedAndApplied() {
        String code = "// EDIT: app/Http/Controllers/ProductController.php\n"
                + "<<<<<<< SEARCH\n        return view('products.index', ['products' => Product::all()]);\n=======\n"
                + "        return view('products.index', ['products' => Product::orderBy('name')->get()]);\n>>>>>>> REPLACE\n"
                + "<<<<<<< SEARCH\nuse App\\Models\\Product;\n=======\nuse App\\Models\\Product;\nuse Illuminate\\Http\\Request;\n>>>>>>> REPLACE\n";
        Reply r = AgentProtocol.parse("Sorted.", List.of(new Block("php", code)));
        FileChange c = r.changes.get(0);
        assertTrue(c.isEdit());
        assertEquals("app/Http/Controllers/ProductController.php", c.path);
        assertEquals(2, c.edits.size());
        String old = "<?php\nuse App\\Models\\Product;\n\nclass ProductController\n{\n    public function index()\n    {\n"
                + "        return view('products.index', ['products' => Product::all()]);\n    }\n}\n";
        String out = AgentProtocol.applyEdits(old, c.edits);
        assertTrue(out.contains("orderBy('name')"));
        assertTrue(out.contains("use Illuminate\\Http\\Request;"));
        assertTrue(out.endsWith("}\n"));
    }

    @Test
    void editToleratesIndentationButNotAmbiguity() {
        String old = "a\n    if ($x) {\n        y();\n    }\nb\n";
        String out = AgentProtocol.applyEdits(old, List.of(new Edit("if ($x) {\n  y();\n}", "if ($x) {\n  z();\n}")));
        assertEquals("a\n    if ($x) {\n      z();\n    }\nb\n", out, "new lines take the file's indentation");
        // the shape seen live: copied text with indentation squeezed to one space
        String ctl = "class C\n{\n    public function index()\n    {\n        return 1;\n    }\n}\n";
        String fixed = AgentProtocol.applyEdits(ctl, List.of(new Edit(" public function index()\n {\n return 1;\n }",
                " public function index()\n {\n return 2;\n }")));
        assertTrue(fixed.contains("    public function index()\n    {\n    return 2;\n    }"), fixed);
        assertThrows(IllegalArgumentException.class, () -> AgentProtocol.applyEdits("x\nx\n", List.of(new Edit("x", "y"))));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> AgentProtocol.applyEdits("abc", List.of(new Edit("zzz", "y"))));
        assertTrue(e.getMessage().contains("not in the current file"));
        // deleting lines leaves no blank line behind
        assertEquals("a\nc\n", AgentProtocol.applyEdits("a\n  b\nc\n", List.of(new Edit("  b", ""))));
        assertEquals("a\nc\n", AgentProtocol.applyEdits("a\n  b\nc\n", List.of(new Edit(" b ", ""))), "tolerant delete");
    }

    @Test
    void severalEditBlocksForOneFileAreMerged() {
        String b1 = "// EDIT: a/x.php\n<<<<<<< SEARCH\none\n=======\n1\n>>>>>>> REPLACE\n";
        String b2 = "// EDIT: a/x.php\n<<<<<<< SEARCH\ntwo\n=======\n2\n>>>>>>> REPLACE\n";
        Reply r = AgentProtocol.parse("", List.of(new Block("php", b1), new Block("php", b2)));
        assertEquals(1, r.changes.size());
        assertEquals("1\n2\n", AgentProtocol.applyEdits("one\ntwo\n", r.changes.get(0).edits));
    }

    // ---------------------------------------------------------------- plan, remember

    @Test
    void planAndRememberLines() {
        String text = "Here is the plan.\n\nPLAN:\n1. [create] database/migrations/2026_01_01_000000_create_products_table.php - the table\n"
                + "2. [update] `app/Models/Product.php` - fillable fields\n3. **[new]** resources/views/products/index.blade.php: list view\n"
                + "REMEMBER: views use Bootstrap 5\n";
        Reply r = AgentProtocol.parse(text, List.of());
        List<PlanStep> plan = r.plan;
        assertEquals(3, plan.size());
        assertEquals("create", plan.get(0).action);
        assertEquals("app/Models/Product.php", plan.get(1).path);
        assertEquals("create", plan.get(2).action);
        assertEquals("list view", plan.get(2).description);
        assertEquals(List.of("views use Bootstrap 5"), r.remember);
        assertFalse(r.explanation.contains("PLAN"), r.explanation);
        assertFalse(r.explanation.contains("REMEMBER"), r.explanation);
        assertTrue(r.explanation.contains("Here is the plan."));
        String step = AgentProtocol.buildStep(plan.get(1), 3, List.of(), "Add products");
        assertTrue(step.startsWith("Now do step 2 of 3 of the plan: [update] app/Models/Product.php"));
        assertTrue(AgentProtocol.planInstruction().contains("PLAN:"));
    }

    /** The real shape of a plan copied from the Copilot app (numbers lost, squeezed duplicate, escaped underscores). */
    @Test
    void planCopiedFromTheCopilotApp() {
        String text = "PLAN:\n\n"
                + "create]database/migrations/2026_01_01_000000_create_categories_table.php?createthecategoriestablemigration(id,name).create] "
                + "database/migrations/2026\\_01\\_01\\_000000\\_create\\_categories\\_table.php - create the categories table migration (id, name).\n"
                + "create]app/Models/Category.php?createtheCategorymodel.create] app/Models/Category.php - create the Category model.\n"
                + "update]routes/web.php?registerroutes.update] routes/web.php - register Category resource routes.\n";
        Reply r = AgentProtocol.parse(text, List.of());
        assertEquals(3, r.plan.size(), r.plan.toString());
        assertEquals("database/migrations/2026_01_01_000000_create_categories_table.php", r.plan.get(0).path);
        assertEquals("create the Category model.", r.plan.get(1).description);
        assertEquals("update", r.plan.get(2).action);
        assertEquals(3, r.plan.get(2).number);
        assertFalse(r.explanation.contains("create]"), r.explanation);
    }

    @Test
    void fixPromptHasProblemsAndFiles() {
        String p = AgentProtocol.buildFix("app/X.php: PHP Parse error: syntax error, unexpected '}' on line 9",
                List.of(new AgentProtocol.SentFile("app/X.php", "as it is now", "<?php }", false)));
        assertTrue(p.contains("unexpected '}'"));
        assertTrue(p.contains("=== FILE: app/X.php"));
        assertTrue(p.contains("EDIT: path"));
    }

    // ---------------------------------------------------------------- context: mentions, errors, facts

    private ProjectContext laravel() throws IOException {
        write("artisan", "x");
        write("composer.json", "{\"require\":{\"laravel/framework\":\"^11.0\"}}");
        write("app/Http/Controllers/ProductController.php", "<?php class ProductController {}");
        write("tests/Feature/ProductController.php", "<?php");
        write("app/Models/Product.php", "<?php\nnamespace App\\Models;\nclass Product {}");
        write("resources/views/layouts/app.blade.php", "x");
        write("routes/web.php", "<?php");
        write("database/migrations/2024_01_01_000000_create_products_table.php",
                "<?php\nreturn new class { public function up() { Schema::create('products', function (Blueprint $table) {\n"
                + "$table->id();\n$table->string('name');\n$table->decimal('price', 8, 2);\n$table->foreignId('category_id')->constrained();\n"
                + "$table->timestamps();\n}); } public function down() { Schema::dropIfExists('products'); } };");
        write("database/migrations/2024_02_01_000000_change_products_table.php",
                "<?php\nreturn new class { public function up() { Schema::table('products', function (Blueprint $table) {\n"
                + "$table->string('sku')->nullable();\n$table->dropColumn('price');\n$table->renameColumn('name', 'title');\n}); } };");
        write(".env", "APP_NAME=Shop\nDB_PASSWORD=secret123\n# comment\nMAIL_HOST=x\n");
        return new ProjectContext(root);
    }

    @Test
    void mentionsResolveToFiles() throws IOException {
        ProjectContext c = laravel();
        assertEquals(List.of("ProductController", "layouts.app", "routes/web.php"),
                ProjectContext.mentions("fix @ProductController and @layouts.app, see @routes/web.php. mail a@b.com"));
        assertEquals("app/Http/Controllers/ProductController.php", c.resolveMention("ProductController"));
        assertEquals("resources/views/layouts/app.blade.php", c.resolveMention("layouts.app"));
        assertEquals("routes/web.php", c.resolveMention("@routes/web.php"));
        assertEquals("app/Models/Product.php", c.resolveMention("Product.php"));
        assertNull(c.resolveMention("Nothing"));
    }

    @Test
    void errorPathsAreFound() throws IOException {
        ProjectContext c = laravel();
        String err = "ErrorException: Undefined variable $x in " + root.toString().replace('/', '\\')
                + "\\app\\Http\\Controllers\\ProductController.php:12\n#0 /var/www/shop/resources/views/layouts/app.blade.php(3)";
        List<String> paths = c.pathsInText(err);
        assertTrue(paths.contains("app/Http/Controllers/ProductController.php"), paths.toString());
        assertTrue(paths.contains("resources/views/layouts/app.blade.php"), paths.toString());
    }

    @Test
    void laravelFactsFromMigrationsAndEnv() throws IOException {
        ProjectContext c = laravel();
        Map<String, Map<String, String>> t = c.tables();
        assertEquals(List.of("id", "title", "category_id", "created_at", "updated_at", "sku"), List.copyOf(t.get("products").keySet()));
        assertEquals(List.of("APP_NAME", "DB_PASSWORD", "MAIL_HOST"), c.envNames());
        String facts = c.laravelFacts(List.of("app/Models/Product.php"), true, true, "GET products -> ProductController@index", 3000);
        assertTrue(facts.contains("products: id, title string, category_id foreignId"), facts);
        assertTrue(facts.contains("DB_PASSWORD"), facts);
        assertFalse(facts.contains("secret123"), "never .env values");
        assertTrue(facts.contains("ROUTES"), facts);
        c.notes(); // no notes file: ""
        assertEquals("", c.notes());
    }

    // ---------------------------------------------------------------- checks

    @Test
    void bladeBalance() {
        assertNull(DevTools.bladeBalance("@extends('a')\n@section('title', 'Home')\n@section('content')\n@if($x) a @elseif($y) b @else c @endif\n"
                + "@foreach($a as $b) @php($c = 1) @endforeach\n@endsection"));
        assertNotNull(DevTools.bladeBalance("@if($x)\n<p>x</p>\n"));
        assertNotNull(DevTools.bladeBalance("@section('content')\n<p>x</p>\n"));
        assertNull(DevTools.bladeBalance("{{-- @if($x) commented --}} <a href=\"mailto:a@if.com\">"), "comments and emails are ignored");
    }

    @Test
    void phpLintWhenPhpIsAvailable() throws IOException {
        DevTools.Result v = DevTools.run(List.of("php", "-v"), root, 20);
        org.junit.jupiter.api.Assumptions.assumeTrue(v.ok(), "php not on PATH");
        write("app/Good.php", "<?php\nclass Good { function f() { return 1; } }\n");
        write("app/Bad.php", "<?php\nclass Bad { function f() { return 1; }\n");
        write("resources/views/x.blade.php", "@if(1)\n");
        List<String> problems = DevTools.check("php", root, List.of("app/Good.php", "app/Bad.php", "resources/views/x.blade.php"));
        assertEquals(2, problems.size(), problems.toString());
        assertTrue(problems.get(0).startsWith("app/Bad.php: "), problems.toString());
        assertTrue(problems.get(1).startsWith("resources/views/x.blade.php: @if"), problems.toString());
    }

    @Test
    void gitCheckpointAndDiffWhenGitIsAvailable() throws IOException {
        org.junit.jupiter.api.Assumptions.assumeTrue(DevTools.run(List.of("git", "--version"), root, 20).ok(), "git not on PATH");
        DevTools.run(List.of("git", "init", "-q"), root, 30);
        DevTools.run(List.of("git", "config", "user.email", "test@example.invalid"), root, 30);
        DevTools.run(List.of("git", "config", "user.name", "Test"), root, 30);
        write("a.txt", "one\n");
        DevTools.run(List.of("git", "add", "-A"), root, 30);
        DevTools.run(List.of("git", "commit", "-q", "-m", "first"), root, 30);
        assertTrue(DevTools.isGitRepo(root));
        assertTrue(DevTools.gitCheckpoint(root, "cp").startsWith("no uncommitted changes"));
        write("a.txt", "two\n");
        String cp = DevTools.gitCheckpoint(root, "jrnetbeanspilot checkpoint");
        assertTrue(cp.startsWith("saved as git stash"), cp);
        assertEquals("two\n", Files.readString(root.resolve("a.txt")).replace("\r\n", "\n"), "working tree untouched");
        assertTrue(DevTools.run(List.of("git", "stash", "list"), root, 30).output.contains("jrnetbeanspilot checkpoint"));
        write("b.txt", "new\n");
        String diff = DevTools.gitDiff(root, 5000);
        assertTrue(diff.contains("+two"), diff);
        assertTrue(diff.contains("b.txt"), diff);
        DevTools.Result r = DevTools.gitCommit(root, "Second commit\n\n- change a\n");
        assertTrue(r.ok(), r.output);
        assertEquals("Second commit", DevTools.run(List.of("git", "log", "-1", "--format=%s"), root, 30).output);
    }

    // ---------------------------------------------------------------- chats, json

    @Test
    void chatsAreSavedAndLoaded() throws IOException {
        ChatStore s = new ChatStore(root.resolve("base"), root.resolve("myproject"));
        Path f = s.newFile();
        s.save(f, "Add products", List.of(new ChatStore.Entry("user", "Add \"products\"\npage", List.of()),
                new ChatStore.Entry("copilot", "Done.", List.of(new Block("php", "<?php\necho \"\\t\";\n")))));
        List<ChatStore.Chat> list = s.list();
        assertEquals(1, list.size());
        ChatStore.Chat c = list.get(0);
        assertEquals("Add products", c.title);
        assertEquals("Add \"products\"\npage", c.entries.get(0).text);
        assertEquals("<?php\necho \"\\t\";\n", c.entries.get(1).blocks.get(0).code);
        s.delete(c);
        assertTrue(s.list().isEmpty());
        // other project: other folder
        assertFalse(ChatStore.id(root.resolve("a")).equals(ChatStore.id(root.resolve("b"))));
    }

    @Test
    void jsonRoundTrip() {
        Object v = Json.parse(Json.write(Map.of("a", List.of("x\u0001y", true, 2.5), "b", "\u00e9\u00f1")));
        assertEquals(Map.of("a", List.of("x\u0001y", true, 2.5), "b", "\u00e9\u00f1"), v);
    }
}
