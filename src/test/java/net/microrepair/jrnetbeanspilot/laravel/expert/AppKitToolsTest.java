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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.17.0: Routes &amp; Access, the Menu Editor, the Audit trail &amp; ownership. */
class AppKitToolsTest {

    @TempDir
    Path dir;

    static final LocalDateTime T = LocalDateTime.of(2026, 12, 28, 10, 0, 0);

    static Map<String, Change> byPath(List<Change> l) {
        Map<String, Change> m = new LinkedHashMap<>();
        for (Change c : l) {
            m.put(c.path, c);
        }
        return m;
    }

    // ---------------------------------------------------------------- PHP arrays, Str::is

    @Test
    void phpArraysAreRead() {
        Object o = AppKit.phpReturn("<?php\n// c\nreturn [\n  'a' => 'x\\'y', /* note */ 'b' => [1, 'two', true],\n"
                + "  'c' => env('APP_X', 'dflt'), \"d\" => null, 'e' => ['k' => ['v']],\n];\n");
        Map<String, Object> m = AppKit.map(o);
        assertEquals("x'y", m.get("a"));
        assertEquals(List.of("1", "two", Boolean.TRUE), m.get("b"));
        assertEquals("dflt", m.get("c"));
        assertTrue(m.containsKey("d"));
        assertNull(m.get("d"));
        assertEquals(List.of("v"), AppKit.map(m.get("e")).get("k"));
        assertNull(AppKit.phpReturn("<?php echo 1;"));
    }

    @Test
    void strIsLikeLaravel() {
        assertTrue(AppKit.strIs("orders.*", "orders.index"));
        assertTrue(AppKit.strIs("*.index", "orders.index"));
        assertTrue(AppKit.strIs("/reports/*", "/reports/2026/x"));
        assertFalse(AppKit.strIs("orders.*", "orders"));
        assertFalse(AppKit.strIs("orders.*", "my-orders.index"));
        assertTrue(AppKit.strIs("a.b", "a.b"));
        assertFalse(AppKit.strIs("a.b", "axb"));
    }

    // ---------------------------------------------------------------- access

    @Test
    void theAccessConfigIsWrittenAndReadBack() {
        AccessConfig c = AccessConfig.defaults();
        c.pages.put("orders.*", List.of("editor"));
        c.pages.put("orders.index", List.of("editor", "viewer"));
        c.pages.put("/reports/*", List.of("guest"));
        c.seeAll.add("editor");
        c.policy = "auth";
        AccessConfig back = AccessConfig.parse(c.php());
        assertNotNull(back);
        assertEquals(c.php(), back.php());
        assertEquals(List.of("editor", "viewer"), back.rule("orders.index", "orders"));
        assertEquals(List.of("editor"), back.rule("orders.update", "orders/{order}"));
        assertEquals(List.of("guest"), back.rule(null, "reports/2026"));
        assertNull(back.rule("customers.index", "customers"));
        assertEquals("admin, editor, viewer", back.who("orders.index", "orders"));
        assertEquals("logged-in users (no rule)", back.who("customers.index", "customers"));
        assertEquals("admin only", back.who("jraccess.users", "access/users"));
        assertEquals("everyone (always open)", back.who("login", "login"));
        assertTrue(back.guestOpens(null, "reports/x"));
        assertFalse(back.guestOpens("customers.index", "customers"));
        assertEquals("", back.problem());
        back.pages.put("x.*", List.of("nobody"));
        assertTrue(back.problem().contains("nobody"));
    }

