<?php

namespace App\Http\Middleware;

use App\Support\JrAccess\Access;
use Closure;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Route;

/** Checks every page against config/jraccess.php: 403 when the user's roles may not open it (guests go to the login page). */
class JrAccess
{
    public function handle(Request $request, Closure $next)
    {
        $route = $request->route();
        $name = $route ? $route->getName() : null;
        if (Access::allows($request->user(), $name, $request->path())) {
            return $next($request);
        }
        if (! $request->user()) {
            if ($request->expectsJson()) {
                abort(401, __('Log in to open this page.'));
            }
            if (Route::has('login')) {
                return redirect()->guest(route('login'));
            }
        }
        abort(403, __('You may not open this page.'));
    }
}
