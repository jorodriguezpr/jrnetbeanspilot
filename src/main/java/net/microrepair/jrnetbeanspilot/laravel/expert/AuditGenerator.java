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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.17.0: Audit trail &amp; ownership: per model, "Audited" (every add, change and delete written to audit_logs:
 * who, old and new values, page, IP) and "OwnedByUser" (a new record gets the logged-in user; each user sees and
 * changes only their own records; the super role and see_all roles of Routes &amp; Access see all). An Audit trail
 * page shows the changes with filters.
 */
public final class AuditGenerator extends AppKit {

    /** What a model gets. */
    public static final class Choice {
        public final String model;
        public final String table;
        public boolean audit;
        public boolean own;
        public String ownerColumn = "user_id";
        /** As the model is now. */
        public final boolean audited;
        public final boolean owned;

        public Choice(String model, String table, boolean audited, boolean owned) {
            this.model = model;
            this.table = table;
            this.audit = this.audited = audited;
            this.own = this.owned = owned;
        }
    }

    public final List<Choice> models = new ArrayList<>();
    public boolean viewer = true;
    public boolean tests = true;

    public AuditGenerator(LaravelProfile p) {
        super(p);
    }

    /** Every model of app/Models (but User and AuditLog) as it is now. */
    public static AuditGenerator of(LaravelProfile p) {
        AuditGenerator g = new AuditGenerator(p);
        for (String m : GridGenerator.models(p)) {
            if (m.equals("User") || m.equals("AuditLog")) {
                continue;
            }
            String php = p.read(file(m));
            Choice c = new Choice(m, tableOf(m, php), uses(php, "Audited"), uses(php, "OwnedByUser"));
            Matcher oc = Pattern.compile("\\$ownerColumn\\s*=\\s*['\"](\\w+)['\"]").matcher(php);
            if (oc.find()) {
                c.ownerColumn = oc.group(1);
            }
            g.models.add(c);
        }
        return g;
    }

    static String file(String model) {
        return "app/Models/" + model.replace('\\', '/') + ".php";
    }

    static String tableOf(String model, String php) {
        Matcher t = Pattern.compile("\\$table\\s*=\\s*['\"]([\\w.]+)['\"]").matcher(php == null ? "" : php);
        if (t.find()) {
            return t.group(1);
        }
        String base = model.substring(model.lastIndexOf('/') + 1);
        return Inflector.plural(Inflector.snake(base));
    }

    static boolean uses(String php, String trait) {
        return php != null && Pattern.compile("(?m)^\\s*use\\s+[\\w\\\\, ]*\\b" + trait + "\\b[\\w\\\\, ]*;").matcher(body(php)).find();
    }

    /** The class body (after the class's "{"). */
    private static String body(String php) {
        Matcher c = Pattern.compile("(?m)^(?:final\\s+|abstract\\s+)*class\\s+\\w+[^{]*\\{").matcher(php);
        return c.find() ? php.substring(c.end()) : "";
    }

    public String problem() {
        for (Choice c : models) {
            if (c.own && !c.ownerColumn.matches("[A-Za-z_]\\w*")) {
                return "The owner column of " + c.model + " must be a column name (such as user_id).";
            }
        }
        return "";
    }