    @Test
    void routesAndAccessOnLaravel12() throws Exception {
        new TestProject(dir).laravel(12).file("bootstrap/providers.php", "<?php\n\nreturn [\n    App\\Providers\\AppServiceProvider::class,\n];\n")
                .file("database/factories/UserFactory.php", "<?php\n")
                .file("database/migrations/0001_01_01_000000_create_users_table.php", "<?php\nSchema::create('users', function (Blueprint $table) {\n"
                        + "    $table->id();\n    $table->string('name');\n    $table->string('email')->unique();\n});\n");
        LaravelProfile p = LaravelProfile.of(dir, null);
        AccessConfig c = AccessGenerator.current(p);
        assertEquals(List.of("admin", "editor", "viewer"), List.copyOf(c.roles.keySet()));
        c.pages.clear(); // the users page must get its rule back
        AccessGenerator g = new AccessGenerator(p, c);
        g.at(T);
        Map<String, Change> m = byPath(g.generate());
        assertTrue(m.containsKey("app/Support/JrAccess/Access.php"));
        assertTrue(m.containsKey("app/Http/Middleware/JrAccess.php"));
        assertTrue(m.containsKey("app/Providers/JrAccessServiceProvider.php"));
        assertTrue(m.containsKey("app/Console/Commands/JrAccessRole.php"));
        assertTrue(m.containsKey("app/Http/Controllers/JrAccess/UserRoleController.php"));
        assertTrue(m.get("resources/views/jraccess/users.blade.php").after.startsWith("@extends('layouts.app')"));
        assertTrue(m.get("bootstrap/providers.php").after.contains("    App\\Providers\\AppServiceProvider::class,\n"
                + "    App\\Providers\\JrAccessServiceProvider::class,\n];"), m.get("bootstrap/providers.php").after);
        Change mig = m.get("database/migrations/2026_12_28_100000_add_role_to_users_table.php");
        assertNotNull(mig, m.keySet().toString());
        assertTrue(mig.after.contains("$table->string('role', 100)->nullable()->index();"));
        AccessConfig written = AccessConfig.parse(m.get("config/jraccess.php").after);
        assertEquals(List.of(), written.pages.get("jraccess.*"));
        assertTrue(m.get("routes/web.php").after.contains("// @jrpilot-access begin"));
        assertTrue(m.get("routes/web.php").after.contains("->name('users.update')"));
        String test = m.get("tests/Feature/JrAccessTest.php").after;
        assertTrue(test.contains("$this->get('/access/users')->assertStatus(403);"), test);
        assertTrue(test.contains("assertSessionHasErrors('role')"));
        assertTrue(g.notes.stream().anyMatch(n -> n.contains("php artisan jraccess:role you@example.com admin")));
    }

    @Test
    void accessOnLaravel10RegistersInConfigAppAndSkipsWhatIsThere() throws Exception {
        new TestProject(dir).laravel(10).file("config/app.php", "<?php\n\nreturn [\n    'name' => 'X',\n"
                + "    'providers' => ServiceProvider::defaultProviders()->merge([\n        App\\Providers\\AppServiceProvider::class,\n"
                + "        App\\Providers\\RouteServiceProvider::class,\n    ])->toArray(),\n];\n")
                .file("database/migrations/2014_10_12_000000_create_users_table.php", "<?php\nSchema::create('users', function (Blueprint $table) {\n"
                        + "    $table->id();\n    $table->string('name');\n    $table->string('role')->nullable();\n});\n")
                .file("app/Support/JrAccess/Access.php", "<?php // mine\n");
        LaravelProfile p = LaravelProfile.of(dir, null);
        AccessGenerator g = new AccessGenerator(p, AccessConfig.defaults());
        Map<String, Change> m = byPath(g.generate());
        assertTrue(m.get("config/app.php").after.contains("        App\\Providers\\RouteServiceProvider::class,\n"
                + "        App\\Providers\\JrAccessServiceProvider::class,\n    ])->toArray(),"), m.get("config/app.php").after);
        assertFalse(m.containsKey("app/Support/JrAccess/Access.php"));
        assertTrue(m.keySet().stream().noneMatch(k -> k.contains("add_role_to_users")), m.keySet().toString());
        assertTrue(g.notes.stream().anyMatch(n -> n.startsWith("app/Support/JrAccess/Access.php is already there")));
        // made again with the same roles: only what changed
        AccessGenerator again = new AccessGenerator(p, AccessConfig.defaults());
        assertTrue(byPath(again.generate()).containsKey("config/jraccess.php"));
    }

    @Test
    void spatieRolesNeedNoColumnNorUsersPage() throws Exception {
        new TestProject(dir).laravel(12).file("composer.json", "{\"require\": {\"laravel/framework\": \"^12.0\", \"spatie/laravel-permission\": \"^6\"}}");
        LaravelProfile p = LaravelProfile.of(dir, null);
        assertEquals("spatie", AccessGenerator.ownRoles(p));
        Map<String, Change> m = byPath(new AccessGenerator(p, AccessConfig.defaults()).generate());
        assertFalse(m.containsKey("app/Http/Controllers/JrAccess/UserRoleController.php"));
        assertTrue(m.keySet().stream().noneMatch(k -> k.contains("add_role_to_users")));
        AccessConfig bad = AccessConfig.defaults();
        bad.roles.put("guest", "Guest");
        assertThrows(IllegalArgumentException.class, () -> new AccessGenerator(p, bad).generate());
    }

