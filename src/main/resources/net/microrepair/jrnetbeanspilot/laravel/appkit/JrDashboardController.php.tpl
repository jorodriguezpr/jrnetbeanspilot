<?php

namespace App\Http\Controllers;

use App\Support\JrDashboard\Dashboard;
use Illuminate\Http\Request;

/** The dashboard of config/jrdashboard.php (JR NetBeans Pilot's Dashboard builder). */
class JrDashboardController extends Controller
{
    public function index(Request $request)
    {
        return view('jrdashboard.index', ['title' => config('jrdashboard.title', 'Dashboard'), 'widgets' => Dashboard::widgets($request->user())]);
    }

    /** The same widgets as JSON (to refresh the page, or for another app). */
    public function data(Request $request)
    {
        return response()->json(['title' => __(config('jrdashboard.title', 'Dashboard')), 'widgets' => Dashboard::widgets($request->user())]);
    }
}
