<link rel="stylesheet" href="{{ asset('vendor/jrpilot/jrpilot.css') }}">
<div class="jrp">
    <div class="jrp-head">
        <h1>{{ __('Users & roles') }}</h1>
        <form method="get" class="jrp-filters">
            <input type="search" name="q" value="{{ request('q') }}" placeholder="{{ __('Name or e-mail') }}">
            <select name="role">
                <option value="">{{ __('Any role') }}</option>
                @foreach ($roles as $key => $label)
                    <option value="{{ $key }}" @selected(request('role') === $key)>{{ __($label) }}</option>
                @endforeach
            </select>
            <button type="submit">{{ __('Find') }}</button>
        </form>
    </div>
    @if (session('status'))
        <div class="jrp-ok">{{ session('status') }}</div>
    @endif
    @error('role')
        <div class="jrp-error">{{ $message }}</div>
    @enderror
    <table class="jrp-table">
        <thead>
            <tr><th>{{ __('Name') }}</th><th>{{ __('E-mail') }}</th><th>{{ __('Role') }}</th></tr>
        </thead>
        <tbody>
            @forelse ($users as $user)
                <tr>
                    <td>{{ $user->name }}</td>
                    <td>{{ $user->email }}</td>
                    <td>
                        <form method="post" action="{{ route('jraccess.users.update', $user->getKey()) }}" class="jrp-inline">
                            @csrf
                            @method('PATCH')
                            <select name="role" aria-label="{{ __('Role of :name', ['name' => $user->name]) }}">
                                <option value="">{{ $defaultRole !== '' ? __('Default (:role)', ['role' => __($roles[$defaultRole] ?? $defaultRole)]) : __('No role') }}</option>
                                @foreach ($roles as $key => $label)
                                    <option value="{{ $key }}" @selected($user->getAttribute($column) === $key)>{{ __($label) }}</option>
                                @endforeach
                            </select>
                            <button type="submit">{{ __('Save') }}</button>
                        </form>
                    </td>
                </tr>
            @empty
                <tr><td colspan="3" class="jrp-muted">{{ __('No users found.') }}</td></tr>
            @endforelse
        </tbody>
    </table>
    {{ $users->links() }}
</div>
