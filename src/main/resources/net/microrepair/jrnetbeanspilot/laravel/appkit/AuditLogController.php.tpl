<?php

namespace App\Http\Controllers\JrAudit;

use App\Http\Controllers\Controller;
use App\Models\AuditLog;
use Illuminate\Http\Request;

/** The audit trail page (JR NetBeans Pilot): who changed what and when, with filters. */
class AuditLogController extends Controller
{
    public function index(Request $request)
    {
        // the page shows every change: without Routes & Access (which limits who opens it) only on a local machine
        if (! class_exists(\App\Support\JrAccess\Access::class) && ! app()->isLocal()) {
            abort(403, __('Limit who opens the audit trail first (Routes & Access).'));
        }
        $query = AuditLog::query()->with('user')->latest('id');
        foreach (['event', 'auditable_type', 'auditable_id', 'user_id'] as $field) {
            if ($request->filled($field)) {
                $query->where($field, $request->input($field));
            }
        }
        if ($request->filled('from')) {
            $query->where('created_at', '>=', $request->date('from')->startOfDay());
        }
        if ($request->filled('to')) {
            $query->where('created_at', '<=', $request->date('to')->endOfDay());
        }

        return view('jraudit.index', [
            'logs' => $query->paginate(25)->withQueryString(),
            'types' => AuditLog::query()->distinct()->orderBy('auditable_type')->pluck('auditable_type'),
        ]);
    }
}
