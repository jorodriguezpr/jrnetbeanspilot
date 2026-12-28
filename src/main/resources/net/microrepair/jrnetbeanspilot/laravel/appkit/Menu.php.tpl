<?php

namespace App\Support\JrMenu;

use Illuminate\Support\Facades\Route;

/**
 * The menu of config/jrmenu.php (made by JR NetBeans Pilot's "Menu Editor"), as the user sees it: a page whose route
 * is gone, or that the user may not open (Routes & Access), is left out; a group with nothing left is left out.
 */
class Menu
{
    public static function items(): array
    {
        $out = [];
        $groups = [];
        foreach ((array) config('jrmenu.items', []) as $item) {
            $link = static::link((array) $item);
            if ($link === null) {
                continue;
            }
            $group = trim((string) ($item['group'] ?? ''));
            if ($group === '') {
                $out[] = $link;
                continue;
            }
            if (! isset($groups[$group])) {
                $groups[$group] = count($out);
                $out[] = ['label' => $group, 'href' => null, 'active' => false, 'children' => []];
            }
            $out[$groups[$group]]['children'][] = $link;
            $out[$groups[$group]]['active'] = $out[$groups[$group]]['active'] || $link['active'];
        }

        return $out;
    }

    private static function link(array $item): ?array
    {
        $label = (string) ($item['label'] ?? '');
        if (! empty($item['url'])) {
            return ['label' => $label, 'href' => (string) $item['url'], 'active' => request()->fullUrlIs((string) $item['url']), 'children' => []];
        }
        $name = (string) ($item['route'] ?? '');
        $route = $name !== '' ? Route::getRoutes()->getByName($name) : null;
        if (! $route || preg_match('/\{(?![^}]*\?)/', $route->uri())) {
            return null;
        }
        if (class_exists(\App\Support\JrAccess\Access::class) && ! \App\Support\JrAccess\Access::can($name)) {
            return null;
        }
        $prefix = str_ends_with($name, '.index') ? substr($name, 0, -6).'.*' : $name;

        return ['label' => $label, 'href' => route($name), 'active' => request()->routeIs($name, $prefix), 'children' => []];
    }
}
