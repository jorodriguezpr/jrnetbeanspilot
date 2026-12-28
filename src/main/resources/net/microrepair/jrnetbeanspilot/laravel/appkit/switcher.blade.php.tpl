{{-- The language switcher (JR NetBeans Pilot's Languages tool): the languages of config/jrlang.php. --}}
@php($jrLocales = (array) config('jrlang.locales', []))
@if (count($jrLocales) > 1)
    <div class="jrlang">
        <details>
            <summary aria-label="{{ __('Language') }}">{{ $jrLocales[app()->getLocale()] ?? strtoupper(app()->getLocale()) }}</summary>
            <ul>
                @foreach ($jrLocales as $code => $name)
                    <li><a href="{{ route('jrlang.switch', $code) }}" lang="{{ $code }}" @if ($code === app()->getLocale()) aria-current="true" class="is-active" @endif>{{ $name }}</a></li>
                @endforeach
            </ul>
        </details>
    </div>
    <style>
        .jrlang { position: relative; display: inline-block; font-size: .9rem; }
        .jrlang summary { cursor: pointer; list-style: none; padding: .35rem .6rem; border-radius: 6px; }
        .jrlang summary::-webkit-details-marker { display: none; }
        .jrlang summary::after { content: " \25BE"; }
        .jrlang ul { position: absolute; right: 0; z-index: 50; min-width: 9rem; margin: .25rem 0 0; padding: .25rem 0; list-style: none;
            background: #fff; color: #191919; border: 1px solid #e3e5e8; border-radius: 8px; box-shadow: 0 6px 20px rgba(0,0,0,.12); }
        .jrlang a { display: block; padding: .35rem .8rem; color: inherit; text-decoration: none; }
        .jrlang a:hover, .jrlang a.is-active { background: #f1f4f8; }
    </style>
@endif
