<?php

namespace App\Models\Concerns;

use Illuminate\Database\Eloquent\Builder;

/**
 * Record ownership (JR NetBeans Pilot): a new record gets the logged-in user as its owner, and each user sees,
 * changes and deletes only their own records. Roles that see every record: the super role and "see_all" of
 * config/jraccess.php (Routes & Access), or seesAllRecords() on the user class. With nobody logged in (console,
 * queues) nothing is limited. The owner column is user_id; a model can name another: protected $ownerColumn = 'owner_id';
 */
trait OwnedByUser
{
    public static function bootOwnedByUser(): void
    {
        static::creating(function ($model) {
            $column = $model->ownerColumn();
            if (auth()->check() && ($model->getAttribute($column) === null || ! static::ownerSeesAll(auth()->user()))) {
                $model->setAttribute($column, auth()->id());
            }
        });
        static::updating(function ($model) {
            $column = $model->ownerColumn();
            if (auth()->check() && $model->isDirty($column) && ! static::ownerSeesAll(auth()->user())) {
                $model->setAttribute($column, $model->getOriginal($column));
            }
        });
        static::addGlobalScope('owned-by-user', function (Builder $query) {
            $user = auth()->user();
            if (! $user || static::ownerSeesAll($user)) {
                return;
            }
            $model = $query->getModel();
            $query->where($model->qualifyColumn($model->ownerColumn()), $user->getAuthIdentifier());
        });
    }

    public function ownerColumn(): string
    {
        return property_exists($this, 'ownerColumn') ? $this->ownerColumn : 'user_id';
    }

    /** The user the record belongs to. */
    public function owner()
    {
        return $this->belongsTo(config('auth.providers.users.model', \App\Models\User::class), $this->ownerColumn());
    }

    protected static function ownerSeesAll($user): bool
    {
        if (class_exists(\App\Support\JrAccess\Access::class)) {
            return \App\Support\JrAccess\Access::seesAll($user);
        }

        return method_exists($user, 'seesAllRecords') && $user->seesAllRecords();
    }
}
