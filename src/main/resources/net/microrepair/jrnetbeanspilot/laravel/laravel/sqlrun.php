<?php
// JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo - https://microrepair.net
// Project: https://github.com/jorodriguezpr/jrnetbeanspilot
// Licensed under the Apache License, Version 2.0 (http://www.apache.org/licenses/LICENSE-2.0)
// SPDX-License-Identifier: Apache-2.0
//
// 0.19.0 (no migrations mode): the Run button of a SQL script. The IDE splits the script into batches (the user has
// already seen them and confirmed); this runs them one by one on the project's own connection INSIDE ONE
// TRANSACTION: on the first error everything is rolled back (MySQL commits table changes by itself, the IDE says so
// before). A batch with a line "-- jrpilot:skip-if column|index|foreign <table> <name>" is skipped when that column,
// index or foreign key already exists (databases that cannot check it in SQL). Prints JSON after the line
// "@@JRSQLRUN@@". It prints no settings or passwords.
// Usage: php sqlrun.php <laravel-root> <batches-json-file> <connection or ""> info|run

error_reporting(E_ALL & ~E_DEPRECATED & ~E_USER_DEPRECATED & ~E_NOTICE & ~E_WARNING);
ini_set('display_errors', 'stderr');

function jr_out(array $data): void
{
    fwrite(STDOUT, "\n@@JRSQLRUN@@\n" . json_encode($data, JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE | JSON_PARTIAL_OUTPUT_ON_ERROR) . "\n");
}

$root = $argv[1] ?? getcwd();
$file = $argv[2] ?? '';
$wanted = $argv[3] ?? '';
$mode = $argv[4] ?? 'info';
try {
    chdir($root);
    require $root . '/vendor/autoload.php';
    $app = require $root . '/bootstrap/app.php';
    $app->make(Illuminate\Contracts\Console\Kernel::class)->bootstrap();
    $db = Illuminate\Support\Facades\DB::connection($wanted !== '' ? $wanted : null);
    $info = [
        'driver' => $db->getDriverName(),
        'connection' => $db->getName(),
        'database' => (string) $db->getDatabaseName(),
    ];
    if ($mode !== 'run') {
        jr_out($info);
        exit(0);
    }
    $batches = json_decode(is_file($file) ? (string) file_get_contents($file) : '[]', true);
    if (!is_array($batches)) {
        throw new RuntimeException('The batches file could not be read.');
    }
    $schema = $db->getSchemaBuilder();
    $exists = function (string $kind, string $table, string $name) use ($schema): bool {
        try {
            if ($kind === 'column') {
                return $schema->hasColumn($table, $name);
            }
            $list = $kind === 'foreign'
                ? (method_exists($schema, 'getForeignKeys') ? $schema->getForeignKeys($table) : [])
                : (method_exists($schema, 'getIndexes') ? $schema->getIndexes($table) : []);
            foreach ($list as $item) {
                if (strcasecmp((string) ($item['name'] ?? ''), $name) === 0) {
                    return true;
                }
            }
        } catch (Throwable $e) {
        }
        return false;
    };
    $done = 0;
    $skipped = 0;
    $db->beginTransaction();
    try {
        foreach ($batches as $i => $sql) {
            $sql = (string) $sql;
            $skip = false;
            if (preg_match_all('/^\s*--\s*jrpilot:skip-if\s+(column|index|foreign)\s+(\S+)\s+(\S+)\s*$/m', $sql, $m, PREG_SET_ORDER)) {
                foreach ($m as $c) {
                    if ($exists($c[1], $c[2], $c[3])) {
                        $skip = true;
                        break;
                    }
                }
            }
            if ($skip) {
                $skipped++;
            } else {
                $db->unprepared($sql);
            }
            $done++;
        }
        if ($db->transactionLevel() > 0) {
            $db->commit();
        }
        jr_out($info + ['ok' => true, 'run' => $done - $skipped, 'skipped' => $skipped, 'total' => count($batches)]);
    } catch (Throwable $e) {
        try {
            if ($db->transactionLevel() > 0) {
                $db->rollBack();
            }
        } catch (Throwable $ignored) {
        }
        jr_out($info + ['ok' => false, 'run' => $done, 'total' => count($batches), 'failed' => $done + 1,
            'error' => $e->getMessage()]);
    }
} catch (Throwable $e) {
    jr_out(['ok' => false, 'error' => $e->getMessage()]);
}
