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
import java.util.List;

/**
 * 0.17.0: Routes &amp; Access: roles x pages. Writes config/jraccess.php (the rules), the check of every web page
 * (middleware JrAccess, added to the web group by JrAccessServiceProvider), @jrcan for Blade, the users' role column,
 * a Users &amp; roles page (only the super role opens it), php artisan jraccess:role, and feature tests.
 */
public final class AccessGenerator extends AppKit {

    /** In the grids' feature tests: they check the grid, not who may open it. */
    public static final String TEST_LIFT = "        // these tests check the grid, not who may open it (Routes & Access)\n"
            + "        if (class_exists(\\App\\Support\\JrAccess\\Access::class)) {\n"
            + "            config(['jraccess.pages' => [], 'jraccess.default' => 'allow']);\n        }\n";

    private final AccessConfig c;
    public boolean usersPage = true;
    public boolean tests = true;

    public AccessGenerator(LaravelProfile p, AccessConfig c) {
        super(p);
        this.c = c;
    }

    /** The config of the app (config/jraccess.php), or the defaults when it has none. */
    public static AccessConfig current(LaravelProfile p) {
        String text = p.read(AccessConfig.FILE);
        AccessConfig c = text == null || text.isEmpty() ? null : AccessConfig.parse(text);
        return c == null ? AccessConfig.defaults() : c;
    }

    /** True when the users come with their own roles (spatie/laravel-permission or a jrRoles() method). */
    public static String ownRoles(LaravelProfile p) {
        if (p.read("composer.json").contains("spatie/laravel-permission")) {
            return "spatie";
        }
        String user = p.read("app/Models/User.php");
        return user != null && user.contains("function jrRoles(") ? "jrRoles" : "";
    }

    public List<Change> generate() {
        String problem = c.problem();
        if (!problem.isEmpty()) {
            throw new IllegalArgumentException(problem);
        }
        if (usersPage && c.rule("jraccess.users", "access/users") == null) {
            // the page that gives roles must never follow an "allow" default
            c.pages.put("jraccess.*", new ArrayList<>());
        }
        once("app/Support/JrAccess/Access.php", "Access.php", "Routes & Access: the rules of config/jraccess.php");
        once("app/Http/Middleware/JrAccess.php", "JrAccess.php", "Routes & Access: checks every page (403 when the role may not open it)");
        once("app/Providers/JrAccessServiceProvider.php", "JrAccessServiceProvider.php",
                "Routes & Access: the page check on every web page, @jrcan for Blade and the jr-page gate");
        registerProvider("JrAccessServiceProvider");
        put(AccessConfig.FILE, c.php(), "Routes & Access: who may open each page");
        String own = ownRoles(p);
        if (own.isEmpty()) {
            once("app/Console/Commands/JrAccessRole.php", "JrAccessRole.php", "php artisan jraccess:role someone@example.com admin");
            if (!hasColumn("users", c.column) && !migrationThere("_add_" + c.column + "_to_users_table.php")) {
                changes.add(Change.create("database/migrations/" + stamp(0) + "_add_" + c.column + "_to_users_table.php", roleMigration(),
                        "The users' " + c.column + " column (run php artisan migrate)"));
            }
            if (usersPage) {
                once("app/Http/Controllers/JrAccess/UserRoleController.php", "UserRoleController.php", "Users & roles: who has which role");
                once("resources/views/jraccess/users.blade.php", page("Users & roles", resource("users.blade.php")),
                        "Users & roles: the page", true);
                once("public/vendor/jrpilot/jrpilot.css", "jrpilot.css", "The look of the menu, Users & roles and the Audit trail");
                routeBlock("access", "Route::prefix('/access/users')->name('jraccess.')->group(function () {\n"
                        + "    Route::get('/', [\\App\\Http\\Controllers\\JrAccess\\UserRoleController::class, 'index'])->name('users');\n"
                        + "    Route::patch('/{user}', [\\App\\Http\\Controllers\\JrAccess\\UserRoleController::class, 'update'])->name('users.update');\n"
                        + "});\n", "Users & roles: its routes (one block, marked @jrpilot-access)");
            }
            notes.add("Give yourself the " + (c.superRole.isEmpty() ? "first" : c.superRole) + " role: php artisan jraccess:role you@example.com "
                    + (c.superRole.isEmpty() ? "<role>" : c.superRole) + (usersPage ? "; then the others get theirs at /access/users." : "."));
        } else {
            notes.add(own.equals("spatie") ? "The users' roles come from spatie/laravel-permission (getRoleNames()): the role keys here "
                    + "must be the names of its roles. Users & roles and jraccess:role are not made: give roles with that package."
                    : "The users' roles come from User::jrRoles(): Users & roles and jraccess:role are not made.");
        }
        gridTests();
        if (tests && p.userFactory && own.isEmpty()) {
            put("tests/Feature/JrAccessTest.php", tests(), "Feature tests of Routes & Access");
        }
        if (!p.auth) {
            notes.add("The app has no login pages (routes/auth.php): pages that need a role answer 403 to guests. "
                    + "Laravel Breeze or another starter kit adds the login.");
        }
        if (c.policy.equals("deny")) {
            notes.add("Pages without a rule are for the " + c.superRole + " role only: check that the pages everyone needs "
                    + "(the home page ...) have a rule with their roles or guest.");
        }
        notes.add("In Blade: @jrcan('orders.index') ... @endjrcan shows a part only to the roles that may open that page.");
        return changes;
    }

