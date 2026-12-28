{{-- The menu of config/jrmenu.php (JR NetBeans Pilot's Menu Editor). Pages the user may not open are left out. --}}
@php($jrMenu = \App\Support\JrMenu\Menu::items())
<link rel="stylesheet" href="{{ asset('vendor/jrpilot/jrpilot.css') }}">
<nav class="jrmenu" aria-label="{{ __('Main menu') }}">
    <input type="checkbox" id="jrmenu-open" class="jrmenu-open">
    <div class="jrmenu-bar">
        <a class="jrmenu-brand" href="{{ url('/') }}">{{ config('jrmenu.brand') ?: config('app.name', 'Laravel') }}</a>
        <label for="jrmenu-open" class="jrmenu-burger" aria-label="{{ __('Menu') }}">&#9776;</label>
    </div>
    <ul class="jrmenu-items">
        @foreach ($jrMenu as $item)
            @if ($item['children'])
                <li class="jrmenu-group">
                    <details>
                        <summary @class(['is-active' => $item['active']])>{{ __($item['label']) }}</summary>
                        <ul>
                            @foreach ($item['children'] as $child)
                                <li><a href="{{ $child['href'] }}" @class(['is-active' => $child['active']]) @if ($child['active']) aria-current="page" @endif>{{ __($child['label']) }}</a></li>
                            @endforeach
                        </ul>
                    </details>
                </li>
            @else
                <li><a href="{{ $item['href'] }}" @class(['is-active' => $item['active']]) @if ($item['active']) aria-current="page" @endif>{{ __($item['label']) }}</a></li>
            @endif
        @endforeach
    </ul>
    @auth
        <div class="jrmenu-user">
            <span>{{ auth()->user()->name ?? auth()->user()->email }}</span>
            @if (Route::has('logout'))
                <form method="post" action="{{ route('logout') }}">
                    @csrf
                    <button type="submit">{{ __('Log out') }}</button>
                </form>
            @endif
        </div>
    @else
        @if (Route::has('login'))
            <div class="jrmenu-user"><a href="{{ route('login') }}">{{ __('Log in') }}</a></div>
        @endif
    @endauth
</nav>
<script>
    document.addEventListener('click', function (e) {
        document.querySelectorAll('.jrmenu details[open]').forEach(function (d) {
            if (!d.contains(e.target)) { d.removeAttribute('open'); }
        });
    });
</script>
