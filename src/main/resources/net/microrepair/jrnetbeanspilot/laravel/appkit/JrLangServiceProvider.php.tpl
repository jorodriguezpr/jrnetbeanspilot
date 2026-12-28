<?php

namespace App\Providers;

use App\Http\Middleware\JrLocale;
use Illuminate\Contracts\Http\Kernel as HttpKernel;
use Illuminate\Support\ServiceProvider;

/** Languages (JR NetBeans Pilot): sets the language of every web page. */
class JrLangServiceProvider extends ServiceProvider
{
    public function register(): void
    {
        // joins the web group of the HTTP kernel when the kernel is made (tests make it after the providers)
        $this->app->afterResolving(HttpKernel::class, fn ($kernel) => $this->everyPage($kernel));
    }

    public function boot(): void
    {
        if ($this->app->resolved(HttpKernel::class)) {
            $this->everyPage($this->app->make(HttpKernel::class));
        }
    }

    private function everyPage($kernel): void
    {
        if (method_exists($kernel, 'appendMiddlewareToGroup')) {
            $kernel->appendMiddlewareToGroup('web', JrLocale::class);
        }
    }
}
