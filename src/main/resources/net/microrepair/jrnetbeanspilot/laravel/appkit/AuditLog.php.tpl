<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

/** One line of the audit trail (written by the Audited trait). */
class AuditLog extends Model
{
    public const UPDATED_AT = null;

    protected $guarded = [];

    protected $casts = [
        'old_values' => 'array',
        'new_values' => 'array',
    ];

    public function user()
    {
        return $this->belongsTo(config('auth.providers.users.model', User::class));
    }

    public function auditable()
    {
        return $this->morphTo();
    }
}
