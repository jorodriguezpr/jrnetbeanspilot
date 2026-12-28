<?php

namespace App\Providers;

use App\Http\Middleware\JrAccess;
use App\Support\JrAccess\Access;
use Illuminate\Contracts\Http\Kernel as HttpKernel;
use Illuminate\Support\Facades\Blade;
use Illuminate\Support\Facades\Gate;
use Illuminate\Support\ServiceProvider;

/** Routes & Access (JR NetBeans Pilot): the page check on every web page, @jrcan in Blade and the "jr-page" gate. */
class JrAccessServiceProvider extends ServiceProvider
{
    public function register(): void
    {
        // the check joins the web group of the HTTP kernel when the kernel is made (tests make it after the providers)
        $this->app->afterResolving(HttpKernel::class, fn ($kernel) => $this->checkEveryPage($kernel));
    }

    public function boot(): void
    {
        $this->app['router']->aliasMiddleware('jraccess', JrAccess::class);
        if ($this->app->resolved(HttpKernel::class)) {
            $this->checkEveryPage($this->app->make(HttpKernel::class));
        }
        Blade::if('jrcan', fn (?string $route) => Access::can($route));
        Gate::define('jr-page', fn ($user, string $route) => Access::can($route, $user));
    }

    private function checkEveryPage($kernel): void
    {
        if (config('jraccess.everywhere', true) && method_exists($kernel, 'appendMiddlewareToGroup')) {
            $kernel->appendMiddlewareToGroup('web', JrAccess::class);
        }
    }
}