    /** The grids' feature tests made by an older version: they get the lines that lift the page rules. */
    private void gridTests() {
        java.nio.file.Path dir = p.root.resolve("tests/Feature");
        if (!java.nio.file.Files.isDirectory(dir)) {
            return;
        }
        try (var files = java.nio.file.Files.list(dir)) {
            for (java.nio.file.Path f : (Iterable<java.nio.file.Path>) files.sorted()::iterator) {
                String name = f.getFileName().toString();
                if (!name.endsWith("GridTest.php")) {
                    continue;
                }
                String rel = "tests/Feature/" + name;
                String before = raw(rel);
                String t = before.replace("\r\n", "\n");
                String head = "    private function user(): static\n    {\n";
                if (!t.contains("(made by JR NetBeans Pilot)") || t.contains("jraccess.pages") || !t.contains(head + "        return ")) {
                    continue;
                }
                t = t.replace(head + "        return ", head + TEST_LIFT + "        return ");
                edit(rel, before.contains("\r\n") ? t.replace("\n", "\r\n") : t,
                        "The grid's tests check the grid, not who may open it: they lift the page rules");
            }
        } catch (java.io.IOException ex) {
            // none
        }
    }

    private String roleMigration() {
        return "<?php\n\nuse Illuminate\\Database\\Migrations\\Migration;\nuse Illuminate\\Database\\Schema\\Blueprint;\n"
                + "use Illuminate\\Support\\Facades\\Schema;\n\nreturn new class extends Migration\n{\n"
                + "    public function up(): void\n    {\n        Schema::table('users', function (Blueprint $table) {\n"
                + "            $table->string(" + q(c.column) + ", 100)->nullable()->index();\n        });\n    }\n\n"
                + "    public function down(): void\n    {\n        Schema::table('users', function (Blueprint $table) {\n"
                + "            $table->dropIndex([" + q(c.column) + "]);\n            $table->dropColumn(" + q(c.column) + ");\n"
                + "        });\n    }\n};\n";
    }

    String tests() {
        String other = "";
        for (String r : c.roles.keySet()) {
            if (!r.equals(c.superRole)) {
                other = r;
                break;
            }
        }
        StringBuilder b = new StringBuilder();
        b.append("<?php\n\nnamespace Tests\\Feature;\n\nuse App\\Models\\User;\nuse App\\Support\\JrAccess\\Access;\n");
        b.append("use Illuminate\\Foundation\\Testing\\RefreshDatabase;\nuse Tests\\TestCase;\n\n");
        b.append("/** Routes & Access (made by JR NetBeans Pilot). */\nclass JrAccessTest extends TestCase\n{\n    use RefreshDatabase;\n\n");
        b.append("    private function as(?string $role): User\n    {\n        return User::factory()->create([").append(q(c.column))
                .append(" => $role]);\n    }\n\n");
        b.append("    public function test_the_most_exact_rule_wins(): void\n    {\n");
        b.append("        config(['jraccess.pages' => ['reports.*' => ['guest'], 'reports.secret' => []], 'jraccess.default' => 'allow']);\n");
        b.append("        $this->assertTrue(Access::allows(null, 'reports.index'));\n");
        b.append("        $this->assertFalse(Access::allows(null, 'reports.secret'));\n");
        b.append("        $this->assertTrue(Access::allows(null, 'anything.else'));\n");
        if (!c.superRole.isEmpty()) {
            b.append("        $this->assertTrue(Access::allows($this->as(").append(q(c.superRole)).append("), 'reports.secret'));\n");
        }
        b.append("    }\n\n");
        b.append("    public function test_a_page_without_a_rule_follows_the_default(): void\n    {\n");
        b.append("        config(['jraccess.pages' => [], 'jraccess.default' => 'auth']);\n");
        b.append("        $this->assertFalse(Access::allows(null, 'orders.index'));\n");
        b.append("        $this->assertTrue(Access::allows($this->as(null), 'orders.index'));\n");
        b.append("        config(['jraccess.default' => 'deny']);\n");
        b.append("        $this->assertFalse(Access::allows($this->as(").append(other.isEmpty() ? "null" : q(other)).append("), 'orders.index'));\n");
        b.append("    }\n");
        if (usersPage && !c.superRole.isEmpty()) {
            b.append("\n    public function test_only_the_super_role_opens_users_and_roles(): void\n    {\n");
            b.append("        $this->get('/access/users')->assertStatus(").append(p.auth ? "302" : "403").append(");\n");
            if (!other.isEmpty()) {
                b.append("        $this->actingAs($this->as(").append(q(other)).append("))->get('/access/users')->assertForbidden();\n");
            }
            b.append("        $this->actingAs($this->as(").append(q(c.superRole)).append("))->get('/access/users')->assertOk();\n");
            b.append("    }\n");
            if (!other.isEmpty()) {
                b.append("\n    public function test_the_super_role_gives_a_role_but_keeps_one_super_user(): void\n    {\n");
                b.append("        $admin = $this->as(").append(q(c.superRole)).append(");\n        $user = $this->as(null);\n");
                b.append("        $this->actingAs($admin)->patch('/access/users/'.$user->id, ['role' => ").append(q(other)).append("])->assertRedirect();\n");
                b.append("        $this->assertSame(").append(q(other)).append(", $user->fresh()->").append(c.column).append(");\n");
                b.append("        $this->actingAs($admin)->patch('/access/users/'.$admin->id, ['role' => ").append(q(other))
                        .append("])->assertSessionHasErrors('role');\n");
                b.append("        $this->assertSame(").append(q(c.superRole)).append(", $admin->fresh()->").append(c.column).append(");\n");
                b.append("    }\n");
            }
        }
        b.append("}\n");
        return b.toString();
    }
}
