<link rel="stylesheet" href="{{ asset('vendor/jrpilot/jrpilot.css') }}">
<div class="jrp">
    <div class="jrp-head">
        <h1>{{ __('Audit trail') }}</h1>
        <form method="get" class="jrp-filters">
            <select name="auditable_type" aria-label="{{ __('Record type') }}">
                <option value="">{{ __('Any record') }}</option>
                @foreach ($types as $type)
                    <option value="{{ $type }}" @selected(request('auditable_type') === $type)>{{ class_basename($type) }}</option>
                @endforeach
            </select>
            <input type="text" name="auditable_id" value="{{ request('auditable_id') }}" placeholder="#" size="6" aria-label="{{ __('Record number') }}">
            <select name="event" aria-label="{{ __('Event') }}">
                <option value="">{{ __('Any change') }}</option>
                @foreach (['created' => __('Added'), 'updated' => __('Changed'), 'deleted' => __('Deleted'), 'restored' => __('Restored')] as $key => $label)
                    <option value="{{ $key }}" @selected(request('event') === $key)>{{ $label }}</option>
                @endforeach
            </select>
            <input type="date" name="from" value="{{ request('from') }}" aria-label="{{ __('From') }}">
            <input type="date" name="to" value="{{ request('to') }}" aria-label="{{ __('To') }}">
            <button type="submit">{{ __('Filter') }}</button>
            <a class="jrp-button jrp-plain" href="{{ url()->current() }}">{{ __('Clear') }}</a>
        </form>
    </div>
    <table class="jrp-table">
        <thead>
            <tr><th>{{ __('When') }}</th><th>{{ __('Who') }}</th><th>{{ __('Record') }}</th><th>{{ __('What') }}</th><th>{{ __('Changes') }}</th></tr>
        </thead>
        <tbody>
            @forelse ($logs as $log)
                <tr>
                    <td class="jrp-muted">{{ $log->created_at?->format('Y-m-d H:i:s') }}</td>
                    <td>{{ $log->user?->name ?? ($log->user_id ? '#'.$log->user_id : __('(nobody logged in)')) }}</td>
                    <td><a href="{{ request()->fullUrlWithQuery(['auditable_type' => $log->auditable_type, 'auditable_id' => $log->auditable_id, 'page' => null]) }}">{{ class_basename($log->auditable_type) }} #{{ $log->auditable_id }}</a></td>
                    <td><span class="jrp-badge {{ $log->event }}">{{ ['created' => __('Added'), 'updated' => __('Changed'), 'deleted' => __('Deleted'), 'restored' => __('Restored')][$log->event] ?? $log->event }}</span></td>
                    <td>
                        <ul class="jrp-changes">
                            @foreach (array_unique(array_merge(array_keys($log->old_values ?? []), array_keys($log->new_values ?? []))) as $field)
                                @php($old = $log->old_values[$field] ?? null)
                                @php($new = $log->new_values[$field] ?? null)
                                @continue($log->event !== 'updated' && ($old ?? $new) === null)
                                <li><strong>{{ $field }}</strong>:
                                    @if ($log->event === 'updated')
                                        <span class="jrp-old">{{ is_scalar($old) ? $old : json_encode($old) }}</span> &rarr; <span class="jrp-new">{{ is_scalar($new) ? $new : json_encode($new) }}</span>
                                    @else
                                        {{ is_scalar($old ?? $new) ? ($old ?? $new) : json_encode($old ?? $new) }}
                                    @endif
                                </li>
                            @endforeach
                        </ul>
                    </td>
                </tr>
            @empty
                <tr><td colspan="5" class="jrp-muted">{{ __('Nothing was changed yet.') }}</td></tr>
            @endforelse
        </tbody>
    </table>
    {{ $logs->links() }}
</div>
