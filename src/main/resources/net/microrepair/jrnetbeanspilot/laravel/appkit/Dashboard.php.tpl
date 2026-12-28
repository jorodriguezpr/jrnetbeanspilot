<?php

namespace App\Support\JrDashboard;

use Illuminate\Database\Eloquent\Builder;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Route;

/**
 * The dashboard of config/jrdashboard.php (made by JR NetBeans Pilot's Dashboard builder): numbers, charts, the
 * latest records and saved queries. Every widget reads through its model, so the model's scopes (such as record
 * ownership) apply: each user sees the numbers of what they may see.
 */
class Dashboard
{
    /** The widgets the user may see, each with what it shows (or an error). */
    public static function widgets($user = null): array
    {
        $out = [];
        foreach ((array) config('jrdashboard.widgets', []) as $i => $w) {
            if (! static::visible($w, $user)) {
                continue;
            }
            $w = (array) $w + ['type' => 'stat', 'label' => '', 'width' => 1];
            $item = ['id' => 'w'.$i, 'type' => $w['type'], 'label' => __($w['label']), 'width' => (int) $w['width'],
                'chart' => $w['chart'] ?? ($w['type'] === 'chart' ? 'bar' : 'table'), 'format' => $w['format'] ?? 'number',
                'link' => static::link($w['link'] ?? '')];
            try {
                $item += match ($w['type']) {
                    'stat' => static::stat($w),
                    'chart' => static::chart($w),
                    'list' => static::latest($w),
                    'query' => static::query($w),
                    default => throw new \InvalidArgumentException('Unknown widget '.$w['type']),
                };
            } catch (\Throwable $e) {
                report($e);
                $item['error'] = app()->hasDebugModeEnabled() ? $e->getMessage() : __('This could not be shown.');
            }
            $out[] = $item;
        }

        return $out;
    }

    /** A widget with roles is shown only to them (Routes & Access); one without roles to everyone who opens the page. */
    protected static function visible($w, $user): bool
    {
        $roles = (array) ($w['roles'] ?? []);
        if (! $roles) {
            return true;
        }
        if (! $user || ! class_exists(\App\Support\JrAccess\Access::class)) {
            return false;
        }
        $mine = \App\Support\JrAccess\Access::roles($user);
        $super = (string) config('jraccess.super', '');

        return ($super !== '' && in_array($super, $mine, true)) || (bool) array_intersect($roles, $mine);
    }

    protected static function link(string $route): ?string
    {
        if ($route === '' || ! Route::has($route)) {
            return null;
        }
        if (class_exists(\App\Support\JrAccess\Access::class) && ! \App\Support\JrAccess\Access::can($route)) {
            return null;
        }

        return route($route);
    }

    /** The model's query with the widget's filters ([column, operator, value], ...). */
    protected static function base(array $w): Builder
    {
        $model = str_contains($w['model'], '\\') ? $w['model'] : 'App\\Models\\'.$w['model'];
        $query = $model::query();
        foreach ((array) ($w['where'] ?? []) as $f) {
            [$column, $op, $value] = array_pad((array) $f, 3, null);
            match ($op) {
                'is empty' => $query->whereNull($column),
                'is not empty' => $query->whereNotNull($column),
                'in' => $query->whereIn($column, array_map('trim', explode(',', (string) $value))),
                default => $query->where($column, $op ?: '=', $value),
            };
        }

        return $query;
    }

    protected static function measure(Builder $query, array $w): string
    {
        $m = $w['measure'] ?? 'count';
        if ($m === 'count' || empty($w['column'])) {
            return 'count(*)';
        }
        abort_unless(in_array($m, ['sum', 'avg', 'min', 'max'], true), 500, 'Unknown measure '.$m);

        return $m.'('.$query->getQuery()->getGrammar()->wrap($w['column']).')';
    }

