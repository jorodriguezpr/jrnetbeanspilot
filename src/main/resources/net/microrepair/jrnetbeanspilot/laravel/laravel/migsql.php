<?php
// JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo - https://microrepair.net
// Project: https://github.com/jorodriguezpr/jrnetbeanspilot
// Licensed under the Apache License, Version 2.0 (http://www.apache.org/licenses/LICENSE-2.0)
// SPDX-License-Identifier: Apache-2.0
//
// 0.19.0 (no migrations mode): turns ONE migration file into the SQL the project's own connection would run for its
// up() method, and prints it as JSON after the line "@@JRMIGSQL@@". It uses Laravel's "pretend" mode: NOTHING is run
// on the database, no migrations table is made or read, and the migration is not recorded anywhere.
// Usage: php migsql.php <laravel-root> <migration-file>

error_reporting(E_ALL & ~E_DEPRECATED & ~E_USER_DEPRECATED & ~E_NOTICE & ~E_WARNING);
ini_set('display_errors', 'stderr');

function jr_out(array $data): void
{
    fwrite(STDOUT, "\n@@JRMIGSQL@@\n" . json_encode($data, JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE | JSON_PARTIAL_OUTPUT_ON_ERROR) . "\n");
}

// A binding written into the SQL text (schema statements rarely have any).
function jr_literal($v): string
{
    if ($v === null) {
        return 'NULL';
    }
    if (is_bool($v)) {
        return $v ? '1' : '0';
    }
    if (is_int($v) || is_float($v)) {
        return (string) $v;
    }
    if ($v instanceof DateTimeInterface) {
        $v = $v->format('Y-m-d H:i:s');
    }
    return "'" . str_replace("'", "''", (string) $v) . "'";
}

function jr_inline(string $sql, array $bindings): string
{
    if (!$bindings) {
        return $sql;
    }
    $out = '';
    $i = 0;
    $len = strlen($sql);
    $quote = null;
    for ($p = 0; $p < $len; $p++) {
        $ch = $sql[$p];
        if ($quote !== null) {
            $out .= $ch;
            if ($ch === $quote) {
                $quote = null;
            }
            continue;
        }
        if ($ch === "'" || $ch === '"') {
            $quote = $ch;
            $out .= $ch;
            continue;
        }
        if ($ch === '?' && $i < count($bindings)) {
            $out .= jr_literal($bindings[$i++]);
            continue;
        }
        $out .= $ch;
    }
    return $out;
}

$root = $argv[1] ?? getcwd();
$file = $argv[2] ?? '';
try {
    if (!is_file($file)) {
        throw new RuntimeException('The migration file was not found.');
    }
    chdir($root);
    require $root . '/vendor/autoload.php';
    $app = require $root . '/bootstrap/app.php';
    $app->make(Illuminate\Contracts\Console\Kernel::class)->bootstrap();

    $before = get_declared_classes();
    $migration = require $file;
    if (!is_object($migration)) {
        // an older named class: "class CreateOrdersTable extends Migration"
        foreach (array_diff(get_declared_classes(), $before) as $class) {
            if (is_subclass_of($class, Illuminate\Database\Migrations\Migration::class)) {
                $migration = new $class();
                break;
            }
        }
    }
    if (!is_object($migration) || !method_exists($migration, 'up')) {
        throw new RuntimeException('The file is not a migration with an up() method.');
    }

    $manager = $app->make('db');
    $name = method_exists($migration, 'getConnection') ? $migration->getConnection() : null;
    $connection = $manager->connection($name ?: null);
    $previous = $manager->getDefaultConnection();
    $manager->setDefaultConnection($connection->getName());
    try {
        // pretend: the statements are collected, none of them is sent to the database
        $queries = $connection->pretend(function () use ($migration) {
            $migration->up();
        });
    } finally {
        $manager->setDefaultConnection($previous);
    }
    $statements = [];
    foreach ($queries as $q) {
        $sql = trim(jr_inline((string) ($q['query'] ?? ''), (array) ($q['bindings'] ?? [])));
        if ($sql !== '') {
            $statements[] = $sql;
        }
    }
    jr_out([
        'driver' => $connection->getDriverName(),
        'connection' => $connection->getName(),
        'database' => (string) $connection->getDatabaseName(),
        'statements' => $statements,
    ]);
} catch (Throwable $e) {
    jr_out(['error' => $e->getMessage()]);
}
