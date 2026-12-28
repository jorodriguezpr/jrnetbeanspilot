<?php

namespace App\Http\Controllers;

use Illuminate\Http\Request;

/**
 * The query pages of JR NetBeans Pilot's Query builder: /queries/{name} answers the rows of a class of app/Queries
 * as JSON, or as a CSV file with ?format=csv. The query's parameters come from the URL (?customer=3&from=2026-01-01).
 */
class JrQueryController extends Controller
{
    public function __invoke(Request $request)
    {
        $class = $request->route()->defaults['jrquery'] ?? null;
        abort_unless(is_string($class) && str_starts_with($class, 'App\\Queries\\') && class_exists($class), 404);
        // the rows may be anyone's: without Routes & Access (which limits who opens the page) only on a local machine
        if (! class_exists(\App\Support\JrAccess\Access::class) && ! app()->isLocal()) {
            abort(403, __('Limit who opens the query pages first (Routes & Access).'));
        }
        $names = array_keys(defined($class.'::PARAMS') ? $class::PARAMS : []);
        $params = array_intersect_key($request->query(), array_flip($names));
        $rows = $class::get($params);

        if ($request->query('format') === 'csv') {
            $name = class_basename($class).'-'.now()->format('Ymd-His').'.csv';

            return response()->streamDownload(function () use ($rows) {
                $out = fopen('php://output', 'w');
                fwrite($out, "\xEF\xBB\xBF");
                $first = true;
                foreach ($rows as $row) {
                    $row = (array) $row;
                    if ($first) {
                        fputcsv($out, array_keys($row));
                        $first = false;
                    }
                    fputcsv($out, array_values($row));
                }
                fclose($out);
            }, $name, ['Content-Type' => 'text/csv; charset=UTF-8']);
        }

        return response()->json(['data' => $rows->values(), 'params' => $names]);
    }
}