    public List<Change> generate() {
        String problem = problem();
        if (!problem.isEmpty()) {
            throw new IllegalArgumentException(problem);
        }
        boolean anyAudit = models.stream().anyMatch(c -> c.audit);
        boolean anyOwn = models.stream().anyMatch(c -> c.own);
        if (anyAudit || viewer) {
            once("app/Models/AuditLog.php", "AuditLog.php", "Audit trail: one line of the log");
            if (!migrationThere("_create_audit_logs_table.php") && !hasTable("audit_logs")) {
                changes.add(Change.create("database/migrations/" + stamp(0) + "_create_audit_logs_table.php", resource("audit_migration.php"),
                        "Audit trail: the audit_logs table (run php artisan migrate)"));
            }
        }
        if (anyAudit) {
            once("app/Models/Concerns/Audited.php", "Audited.php", "Audit trail: writes every add, change and delete");
        }
        if (anyOwn) {
            once("app/Models/Concerns/OwnedByUser.php", "OwnedByUser.php", "Ownership: each user sees and changes their own records");
        }
        int n = 1;
        for (Choice c : models) {
            String path = file(c.model);
            String before = current(path);
            String t = before.replace("\r\n", "\n");
            t = trait(t, "Audited", c.audit);
            t = trait(t, "OwnedByUser", c.own);
            if (c.own) {
                t = ownerProperty(t, c.ownerColumn);
                if (!hasColumn(c.table, c.ownerColumn) && !migrationThere("_add_" + c.ownerColumn + "_to_" + c.table + "_table.php")) {
                    changes.add(Change.create("database/migrations/" + stamp(n++) + "_add_" + c.ownerColumn + "_to_" + c.table + "_table.php",
                            ownerMigration(c), "Ownership: the " + c.table + " table's " + c.ownerColumn + " column (run php artisan migrate)"));
                    notes.add("The " + c.table + " records that are there have no owner yet: only the roles that see all records see them, "
                            + "until " + c.ownerColumn + " is filled.");
                }
            }
            String after = before.contains("\r\n") ? t.replace("\n", "\r\n") : t;
            if (!after.equals(before)) {
                List<String> what = new ArrayList<>();
                if (c.audit != c.audited) {
                    what.add(c.audit ? "its changes are audited" : "no longer audited");
                }
                if (c.own != c.owned) {
                    what.add(c.own ? "each user sees only their own records" : "no longer kept per user");
                }
                edit(path, after, c.model + ": " + (what.isEmpty() ? "the owner column" : String.join(", ", what)));
            }
        }
        if (viewer) {
            once("app/Http/Controllers/JrAudit/AuditLogController.php", "AuditLogController.php", "Audit trail: the page's controller");
            once("resources/views/jraudit/index.blade.php", page("Audit trail", resource("audit.blade.php")), "Audit trail: the page", true);
            once("public/vendor/jrpilot/jrpilot.css", "jrpilot.css", "The look of the menu, Users & roles and the Audit trail");
            routeBlock("audit", "Route::get('/audit', [\\App\\Http\\Controllers\\JrAudit\\AuditLogController::class, 'index'])->name('jraudit.index');\n",
                    "Audit trail: its route (one block, marked @jrpilot-audit)");
            accessRule();
        }
        if (tests && (anyAudit || anyOwn)) {
            put("tests/Feature/JrAuditTest.php", tests(anyAudit, anyOwn && p.userFactory), "Feature tests of the audit trail and ownership");
        }
        for (Choice c : models) {
            if (c.own && !c.owned) {
                notes.add(c.model + ": keep " + c.ownerColumn + " out of its forms; the owner is set from the logged-in user.");
            }
        }
        if (anyOwn) {
            notes.add("Ownership limits every query of those models while someone is logged in (lists, finds, route binding: another "
                    + "user's record answers 404). Model::withoutGlobalScope('owned-by-user') lifts it where all records are needed.");
        }
        return changes;
    }

    private boolean hasTable(String table) {
        DbSchema db = p.database();
        return db != null ? db.tables.stream().anyMatch(t -> t.name.equalsIgnoreCase(table)) : p.tables.containsKey(table);
    }

    /** Limits the Audit trail page to the super role when Routes & Access is there and no rule names it. */
    private void accessRule() {
        String text = current(AccessConfig.FILE);
        AccessConfig c = text.isEmpty() ? null : AccessConfig.parse(text);
        if (c == null) {
            notes.add("The Audit trail page (/audit) opens only on a local machine until Routes & Access limits who opens it: "
                    + "run Routes & Access (it gives the page to the super role).");
            return;
        }
        if (c.rule("jraudit.index", "audit") == null) {
            c.pages.put("jraudit.*", new ArrayList<>());
            edit(AccessConfig.FILE, text.contains("\r\n") ? c.php().replace("\n", "\r\n") : c.php(),
                    "Routes & Access: the Audit trail is for the " + (c.superRole.isEmpty() ? "super" : c.superRole) + " role");
        }
    }

