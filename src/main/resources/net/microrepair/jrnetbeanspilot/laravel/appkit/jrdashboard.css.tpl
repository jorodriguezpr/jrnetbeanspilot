/* The dashboard of JR NetBeans Pilot (public/vendor/jrpilot/jrdashboard.css): written once, change it freely. */
.jrdash {
    color-scheme: light;
    --surface-1: #ffffff; --surface-2: #f6f7f9; --border: #e3e5e8; --text-primary: #191919; --text-secondary: #666666;
    --good: #008a17; --critical: #d12f30;
    --series-1: #257de0; --series-2: #f47230; --series-3: #00b894; --series-4: #f2a600;
    --series-5: #ee7fac; --series-6: #008a17; --series-7: #6a4ce2; --series-8: #ec4647; --series-other: #9a9a9a;
    max-width: 1280px; margin: 0 auto; padding: 1.25rem; color: var(--text-primary); font-family: inherit;
}
@media (prefers-color-scheme: dark) {
    :root:where(:not([data-theme="light"])) .jrdash {
        color-scheme: dark;
        --surface-1: #191919; --surface-2: #222222; --border: #333333; --text-primary: #efefef; --text-secondary: #9c9c9c;
        --good: #0aac23; --critical: #eb6263;
        --series-1: #338ced; --series-2: #e76624; --series-3: #00a888; --series-4: #d28e05;
        --series-5: #e24d8b; --series-6: #0aac23; --series-7: #9887ef; --series-8: #eb6263; --series-other: #7a7a7a;
    }
}
.jrdash-head h1 { font-size: 1.5rem; font-weight: 600; margin: 0 0 1rem; }
.jrdash-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 1rem; }
.jrdash-card { background: var(--surface-1); border: 1px solid var(--border); border-radius: 10px; padding: 1rem 1.1rem; min-width: 0; }
.jrdash-w2 { grid-column: span 2; } .jrdash-w3 { grid-column: span 3; } .jrdash-w4 { grid-column: span 4; }
.jrdash-card header { display: flex; justify-content: space-between; align-items: baseline; gap: .5rem; margin-bottom: .5rem; }
.jrdash-card h2 { font-size: .95rem; font-weight: 600; color: var(--text-secondary); margin: 0; }
.jrdash-card header a { font-size: .85rem; color: var(--series-1); text-decoration: none; }
.jrdash-card header a:hover { text-decoration: underline; }
.jrdash-value { font-size: 2.2rem; font-weight: 650; line-height: 1.15; font-variant-numeric: tabular-nums; }
.jrdash-change { font-size: .85rem; color: var(--text-secondary); margin-top: .25rem; }
.jrdash-change b { font-weight: 600; }
.jrdash-change.is-up b { color: var(--good); } .jrdash-change.is-down b { color: var(--critical); }
.jrdash-chart { position: relative; height: 260px; }
.jrdash-card table { width: 100%; border-collapse: collapse; font-size: .9rem; }
.jrdash-card th { text-align: left; color: var(--text-secondary); font-weight: 600; border-bottom: 1px solid var(--border); padding: .35rem .4rem; }
.jrdash-card td { border-bottom: 1px solid var(--border); padding: .35rem .4rem; font-variant-numeric: tabular-nums; }
.jrdash-card tr:last-child td { border-bottom: 0; }
.jrdash-card details { margin-top: .5rem; font-size: .85rem; color: var(--text-secondary); }
.jrdash-card summary { cursor: pointer; }
.jrdash-error { color: var(--critical); font-size: .9rem; }
.jrdash-bars { list-style: none; margin: 0; padding: 0; }
.jrdash-bars li { display: grid; grid-template-columns: 9rem 1fr 5rem; gap: .5rem; align-items: center; font-size: .85rem; margin: .2rem 0; }
.jrdash-bars span.bar { display: block; height: 10px; border-radius: 0 4px 4px 0; background: var(--series-1); }
.jrdash-bars span.v { text-align: right; font-variant-numeric: tabular-nums; }
@media (max-width: 900px) { .jrdash-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } .jrdash-w3, .jrdash-w4 { grid-column: span 2; } }
@media (max-width: 560px) { .jrdash-grid { grid-template-columns: minmax(0, 1fr); } .jrdash-w2, .jrdash-w3, .jrdash-w4 { grid-column: auto; } }