    /** [from, to] of a period: today, week, month, year, 7d, 30d, 90d, or all (null). $back: the same span one period before. */
    protected static function span(string $period, bool $back = false): ?array
    {
        $now = Carbon::now();
        $from = match ($period) {
            'today' => $now->copy()->startOfDay(),
            'week' => $now->copy()->startOfWeek(),
            'month' => $now->copy()->startOfMonth(),
            'year' => $now->copy()->startOfYear(),
            '7d' => $now->copy()->subDays(7),
            '30d' => $now->copy()->subDays(30),
            '90d' => $now->copy()->subDays(90),
            default => null,
        };
        if (! $from) {
            return null;
        }
        if (! $back) {
            return [$from, $now];
        }

        return match ($period) {
            'today' => [$from->subDay(), $now->subDay()],
            'week' => [$from->subWeek(), $now->subWeek()],
            'month' => [$from->subMonthNoOverflow(), $now->subMonthNoOverflow()],
            'year' => [$from->subYear(), $now->subYear()],
            default => [$from->copy()->subDays((int) rtrim($period, 'd')), $from],
        };
    }

    protected static function stat(array $w): array
    {
        $period = $w['period'] ?? 'all';
        $date = $w['date'] ?? 'created_at';
        $run = function (?array $span) use ($w, $date) {
            $query = static::base($w);
            if ($span) {
                $query->whereBetween($date, $span);
            }
            $v = $query->toBase()->selectRaw(static::measure($query, $w).' as v')->value('v');

            return $v === null ? 0 : $v + 0;
        };
        $value = $run(static::span($period));
        $out = ['value' => $value, 'text' => static::format($value, $w['format'] ?? 'number')];
        if (! empty($w['compare']) && $period !== 'all') {
            $before = $run(static::span($period, true));
            $out['before'] = $before;
            $out['change'] = $before == 0 ? null : round(($value - $before) / abs($before) * 100, 1);
        }

        return $out;
    }

    /** The SQL of a date's month (YYYY-MM) or day (YYYY-MM-DD) on this connection's database. */
    protected static function bucket(Builder $query, string $column, string $by): string
    {
        $col = $query->getQuery()->getGrammar()->wrap($column);
        $day = $by === 'day';

        return match ($query->getQuery()->getConnection()->getDriverName()) {
            'sqlite' => "strftime('".($day ? '%Y-%m-%d' : '%Y-%m')."', $col)",
            'pgsql' => "to_char($col, '".($day ? 'YYYY-MM-DD' : 'YYYY-MM')."')",
            'sqlsrv' => "format($col, '".($day ? 'yyyy-MM-dd' : 'yyyy-MM')."')",
            default => "date_format($col, '".($day ? '%Y-%m-%d' : '%Y-%m')."')",
        };
    }

    protected static function chart(array $w): array
    {
        $by = $w['by'] ?? 'month';
        $query = static::base($w);
        $measure = static::measure($query, $w);
        if ($by === 'month' || $by === 'day') {
            $date = $w['date'] ?? 'created_at';
            $n = max(1, min(366, (int) ($w[$by === 'day' ? 'days' : 'months'] ?? ($by === 'day' ? 30 : 12))));
            $start = $by === 'day' ? Carbon::now()->subDays($n - 1)->startOfDay() : Carbon::now()->startOfMonth()->subMonthsNoOverflow($n - 1);
            $expr = static::bucket($query, $date, $by);
            $found = $query->where($date, '>=', $start)->toBase()->selectRaw("$expr as k, $measure as v")->groupByRaw($expr)
                ->pluck('v', 'k')->all();
            $labels = [];
            $values = [];
            for ($i = 0; $i < $n; $i++) {
                $d = $by === 'day' ? $start->copy()->addDays($i) : $start->copy()->addMonthsNoOverflow($i);
                $k = $d->format($by === 'day' ? 'Y-m-d' : 'Y-m');
                $labels[] = $by === 'day' ? $d->isoFormat('MMM D') : $d->isoFormat('MMM YYYY');
                $values[] = isset($found[$k]) ? $found[$k] + 0 : 0;
            }

            return ['labels' => $labels, 'values' => $values];
        }
        $limit = max(1, min(50, (int) ($w['limit'] ?? 10)));
        $col = $query->getQuery()->getGrammar()->wrap($by);
        $rows = $query->toBase()->selectRaw("$col as k, $measure as v")->groupBy($by)->orderByDesc('v')->limit($limit)->get();
        $names = static::names($w['labels'][$by] ?? null, $rows->pluck('k')->all());

        return ['labels' => $rows->map(fn ($r) => static::name($r->k, $names))->all(), 'values' => $rows->map(fn ($r) => $r->v + 0)->all()];
    }

