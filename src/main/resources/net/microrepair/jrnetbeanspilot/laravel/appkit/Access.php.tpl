<?php

namespace App\Support\JrAccess;

use Illuminate\Support\Str;

/**
 * Who may open each page: the rules of config/jraccess.php (made by JR NetBeans Pilot's "Routes & Access").
 * A rule's key is a route name or a pattern (orders.*), or a URL pattern starting with / (/reports/*).
 * Its value is the roles that may open the page; "guest" means not logged in. The most exact rule wins.
 */
class Access
{
    /** The roles of a user: jrRoles() when the user class has it, the roles of spatie/laravel-permission, or the role column. */
    public static function roles($user): array
    {
        if (! $user) {
            return ['guest'];
        }
        if (method_exists($user, 'jrRoles')) {
            return array_values(array_filter((array) $user->jrRoles()));
        }
        if (method_exists($user, 'getRoleNames')) {
            return $user->getRoleNames()->all();
        }
        $role = $user->getAttribute(config('jraccess.column', 'role'));
        if ($role === null || $role === '') {
            $role = config('jraccess.default_role', '');
        }

        return array_values(array_filter(array_map('trim', explode(',', (string) $role))));
    }

    /** The roles of the most exact rule that matches the route name or the URL; null when no rule does. */
    public static function rule(?string $name, string $path): ?array
    {
        $path = '/'.ltrim($path, '/');
        $best = null;
        $score = -1;
        foreach ((array) config('jraccess.pages', []) as $pattern => $roles) {
            $pattern = (string) $pattern;
            $subject = str_starts_with($pattern, '/') ? $path : $name;
            if ($subject === null || $subject === '' || ! Str::is($pattern, $subject)) {
                continue;
            }
            $s = str_contains($pattern, '*') ? strlen(str_replace('*', '', $pattern)) : 100000 + strlen($pattern);
            if ($s > $score) {
                $best = array_values((array) $roles);
                $score = $s;
            }
        }

        return $best;
    }

    /** May the user (null: a guest) open the route with this name and URL? */
    public static function allows($user, ?string $name, string $path = ''): bool
    {
        foreach ((array) config('jraccess.open', []) as $open) {
            if ($name !== null && $name !== '' && Str::is($open, $name)) {
                return true;
            }
        }
        $roles = static::roles($user);
        $super = (string) config('jraccess.super', 'admin');
        if ($user && $super !== '' && in_array($super, $roles, true)) {
            return true;
        }
        $rule = static::rule($name, $path);
        if ($rule === null) {
            $default = config('jraccess.default', 'allow');

            return $default === 'allow' || ($default === 'auth' && $user !== null);
        }

        return count(array_intersect($roles, $rule)) > 0;
    }

    /** For Blade (@jrcan('orders.index')) and the menu: may the user open the page with this route name? */
    public static function can(?string $routeName, $user = null): bool
    {
        $user ??= auth()->user();
        $route = $routeName ? app('router')->getRoutes()->getByName($routeName) : null;

        return static::allows($user, $routeName, $route ? $route->uri() : '');
    }

    /** Does the user see every record of the models kept per user (OwnedByUser)? The super role and "see_all" roles do. */
    public static function seesAll($user): bool
    {
        if (! $user) {
            return false;
        }

        return count(array_intersect(static::roles($user),
            array_merge([(string) config('jraccess.super', 'admin')], (array) config('jraccess.see_all', [])))) > 0;
    }
}
