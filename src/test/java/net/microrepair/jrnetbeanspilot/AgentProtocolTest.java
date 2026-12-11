// JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com> - https://microrepair.net
// Licensed under the Apache License, Version 2.0. SPDX-License-Identifier: Apache-2.0
package net.microrepair.jrnetbeanspilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.microrepair.jrnetbeanspilot.AgentProtocol.FileChange;
import net.microrepair.jrnetbeanspilot.AgentProtocol.Reply;
import net.microrepair.jrnetbeanspilot.CodeText.Block;
import org.junit.jupiter.api.Test;

class AgentProtocolTest {

    @Test
    void markersInsideBlocksGiveThePaths() {
        String text = "I updated the controller and the view.\n\n"
                + "```php\n// FILE: app/Http/Controllers/HomeController.php\n<?php\n\nclass HomeController {}\n```\n\n"
                + "```blade\n{{-- FILE: resources/views/home.blade.php --}}\n@extends('layouts.master')\n```\n\n"
                + "RUN: php artisan view:clear\n";
        Reply r = AgentProtocol.parse(text, List.of());
        assertEquals(2, r.changes.size());
        FileChange c = r.changes.get(0);
        assertEquals("app/Http/Controllers/HomeController.php", c.path);
        assertTrue(c.content.startsWith("<?php"), c.content);
        assertFalse(c.content.contains("FILE:"));
        assertEquals("resources/views/home.blade.php", r.changes.get(1).path);
        assertEquals("@extends('layouts.master')\n", r.changes.get(1).content);
        assertEquals(List.of("php artisan view:clear"), r.commands);
        assertTrue(r.explanation.startsWith("I updated"));
        assertFalse(r.explanation.contains("RUN:"));
    }

    /** Shape of a real Copilot answer: the copied text holds the code WITHOUT fences; the bridge gives the blocks. */
    @Test
    void copiedTextWithoutFencesKeepsOnlyTheExplanation() {
        String ctl = "// FILE: app/Http/Controllers/ProductController.php\n<?php\nnamespace App\\Http\\Controllers;\n\n"
                + "class ProductController extends Controller\n{\n    public function index()\n    {\n        return view('products.index');\n    }\n}";
        String view = "{{-- FILE: resources/views/products/index.blade.php --}}\n@extends('layouts.masterview')\n\n@section('content')\n<ul></ul>\n@endsection";
        String text = "Updated the controller and the view.\n\n" + ctl + "\n\n" + view.replace("<ul></ul>", "  <ul></ul>  ")
                + "\n\n\nChanges made:\n\nController sorts by name.\nRUN: php artisan view:clear\n";
        Reply r = AgentProtocol.parse(text, List.of(new Block("php", ctl), new Block("blade", view)));
        assertEquals(2, r.withPath().size());
        assertFalse(r.explanation.contains("namespace"), r.explanation);
        assertFalse(r.explanation.contains("@section"), r.explanation);
        assertTrue(r.explanation.contains("Updated the controller"), r.explanation);
        assertTrue(r.explanation.contains("Controller sorts by name."), r.explanation);
        assertEquals(List.of("php artisan view:clear"), r.commands);
    }

    @Test
    void markerAfterPhpOpenTagAndBridgeBlocks() {
        List<Block> blocks = List.of(new Block("php", "<?php\n// FILE: app/Models/Post.php\nnamespace App\\Models;\n"));
        Reply r = AgentProtocol.parse("Here it is.", blocks);
        assertEquals("app/Models/Post.php", r.changes.get(0).path);
        assertEquals("<?php\nnamespace App\\Models;\n", r.changes.get(0).content);
    }

    @Test
    void pathOnTheLineBeforeTheFence() {
        String text = "**app/Http/Requests/StorePostRequest.php**\n```php\n<?php\nclass StorePostRequest {}\n```\n";
        Reply r = AgentProtocol.parse(text, List.of());
        assertEquals("app/Http/Requests/StorePostRequest.php", r.changes.get(0).path);
    }

