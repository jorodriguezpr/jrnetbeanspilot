<!DOCTYPE html>
<html lang="{{ str_replace('_', '-', app()->getLocale()) }}">
<head>
    <meta charset="utf-8">
    <title>{{ $title }}</title>
    <style>
        body { font-family: DejaVu Sans, Arial, Helvetica, sans-serif; font-size: 11px; color: #111; margin: 16px; }
        h1 { font-size: 16px; margin: 0 0 4px; }
        .meta { color: #666; margin-bottom: 10px; }
        table { width: 100%; border-collapse: collapse; }
        th, td { border: 1px solid #ccc; padding: 4px 6px; text-align: left; vertical-align: top; }
        th { background: #f1f5f9; }
        td.num { text-align: right; white-space: nowrap; }
        tfoot td { font-weight: bold; background: #f8fafc; }
        @media print { body { margin: 0; } .noprint { display: none; } }
    </style>
</head>
<body>
    <h1>{{ $title }}</h1>
    <div class="meta">{{ now()->format('Y-m-d H:i') }} &middot; {{ count($rows) }} {{ __('rows') }}</div>
    <table>
        <thead>
            <tr>
                @foreach ($headings as $h)
                    <th>{{ $h }}</th>
                @endforeach
            </tr>
        </thead>
        <tbody>
            @foreach ($rows as $row)
                <tr>
                    @foreach (array_values($row) as $i => $v)
                        <td @class(['num' => is_int($v) || is_float($v)])>{{ is_bool($v) ? ($v ? __('Yes') : __('No')) : $v }}</td>
                    @endforeach
                </tr>
            @endforeach
        </tbody>
        @if (! empty($totals))
            <tfoot>
                <tr>
                    @foreach (array_keys($headings) as $i)
                        <td class="num">{{ $totals[$i] ?? '' }}</td>
                    @endforeach
                </tr>
            </tfoot>
        @endif
    </table>
    @if ($autoPrint ?? false)
        <script>window.addEventListener('load', function () { window.print(); });</script>
    @endif
</body>
</html>