    // ---------------------------------------------------------------- menu

    @Test
    void theMenuGoesIntoTheLayoutOnce() throws Exception {
        new TestProject(dir).laravel(12).file("resources/views/layouts/app.blade.php",
                "<html>\n<body class=\"x\">\n    @include('layouts.navigation')\n    @yield('content')\n</body>\n</html>\n");
        LaravelProfile p = LaravelProfile.of(dir, null);
        MenuBuilder.Spec s = MenuBuilder.current(p);
        assertEquals("resources/views/layouts/app.blade.php", s.layout);
        s.brand = "Shop";
        s.items.add(new MenuBuilder.Item("Orders", "orders.index", "Sales"));
        s.items.add(new MenuBuilder.Item("Customers", "customers-grid.index", "Sales"));
        MenuBuilder.Item site = new MenuBuilder.Item("Help", "", "");
        site.url = "https://example.com/help";
        s.items.add(site);
        MenuBuilder g = new MenuBuilder(p, s);
        Map<String, Change> m = byPath(g.generate());
        String layout = m.get("resources/views/layouts/app.blade.php").after;
        assertTrue(layout.contains("<body class=\"x\">\n    {{-- @jrpilot-menu --}}\n    @include('vendor.jrmenu.menu')"), layout);
        assertTrue(layout.contains("@include('layouts.navigation')"));
        assertTrue(g.notes.stream().anyMatch(n -> n.contains("keeps its own navigation")));
        String cfg = m.get("config/jrmenu.php").after;
        assertTrue(cfg.contains("['label' => 'Orders', 'route' => 'orders.index', 'group' => 'Sales'],"), cfg);
        assertTrue(cfg.contains("['label' => 'Help', 'url' => 'https://example.com/help'],"));
        assertTrue(m.containsKey("app/Support/JrMenu/Menu.php"));
        assertTrue(m.containsKey("resources/views/vendor/jrmenu/menu.blade.php"));
        assertTrue(m.containsKey("tests/Feature/JrMenuTest.php"));

        new TestProject(dir).file("config/jrmenu.php", cfg).file("resources/views/layouts/app.blade.php", layout);
        LaravelProfile p2 = LaravelProfile.of(dir, null);
        MenuBuilder.Spec back = MenuBuilder.current(p2);
        assertEquals("Shop", back.brand);
        assertEquals(3, back.items.size());
        assertEquals("Sales", back.items.get(1).group);
        assertEquals("https://example.com/help", back.items.get(2).url);
        assertFalse(byPath(new MenuBuilder(p2, back).generate()).containsKey("resources/views/layouts/app.blade.php"));
    }

    @Test
    void theMenuCanTakeThePlaceOfTheNavigation() throws Exception {
        new TestProject(dir).laravel(12).file("resources/views/layouts/app.blade.php",
                "<html>\n<body>\n    <div>\n        @include('layouts.navigation')\n    </div>\n</body>\n</html>\n");
        LaravelProfile p = LaravelProfile.of(dir, null);
        MenuBuilder.Spec s = MenuBuilder.current(p);
        s.replaceNav = true;
        s.items.add(new MenuBuilder.Item("Home", "home", ""));
        String layout = byPath(new MenuBuilder(p, s).generate()).get("resources/views/layouts/app.blade.php").after;
        assertTrue(layout.contains("        {{-- @include('layouts.navigation') --}}\n        {{-- @jrpilot-menu --}}\n        @include('vendor.jrmenu.menu')\n"), layout);
        assertEquals("Orders", MenuBuilder.labelOf("orders.index"));
        assertEquals("Deliveries", MenuBuilder.labelOf("deliveries-grid.index"));
        assertEquals("Users", MenuBuilder.labelOf("jraccess.users"));
        assertEquals("Dashboard", MenuBuilder.labelOf("dashboard"));
    }

    // ---------------------------------------------------------------- audit & ownership

    static final String ORDER = "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Factories\\HasFactory;\n"
            + "use Illuminate\\Database\\Eloquent\\Model;\n\nclass Order extends Model\n{\n    use HasFactory;\n\n    protected $fillable = ['total'];\n}\n";

