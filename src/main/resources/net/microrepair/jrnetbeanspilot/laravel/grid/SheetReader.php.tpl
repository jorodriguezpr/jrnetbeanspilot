<?php

namespace App\Support\JrGrid;

use RuntimeException;
use ZipArchive;

/**
 * Reads the files the grids of JR NetBeans Pilot import: CSV (comma, semicolon or tab; UTF-8 with or without BOM),
 * Excel .xlsx (the first sheet; only PHP's zip extension is needed) and JSON (a list of objects, or {"data": [...]}).
 * The first row (or the objects' keys) are the headings.
 */
class SheetReader
{
    /** @return array{headers: string[], rows: array<int, array>} */
    public static function read(string $path, string $extension): array
    {
        return match (strtolower($extension)) {
            'csv', 'txt' => self::csv($path),
            'xlsx' => self::xlsx($path),
            'json' => self::json($path),
            default => throw new RuntimeException('Import a .csv, .xlsx or .json file.'),
        };
    }

    private static function csv(string $path): array
    {
        $text = (string) file_get_contents($path);
        $text = preg_replace('/^\xEF\xBB\xBF/', '', $text);
        if (! mb_check_encoding($text, 'UTF-8')) {
            $text = mb_convert_encoding($text, 'UTF-8', 'Windows-1252');
        }
        $first = strtok($text, "\n") ?: '';
        $delimiter = ',';
        $best = substr_count($first, ',');
        foreach ([';', "\t", '|'] as $d) {
            if (substr_count($first, $d) > $best) {
                $best = substr_count($first, $d);
                $delimiter = $d;
            }
        }
        $h = fopen('php://temp', 'r+');
        fwrite($h, $text);
        rewind($h);
        $headers = null;
        $rows = [];
        while (($line = fgetcsv($h, 0, $delimiter, '"', '\\')) !== false) {
            if ($line === [null] || $line === ['']) {
                continue;
            }
            if ($headers === null) {
                $headers = array_map(fn ($v) => trim((string) $v), $line);
                continue;
            }
            $rows[] = array_slice(array_pad($line, count($headers), null), 0, count($headers));
        }
        fclose($h);

        return ['headers' => $headers ?? [], 'rows' => $rows];
    }

    private static function xlsx(string $path): array
    {
        if (! class_exists(ZipArchive::class)) {
            throw new RuntimeException('Reading Excel files needs the PHP zip extension (enable extension=zip in php.ini).');
        }
        $zip = new ZipArchive();
        if ($zip->open($path) !== true) {
            throw new RuntimeException('That is not an Excel .xlsx file.');
        }
        $shared = [];
        $ss = $zip->getFromName('xl/sharedStrings.xml');
        if ($ss !== false) {
            $x = simplexml_load_string($ss);
            foreach ($x->si as $si) {
                $text = '';
                if (isset($si->t)) {
                    $text = (string) $si->t;
                } else {
                    foreach ($si->r as $run) {
                        $text .= (string) $run->t;
                    }
                }
                $shared[] = $text;
            }
        }
        $sheet = $zip->getFromName('xl/worksheets/sheet1.xml');
        $zip->close();
        if ($sheet === false) {
            throw new RuntimeException('The Excel file has no first sheet.');
        }
        $x = simplexml_load_string($sheet);
        $table = [];
        foreach ($x->sheetData->row as $row) {
            $cells = [];
            foreach ($row->c as $c) {
                $col = self::index(preg_replace('/\d+/', '', (string) $c['r']));
                $t = (string) $c['t'];
                $v = $t === 'inlineStr' ? (string) $c->is->t : (string) $c->v;
                if ($t === 's') {
                    $v = $shared[(int) $v] ?? '';
                } elseif ($t === 'b') {
                    $v = $v === '1';
                } elseif ($t !== 'inlineStr' && $t !== 'str' && is_numeric($v)) {
                    $v = $v + 0;
                }
                $cells[$col] = $v;
            }
            if ($cells) {
                $max = max(array_keys($cells));
                $line = [];
                for ($i = 0; $i <= $max; $i++) {
                    $line[] = $cells[$i] ?? null;
                }
                $table[] = $line;
            }
        }
        $headers = array_map(fn ($v) => trim((string) $v), array_shift($table) ?? []);
        $rows = array_map(fn ($r) => array_slice(array_pad($r, count($headers), null), 0, count($headers)), $table);

        return ['headers' => $headers, 'rows' => $rows];
    }

    private static function json(string $path): array
    {
        $data = json_decode((string) file_get_contents($path), true);
        if (is_array($data) && isset($data['data']) && is_array($data['data'])) {
            $data = $data['data'];
        }
        if (! is_array($data) || ! array_is_list($data)) {
            throw new RuntimeException('The JSON file must hold a list of records: [{"name": "..."}, ...]');
        }
        $headers = [];
        foreach ($data as $rec) {
            foreach (array_keys((array) $rec) as $k) {
                if (! in_array((string) $k, $headers, true)) {
                    $headers[] = (string) $k;
                }
            }
        }
        $rows = [];
        foreach ($data as $rec) {
            $line = [];
            foreach ($headers as $k) {
                $v = ((array) $rec)[$k] ?? null;
                $line[] = is_array($v) ? json_encode($v) : $v;
            }
            $rows[] = $line;
        }

        return ['headers' => $headers, 'rows' => $rows];
    }

    /** A -> 0, Z -> 25, AA -> 26 */
    private static function index(string $letters): int
    {
        $n = 0;
        foreach (str_split(strtoupper($letters)) as $ch) {
            $n = $n * 26 + (ord($ch) - 64);
        }

        return max(0, $n - 1);
    }
}
