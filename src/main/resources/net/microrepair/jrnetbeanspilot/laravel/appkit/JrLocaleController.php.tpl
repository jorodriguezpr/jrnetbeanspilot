<?php

namespace App\Http\Controllers;

use Illuminate\Http\Request;
use Illuminate\Support\Facades\Schema;

/** The language switcher (JR NetBeans Pilot): keeps the language chosen, then goes back to the page. */
class JrLocaleController extends Controller
{
    public function __invoke(Request $request, string $locale)
    {
        abort_unless(array_key_exists($locale, (array) config('jrlang.locales', [])), 404);
        $request->session()->put('jrlocale', $locale);
        $user = $request->user();
        if ($user && Schema::hasColumn($user->getTable(), 'locale')) {
            $user->forceFill(['locale' => $locale])->save();
        }

        return redirect()->back(302, [], url('/'));
    }
}
