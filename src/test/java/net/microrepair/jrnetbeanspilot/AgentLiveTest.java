// JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com> - https://microrepair.net
// Licensed under the Apache License, Version 2.0. SPDX-License-Identifier: Apache-2.0
package net.microrepair.jrnetbeanspilot;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/**
 * Live: one agent question to the real Copilot app (new chat), for a small fictitious Laravel project.
 * Checks that Copilot follows the protocol (complete files with "FILE:" markers).
 * mvn test -Dtest=AgentLiveTest -Djrpilot.agent=true [-Djrpilot.pad=20000 to test a long prompt]
 */
class AgentLiveTest {

    @TempDir
    Path root;

    private void write(String rel, String text) throws IOException {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, text);
    }

    @Test
    @EnabledIfSystemProperty(named = "jrpilot.agent", matches = "true")
    void copilotFollowsTheProtocol() throws Exception {
        write("artisan", "#!/usr/bin/env php");
        write("composer.json", "{\"require\":{\"laravel/framework\":\"^11.0\"}}");
        write("resources/views/layouts/masterview.blade.php",
                "<!DOCTYPE html>\n<html>\n<head><title>Shop</title></head>\n<body>\n@yield('content')\n</body>\n</html>\n");
        write("resources/views/products/index.blade.php",
                "@extends('layouts.masterview')\n@section('content')\n<ul>@foreach($products as $p)<li>{{ $p->name }}</li>@endforeach</ul>\n@endsection\n");
        write("app/Http/Controllers/ProductController.php",
                "<?php\n\nnamespace App\\Http\\Controllers;\n\nuse App\\Models\\Product;\n\nclass ProductController extends Controller\n{\n"
                + "    public function index()\n    {\n        return view('products.index', ['products' => Product::all()]);\n    }\n}\n");
        write("app/Models/Product.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\n"
                + "class Product extends Model\n{\n    protected $fillable = ['name', 'price'];\n}\n");
        write("routes/web.php", "<?php\n\nuse App\\Http\\Controllers\\ProductController;\n\n"
                + "Route::get('/products', [ProductController::class, 'index']);\n");

        ProjectContext ctx = new ProjectContext(root);
        String working = "resources/views/products/index.blade.php";
        List<ProjectContext.Item> rel = ctx.related(working, 8);
        ProjectContext.Packed p = ctx.pack(working, rel, 12000);
        String request = "Show the price next to each product name, formatted with 2 decimals, and sort the products by name in the controller.";
        int pad = Integer.getInteger("jrpilot.pad", 0);
        if (pad > 0) {
            StringBuilder filler = new StringBuilder("<?php\n// filler to test a long question\n");
            while (filler.length() < pad) {
                filler.append("// lorem ipsum dolor sit amet consectetur adipiscing elit sed do eiusmod tempor\n");
            }
            p.files.add(new AgentProtocol.SentFile("app/Support/Filler.php", "unrelated, ignore it", filler.toString(), false));
        }
        String prompt = AgentProtocol.buildPrompt("shop", ctx.framework(), working, ctx.tree(1500), "", ctx.laravelFacts(List.of(working), true, true, "", 2000), p.files, p.omitted, "",
                request, true);
        System.out.println("PROMPT CHARS: " + prompt.length() + " | related: " + rel);

        Path f = Files.createTempFile("jrpilot-agent", ".txt");
        try {
            Files.writeString(f, prompt, StandardCharsets.UTF_8);
            Map<String, Object> r = Bridge.run("ask", List.of("-PromptFile", f.toString(), "-TimeoutSec", "240", "-NewChat"),
                    Settings.DEFAULT_EXE, m -> System.out.println("  " + m), null);
            String text = String.valueOf(r.get("text"));
            AgentProtocol.Reply reply = AgentProtocol.parse(text, CodeText.normaliseBlocks(r.get("blocks")));
            System.out.println("=== ANSWER ===\n" + text);
            System.out.println("=== PARSED === changes:");
            for (AgentProtocol.FileChange c : reply.changes) {
                System.out.println("  " + c.path + " (" + c.lineCount() + " lines)"
                        + (c.path != null && ctx.exists(c.path) ? " partial? " + AgentProtocol.partialWarning(ctx.readFull(c.path), c.content) : ""));
            }
            System.out.println("  need=" + reply.needFiles + " delete=" + reply.deleteFiles + " run=" + reply.commands);
            assertFalse(reply.withPath().isEmpty(), "Copilot gave no file with a FILE: marker");
            assertTrue(reply.withPath().stream().anyMatch(c -> c.path.equals(working)
                    || c.path.equals("app/Http/Controllers/ProductController.php")), "expected the view or the controller");
        } finally {
            Files.deleteIfExists(f);
        }
    }

    private static Map<String, Object> askCopilot(String prompt) throws Exception {
        Path f = Files.createTempFile("jrpilot-agent", ".txt");
        try {
            Files.writeString(f, prompt, StandardCharsets.UTF_8);
            System.out.println("PROMPT CHARS: " + prompt.length());
            return Bridge.run("ask", List.of("-PromptFile", f.toString(), "-TimeoutSec", "300", "-NewChat"),
                    Settings.DEFAULT_EXE, m -> System.out.println("  " + m), null);
        } finally {
            Files.deleteIfExists(f);
        }
    }

    /** Live: a big controller where one method changes - Copilot should answer with an EDIT block that applies. */
    @Test
    @EnabledIfSystemProperty(named = "jrpilot.agent2", matches = "true")
    void copilotUsesEditBlocksForABigFile() throws Exception {
        write("artisan", "#!/usr/bin/env php");
        write("composer.json", "{\"require\":{\"laravel/framework\":\"^11.0\"}}");
        StringBuilder ctl = new StringBuilder("<?php\n\nnamespace App\\Http\\Controllers;\n\nuse App\\Models\\Product;\n"
                + "use Illuminate\\Http\\Request;\n\nclass ProductController extends Controller\n{\n"
                + "    public function index()\n    {\n        return view('products.index', ['products' => Product::all()]);\n    }\n");
        for (int k = 1; k <= 24; k++) {
            ctl.append("\n    /** Report number ").append(k).append(". */\n    public function report").append(k)
                    .append("(Request $request)\n    {\n        $from = $request->input('from');\n")
                    .append("        $rows = Product::where('created_at', '>=', $from)->get();\n")
                    .append("        return response()->json(['report' => ").append(k).append(", 'rows' => $rows]);\n    }\n");
        }
        ctl.append("}\n");
        write("app/Http/Controllers/ProductController.php", ctl.toString());
        ProjectContext ctx = new ProjectContext(root);
        String working = "app/Http/Controllers/ProductController.php";
        ProjectContext.Packed p = ctx.pack(working, List.of(), 18000);
        String prompt = AgentProtocol.buildPrompt("shop", ctx.framework(), working, "", "", "", p.files, p.omitted, "",
                "In index(), sort the products by name. Change nothing else.", true);
        Map<String, Object> r = askCopilot(prompt);
        String text = String.valueOf(r.get("text"));
        AgentProtocol.Reply reply = AgentProtocol.parse(text, CodeText.normaliseBlocks(r.get("blocks")));
        System.out.println("=== ANSWER ===\n" + text);
        assertFalse(reply.withPath().isEmpty(), "no file in the answer");
        AgentProtocol.FileChange c = reply.withPath().get(0);
        System.out.println("=== kind: " + (c.isEdit() ? "EDIT with " + c.edits.size() + " change(s)" : "whole file, " + c.lineCount() + " lines"));
        String result = c.isEdit() ? AgentProtocol.applyEdits(ctx.readFull(working), c.edits) : c.content;
        assertTrue(result.contains("orderBy('name')") || result.contains("sortBy('name')"), result);
        assertTrue(result.contains("public function report24("), "the rest of the file must still be there");
    }

    /** Live: plan mode - Copilot should answer with PLAN steps, no code. */
    @Test
    @EnabledIfSystemProperty(named = "jrpilot.agent2", matches = "true")
    void copilotAnswersWithAPlan() throws Exception {
        write("artisan", "#!/usr/bin/env php");
        write("composer.json", "{\"require\":{\"laravel/framework\":\"^11.0\"}}");
        write("routes/web.php", "<?php\n\nuse Illuminate\\Support\\Facades\\Route;\n\nRoute::get('/', fn () => view('welcome'));\n");
        write("resources/views/layouts/app.blade.php", "<!DOCTYPE html>\n<html><body>@yield('content')</body></html>\n");
        ProjectContext ctx = new ProjectContext(root);
        String working = "routes/web.php";
        ProjectContext.Packed p = ctx.pack(working, ctx.related(working, 8), 18000);
        String prompt = AgentProtocol.buildPrompt("shop", ctx.framework(), working, ctx.tree(1500), "", "", p.files, p.omitted, "",
                "Add a Category module: migration, model, resource controller, index/create views using layouts.app, and routes.\n\n"
                + AgentProtocol.planInstruction(), true);
        Map<String, Object> r = askCopilot(prompt);
        String text = String.valueOf(r.get("text"));
        AgentProtocol.Reply reply = AgentProtocol.parse(text, CodeText.normaliseBlocks(r.get("blocks")));
        System.out.println("=== ANSWER ===\n" + text);
        System.out.println("=== PLAN ===");
        reply.plan.forEach(s -> System.out.println("  " + s));
        assertTrue(reply.plan.size() >= 4, "expected a plan of several steps");
        assertTrue(reply.plan.stream().anyMatch(s -> s.path.equals("routes/web.php")), "routes step");
    }
}
