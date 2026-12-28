<?php

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;
use Illuminate\Support\Carbon;

/**
 * The language of every web page (JR NetBeans Pilot's Languages tool): the one chosen with the switcher, else the
 * user's "locale" column when the users have one, else the browser's (when config jrlang.detect is on), among
 * the languages of config/jrlang.php.
 */
class JrLocale
{
    public function handle(Request $request, Closure $next)
    {
        $locales = array_keys((array) config('jrlang.locales', []));
        if ($locales) {
            $locale = $request->hasSession() ? $request->session()->get('jrlocale') : null;
            $user = $request->user();
            if (! in_array($locale, $locales, true) && $user && isset($user->locale) && in_array($user->locale, $locales, true)) {
                $locale = $user->locale;
            }
            if (! in_array($locale, $locales, true) && config('jrlang.detect', true) && $request->header('Accept-Language')) {
                $locale = $request->getPreferredLanguage($locales);
            }
            if (in_array($locale, $locales, true)) {
                app()->setLocale($locale);
                Carbon::setLocale($locale);
            }
        }

        return $next($request);
    }
}
