<?php

namespace App\Support\JrGrid;

use Illuminate\Database\Eloquent\Builder;
use Illuminate\Http\Request;

/**
 * The server side of the data grids made by JR NetBeans Pilot (the DataTables protocol): the search box, the column
 * filters, sorting, paging and the footer totals, on any Eloquent query. Shared by every grid of the application.
 * It is not written again once it is here, so it can be changed.
 */
class GridQuery
{
    /** Types searched with LIKE; the other types are matched exactly. */
    private const TEXT = ['string', 'text', 'email', 'url', 'enum', 'uuid'];

    /**
     * Search box and column filters.
     *
     * @param  array<string, array{search?: bool, sort?: bool, type?: string}>  $columns
     */
    public static function filter(Builder $query, Request $request, array $columns): Builder
    {
        self::fixed($query, $request, $columns);
        $search = trim((string) ($request->input('search.value') ?? $request->input('q', '')));
        if ($search !== '') {
            $query->where(function (Builder $q) use ($columns, $search) {
                foreach ($columns as $name => $c) {
                    if (empty($c['search'])) {
                        continue;
                    }
                    $type = $c['type'] ?? 'string';
                    if (in_array($type, self::TEXT, true)) {
                        $q->orWhere($q->qualifyColumn($name), 'like', '%'.self::like($search).'%');
                    } elseif (is_numeric($search) && in_array($type, ['integer', 'decimal', 'foreign'], true)) {
                        $q->orWhere($q->qualifyColumn($name), $search);
                    }
                }
            });
        }
        foreach ((array) $request->input('columns', []) as $col) {
            $name = is_array($col) ? ($col['data'] ?? null) : null;
            $value = is_array($col) ? trim((string) ($col['search']['value'] ?? '')) : '';
            if ($value === '' || ! is_string($name) || empty($columns[$name]['search'])) {
                continue;
            }
            $type = $columns[$name]['type'] ?? 'string';
            if ($type === 'boolean') {
                $query->where($query->qualifyColumn($name), in_array(strtolower($value), ['1', 'true', 'yes', 'si', 'sí'], true));
            } elseif (in_array($type, self::TEXT, true)) {
                $query->where($query->qualifyColumn($name), 'like', '%'.self::like($value).'%');
            } else {
                $query->where($query->qualifyColumn($name), $value);
            }
        }

        return $query;
    }

    /**
     * A grid inside a parent's page shows only that parent's rows: fixed[customer_id]=5 (foreign key columns only).
     */
    public static function fixed(Builder $query, Request $request, array $columns): Builder
    {
        foreach ((array) $request->input('fixed', []) as $name => $value) {
            if (is_string($name) && ($columns[$name]['type'] ?? '') === 'foreign' && is_scalar($value)) {
                $query->where($query->qualifyColumn($name), $value);
            }
        }

        return $query;
    }

    /** Sorting by the columns the request names (only sortable ones), else by the key, newest first. */
    public static function order(Builder $query, Request $request, array $columns, string $key): Builder
    {
        $sorted = false;
        foreach ((array) $request->input('order', []) as $o) {
            $i = (int) ($o['column'] ?? -1);
            $name = $o['name'] ?? $request->input("columns.$i.data");
            if (is_string($name) && ! empty($columns[$name]['sort'])) {
                $query->orderBy($query->qualifyColumn($name), strtolower((string) ($o['dir'] ?? '')) === 'desc' ? 'desc' : 'asc');
                $sorted = true;
            }
        }
        if (! $sorted) {
            $query->orderBy($query->qualifyColumn($key), 'desc');
        }

        return $query;
    }

    /**
     * The answer of the grid's data URL: draw, recordsTotal, recordsFiltered, data (rows made by $row) and totals.
     *
     * @param  string[]  $totals  columns summed over all the filtered rows
     */
    public static function data(Builder $query, Request $request, array $columns, string $key, callable $row, array $totals = []): array
    {
        $all = self::fixed(clone $query, $request, $columns)->toBase()->getCountForPagination();
        self::filter($query, $request, $columns);
        $filtered = (clone $query)->toBase()->getCountForPagination();
        $sums = [];
        foreach ($totals as $t) {
            $sums[$t] = (float) (clone $query)->sum($query->qualifyColumn($t));
        }
        self::order($query, $request, $columns, $key);
        $length = (int) $request->input('length', 25);
        $length = $length < 0 ? 5000 : min(max($length, 1), 1000);
        $rows = $query->skip(max(0, (int) $request->input('start', 0)))->take($length)->get();

        return [
            'draw' => (int) $request->input('draw', 0),
            'recordsTotal' => $all,
            'recordsFiltered' => $filtered,
            'data' => $rows->map($row)->values()->all(),
            'totals' => $sums,
        ];
    }

    private static function like(string $s): string
    {
        return str_replace(['\\', '%', '_'], ['\\\\', '\\%', '\\_'], $s);
    }
}