    @Test
    void traitsAreAddedAndTakenAway() {
        String on = AuditGenerator.trait(ORDER, "Audited", true);
        assertTrue(on.contains("use Illuminate\\Database\\Eloquent\\Model;\nuse App\\Models\\Concerns\\Audited;\n"), on);
        assertTrue(on.contains("    use HasFactory, Audited;\n"), on);
        String both = AuditGenerator.trait(on, "OwnedByUser", true);
        assertTrue(both.contains("    use HasFactory, Audited, OwnedByUser;\n"), both);
        assertEquals(both, AuditGenerator.trait(both, "OwnedByUser", true));
        String off = AuditGenerator.trait(AuditGenerator.trait(both, "Audited", false), "OwnedByUser", false);
        assertEquals(ORDER, off);
        String bare = "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass Tag extends Model\n{\n"
                + "    protected $guarded = [];\n}\n";
        String b = AuditGenerator.trait(bare, "Audited", true);
        assertTrue(b.contains("class Tag extends Model\n{\n    use Audited;\n\n    protected $guarded = [];\n}\n"), b);
        assertEquals(bare, AuditGenerator.trait(b, "Audited", false));
        String empty = "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass Note extends Model\n{\n}\n";
        String e = AuditGenerator.trait(empty, "Audited", true);
        assertTrue(e.contains("class Note extends Model\n{\n    use Audited;\n}\n"), e);
        String owner = AuditGenerator.ownerProperty(ORDER, "owner_id");
        assertTrue(owner.contains("protected $ownerColumn = 'owner_id';"), owner);
        assertEquals(ORDER, AuditGenerator.ownerProperty(owner, "user_id"));
    }

    @Test
    void auditAndOwnershipMakeTheirFiles() throws Exception {
        new TestProject(dir).laravel(12).file("app/Models/Order.php", ORDER)
                .file("database/factories/UserFactory.php", "<?php\n")
                .file("database/migrations/2025_01_01_000000_create_orders_table.php", "<?php\nSchema::create('orders', function (Blueprint $table) {\n"
                        + "    $table->id();\n    $table->decimal('total', 10, 2);\n    $table->timestamps();\n});\n")
                .file("app/Models/User.php", "<?php\n\nnamespace App\\Models;\n\nclass User extends Authenticatable\n{\n}\n");
        LaravelProfile p = LaravelProfile.of(dir, null);
        AuditGenerator g = AuditGenerator.of(p);
        g.at(T);
        assertTrue(g.models.stream().noneMatch(c -> c.model.equals("User")));
        AuditGenerator.Choice order = g.models.stream().filter(c -> c.model.equals("Order")).findFirst().orElseThrow();
        assertEquals("orders", order.table);
        order.audit = true;
        order.own = true;
        Map<String, Change> m = byPath(g.generate());
        assertTrue(m.containsKey("database/migrations/2026_12_28_100000_create_audit_logs_table.php"), m.keySet().toString());
        Change owner = m.get("database/migrations/2026_12_28_100001_add_user_id_to_orders_table.php");
        assertNotNull(owner, m.keySet().toString());
        assertTrue(owner.after.contains("$table->foreignId('user_id')->nullable()->constrained('users')->nullOnDelete();"));
        assertTrue(owner.after.contains("$table->dropConstrainedForeignId('user_id');"));
        assertTrue(m.get("app/Models/Order.php").after.contains("use HasFactory, Audited, OwnedByUser;"));
        assertTrue(m.containsKey("app/Models/Concerns/Audited.php"));
        assertTrue(m.containsKey("app/Models/Concerns/OwnedByUser.php"));
        assertTrue(m.containsKey("app/Models/AuditLog.php"));
        assertTrue(m.get("routes/web.php").after.contains("->name('jraudit.index');"));
        assertTrue(m.get("tests/Feature/JrAuditTest.php").after.contains("use Audited, OwnedByUser;"));
        assertTrue(g.notes.stream().anyMatch(n -> n.contains("opens only on a local machine")));
        assertFalse(m.containsKey(AccessConfig.FILE));

        // with Routes & Access the page is given to the super role
        new TestProject(dir).file(AccessConfig.FILE, AccessConfig.defaults().php());
        AuditGenerator g2 = AuditGenerator.of(LaravelProfile.of(dir, null));
        g2.tests = false;
        AccessConfig after = AccessConfig.parse(byPath(g2.generate()).get(AccessConfig.FILE).after);
        assertEquals(List.of(), after.pages.get("jraudit.*"));
    }
}
