// JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com> - https://microrepair.net
// Licensed under the Apache License, Version 2.0. SPDX-License-Identifier: Apache-2.0
package net.microrepair.jrnetbeanspilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectContextTest {

    @TempDir
    Path root;

    private void write(String rel, String text) throws IOException {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, text);
    }

    @BeforeEach
    void laravelProject() throws IOException {
        write("artisan", "#!/usr/bin/env php");
        write("composer.json", "{\"require\":{\"laravel/framework\":\"^11.0\"},\"autoload\":{\"psr-4\":{\"App\\\\\":\"app/\"}}}");
        write("resources/views/layouts/masterview.blade.php",
                "<html>@include('partials.nav')<x-alert type=\"x\"/>@yield('content')</html>");
        write("resources/views/partials/nav.blade.php", "<nav></nav>");
        write("resources/views/components/alert.blade.php", "<div>{{ $slot }}</div>");
        write("app/View/Components/Alert.php", "<?php class Alert {}");
        write("resources/views/home.blade.php", "@extends('layouts.masterview')\n@section('content') hi @endsection");
        write("resources/views/posts/index.blade.php", "@extends('layouts.masterview')");
        write("app/Http/Controllers/HomeController.php",
                "<?php\nnamespace App\\Http\\Controllers;\nuse App\\Models\\Post;\nuse Illuminate\\Http\\Request;\n"
                + "class HomeController { public function index() { return view('home', ['p' => Post::all()]); } "
                + "public function master() { return view('layouts.masterview'); } }");
        write("app/Http/Controllers/PostController.php",
                "<?php\nnamespace App\\Http\\Controllers;\nuse App\\Models\\Post;\nuse App\\Http\\Requests\\StorePostRequest;\n"
                + "class PostController { function index() { return view('posts.index'); } }");
        write("app/Http/Requests/StorePostRequest.php", "<?php class StorePostRequest {}");
        write("app/Models/Post.php", "<?php\nnamespace App\\Models;\nclass Post extends Model {}");
        write("app/Models/Category.php", "<?php\nnamespace App\\Models;\nclass Category extends Model { protected $table = 'cats'; }");
        write("database/migrations/2024_01_01_000000_create_posts_table.php", "Schema::create('posts', function () {});");
        write("database/migrations/2024_01_02_000000_create_cats_table.php", "Schema::create('cats', function () {});");
        write("routes/web.php", "<?php\nuse App\\Http\\Controllers\\PostController;\nRoute::get('/posts', [PostController::class, 'index']);\n"
                + "Route::view('/about', 'home');");
        write("vendor/laravel/framework/x.php", "view('layouts.masterview')");
        write("storage/logs/laravel.log", "x");
    }

    private Map<String, String> related(String file) {
        ProjectContext c = new ProjectContext(root);
        return c.related(file, 30).stream().collect(Collectors.toMap(i -> i.path, i -> i.reason));
    }

    @Test
    void detectsLaravelAndRoot() throws IOException {
        assertTrue(ProjectContext.isLaravel(root));
        assertEquals(root, ProjectContext.findRoot(root.resolve("app/Models/Post.php")));
    }

    @Test
    void layoutView() {
        Map<String, String> r = related("resources/views/layouts/masterview.blade.php");
        assertEquals("renders this view", r.get("app/Http/Controllers/HomeController.php"));
        assertEquals("extends this layout", r.get("resources/views/home.blade.php"));
        assertEquals("extends this layout", r.get("resources/views/posts/index.blade.php"));
        assertEquals("view used here", r.get("resources/views/partials/nav.blade.php"));
        assertEquals("component used here", r.get("resources/views/components/alert.blade.php"));
        assertEquals("component class used here", r.get("app/View/Components/Alert.php"));
        assertEquals("model used by HomeController", r.get("app/Models/Post.php"));
        assertFalse(r.keySet().stream().anyMatch(p -> p.startsWith("vendor/")), r.toString());
    }

    @Test
    void viewRenderedByRoute() {
        Map<String, String> r = related("resources/views/home.blade.php");
        assertEquals("route for this view", r.get("routes/web.php"));
        assertEquals("layout this view extends", r.get("resources/views/layouts/masterview.blade.php"));
    }

    @Test
    void controller() {
        Map<String, String> r = related("app/Http/Controllers/PostController.php");
        assertEquals("view it renders", r.get("resources/views/posts/index.blade.php"));
        assertEquals("model it uses", r.get("app/Models/Post.php"));
        assertEquals("form request it uses", r.get("app/Http/Requests/StorePostRequest.php"));
        assertEquals("routes to this controller", r.get("routes/web.php"));
    }

    @Test
    void model() {
        Map<String, String> r = related("app/Models/Post.php");
        assertEquals("uses this model", r.get("app/Http/Controllers/PostController.php"));
        assertEquals("migration for table posts", r.get("database/migrations/2024_01_01_000000_create_posts_table.php"));
        Map<String, String> c = related("app/Models/Category.php");
        assertEquals("migration for table cats", c.get("database/migrations/2024_01_02_000000_create_cats_table.php"));
    }

    @Test
    void routes() {
        Map<String, String> r = related("routes/web.php");
        assertEquals("controller in these routes", r.get("app/Http/Controllers/PostController.php"));
        assertEquals("view in these routes", r.get("resources/views/home.blade.php"));
    }

    @Test
    void treeSkipsVendorAndStorage() {
        String t = new ProjectContext(root).tree(4000);
        assertTrue(t.contains("app/Http/Controllers/: HomeController.php, PostController.php"), t);
        assertFalse(t.contains("vendor"), t);
        assertFalse(t.contains("laravel.log"), t);
        assertTrue(new ProjectContext(root).tree(60).contains("more folders"));
    }

    @Test
    void packRespectsTheBudget() {
        ProjectContext c = new ProjectContext(root);
        String cur = "resources/views/layouts/masterview.blade.php";
        List<ProjectContext.Item> items = c.related(cur, 30);
        ProjectContext.Packed all = c.pack(cur, items, 100_000);
        assertEquals(items.size() + 1, all.files.size());
        assertTrue(all.omitted.isEmpty());
        ProjectContext.Packed small = c.pack(cur, items, 400);
        assertEquals(cur, small.files.get(0).path);
        assertFalse(small.omitted.isEmpty());
    }

    @Test
    void names() {
        assertEquals("layouts.app", ProjectContext.viewName("resources/views/layouts/app.blade.php"));
        assertEquals("UserProfile/Card", ProjectContext.studly("user-profile.card"));
        assertEquals("categories", ProjectContext.tableOf("", "Category"));
        assertEquals("order_items", ProjectContext.tableOf("", "OrderItem"));
        assertEquals("boxes", ProjectContext.tableOf("", "Box"));
    }
}
