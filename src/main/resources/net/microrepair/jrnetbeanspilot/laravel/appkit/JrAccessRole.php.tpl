<?php

namespace App\Console\Commands;

use Illuminate\Console\Command;

/** php artisan jraccess:role someone@example.com admin  (Routes & Access, JR NetBeans Pilot): gives a user a role. */
class JrAccessRole extends Command
{
    protected $signature = 'jraccess:role {email : The user\'s e-mail} {role? : One of the roles of config/jraccess.php (empty: the default role)}';

    protected $description = 'Give a user a role of config/jraccess.php';

    public function handle(): int
    {
        $roles = array_keys((array) config('jraccess.roles', []));
        $role = (string) $this->argument('role');
        if ($role !== '' && ! in_array($role, $roles, true)) {
            $this->error('Unknown role "'.$role.'". The roles: '.implode(', ', $roles));

            return self::FAILURE;
        }
        $class = config('auth.providers.users.model', \App\Models\User::class);
        $user = $class::query()->where('email', $this->argument('email'))->first();
        if (! $user) {
            $this->error('No user has the e-mail '.$this->argument('email'));

            return self::FAILURE;
        }
        $user->forceFill([config('jraccess.column', 'role') => $role === '' ? null : $role])->save();
        $this->info($user->email.' now has the role '.($role === '' ? '(default)' : $role).'.');

        return self::SUCCESS;
    }
}