    /** Adds or removes the trait (its "use" line in the class and its import). */
    static String trait(String php, String trait, boolean on) {
        String imp = "App\\Models\\Concerns\\" + trait;
        boolean has = uses(php, trait);
        if (on == has) {
            return on ? withImport(php, imp) : php;
        }
        if (on) {
            Matcher c = Pattern.compile("(?m)^(?:final\\s+|abstract\\s+)*class\\s+\\w+[^{]*\\{").matcher(php);
            if (!c.find()) {
                return php;
            }
            int at = c.end();
            Matcher u = Pattern.compile("\\G\\s*use\\s+[\\w\\\\, ]+;").matcher(php);
            u.region(at, php.length());
            String out;
            if (u.find()) {
                int semi = u.end() - 1;
                out = php.substring(0, semi) + ", " + trait + php.substring(semi);
            } else {
                String rest = php.substring(at).replaceFirst("^[ \\t]*\\n", "");
                out = php.substring(0, at) + "\n    use " + trait + ";\n" + (rest.stripLeading().startsWith("}") ? "" : "\n") + rest;
            }
            return withImport(out, imp);
        }
        // off: "use HasFactory, Audited;" -> "use HasFactory;"; "use Audited;" -> removed
        String out = php.replaceAll("(?m)^([ \\t]*use\\s+[\\w\\\\, ]*?),\\s*" + trait + "\\b", "$1")
                .replaceAll("(?m)^([ \\t]*use\\s+)" + trait + "\\s*,\\s*", "$1")
                .replaceAll("(?m)^[ \\t]*use\\s+" + trait + "\\s*;[ \\t]*\\n", "").replaceFirst("(?m)(^(?:final\\s+|abstract\\s+)*class\\s+\\w+[^{]*\\{)\\n[ \\t]*\\n", "$1\n");
        return out.replaceAll("(?m)^use\\s+" + Pattern.quote(imp) + "\\s*;[ \\t]*\\n", "");
    }

    /** Adds "use App\Models\Concerns\X;" with the other imports (once). */
    static String withImport(String php, String imp) {
        if (Pattern.compile("(?m)^use\\s+" + Pattern.quote(imp) + "\\s*;").matcher(php).find()) {
            return php;
        }
        Matcher last = Pattern.compile("(?m)^use\\s+[\\w\\\\]+(?:\\s+as\\s+\\w+)?\\s*;[ \\t]*$").matcher(php);
        int at = -1;
        int classAt = php.indexOf("\nclass ");
        while (last.find()) {
            if (classAt < 0 || last.start() < classAt) {
                at = last.end();
            }
        }
        if (at < 0) {
            Matcher ns = Pattern.compile("(?m)^namespace\\s+[\\w\\\\]+\\s*;[ \\t]*$").matcher(php);
            if (!ns.find()) {
                return php;
            }
            return php.substring(0, ns.end()) + "\n\nuse " + imp + ";" + php.substring(ns.end());
        }
        return php.substring(0, at) + "\nuse " + imp + ";" + php.substring(at);
    }

    /** protected $ownerColumn = '...'; when the column is not user_id (and the right one when it changed). */
    static String ownerProperty(String php, String column) {
        Matcher m = Pattern.compile("(?m)(?:^[ \\t]*/\\*\\*[^\\n]*\\*/[ \\t]*\\n)?^[ \\t]*protected\\s+(?:string\\s+)?\\$ownerColumn\\s*=\\s*['\"](\\w+)['\"]\\s*;[ \\t]*\\n?").matcher(php);
        if (m.find()) {
            if (column.equals("user_id")) {
                String a = php.substring(0, m.start());
                String b = php.substring(m.end());
                return a + (a.endsWith("\n\n") && b.startsWith("\n") ? b.substring(1) : b);
            }
            return m.group(1).equals(column) ? php : php.substring(0, m.start(1)) + column + php.substring(m.end(1));
        }
        if (column.equals("user_id")) {
            return php;
        }
        String out = PhpEdit.addProperty(php, "    /** The user the record belongs to (OwnedByUser). */\n    protected $ownerColumn = " + q(column) + ";");
        return out == null ? php : out;
    }

