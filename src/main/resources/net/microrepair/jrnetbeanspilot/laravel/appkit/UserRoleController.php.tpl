<?php

namespace App\Http\Controllers\JrAccess;

use App\Http\Controllers\Controller;
use App\Support\JrAccess\Access;
use Illuminate\Http\Request;
use Illuminate\Validation\Rule;

/** Users & roles (Routes & Access, JR NetBeans Pilot): who has which role. Only the super role opens it (config/jraccess.php). */
class UserRoleController extends Controller
{
    private function users()
    {
        $class = config('auth.providers.users.model', \App\Models\User::class);

        return $class::query();
    }

    private function column(): string
    {
        return config('jraccess.column', 'role');
    }

    public function index(Request $request)
    {
        $query = $this->users();
        if ($request->filled('q')) {
            $q = '%'.str_replace(['\\', '%', '_'], ['\\\\', '\\%', '\\_'], $request->input('q')).'%';
            $query->where(fn ($w) => $w->where('name', 'like', $q)->orWhere('email', 'like', $q));
        }
        if ($request->filled('role')) {
            $query->where($this->column(), $request->input('role'));
        }

        return view('jraccess.users', [
            'users' => $query->orderBy('name')->paginate(25)->withQueryString(),
            'roles' => (array) config('jraccess.roles', []),
            'column' => $this->column(),
            'defaultRole' => config('jraccess.default_role', ''),
        ]);
    }

    public function update(Request $request, $user)
    {
        $user = $this->users()->findOrFail($user);
        $data = $request->validate([
            'role' => ['nullable', 'string', Rule::in(array_keys((array) config('jraccess.roles', [])))],
        ]);
        $super = (string) config('jraccess.super', 'admin');
        $column = $this->column();
        if ($user->getAttribute($column) === $super && ($data['role'] ?? null) !== $super
            && $this->users()->where($column, $super)->count() <= 1) {
            return back()->withErrors(['role' => __('Keep at least one user with the :role role.', ['role' => $super])]);
        }
        $user->forceFill([$column => $data['role'] ?? null])->save();

        return back()->with('status', __('The role of :name was saved.', ['name' => $user->name]));
    }
}
