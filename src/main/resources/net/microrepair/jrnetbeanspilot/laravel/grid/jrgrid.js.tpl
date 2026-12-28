/*!
 * JR Grid 0.18 - the data grids made by JR NetBeans Pilot (https://github.com/jorodriguezpr/jrnetbeanspilot).
 * Server-side DataTables with inline edit, add / edit / view in a window (search selects, linked choices, auto-fill,
 * uploads with preview, fields shown by a condition, steps), delete and bulk delete, footer totals, export (Excel,
 * CSV, PDF, print), import (CSV, Excel, JSON), and grids of one parent's rows inside its page.
 * Every word it shows comes from cfg.texts (translated by the controller with __()).
 * jQuery and DataTables are loaded from the CDN only when the page does not have them already.
 */
(function () {
    'use strict';

    var CDN = {
        jquery: 'https://code.jquery.com/jquery-3.7.1.min.js',
        dtJs: 'https://cdn.datatables.net/2.1.8/js/dataTables.min.js',
        dtCss: 'https://cdn.datatables.net/2.1.8/css/dataTables.dataTables.min.css'
    };

    function load(src) {
        return new Promise(function (ok, fail) {
            var s = document.createElement('script');
            s.src = src;
            s.onload = ok;
            s.onerror = function () { fail(new Error('Could not load ' + src)); };
            document.head.appendChild(s);
        });
    }

    function css(href) {
        if (!document.querySelector('link[href="' + href + '"]')) {
            var l = document.createElement('link');
            l.rel = 'stylesheet';
            l.href = href;
            document.head.appendChild(l);
        }
    }

    var loading = null;

    function ready() {
        if (loading) {
            return loading;
        }
        var p = Promise.resolve();
        if (!window.jQuery) {
            p = p.then(function () { return load(CDN.jquery); });
        }
        loading = p.then(function () {
            if (!window.jQuery.fn.DataTable) {
                if (!document.querySelector('link[href*="dataTables"],link[href*="datatables"]')) {
                    css(CDN.dtCss);
                }
                return load(CDN.dtJs);
            }
        });
        return loading;
    }

    function esc(s) {
        return String(s == null ? '' : s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    function el(tag, attrs, html) {
        var e = document.createElement(tag);
        Object.keys(attrs || {}).forEach(function (k) {
            if (attrs[k] !== null && attrs[k] !== undefined && attrs[k] !== false) {
                e.setAttribute(k, attrs[k] === true ? '' : attrs[k]);
            }
        });
        if (html !== undefined) {
            e.innerHTML = html;
        }
        return e;
    }

    // ------------------------------------------------------------ formatting

    var numberFmt = {};

    function fmt(col, v, row) {
        var f = col.format || 'text';
        if (f === 'image' || f === 'file') {
            var url = row ? row[col.name + '_url'] : null;
            if (!url) {
                return '<span class="jrg-muted">\u2014</span>';
            }
            return f === 'image' ? '<a href="' + esc(url) + '" target="_blank"><img src="' + esc(url) + '" alt="" class="jrg-thumb"></a>'
                : '<a href="' + esc(url) + '" target="_blank">' + esc(String(v).split('/').pop()) + '</a>';
        }
        if (v === null || v === undefined || v === '') {
            return '<span class="jrg-muted">\u2014</span>';
        }
        if (col.type === 'foreign' && row && row[col.name + '_label'] !== undefined && row[col.name + '_label'] !== null) {
            return esc(row[col.name + '_label']);
        }
        switch (f) {
            case 'money':
            case 'number':
                var n = Number(v);
                if (isNaN(n)) {
                    return esc(v);
                }
                var key = f + (col.decimals == null ? '' : col.decimals);
                numberFmt[key] = numberFmt[key] || new Intl.NumberFormat(undefined, f === 'money'
                    ? {minimumFractionDigits: 2, maximumFractionDigits: 2}
                    : {maximumFractionDigits: col.decimals == null ? 4 : col.decimals});
                return numberFmt[key].format(n);
            case 'date':
                var d = String(v).slice(0, 10);
                var dt = new Date(d + 'T00:00:00');
                return isNaN(dt) ? esc(v) : esc(dt.toLocaleDateString());
            case 'datetime':
                var t = new Date(String(v).replace(' ', 'T'));
                return isNaN(t) ? esc(v) : esc(t.toLocaleString());
            case 'boolean':
                return v === true || v === 1 || v === '1' || v === 'true'
                    ? '<span class="jrg-badge jrg-yes">' + esc(col.yes || 'Yes') + '</span>'
                    : '<span class="jrg-badge jrg-no">' + esc(col.no || 'No') + '</span>';
            case 'badge':
                var i = (col.options || []).indexOf(String(v));
                return '<span class="jrg-badge jrg-c' + ((i < 0 ? String(v).length : i) % 6) + '">' + esc(v) + '</span>';
            default:
                var s = String(v);
                return s.length > 120 ? '<span title="' + esc(s) + '">' + esc(s.slice(0, 117)) + '\u2026</span>' : esc(s);
        }
    }

    /** A plain input for a column (not foreign keys or files). */
    function inputFor(col, value, cls) {
        var t = col.type, v = value == null ? '' : value, c = cls || {};
        if (t === 'boolean') {
            return '<input type="checkbox" name="' + esc(col.name) + '" value="1"' + (v === true || v === 1 || v === '1' ? ' checked' : '')
                + ' class="' + esc(c.checkbox || '') + '">';
        }
        if (col.options && col.options.length) {
            var opts = '<option value=""></option>';
            col.options.forEach(function (o) {
                opts += '<option value="' + esc(o) + '"' + (String(o) === String(v) ? ' selected' : '') + '>' + esc(o) + '</option>';
            });
            return '<select name="' + esc(col.name) + '" class="' + esc(c.select || '') + '">' + opts + '</select>';
        }
        if (t === 'text' || t === 'json') {
            return '<textarea name="' + esc(col.name) + '" rows="3" class="' + esc(c.textarea || '') + '">' + esc(typeof v === 'object' ? JSON.stringify(v) : v) + '</textarea>';
        }
        var type = {integer: 'number', bigInteger: 'number', decimal: 'number', 'float': 'number', date: 'date', datetime: 'datetime-local',
            timestamp: 'datetime-local', time: 'time', email: 'email', url: 'url'}[t] || 'text';
        if ((t === 'datetime' || t === 'timestamp') && v) {
            v = String(v).replace(' ', 'T').slice(0, 16);
        }
        if (t === 'date' && v) {
            v = String(v).slice(0, 10);
        }
        return '<input type="' + type + '" name="' + esc(col.name) + '" value="' + esc(v) + '"'
            + (t === 'decimal' || t === 'float' ? ' step="any"' : type === 'number' ? ' step="1"' : '') + ' class="' + esc(c.input || '') + '">';
    }

    // ------------------------------------------------------------ the grid

    function Grid(cfg) {
        this.cfg = cfg;
        this.root = document.querySelector(cfg.el);
        this.table = this.root.querySelector('table');
        this.cls = cfg.classes || {};
        this.fixed = cfg.fixed || {};
        this.selected = {};
    }

    Grid.prototype.isFixed = function (name) {
        return Object.prototype.hasOwnProperty.call(this.fixed, name);
    };

    Grid.prototype.request = function (method, url, body, isForm) {
        var headers = {'X-CSRF-TOKEN': this.cfg.csrf, 'Accept': 'application/json', 'X-Requested-With': 'XMLHttpRequest'};
        if (body && !isForm) {
            headers['Content-Type'] = 'application/json';
        }
        return fetch(url, {method: method, headers: headers, credentials: 'same-origin', body: body ? (isForm ? body : JSON.stringify(body)) : undefined})
            .then(function (r) {
                return r.json().catch(function () { return {}; }).then(function (j) {
                    if (!r.ok) {
                        var err = new Error(j.message || ('The server answered ' + r.status));
                        err.errors = j.errors || {};
                        err.status = r.status;
                        throw err;
                    }
                    return j;
                });
            });
    };

    Grid.prototype.url = function (name, key) {
        return this.cfg.urls[name].replace('__KEY__', encodeURIComponent(key));
    };

    Grid.prototype.toast = function (text, bad) {
        var t = el('div', {'class': 'jrg-toast' + (bad ? ' jrg-bad' : '')}, esc(text));
        document.body.appendChild(t);
        setTimeout(function () { t.classList.add('jrg-hide'); }, 2600);
        setTimeout(function () { t.remove(); }, 3200);
    };

    Grid.prototype.start = function () {
        var self = this, cfg = this.cfg, $ = window.jQuery;
        var columns = [];
        if (cfg.features.bulk) {
            columns.push({data: null, orderable: false, searchable: false, className: 'jrg-check', width: '24px',
                render: function (d, t, row) { return '<input type="checkbox" class="jrg-pick" value="' + esc(row[cfg.key]) + '">'; }});
        }
        cfg.columns.filter(function (c) { return c.show && !self.isFixed(c.name); }).forEach(function (c) {
            var num = c.format === 'money' || c.format === 'number';
            columns.push({data: c.name, name: c.name, title: esc(c.label), orderable: !!c.sort, searchable: !!c.search, type: num ? 'num' : 'string',
                className: (c.inline ? 'jrg-inline ' : '') + (num ? 'jrg-num' : ''),
                render: function (d, type, row) { return type === 'display' ? fmt(c, d, row) : d; }});
        });
        var actions = cfg.features.modal || cfg.features['delete'] || cfg.urls.page;
        if (actions) {
            columns.push({data: null, orderable: false, searchable: false, className: 'jrg-actions', render: function (d, t, row) {
                var k = esc(row[cfg.key]), b = '';
                if (cfg.urls.page) {
                    b += '<a class="jrg-act" href="' + esc(self.url('page', row[cfg.key])) + '" title="Open">\u2197</a>';
                } else if (cfg.features.modal) {
                    b += '<button type="button" class="jrg-act" data-act="view" data-key="' + k + '" title="View">\u{1F441}</button>';
                }
                if (cfg.features.modal) {
                    b += '<button type="button" class="jrg-act" data-act="edit" data-key="' + k + '" title="Edit">\u270E</button>';
                }
                if (cfg.features['delete']) {
                    b += '<button type="button" class="jrg-act jrg-del" data-act="delete" data-key="' + k + '" title="Delete">\u2715</button>';
                }
                return b;
            }});
        }
        var hasTotals = cfg.columns.some(function (c) { return c.show && c.total && !self.isFixed(c.name); });
        if (hasTotals && !this.table.querySelector('tfoot')) {
            var tf = el('tfoot'), tr = el('tr');
            columns.forEach(function (c) { tr.appendChild(el('th', {'class': 'jrg-total', 'data-col': c.name || ''})); });
            tf.appendChild(tr);
            this.table.appendChild(tf);
        }
        this.dt = $(this.table).DataTable({
            serverSide: true,
            processing: true,
            ajax: {url: cfg.urls.data, type: 'GET', data: function (d) {
                if (Object.keys(self.fixed).length) {
                    d.fixed = self.fixed;
                }
            }},
            columns: columns,
            order: [],
            pageLength: cfg.pageLength || (Object.keys(this.fixed).length ? 10 : 25),
            lengthMenu: [10, 25, 50, 100, 250],
            language: cfg.language || this.tableTexts(),
            drawCallback: function () { self.selected = {}; self.picks(); }
        });
        this.dt.on('xhr', function (e, s, json) {
            if (!json || !json.totals) {
                return;
            }
            Object.keys(json.totals).forEach(function (name) {
                var col = cfg.columns.filter(function (c) { return c.name === name; })[0];
                var th = self.table.querySelector('tfoot th[data-col="' + name + '"]');
                if (th && col) {
                    th.innerHTML = fmt(col, json.totals[name]);
                }
            });
        });
        this.toolbar();
        this.events();
    };

    Grid.prototype.toolbar = function () {
        var self = this, cfg = this.cfg, bar = this.root.querySelector('.jrg-toolbar');
        if (!bar) {
            return;
        }
        if (cfg.features.modal) {
            var add = el('button', {type: 'button', 'class': this.cls.primary || ''}, esc(cfg.texts.add || 'Add'));
            add.addEventListener('click', function () { self.form(null, 'add'); });
            bar.appendChild(add);
        }
        if (cfg.features.bulk) {
            var bulk = el('button', {type: 'button', 'class': this.cls.secondary || '', disabled: true}, esc(cfg.texts.bulk || 'Delete selected'));
            bulk.classList.add('jrg-bulk');
            bulk.addEventListener('click', function () { self.bulkDelete(); });
            bar.appendChild(bulk);
        }
        (cfg.features['export'] || []).forEach(function (f) {
            var label = cfg.texts[f === 'xlsx' ? 'excel' : f] || {xlsx: 'Excel', csv: 'CSV', pdf: 'PDF', print: 'Print'}[f] || f;
            var b = el('button', {type: 'button', 'class': self.cls.secondary || ''}, esc(label));
            b.addEventListener('click', function () { self.exportAs(f); });
            bar.appendChild(b);
        });
        if (cfg.features['import'] && !Object.keys(this.fixed).length) {
            var imp = el('button', {type: 'button', 'class': this.cls.secondary || ''}, esc(cfg.texts['import'] || 'Import'));
            imp.addEventListener('click', function () { self.importDialog(); });
            bar.appendChild(imp);
        }
    };

    Grid.prototype.events = function () {
        var self = this;
        this.table.addEventListener('click', function (e) {
            var b = e.target.closest('button.jrg-act');
            if (!b) {
                return;
            }
            var key = b.getAttribute('data-key'), act = b.getAttribute('data-act');
            if (act === 'delete') {
                self.remove(key);
            } else {
                self.request('GET', self.url('show', key)).then(function (row) { self.form(row, act); }).catch(function (err) { self.toast(err.message, true); });
            }
        });
        this.table.addEventListener('change', function (e) {
            if (e.target.classList.contains('jrg-pick')) {
                self.selected[e.target.value] = e.target.checked;
                self.picks();
            }
        });
        if (this.cfg.features.inline) {
            this.table.addEventListener('dblclick', function (e) {
                var td = e.target.closest('td.jrg-inline');
                if (td && !td.querySelector('.jrg-editor')) {
                    self.inline(td);
                }
            });
        }
    };

    Grid.prototype.picks = function () {
        var n = Object.keys(this.selected).filter(function (k) { return this.selected[k]; }, this).length;
        var b = this.root.querySelector('.jrg-bulk');
        if (b) {
            b.disabled = n === 0;
            b.textContent = (this.cfg.texts.bulk || 'Delete selected') + (n ? ' (' + n + ')' : '');
        }
    };

    // ------------------------------------------------------------ the search select of a foreign key

    /**
     * A text box that searches the related table as you type and keeps the chosen record's key.
     * parent(): the value of the field this one depends on; onPick(item): after a choice (item.fill has the auto-fill).
     */
    Grid.prototype.searchSelect = function (col, value, label, parent, onPick) {
        var self = this, box = el('div', {'class': 'jrg-ss'});
        var text = el('input', {type: 'text', 'class': (this.cls.input || '') + ' jrg-ss-text', autocomplete: 'off', placeholder: this.cfg.texts.search || 'Search...'});
        var hidden = el('input', {type: 'hidden', name: col.name});
        var list = el('ul', {'class': 'jrg-ss-list', hidden: true});
        box.appendChild(text);
        box.appendChild(hidden);
        box.appendChild(list);
        var api = {el: box, input: hidden, text: text, items: [], at: -1};
        api.set = function (id, lbl) {
            hidden.value = id == null ? '' : id;
            text.value = id == null || id === '' ? '' : (lbl == null ? id : lbl);
            api.label = text.value;
        };
        api.set(value, label);
        var timer = null, seq = 0;
        var find = function () {
            var mine = ++seq;
            var q = new URLSearchParams();
            q.set('q', text.value === api.label ? '' : text.value);
            var pv = parent ? parent() : null;
            if (col.depends) {
                if (pv === null || pv === undefined || pv === '') {
                    list.innerHTML = '<li class="jrg-ss-note">' + esc(self.cfg.texts.chooseFirst || 'Choose the field it depends on first') + '</li>';
                    list.hidden = false;
                    return;
                }
                q.set('parent', pv);
            }
            self.request('GET', self.url('options', col.name) + '?' + q.toString()).then(function (r) {
                if (mine !== seq) {
                    return; // an older search answered late
                }
                api.items = r.items || [];
                api.at = -1;
                list.innerHTML = api.items.map(function (it, i) { return '<li data-i="' + i + '">' + esc(it.label) + '</li>'; }).join('')
                    + (api.items.length ? '' : '<li class="jrg-ss-note">' + esc(self.cfg.texts.none || 'Nothing found') + '</li>')
                    + (r.more ? '<li class="jrg-ss-note">' + esc(self.cfg.texts.more || 'More: type to narrow it') + '</li>' : '');
                list.hidden = false;
            }).catch(function () { list.hidden = true; });
        };
        var pick = function (i) {
            var it = api.items[i];
            if (!it) {
                return;
            }
            api.set(it.id, it.label);
            document.querySelectorAll('.jrg-ss-list').forEach(function (l) { l.hidden = true; });
            if (onPick) {
                onPick(it);
            }
        };
        text.addEventListener('focus', function () {
            // typing replaces the chosen record's name
            text.select();
            find();
        });
        text.addEventListener('input', function () {
            clearTimeout(timer);
            timer = setTimeout(find, 250);
        });
        text.addEventListener('keydown', function (e) {
            var lis = list.querySelectorAll('li[data-i]');
            if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
                e.preventDefault();
                api.at = Math.max(0, Math.min(lis.length - 1, api.at + (e.key === 'ArrowDown' ? 1 : -1)));
                lis.forEach(function (li, k) { li.classList.toggle('jrg-ss-on', k === api.at); });
            } else if (e.key === 'Enter' && !list.hidden && api.at >= 0) {
                e.preventDefault();
                e.stopPropagation();
                pick(api.at);
            } else if (e.key === 'Escape') {
                list.hidden = true;
            }
        });
        text.addEventListener('blur', function () {
            setTimeout(function () {
                list.hidden = true;
                if (text.value === '') {
                    hidden.value = '';
                    api.label = '';
                } else if (text.value !== api.label) {
                    text.value = api.label || '';
                }
            }, 150);
        });
        list.addEventListener('mousedown', function (e) {
            var li = e.target.closest('li[data-i]');
            if (li) {
                e.preventDefault();
                pick(Number(li.getAttribute('data-i')));
            }
        });
        api.clear = function () { api.set(null, null); };
        return api;
    };

    // a click anywhere else closes the open search lists
    document.addEventListener('mousedown', function (e) {
        document.querySelectorAll('.jrg-ss-list').forEach(function (l) {
            if (!l.hidden && !l.parentNode.contains(e.target)) {
                l.hidden = true;
            }
        });
    });

    // ------------------------------------------------------------ inline edit

    Grid.prototype.inline = function (td) {
        var self = this, cfg = this.cfg, cell = this.dt.cell(td), row = this.dt.row(td.closest('tr')).data();
        var name = this.dt.column(cell.index().column).dataSrc();
        var col = cfg.columns.filter(function (c) { return c.name === name; })[0];
        if (!col || !row) {
            return;
        }
        var before = td.innerHTML, done = false;
        var save = function (value) {
            if (done) {
                return;
            }
            done = true;
            var was = row[name];
            if (String(value) === String(was == null ? '' : was)) {
                td.innerHTML = before;
                return;
            }
            td.classList.add('jrg-saving');
            self.request('PATCH', self.url('field', row[cfg.key]), {field: name, value: value}).then(function (fresh) {
                self.dt.row(td.closest('tr')).data(fresh);
                td.classList.remove('jrg-saving');
                self.dt.draw(false);
            }).catch(function (err) {
                td.classList.remove('jrg-saving');
                td.innerHTML = before;
                self.toast((err.errors && err.errors.value ? err.errors.value.join(' ') : err.message), true);
            });
        };
        var cancel = function () {
            if (!done) {
                done = true;
                td.innerHTML = before;
            }
        };
        td.innerHTML = '';
        var holder = el('span', {'class': 'jrg-editor'});
        td.appendChild(holder);
        if (col.type === 'foreign') {
            var ss = this.searchSelect(col, row[name], row[name + '_label'], col.depends ? function () { return row[col.depends.on]; } : null,
                function (it) { save(it.id); });
            holder.appendChild(ss.el);
            ss.text.focus();
            ss.text.addEventListener('keydown', function (e) {
                if (e.key === 'Escape') {
                    cancel();
                }
            });
            ss.text.addEventListener('blur', function () { setTimeout(function () { if (!done) { cancel(); } }, 250); });
            return;
        }
        holder.innerHTML = inputFor(col, row[name], this.cls);
        var input = holder.querySelector('input,select,textarea');
        input.focus();
        var value = function () { return input.type === 'checkbox' ? input.checked : input.value; };
        input.addEventListener('keydown', function (e) {
            if (e.key === 'Enter' && input.tagName !== 'TEXTAREA') {
                e.preventDefault();
                save(value());
            } else if (e.key === 'Escape') {
                cancel();
            }
        });
        input.addEventListener('blur', function () { save(value()); });
        if (input.type === 'checkbox' || input.tagName === 'SELECT') {
            input.addEventListener('change', function () { save(value()); });
        }
    };

    // ------------------------------------------------------------ add / edit / view

    Grid.prototype.dialog = function (title, body, buttons) {
        var d = el('dialog', {'class': 'jrg-dialog'});
        d.innerHTML = '<form method="dialog" class="jrg-form"><h3>' + esc(title) + '</h3><div class="jrg-steps"></div><div class="jrg-body"></div>'
            + '<p class="jrg-err"></p><div class="jrg-buttons"></div></form>';
        d.querySelector('.jrg-body').appendChild(body);
        var bar = d.querySelector('.jrg-buttons');
        buttons.forEach(function (b) { bar.appendChild(b); });
        document.body.appendChild(d);
        d.addEventListener('close', function () { d.remove(); });
        d.showModal();
        return d;
    };

    /** The field of a column in the window: an element, and how to read its value. */
    Grid.prototype.field = function (c, row, fields) {
        var self = this, cls = this.cls;
        var f = el('div', {'class': 'jrg-field ' + (cls.field || ''), 'data-name': c.name});
        f.appendChild(el('label', {'class': cls.label || ''}, esc(c.label) + (c.required ? ' *' : '')));
        var value = row ? row[c.name] : (c['default'] == null ? null : c['default']);
        var out = {el: f, col: c};
        if (c.type === 'foreign') {
            var ss = this.searchSelect(c, value, row ? row[c.name + '_label'] : null, c.depends ? function () {
                var p = fields[c.depends.on];
                return p ? p.get() : (self.isFixed(c.depends.on) ? self.fixed[c.depends.on] : null);
            } : null, function (it) {
                // linked choices: the fields that depend on this one start again; auto-fill from the chosen record
                Object.keys(fields).forEach(function (k) {
                    var o = fields[k];
                    if (o.col.depends && o.col.depends.on === c.name && o.clear) {
                        o.clear();
                    }
                });
                Object.keys(it.fill || {}).forEach(function (k) {
                    if (fields[k] && fields[k].set && it.fill[k] !== null && it.fill[k] !== undefined) {
                        fields[k].set(it.fill[k]);
                    }
                });
                if (self.onChange) {
                    self.onChange();
                }
            });
            f.appendChild(ss.el);
            out.get = function () { return ss.input.value === '' ? null : ss.input.value; };
            out.clear = ss.clear;
        } else if (c.format === 'image' || c.format === 'file') {
            var zone = el('div', {'class': 'jrg-drop'});
            var url = row ? row[c.name + '_url'] : null;
            zone.innerHTML = '<div class="jrg-preview">' + (url ? (c.format === 'image' ? '<img src="' + esc(url) + '" alt="">' : '<a href="' + esc(url) + '" target="_blank">'
                + esc(String(value).split('/').pop()) + '</a>') : '') + '</div><span>' + esc(this.cfg.texts.drop || 'Drop a file here or choose one') + '</span>';
            var file = el('input', {type: 'file', name: c.name, accept: c.format === 'image' ? 'image/*' : null});
            zone.appendChild(file);
            var show = function (fl) {
                var pv = zone.querySelector('.jrg-preview');
                if (!fl) {
                    return;
                }
                if (c.format === 'image' && fl.type.indexOf('image/') === 0) {
                    var r = new FileReader();
                    r.onload = function () { pv.innerHTML = '<img src="' + r.result + '" alt="">'; };
                    r.readAsDataURL(fl);
                } else {
                    pv.textContent = fl.name + ' (' + Math.ceil(fl.size / 1024) + ' KB)';
                }
            };
            file.addEventListener('change', function () { show(file.files[0]); });
            zone.addEventListener('dragover', function (e) { e.preventDefault(); zone.classList.add('jrg-over'); });
            zone.addEventListener('dragleave', function () { zone.classList.remove('jrg-over'); });
            zone.addEventListener('drop', function (e) {
                e.preventDefault();
                zone.classList.remove('jrg-over');
                if (e.dataTransfer.files.length) {
                    file.files = e.dataTransfer.files;
                    show(file.files[0]);
                }
            });
            f.appendChild(zone);
            out.file = file;
            out.get = function () { return undefined; };
        } else {
            var wrap = el('div', {}, inputFor(c, value, cls));
            var input = wrap.firstElementChild;
            f.appendChild(input);
            out.get = function () { return input.type === 'checkbox' ? input.checked : (input.value === '' ? null : input.value); };
            out.set = function (v) {
                if (input.type === 'checkbox') {
                    input.checked = !!v;
                } else {
                    input.value = v;
                }
            };
            input.addEventListener('change', function () { if (self.onChange) { self.onChange(); } });
            input.addEventListener('input', function () { if (self.onChange) { self.onChange(); } });
        }
        f.appendChild(el('span', {'class': 'jrg-ferr', 'data-for': c.name}));
        return out;
    };

    Grid.prototype.form = function (row, mode) {
        var self = this, cfg = this.cfg, cls = this.cls;
        var cols = cfg.columns.filter(function (c) { return (mode === 'view' ? c.show || c.form : c.form) && !self.isFixed(c.name); });
        var body = el('div');
        var fields = {};
        if (mode === 'view') {
            var dl = el('dl', {'class': 'jrg-view'});
            cols.forEach(function (c) {
                dl.appendChild(el('dt', {}, esc(c.label)));
                dl.appendChild(el('dd', {}, fmt(c, row[c.name], row)));
            });
            body.appendChild(dl);
        } else {
            cols.forEach(function (c) {
                fields[c.name] = self.field(c, row, fields);
            });
        }
        // steps: the fields of each step together, Next / Back between them
        var steps = [];
        cols.forEach(function (c) {
            var s = c.step || 1;
            if (steps.indexOf(s) < 0) {
                steps.push(s);
            }
        });
        steps.sort(function (a, b) { return a - b; });
        if (mode !== 'view') {
            steps.forEach(function (s) {
                var part = el('div', {'class': 'jrg-step', 'data-step': s});
                cols.filter(function (c) { return (c.step || 1) === s; }).forEach(function (c) { part.appendChild(fields[c.name].el); });
                body.appendChild(part);
            });
        }
        var close = el('button', {type: 'button', 'class': cls.secondary || ''}, esc(cfg.texts.close || 'Close'));
        var back = el('button', {type: 'button', 'class': cls.secondary || ''}, esc(cfg.texts.back || 'Back'));
        var next = el('button', {type: 'button', 'class': cls.primary || ''}, esc(cfg.texts.next || 'Next'));
        var save = el('button', {type: 'button', 'class': cls.primary || ''}, esc(cfg.texts.save || 'Save'));
        var buttons = mode === 'view' ? [close] : steps.length > 1 ? [close, back, next, save] : [close, save];
        var d = this.dialog(mode === 'add' ? (cfg.texts.add || 'Add') : mode === 'edit' ? (cfg.texts.edit || 'Edit') : (cfg.texts.view || 'View'), body, buttons);
        close.addEventListener('click', function () { d.close(); });
        if (mode === 'view') {
            return;
        }
        var at = 0;
        var nav = d.querySelector('.jrg-steps');
        var go = function (i) {
            at = Math.max(0, Math.min(steps.length - 1, i));
            body.querySelectorAll('.jrg-step').forEach(function (p) { p.hidden = Number(p.getAttribute('data-step')) !== steps[at]; });
            if (steps.length > 1) {
                nav.innerHTML = steps.map(function (s, k) { return '<span class="' + (k === at ? 'jrg-on' : '') + '">' + (k + 1) + '</span>'; }).join('');
                back.disabled = at === 0;
                next.hidden = at === steps.length - 1;
                save.hidden = at !== steps.length - 1;
            }
        };
        back.addEventListener('click', function () { go(at - 1); });
        next.addEventListener('click', function () { go(at + 1); });
        // fields shown by a condition
        this.onChange = function () {
            cols.forEach(function (c) {
                if (!c.showIf) {
                    return;
                }
                var src = fields[c.showIf.field];
                var v = src ? src.get() : (row ? row[c.showIf.field] : null);
                var on = c.showIf.values.map(String).indexOf(String(v === true ? 1 : v === false ? 0 : v)) >= 0;
                fields[c.name].el.hidden = !on;
            });
        };
        this.onChange();
        go(0);
        save.addEventListener('click', function () {
            var data = {}, files = false;
            cols.forEach(function (c) {
                var o = fields[c.name];
                if (o.file && o.file.files.length) {
                    files = true;
                } else if (!o.file) {
                    data[c.name] = o.get();
                }
            });
            Object.keys(self.fixed).forEach(function (k) { data[k] = self.fixed[k]; });
            d.querySelectorAll('.jrg-ferr').forEach(function (s) { s.textContent = ''; });
            save.disabled = true;
            var call;
            if (files) {
                var fd = new FormData();
                Object.keys(data).forEach(function (k) {
                    var v = data[k];
                    fd.append(k, v === null || v === undefined ? '' : v === true ? '1' : v === false ? '0' : v);
                });
                cols.forEach(function (c) {
                    var o = fields[c.name];
                    if (o.file && o.file.files.length) {
                        fd.append(c.name, o.file.files[0]);
                    }
                });
                if (row) {
                    fd.append('_method', 'PUT');
                }
                call = self.request('POST', row ? self.url('update', row[cfg.key]) : cfg.urls.store, fd, true);
            } else {
                call = row ? self.request('PUT', self.url('update', row[cfg.key]), data) : self.request('POST', cfg.urls.store, data);
            }
            call.then(function () {
                d.close();
                self.dt.draw(false);
                self.toast(row ? (cfg.texts.saved || 'Saved.') : (cfg.texts.added || 'Added.'));
            }).catch(function (err) {
                save.disabled = false;
                var first = null;
                Object.keys(err.errors || {}).forEach(function (k) {
                    var s = d.querySelector('.jrg-ferr[data-for="' + k + '"]');
                    if (s) {
                        s.textContent = err.errors[k].join(' ');
                        var c = cfg.columns.filter(function (x) { return x.name === k; })[0];
                        if (c && first === null) {
                            first = steps.indexOf(c.step || 1);
                        }
                    }
                });
                if (first !== null && first >= 0) {
                    go(first);
                }
                d.querySelector('.jrg-err').textContent = err.message;
            });
        });
    };

    Grid.prototype.remove = function (key) {
        var self = this;
        if (!window.confirm(this.cfg.texts.confirm || 'Delete this record?')) {
            return;
        }
        this.request('DELETE', this.url('destroy', key)).then(function () {
            self.dt.draw(false);
            self.toast(self.cfg.texts.deleted || 'Deleted.');
        }).catch(function (err) { self.toast(err.message, true); });
    };

    Grid.prototype.bulkDelete = function () {
        var self = this, ids = Object.keys(this.selected).filter(function (k) { return self.selected[k]; });
        if (!ids.length || !window.confirm((this.cfg.texts.confirmBulk || 'Delete the selected records?') + ' (' + ids.length + ')')) {
            return;
        }
        this.request('POST', this.cfg.urls.bulk, {ids: ids}).then(function (r) {
            self.dt.draw(false);
            self.toast((r.deleted || 0) + ' ' + (self.cfg.texts.deletedMany || 'deleted.')
                + (r.refused ? ' ' + r.refused + ' ' + (self.cfg.texts.refused || 'not deleted (refused)') : ''), !!r.refused);
        }).catch(function (err) { self.toast(err.message, true); });
    };

    /** DataTables' own words from cfg.texts (its English when a text is not given). */
    Grid.prototype.tableTexts = function () {
        var t = this.cfg.texts || {}, out = {}, pg = {};
        var map = {search: 'dtSearch', info: 'dtInfo', emptyTable: 'dtEmpty', infoEmpty: 'dtInfoEmpty', infoFiltered: 'dtFiltered',
            lengthMenu: 'dtLength', loadingRecords: 'dtLoading', zeroRecords: 'dtNotFound'};
        Object.keys(map).forEach(function (k) { if (t[map[k]]) { out[k] = t[map[k]]; } });
        ['First', 'Last', 'Next', 'Previous'].forEach(function (k) { if (t['dt' + k]) { pg[k.toLowerCase()] = t['dt' + k]; } });
        if (Object.keys(pg).length) {
            out.paginate = pg;
        }
        return out;
    };

    // ------------------------------------------------------------ export

    Grid.prototype.exportAs = function (format) {
        var self = this, p = this.dt.ajax.params() || {};
        var q = new URLSearchParams();
        q.set('format', format);
        if (p.search && p.search.value) {
            q.set('search[value]', p.search.value);
        }
        (p.order || []).forEach(function (o, i) {
            q.set('order[' + i + '][column]', o.column);
            q.set('order[' + i + '][dir]', o.dir);
        });
        (p.columns || []).forEach(function (c, i) {
            q.set('columns[' + i + '][data]', c.data == null ? '' : c.data);
            if (c.search && c.search.value) {
                q.set('columns[' + i + '][search][value]', c.search.value);
            }
        });
        Object.keys(this.fixed).forEach(function (k) { q.set('fixed[' + k + ']', self.fixed[k]); });
        var url = this.cfg.urls['export'] + '?' + q.toString();
        if (format === 'print') {
            window.open(url, '_blank');
        } else {
            window.location.href = url;
        }
    };

    // ------------------------------------------------------------ import

    Grid.prototype.importDialog = function () {
        var self = this, cfg = this.cfg, cls = this.cls;
        var body = el('div', {'class': 'jrg-import'});
        body.innerHTML = '<p>' + esc(cfg.texts.importHelp || 'Choose a CSV, Excel (.xlsx) or JSON file. Its first row names the columns.') + '</p>'
            + '<input type="file" accept=".csv,.txt,.xlsx,.json" class="' + esc(cls.input || '') + '">'
            + '<div class="jrg-step2"></div><div class="jrg-report"></div>';
        var close = el('button', {type: 'button', 'class': cls.secondary || ''}, esc(cfg.texts.close || 'Close'));
        var run = el('button', {type: 'button', 'class': cls.primary || '', disabled: true}, esc(cfg.texts.importRun || 'Import'));
        var d = this.dialog(cfg.texts['import'] || 'Import', body, [close, run]);
        d.classList.add('jrg-wide');
        close.addEventListener('click', function () { d.close(); });
        var token = null;
        var file = body.querySelector('input[type=file]');
        file.addEventListener('change', function () {
            if (!file.files.length) {
                return;
            }
            var fd = new FormData();
            fd.append('file', file.files[0]);
            d.querySelector('.jrg-err').textContent = '';
            self.request('POST', cfg.urls.importPreview, fd, true).then(function (p) {
                token = p.token;
                var cols = cfg.columns.filter(function (c) { return c.importable; });
                var colOpts = function (sel) {
                    return '<option value="">' + esc(cfg.texts.skip || '(not imported)') + '</option>' + cols.map(function (c) {
                        return '<option value="' + esc(c.name) + '"' + (c.name === sel ? ' selected' : '') + '>' + esc(c.label) + '</option>';
                    }).join('');
                };
                var h = '<p>' + esc(p.count) + ' ' + esc(cfg.texts.rowsInFile || 'rows in the file.') + '</p><table class="jrg-map"><tr><th>'
                    + esc(cfg.texts.heading || 'In the file') + '</th><th>' + esc(cfg.texts.column || 'Column') + '</th><th>'
                    + esc(cfg.texts.example || 'First value') + '</th></tr>';
                p.headers.forEach(function (hd, i) {
                    h += '<tr><td>' + esc(hd) + '</td><td><select data-h="' + esc(hd) + '" class="' + esc(cls.select || '') + '">'
                        + colOpts(p.mapping[hd]) + '</select></td><td>' + esc(p.sample[0] ? p.sample[0][i] : '') + '</td></tr>';
                });
                h += '</table><p><label>' + esc(cfg.texts.mode || 'Rows:') + ' <select class="jrg-mode ' + esc(cls.select || '') + '">'
                    + '<option value="insert">' + esc(cfg.texts.modeInsert || 'Add new rows') + '</option>'
                    + '<option value="upsert">' + esc(cfg.texts.modeUpsert || 'Add new rows, update the ones found') + '</option>'
                    + '<option value="update">' + esc(cfg.texts.modeUpdate || 'Only update the rows found') + '</option></select></label> '
                    + '<label>' + esc(cfg.texts.key || 'found by') + ' <select class="jrg-key ' + esc(cls.select || '') + '">'
                    + cols.map(function (c) { return '<option value="' + esc(c.name) + '"' + (c.name === cfg.importKey ? ' selected' : '') + '>' + esc(c.label) + '</option>'; }).join('')
                    + '</select></label></p><p><label><input type="checkbox" class="jrg-all"> '
                    + esc(cfg.texts.allOrNothing || 'All or nothing: when a row has an error, nothing is imported') + '</label></p>';
                body.querySelector('.jrg-step2').innerHTML = h;
                run.disabled = false;
            }).catch(function (err) { d.querySelector('.jrg-err').textContent = err.message; });
        });
        run.addEventListener('click', function () {
            var mapping = {};
            body.querySelectorAll('select[data-h]').forEach(function (s) { mapping[s.getAttribute('data-h')] = s.value; });
            run.disabled = true;
            d.querySelector('.jrg-err').textContent = '';
            self.request('POST', cfg.urls.importRun, {token: token, mapping: mapping, mode: body.querySelector('.jrg-mode').value,
                key: body.querySelector('.jrg-key').value, allOrNothing: body.querySelector('.jrg-all').checked}).then(function (r) {
                var h = '<p><b>' + esc(r.inserted) + '</b> ' + esc(cfg.texts.inserted || 'added') + ', <b>' + esc(r.updated) + '</b> '
                    + esc(cfg.texts.updated || 'updated') + ', <b>' + esc(r.skipped) + '</b> ' + esc(cfg.texts.skipped || 'skipped')
                    + (r.rolledBack ? ' \u2014 ' + esc(cfg.texts.rolledBack || 'nothing was imported because some rows have errors') : '') + '.</p>';
                if (r.errors && r.errors.length) {
                    h += '<table class="jrg-map"><tr><th>' + esc(cfg.texts.line || 'Line') + '</th><th>' + esc(cfg.texts.problem || 'Problem') + '</th></tr>';
                    r.errors.forEach(function (e) { h += '<tr><td>' + esc(e.row) + '</td><td>' + esc(e.messages.join(' ')) + '</td></tr>'; });
                    h += '</table>';
                }
                body.querySelector('.jrg-step2').innerHTML = '';
                body.querySelector('.jrg-report').innerHTML = h;
                self.dt.draw(false);
            }).catch(function (err) {
                run.disabled = false;
                d.querySelector('.jrg-err').textContent = err.message;
            });
        });
    };

    window.JrGrid = {
        init: function (cfg) {
            var start = function () {
                ready().then(function () { new Grid(cfg).start(); }).catch(function (e) {
                    var r = document.querySelector(cfg.el);
                    if (r) {
                        r.insertAdjacentHTML('afterbegin', '<p class="jrg-err">' + esc(e.message) + '</p>');
                    }
                });
            };
            if (document.readyState === 'loading') {
                document.addEventListener('DOMContentLoaded', start);
            } else {
                start();
            }
        }
    };
})();
