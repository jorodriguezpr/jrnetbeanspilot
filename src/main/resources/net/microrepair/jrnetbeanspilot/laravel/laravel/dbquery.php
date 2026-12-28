<?php
// JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo - https://microrepair.net
// Project: https://github.com/jorodriguezpr/jrnetbeanspilot
// Licensed under the Apache License, Version 2.0 (http://www.apache.org/licenses/LICENSE-2.0)
// SPDX-License-Identifier: Apache-2.0
//
// 0.18.0: the Query builder's preview. Runs the query class the builder made (the same code it writes), with the
// project's own connection, inside a transaction that is rolled back, and prints its SQL and its first rows as JSON
// after the line "@@JRQUERY@@". Usage: php dbquery.php <laravel-root> <class-file> <class> <params-json-file> [max-rows]

error_reporting(E_ALL & ~E_DEPRECATED & ~E_USER_DEPRECATED & ~E_NOTICE & ~E_WARNING);
ini_set('display_errors', 'stderr');

function jr_out(array $data): void
{
    fwrite(STDOUT, "\n@@JRQUERY@@\n" . json_encode($data, JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE | JSON_PARTIAL_OUTPUT_ON_ERROR) . "\n");
}

$root = $argv[1] ?? getcwd();
$file = $argv[2] ?? '';
$class = $argv[3] ?? '';
$params = json_decode(is_file($argv[4] ?? '') ? file_get_contents($argv[4]) : '{}', true) ?: [];
$max = max(1, min(500, (int) ($argv[5] ?? 50)));
try {
    chdir($root);
    require $root . '/vendor/autoload.php';
    $app = require $root . '/bootstrap/app.php';
    $app->make(Illuminate\Contracts\Console\Kernel::class)->bootstrap();
    require $file;
    $db = Illuminate\Support\Facades\DB::connection();
    $db->beginTransaction();
    try {
        $q = $class::query($params);
        $base = $q instanceof Illuminate\Database\Eloquent\Builder ? $q->toBase() : $q;
        $sql = $base->toSql();
        $bindings = $base->getBindings();
        $limit = $base->limit === null ? $max : min($base->limit, $max);
        $start = microtime(true);
        $rows = (clone $base)->limit($limit + 1)->get()->map(fn ($r) => (array) $r)->all();
        $ms = (int) round((microtime(true) - $start) * 1000);
        $more = count($rows) > $limit;
        $rows = array_slice($rows, 0, $limit);
        $columns = $rows ? array_keys($rows[0]) : [];
        jr_out(['sql' => $sql, 'bindings' => $bindings, 'columns' => $columns, 'rows' => $rows, 'more' => $more, 'ms' => $ms,
            'driver' => $db->getDriverName()]);
    } finally {
        $db->rollBack();
    }
} catch (Throwable $e) {
    jr_out(['error' => $e->getMessage()]);
}