    private String ownerMigration(Choice c) {
        return "<?php\n\nuse Illuminate\\Database\\Migrations\\Migration;\nuse Illuminate\\Database\\Schema\\Blueprint;\n"
                + "use Illuminate\\Support\\Facades\\Schema;\n\nreturn new class extends Migration\n{\n"
                + "    public function up(): void\n    {\n        Schema::table(" + q(c.table) + ", function (Blueprint $table) {\n"
                + "            $table->foreignId(" + q(c.ownerColumn) + ")->nullable()->constrained('users')->nullOnDelete();\n"
                + "        });\n    }\n\n"
                + "    public function down(): void\n    {\n        Schema::table(" + q(c.table) + ", function (Blueprint $table) {\n"
                + "            $table->dropConstrainedForeignId(" + q(c.ownerColumn) + ");\n        });\n    }\n};\n";
    }

    String tests(boolean audit, boolean own) {
        StringBuilder b = new StringBuilder("<?php\n\nnamespace Tests\\Feature;\n\n");
        if (audit) {
            b.append("use App\\Models\\AuditLog;\nuse App\\Models\\Concerns\\Audited;\n");
        }
        if (own) {
            b.append("use App\\Models\\Concerns\\OwnedByUser;\nuse App\\Models\\User;\n");
        }
        b.append("use Illuminate\\Database\\Eloquent\\Model;\nuse Illuminate\\Database\\Schema\\Blueprint;\n");
        b.append("use Illuminate\\Foundation\\Testing\\RefreshDatabase;\nuse Illuminate\\Support\\Facades\\Schema;\nuse Tests\\TestCase;\n\n");
        b.append("/** The audit trail and ownership (made by JR NetBeans Pilot), on a table of their own. */\n");
        b.append("class JrAuditTest extends TestCase\n{\n    use RefreshDatabase;\n\n");
        b.append("    protected function setUp(): void\n    {\n        parent::setUp();\n");
        b.append("        Schema::create('jr_audit_test_rows', function (Blueprint $table) {\n");
        b.append("            $table->id();\n            $table->string('name');\n            $table->string('secret')->nullable();\n");
        b.append("            $table->unsignedBigInteger('user_id')->nullable();\n            $table->timestamps();\n        });\n    }\n\n");
        b.append("    private function row(): Model\n    {\n        return new class extends Model {\n");
        b.append("            use ").append(audit && own ? "Audited, OwnedByUser" : audit ? "Audited" : "OwnedByUser").append(";\n\n");
        b.append("            protected $table = 'jr_audit_test_rows';\n            protected $guarded = [];\n");
        b.append("            protected $hidden = ['secret'];\n        };\n    }\n");
        if (audit) {
            b.append("\n    public function test_adds_changes_and_deletes_are_written(): void\n    {\n");
            b.append("        $row = $this->row()->create(['name' => 'First', 'secret' => 'x']);\n");
            b.append("        $row->update(['name' => 'Second']);\n        $row->touch();\n        $row->delete();\n");
            b.append("        $logs = AuditLog::query()->orderBy('id')->get();\n");
            b.append("        $this->assertSame(['created', 'updated', 'deleted'], $logs->pluck('event')->all());\n");
            b.append("        $this->assertSame('First', $logs[0]->new_values['name']);\n");
            b.append("        $this->assertArrayNotHasKey('secret', $logs[0]->new_values);\n");
            b.append("        $this->assertSame(['name' => 'First'], $logs[1]->old_values);\n");
            b.append("        $this->assertSame(['name' => 'Second'], $logs[1]->new_values);\n");
            b.append("        $this->assertSame((string) $row->id, $logs[2]->auditable_id);\n    }\n");
        }
        if (own) {
            b.append("\n    public function test_each_user_sees_only_their_own_records(): void\n    {\n");
            b.append("        [$ana, $ben] = User::factory()->count(2)->create();\n");
            b.append("        $this->actingAs($ana);\n        $mine = $this->row()->create(['name' => 'Ana\\'s']);\n");
            b.append("        $this->assertSame($ana->id, (int) $mine->user_id);\n");
            b.append("        $this->actingAs($ben);\n        $this->row()->create(['name' => 'Ben\\'s', 'user_id' => $ana->id]);\n");
            b.append("        $this->assertSame(['Ben\\'s'], $this->row()->newQuery()->pluck('name')->all());\n");
            b.append("        $this->assertNull($this->row()->newQuery()->find($mine->id));\n");
            b.append("        auth()->logout();\n        $this->assertSame(2, $this->row()->newQuery()->count());\n    }\n");
        }
        b.append("}\n");
        return b.toString();
    }
}
