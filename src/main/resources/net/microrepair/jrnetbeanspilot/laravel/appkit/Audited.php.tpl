<?php

namespace App\Models\Concerns;

use App\Models\AuditLog;
use Illuminate\Database\Eloquent\SoftDeletes;

/**
 * Audit trail (JR NetBeans Pilot): every add, change, delete (and restore) of the model is written to audit_logs
 * with who did it, the old and the new values, the page and the IP address. Hidden attributes (password ...) and
 * the names in $auditExclude are not written. A failed audit write is reported to the log and does not stop the save.
 */
trait Audited
{
    public static function bootAudited(): void
    {
        static::created(fn ($model) => $model->writeAudit('created', [], $model->auditValues($model->getAttributes())));
        static::updated(function ($model) {
            $new = $model->auditValues($model->getChanges());
            unset($new[$model->getUpdatedAtColumn() ?? 'updated_at']);
            if ($new) {
                $model->writeAudit('updated', array_intersect_key($model->auditValues($model->getOriginal()), $new), $new);
            }
        });
        static::deleted(function ($model) {
            $model->writeAudit('deleted', $model->auditValues($model->getAttributes()), []);
        });
        if (in_array(SoftDeletes::class, class_uses_recursive(static::class), true)) {
            static::restored(fn ($model) => $model->writeAudit('restored', [], $model->auditValues($model->getAttributes())));
        }
    }

    /** The history of this record, the newest first. */
    public function audits()
    {
        return $this->morphMany(AuditLog::class, 'auditable')->latest('id');
    }

    /** The attributes as written to the log: without hidden ones and $auditExclude; dates and objects as text. */
    protected function auditValues(array $values): array
    {
        $skip = array_merge($this->getHidden(), ['password', 'remember_token'],
            property_exists($this, 'auditExclude') ? (array) $this->auditExclude : []);
        $out = [];
        foreach ($values as $key => $value) {
            if (in_array($key, $skip, true)) {
                continue;
            }
            if ($value instanceof \DateTimeInterface) {
                $value = $value->format('Y-m-d H:i:s');
            } elseif ($value instanceof \BackedEnum) {
                $value = $value->value;
            } elseif (is_object($value) || is_array($value)) {
                $value = json_encode($value);
            }
            $out[$key] = $value;
        }

        return $out;
    }

    protected function writeAudit(string $event, array $old, array $new): void
    {
        try {
            $request = app()->runningInConsole() ? null : request();
            AuditLog::create([
                'user_id' => auth()->id(),
                'event' => $event,
                'auditable_type' => $this->getMorphClass(),
                'auditable_id' => (string) $this->getKey(),
                'old_values' => $old ?: null,
                'new_values' => $new ?: null,
                'url' => $request ? mb_substr($request->fullUrl(), 0, 2000) : 'console',
                'ip' => $request?->ip(),
                'user_agent' => $request ? mb_substr((string) $request->userAgent(), 0, 500) : null,
            ]);
        } catch (\Throwable $e) {
            report($e);
        }
    }
}
