/* Menu, Users & roles and Audit trail pages (JR NetBeans Pilot). Written once: change it freely. */
.jrmenu{--jr-bg:#1f2937;--jr-fg:#f9fafb;--jr-hi:#4f46e5;position:relative;display:flex;flex-wrap:wrap;align-items:center;gap:.25rem 1rem;
  background:var(--jr-bg);color:var(--jr-fg);padding:.5rem 1rem;font:14px/1.4 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif;z-index:40}
.jrmenu a{color:inherit;text-decoration:none}
.jrmenu-open{position:absolute;opacity:0;pointer-events:none}
.jrmenu-bar{display:flex;align-items:center;justify-content:space-between;gap:1rem}
.jrmenu-brand{font-weight:600;font-size:15px}
.jrmenu-burger{display:none;cursor:pointer;font-size:20px;padding:0 .25rem}
.jrmenu-items{display:flex;flex-wrap:wrap;align-items:center;gap:.25rem;list-style:none;margin:0;padding:0;flex:1}
.jrmenu-items>li>a,.jrmenu-items summary{display:block;padding:.4rem .7rem;border-radius:6px;cursor:pointer}
.jrmenu-items summary{list-style:none}
.jrmenu-items summary::-webkit-details-marker{display:none}
.jrmenu-items summary::after{content:" \25BE";opacity:.7}
.jrmenu-items a:hover,.jrmenu-items summary:hover{background:rgba(255,255,255,.1)}
.jrmenu-items .is-active{background:var(--jr-hi)}
.jrmenu-group{position:relative}
.jrmenu-group ul{position:absolute;left:0;top:100%;min-width:12rem;list-style:none;margin:.25rem 0 0;padding:.25rem;background:#fff;color:#111827;
  border:1px solid #e5e7eb;border-radius:8px;box-shadow:0 8px 24px rgba(0,0,0,.12)}
.jrmenu-group ul a{display:block;padding:.4rem .7rem;border-radius:6px}
.jrmenu-group ul a:hover{background:#f3f4f6}
.jrmenu-group ul a.is-active{background:#eef2ff;color:#3730a3}
.jrmenu-user{display:flex;align-items:center;gap:.5rem;margin-left:auto}
.jrmenu-user form{margin:0}
.jrmenu-user button{background:transparent;border:1px solid rgba(255,255,255,.35);color:inherit;border-radius:6px;padding:.25rem .6rem;cursor:pointer}
@media (max-width:760px){
  .jrmenu{flex-direction:column;align-items:stretch}
  .jrmenu-burger{display:block}
  .jrmenu-items,.jrmenu-user{display:none}
  .jrmenu-open:checked~.jrmenu-items{display:flex;flex-direction:column;align-items:stretch}
  .jrmenu-open:checked~.jrmenu-user{display:flex;margin-left:0}
  .jrmenu-group ul{position:static;box-shadow:none;margin:0 0 0 1rem;background:transparent;color:inherit;border:0}
  .jrmenu-group ul a:hover{background:rgba(255,255,255,.1)}
}

.jrp{font:14px/1.45 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif;color:#111827;max-width:1200px;margin:1rem auto;padding:0 1rem}
.jrp h1{font-size:22px;font-weight:600;margin:0}
.jrp-head{display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:.75rem;margin-bottom:1rem}
.jrp-filters,.jrp-inline{display:flex;flex-wrap:wrap;align-items:center;gap:.4rem;margin:0}
.jrp input,.jrp select{border:1px solid #d1d5db;border-radius:6px;padding:.35rem .5rem;font:inherit;background:#fff}
.jrp button,.jrp .jrp-button{border:1px solid #4f46e5;background:#4f46e5;color:#fff;border-radius:6px;padding:.35rem .8rem;font:inherit;cursor:pointer;text-decoration:none}
.jrp .jrp-plain{background:#fff;color:#374151;border-color:#d1d5db}
.jrp-table{width:100%;border-collapse:collapse;background:#fff;border:1px solid #e5e7eb;border-radius:8px;overflow:hidden}
.jrp-table th{background:#f9fafb;text-align:left;font-weight:600;color:#4b5563}
.jrp-table th,.jrp-table td{padding:.55rem .75rem;border-bottom:1px solid #f1f5f9;vertical-align:top}
.jrp-muted{color:#6b7280}
.jrp-ok{background:#ecfdf5;border:1px solid #a7f3d0;color:#065f46;border-radius:6px;padding:.5rem .75rem;margin-bottom:.75rem}
.jrp-error{background:#fef2f2;border:1px solid #fecaca;color:#991b1b;border-radius:6px;padding:.5rem .75rem;margin-bottom:.75rem}
.jrp-badge{display:inline-block;border-radius:999px;padding:.05rem .55rem;font-size:12px;font-weight:600;background:#e5e7eb;color:#374151}
.jrp-badge.created{background:#dcfce7;color:#166534}.jrp-badge.updated{background:#dbeafe;color:#1e40af}
.jrp-badge.deleted{background:#fee2e2;color:#991b1b}.jrp-badge.restored{background:#fef3c7;color:#92400e}
.jrp-changes{margin:0;padding:0;list-style:none}
.jrp-changes li{margin:.1rem 0}
.jrp-old{color:#991b1b;text-decoration:line-through}
.jrp-new{color:#166534}
.jrp nav[role=navigation]{margin-top:1rem}