    /** The names of foreign keys: [table, key, name column] for the ids found. */
    protected static function names(?array $labels, array $ids): array
    {
        if (! $labels || ! $ids) {
            return [];
        }
        [$table, $key, $name] = $labels;

        return DB::table($table)->whereIn($key, array_filter($ids, fn ($v) => $v !== null))->pluck($name, $key)->all();
    }

    protected static function name($value, array $names): string
    {
        if ($value === null || $value === '') {
            return __('(none)');
        }
        if (is_bool($value)) {
            return $value ? __('Yes') : __('No');
        }

        return (string) ($names[$value] ?? $value);
    }

    protected static function latest(array $w): array
    {
        $query = static::base($w);
        $columns = (array) ($w['columns'] ?? []);
        $order = $w['order'] ?? null;
        if ($order) {
            $query->orderByDesc($order);
        } else {
            $query->latest($query->getModel()->getKeyName());
        }
        $records = $query->limit(max(1, min(50, (int) ($w['limit'] ?? 5))))->get();
        $names = [];
        foreach ((array) ($w['labels'] ?? []) as $column => $l) {
            $names[$column] = static::names($l, $records->pluck($column)->all());
        }
        $rows = $records->map(function ($r) use ($columns, $names) {
            $row = [];
            foreach ($columns as $c) {
                $v = $r->getAttribute($c);
                $row[] = isset($names[$c]) ? static::name($v, $names[$c])
                    : ($v instanceof \DateTimeInterface ? $v->format('Y-m-d H:i') : (is_bool($v) ? ($v ? __('Yes') : __('No')) : $v));
            }

            return $row;
        })->all();
        $headings = array_map(fn ($c) => __(($w['headings'][$c] ?? null) ?: ucfirst(str_replace(['_id', '_'], ['', ' '], $c))), $columns);

        return ['headings' => $headings, 'rows' => $rows];
    }

    /** A saved query of app/Queries: as a table, or as a chart of one column by another. */
    protected static function query(array $w): array
    {
        $class = 'App\\Queries\\'.$w['query'];
        $rows = $class::get((array) ($w['params'] ?? []))->take(max(1, min(200, (int) ($w['limit'] ?? 10))))->map(fn ($r) => (array) $r);
        if (($w['chart'] ?? 'table') === 'table') {
            $headings = $rows->isEmpty() ? [] : array_keys($rows->first());

            return ['headings' => array_map(fn ($h) => __(ucfirst(str_replace('_', ' ', $h))), $headings), 'rows' => $rows->map(fn ($r) => array_values($r))->all()];
        }
        $label = $w['labelColumn'] ?? null;
        $value = $w['valueColumn'] ?? null;

        return ['labels' => $rows->map(fn ($r) => (string) ($r[$label] ?? reset($r)))->all(),
            'values' => $rows->map(fn ($r) => ($r[$value] ?? end($r)) + 0)->all()];
    }

    public static function format($value, string $format): string
    {
        return match ($format) {
            'money' => number_format((float) $value, 2),
            'percent' => number_format((float) $value, 1).'%',
            'decimal' => number_format((float) $value, 2),
            default => is_float($value) && floor($value) != $value ? number_format($value, 2) : number_format((float) $value),
        };
    }
}
