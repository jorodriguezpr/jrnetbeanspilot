<?php

namespace App\Support\JrGrid;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Facades\Validator;
use Illuminate\Support\Str;
use RuntimeException;
use Throwable;

/**
 * Imports a CSV, Excel or JSON file into the model of a JR NetBeans Pilot grid, in two steps:
 * preview (the file is kept for a while; its headings are matched to the columns by name) and run (every row is
 * checked with the grid's own validation rules; new rows are added, or rows found by a key column are updated).
 * Shared by every grid; not written again once it is here.
 */
class GridImporter
{
    private const DIR = 'jrgrid-imports';

    /**
     * Keeps the uploaded file and answers its headings, the first rows and the suggested matching.
     *
     * @param  string[]  $columns  the columns that can be filled
     */
    public static function preview(UploadedFile $file, array $columns): array
    {
        $ext = strtolower($file->getClientOriginalExtension() ?: $file->extension());
        if (! in_array($ext, ['csv', 'txt', 'xlsx', 'json'], true)) {
            throw new RuntimeException('Import a .csv, .xlsx or .json file.');
        }
        self::cleanOld();
        $token = Str::random(32);
        $file->storeAs(self::DIR, $token.'.'.$ext, 'local');
        $sheet = SheetReader::read(self::path($token.'.'.$ext), $ext);
        $mapping = [];
        foreach ($sheet['headers'] as $h) {
            $mapping[$h] = self::match($h, $columns);
        }

        return [
            'token' => $token.'.'.$ext,
            'headers' => $sheet['headers'],
            'sample' => array_slice($sheet['rows'], 0, 10),
            'count' => count($sheet['rows']),
            'mapping' => $mapping,
        ];
    }

    /**
     * Imports the kept file.
     *
     * @param  class-string<Model>  $model
     * @param  array<string, string>  $mapping  heading => column ('' = not imported)
     * @param  string  $mode  insert | update | upsert
     * @param  callable(?Model): array  $rules  the validation rules (the row found for update/upsert, or null)
     * @param  array<string, string>  $types  column => type (date, datetime, boolean, integer, decimal ...)
     */
    public static function run(string $token, string $model, array $mapping, string $mode, ?string $key, callable $rules,
        array $types, bool $allOrNothing): array
    {
        if (! preg_match('/^[A-Za-z0-9]{32}\.(csv|txt|xlsx|json)$/', $token) || ! is_file(self::path($token))) {
            throw new RuntimeException('The file is no longer there: choose it again.');
        }
        if (! in_array($mode, ['insert', 'update', 'upsert'], true)) {
            throw new RuntimeException('Choose how to import: add, update or both.');
        }
        if ($mode !== 'insert' && ($key === null || ! in_array($key, $mapping, true))) {
            throw new RuntimeException('To update rows, choose the key column and match a heading of the file to it.');
        }
        $sheet = SheetReader::read(self::path($token), pathinfo($token, PATHINFO_EXTENSION));
        $report = ['inserted' => 0, 'updated' => 0, 'skipped' => 0, 'errors' => [], 'rows' => count($sheet['rows'])];
        $work = function () use ($sheet, $model, $mapping, $mode, $key, $rules, $types, &$report, $allOrNothing) {
            foreach ($sheet['rows'] as $n => $line) {
                $data = [];
                foreach ($sheet['headers'] as $i => $h) {
                    $col = $mapping[$h] ?? '';
                    if ($col !== '' && $col !== null) {
                        $data[$col] = self::value($line[$i] ?? null, $types[$col] ?? 'string');
                    }
                }
                if (! array_filter($data, fn ($v) => $v !== null && $v !== '')) {
                    $report['skipped']++;
                    continue;
                }
                $found = $mode !== 'insert' && ($data[$key] ?? null) !== null ? $model::where($key, $data[$key])->first() : null;
                if ($mode === 'update' && ! $found) {
                    $report['skipped']++;
                    self::error($report, $n + 2, ['No row has '.$key.' = '.$data[$key].'.']);
                    continue;
                }
                if ($mode === 'insert' && $key && ($data[$key] ?? null) !== null && $model::where($key, $data[$key])->exists()) {
                    $report['skipped']++;
                    self::error($report, $n + 2, ['A row with '.$key.' = '.$data[$key].' is already there.']);
                    continue;
                }
                $ruleSet = array_intersect_key($rules($found), $data);
                $v = Validator::make($data, $ruleSet);
                if ($v->fails()) {
                    $report['skipped']++;
                    self::error($report, $n + 2, $v->errors()->all());
                    continue;
                }
                $row = $found ?? new $model();
                $row->forceFill($v->validated() + array_diff_key($data, $ruleSet))->save();
                $found ? $report['updated']++ : $report['inserted']++;
            }
            if ($allOrNothing && $report['errors']) {
                throw new RuntimeException('rollback');
            }
        };
        try {
            DB::transaction($work);
        } catch (RuntimeException $e) {
            if ($e->getMessage() !== 'rollback') {
                throw $e;
            }
            $report['inserted'] = $report['updated'] = 0;
            $report['skipped'] = $report['rows'];
            $report['rolledBack'] = true;
        }
        Storage::disk('local')->delete(self::DIR.'/'.$token);

        return $report;
    }

    /** A file value as the column's type: "" -> null, yes/no -> bool, Excel day numbers -> dates. */
    private static function value(mixed $v, string $type): mixed
    {
        if (is_string($v)) {
            $v = trim($v);
        }
        if ($v === '' || $v === null) {
            return null;
        }
        switch ($type) {
            case 'boolean':
                return in_array(mb_strtolower((string) $v), ['1', 'true', 'yes', 'y', 'si', 'sí', 's', 'x'], true);
            case 'date':
            case 'datetime':
                if (is_numeric($v) && $v > 20000 && $v < 80000) {
                    $ts = (int) round(($v - 25569) * 86400);

                    return gmdate($type === 'date' ? 'Y-m-d' : 'Y-m-d H:i:s', $ts);
                }

                return $v;
            case 'integer':
            case 'foreign':
                return is_numeric($v) ? (int) $v : $v;
            case 'decimal':
                return is_numeric($v) ? $v + 0 : (is_numeric(str_replace(',', '.', (string) $v)) ? str_replace(',', '.', (string) $v) + 0 : $v);
            default:
                return is_scalar($v) ? (string) $v : json_encode($v);
        }
    }

    /** The column a heading names: "Invoice Number" -> invoice_number. */
    private static function match(string $heading, array $columns): string
    {
        $h = Str::snake(Str::ascii(trim($heading)));
        $h = trim(preg_replace('/[^a-z0-9]+/', '_', strtolower($h)), '_');
        foreach ($columns as $c) {
            if ($c === $h || str_replace('_', '', $c) === str_replace('_', '', $h)) {
                return $c;
            }
        }

        return '';
    }

    private static function error(array &$report, int $line, array $messages): void
    {
        if (count($report['errors']) < 500) {
            $report['errors'][] = ['row' => $line, 'messages' => array_values($messages)];
        }
    }

    private static function path(string $name): string
    {
        return Storage::disk('local')->path(self::DIR.'/'.$name);
    }

    /** Files left from imports more than a day old are removed. */
    private static function cleanOld(): void
    {
        try {
            foreach (Storage::disk('local')->files(self::DIR) as $f) {
                if (Storage::disk('local')->lastModified($f) < time() - 86400) {
                    Storage::disk('local')->delete($f);
                }
            }
        } catch (Throwable $e) {
            // nothing to clean
        }
    }
}
