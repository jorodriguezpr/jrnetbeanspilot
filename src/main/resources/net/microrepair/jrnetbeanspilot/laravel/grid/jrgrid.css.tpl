/* JR Grid - the data grids made by JR NetBeans Pilot. Shared by every grid; change it freely. */
.jrg-toolbar { display: flex; flex-wrap: wrap; gap: .5rem; margin: 0 0 .75rem; align-items: center; }
.jrg-toolbar button[disabled] { opacity: .5; cursor: not-allowed; }
.jrg-grid table.dataTable td.jrg-num, .jrg-grid table.dataTable th.jrg-total { text-align: right; white-space: nowrap; }
.jrg-grid td.jrg-inline { cursor: cell; }
.jrg-grid td.jrg-inline:hover { outline: 1px dashed rgba(99, 102, 241, .55); outline-offset: -3px; }
.jrg-grid td.jrg-saving { opacity: .5; }
.jrg-grid .jrg-editor input, .jrg-grid .jrg-editor select, .jrg-grid .jrg-editor textarea { width: 100%; min-width: 6rem; box-sizing: border-box; }
.jrg-grid td.jrg-actions { white-space: nowrap; text-align: right; }
.jrg-act { background: none; border: 0; cursor: pointer; padding: .15rem .35rem; font-size: 1rem; opacity: .75; }
.jrg-act:hover { opacity: 1; }
.jrg-act.jrg-del { color: #c62828; }
.jrg-muted { color: #9ca3af; }
.jrg-badge { display: inline-block; padding: .1rem .5rem; border-radius: 999px; font-size: .78rem; font-weight: 600; background: #eef2ff; color: #3730a3; }
.jrg-badge.jrg-yes { background: #dcfce7; color: #166534; }
.jrg-badge.jrg-no { background: #f3f4f6; color: #4b5563; }
.jrg-c1 { background: #fef3c7; color: #92400e; } .jrg-c2 { background: #dbeafe; color: #1e40af; }
.jrg-c3 { background: #fce7f3; color: #9d174d; } .jrg-c4 { background: #dcfce7; color: #166534; } .jrg-c5 { background: #ede9fe; color: #5b21b6; }
.jrg-dialog { border: 0; border-radius: .75rem; padding: 0; width: min(560px, 94vw); box-shadow: 0 20px 50px rgba(0, 0, 0, .25); }
.jrg-dialog.jrg-wide { width: min(860px, 96vw); }
.jrg-dialog::backdrop { background: rgba(15, 23, 42, .45); }
.jrg-form { padding: 1.25rem 1.5rem; margin: 0; }
.jrg-form h3 { margin: 0 0 1rem; font-size: 1.15rem; }
.jrg-body { max-height: 65vh; overflow: auto; }
.jrg-field { margin-bottom: .75rem; }
.jrg-field label { display: block; font-weight: 600; margin-bottom: .25rem; }
.jrg-field input:not([type=checkbox]), .jrg-field select, .jrg-field textarea { width: 100%; box-sizing: border-box; }
.jrg-ferr, .jrg-err { color: #c62828; font-size: .85rem; }
.jrg-buttons { display: flex; justify-content: flex-end; gap: .5rem; margin-top: 1rem; }
.jrg-view { display: grid; grid-template-columns: max-content 1fr; gap: .4rem 1rem; margin: 0; }
.jrg-view dt { font-weight: 600; color: #4b5563; }
.jrg-view dd { margin: 0; }
.jrg-map { width: 100%; border-collapse: collapse; margin: .5rem 0; font-size: .9rem; }
.jrg-map th, .jrg-map td { border-bottom: 1px solid #e5e7eb; padding: .3rem .4rem; text-align: left; vertical-align: top; }
.jrg-toast { position: fixed; right: 1rem; bottom: 1rem; z-index: 9999; background: #1f2937; color: #fff; padding: .6rem 1rem;
    border-radius: .5rem; box-shadow: 0 8px 24px rgba(0, 0, 0, .25); transition: opacity .5s; }
.jrg-toast.jrg-bad { background: #b91c1c; }
.jrg-toast.jrg-hide { opacity: 0; }
/* 0.16: search selects, uploads, steps, the record's page */
.jrg-ss { position: relative; }
.jrg-ss-text { width: 100%; box-sizing: border-box; }
.jrg-ss-list { position: absolute; z-index: 50; left: 0; right: 0; top: 100%; margin: 2px 0 0; padding: .25rem 0; list-style: none; background: #fff;
    border: 1px solid #d1d5db; border-radius: .4rem; box-shadow: 0 8px 20px rgba(0, 0, 0, .12); max-height: 15rem; overflow: auto; }
.jrg-ss-list li { padding: .35rem .7rem; cursor: pointer; }
.jrg-ss-list li:hover, .jrg-ss-list li.jrg-ss-on { background: #eef2ff; }
.jrg-ss-list li.jrg-ss-note { color: #6b7280; cursor: default; font-size: .85rem; }
.jrg-drop { position: relative; border: 2px dashed #cbd5e1; border-radius: .5rem; padding: .75rem; text-align: center; color: #6b7280; font-size: .9rem; }
.jrg-drop.jrg-over { border-color: #6366f1; background: #eef2ff; }
.jrg-drop input[type=file] { position: absolute; inset: 0; opacity: 0; cursor: pointer; }
.jrg-preview img { max-width: 100%; max-height: 9rem; border-radius: .35rem; display: block; margin: 0 auto .4rem; }
.jrg-thumb { width: 40px; height: 40px; object-fit: cover; border-radius: .3rem; vertical-align: middle; }
.jrg-thumb-lg { max-width: 220px; max-height: 160px; border-radius: .4rem; }
.jrg-steps { display: flex; gap: .4rem; margin: -.25rem 0 .75rem; }
.jrg-steps span { width: 1.6rem; height: 1.6rem; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; background: #e5e7eb; font-size: .8rem; }
.jrg-steps span.jrg-on { background: #4f46e5; color: #fff; }
.jrg-record { margin: 1rem 0 1.5rem; }
.jrg-child { margin-top: 1.5rem; }
.jrg-child h2 { margin: 0 0 .5rem; }
a.jrg-act { text-decoration: none; color: inherit; }