    @Test
    void blocksWithoutPathAreKeptUnassigned() {
        Reply r = AgentProtocol.parse("Try this:\n```php\necho 1;\n```\n", List.of());
        assertEquals(1, r.changes.size());
        assertNull(r.changes.get(0).path);
        assertTrue(r.withPath().isEmpty());
    }

    @Test
    void needDeleteAndUnsafePaths() {
        String text = "NEED FILE: app/Models/User.php\n- NEED FILE: `routes/web.php`\nNEED FILE: ../secret.txt\n"
                + "DELETE FILE: resources/views/old.blade.php\n"
                + "```php\n// FILE: C:/Windows/evil.php\necho 1;\n```\n";
        Reply r = AgentProtocol.parse(text, List.of());
        assertEquals(List.of("app/Models/User.php", "routes/web.php"), r.needFiles);
        assertEquals(List.of("resources/views/old.blade.php"), r.deleteFiles);
        assertNull(r.changes.get(0).path);
        assertEquals("C:/Windows/evil.php", r.changes.get(0).rejectedPath);
    }

    @Test
    void safePathRules() {
        assertEquals("app/X.php", AgentProtocol.safePath(".\\app\\X.php"));
        assertNull(AgentProtocol.safePath("/etc/passwd"));
        assertNull(AgentProtocol.safePath("app/../../x"));
        assertNull(AgentProtocol.safePath("C:\\x.php"));
        assertNull(AgentProtocol.safePath("https://x/y"));
        assertNull(AgentProtocol.safePath("app//x"));
        assertNull(AgentProtocol.safePath(""));
    }

    @Test
    void laterBlockForTheSameFileWins() {
        String text = "```php\n// FILE: a/b.php\none\n```\n```php\n// FILE: a/b.php\ntwo\n```\n";
        Reply r = AgentProtocol.parse(text, List.of());
        assertEquals(1, r.changes.size());
        assertEquals("two\n", r.changes.get(0).content);
    }

    @Test
    void partialWarnings() {
        StringBuilder old = new StringBuilder();
        for (int i = 0; i < 50; i++) {
            old.append("line ").append(i).append('\n');
        }
        assertNotNull(AgentProtocol.partialWarning(old.toString(), "a\nb\n"));
        assertNotNull(AgentProtocol.partialWarning("x", "<?php\n// ... rest of the code unchanged\n"));
        assertNull(AgentProtocol.partialWarning(old.toString(), old + "more\n"));
        assertNull(AgentProtocol.partialWarning(null, "new file"));
    }

    @Test
    void promptHasFilesRulesAndRequestLast() {
        List<AgentProtocol.SentFile> files = List.of(
                new AgentProtocol.SentFile("resources/views/master.blade.php", "the file I am working on", "<html>```x```</html>", false));
        String p = AgentProtocol.buildPrompt("shop", "Laravel", "resources/views/master.blade.php", "app/: x.php\n",
                "- Bootstrap 5", "DATABASE TABLES:\nusers: id, name string", files, List.of("app/Models/User.php"), "", "Improve it", true);
        assertTrue(p.contains("PROJECT: shop (Laravel)"));
        assertTrue(p.contains("PROJECT NOTES (my conventions - follow them):\n- Bootstrap 5"));
        assertTrue(p.contains("users: id, name string"));
        assertTrue(p.contains("<<<<<<< SEARCH"));
        assertTrue(p.contains("=== FILE: resources/views/master.blade.php"));
        assertTrue(p.contains("~~~~blade"), "content with ``` must use a ~~~~ fence");
        assertTrue(p.contains("NEED FILE"));
        assertTrue(p.contains("app/Models/User.php"));
        assertTrue(p.endsWith("MY REQUEST:\nImprove it"));
        String chat = AgentProtocol.buildPrompt("shop", "", "", "", "", "", files, List.of(), "", "Explain", false);
        assertFalse(chat.contains("HOW TO ANSWER"));
    }
}
