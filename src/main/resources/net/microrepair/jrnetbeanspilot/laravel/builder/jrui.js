/*!
 * jrui 1.0.0 - UI components for pages made with the Visual Builder of JR NetBeans Pilot.
 * Copyright 2026 Jose Rodriguez. Licensed under the Apache License, Version 2.0.
 *
 * Each component starts from ordinary HTML that works without this script: a number input becomes
 * stars, a select becomes a searchable list, and so on. The original input stays in the page (hidden)
 * and keeps the value, so forms, validation and Livewire work as before.
 *
 * Usage: <input type="number" name="score" max="5" data-jrui="rating">, then this script.
 * Parts added later (modals, Livewire, line items) are set up by themselves.
 * JrUI.init(element) sets up a part of the page by hand; JrUI.register(name, fn) adds a component.
 */
(function () {
    'use strict';

    var VERSION = '1.0.0';
    var widgets = {};

    // ------------------------------------------------------------------ helpers

    function h(tag, attrs, kids) {
        var el = document.createElement(tag);
        if (attrs) {
            Object.keys(attrs).forEach(function (k) {
                var v = attrs[k];
                if (v === null || v === undefined || v === false) {
                    return;
                }
                if (k === 'text') {
                    el.textContent = v;
                } else if (k === 'cls') {
                    el.className = v;
                } else if (k.indexOf('on') === 0 && typeof v === 'function') {
                    el.addEventListener(k.substring(2), v);
                } else {
                    el.setAttribute(k, v === true ? '' : String(v));
                }
            });
        }
        (kids || []).forEach(function (c) {
            if (c !== null && c !== undefined) {
                el.appendChild(typeof c === 'string' ? document.createTextNode(c) : c);
            }
        });
        return el;
    }

    /** Tells the page (and Livewire, Alpine...) that the input's value changed. */
    function fire(el) {
        el.dispatchEvent(new Event('input', {bubbles: true}));
        el.dispatchEvent(new Event('change', {bubbles: true}));
    }

    /** Hides the original input but keeps it in the form (it still sends its value and can be checked). */
    function hide(el) {
        el.classList.add('jrui-sr');
        el.setAttribute('tabindex', '-1');
        el.setAttribute('aria-hidden', 'true');
    }

    function data(el, key, def) {
        var v = el.getAttribute('data-jrui-' + key);
        return v === null || v === '' ? def : v;
    }

    function num(v, def) {
        var n = parseFloat(v);
        return isNaN(n) ? def : n;
    }

    function after(ref, el) {
        ref.parentNode.insertBefore(el, ref.nextSibling);
        return el;
    }

    /** When the browser says a hidden input is invalid, mark the widget and move the focus to it. */
    function invalidGoesTo(input, widget, focusEl) {
        input.addEventListener('invalid', function () {
            widget.classList.add('jrui-invalid');
            if (focusEl && focusEl.focus) {
                focusEl.focus();
            }
        });
        input.addEventListener('change', function () {
            widget.classList.remove('jrui-invalid');
        });
    }

    function bytes(n) {
        n = Number(n) || 0;
        if (n < 1024) {
            return n + ' B';
        }
        if (n < 1048576) {
            return (n / 1024).toFixed(n < 10240 ? 1 : 0) + ' KB';
        }
        return (n / 1048576).toFixed(1) + ' MB';
    }

    function pad2(n) {
        return (n < 10 ? '0' : '') + n;
    }

    function isoDate(d) {
        return d.getFullYear() + '-' + pad2(d.getMonth() + 1) + '-' + pad2(d.getDate());
    }

    // ------------------------------------------------------------------ rating

    widgets.rating = function (input) {
        var max = Math.max(1, Math.min(10, Math.round(num(input.getAttribute('max'), 5))));
        var min = Math.max(0, Math.round(num(input.getAttribute('min'), 1)));
        var box = h('div', {cls: 'jrui-rating', role: 'radiogroup', 'aria-label': labelOf(input)});
        var stars = [];
        hide(input);
        function value() {
            return Math.round(num(input.value, 0));
        }
        function paint(upTo) {
            stars.forEach(function (s, i) {
                var on = i < upTo;
                s.classList.toggle('on', on);
                s.setAttribute('aria-checked', String(i + 1 === value()));
                s.tabIndex = (i + 1 === (value() || 1)) ? 0 : -1;
            });
        }
        function set(v) {
            if (input.disabled || input.readOnly) {
                return;
            }
            input.value = v === 0 ? '' : String(v);
            paint(v);
            fire(input);
        }
        for (var i = 1; i <= max; i++) {
            (function (n) {
                var s = h('button', {type: 'button', cls: 'jrui-star', role: 'radio', 'aria-label': n + ' / ' + max,
                    text: '\u2605'});
                s.addEventListener('click', function () {
                    set(value() === n && !input.required ? 0 : Math.max(n, min));
                });
                s.addEventListener('mouseenter', function () { paint(n); });
                s.addEventListener('keydown', function (e) {
                    var v = value() || 0;
                    if (e.key === 'ArrowRight' || e.key === 'ArrowUp') {
                        set(Math.min(max, v + 1));
                    } else if (e.key === 'ArrowLeft' || e.key === 'ArrowDown') {
                        set(Math.max(min, v - 1));
                    } else {
                        return;
                    }
                    e.preventDefault();
                    stars[Math.max(0, value() - 1)].focus();
                });
                stars.push(s);
                box.appendChild(s);
            })(i);
        }
        box.addEventListener('mouseleave', function () { paint(value()); });
        after(input, box);
        input.addEventListener('change', function () { paint(value()); });
        invalidGoesTo(input, box, stars[0]);
        paint(value());
    };

    function labelOf(input) {
        if (input.id) {
            var l = document.querySelector('label[for="' + cssEscape(input.id) + '"]');
            if (l) {
                return l.textContent.replace(/\*\s*$/, '').trim();
            }
        }
        return input.getAttribute('aria-label') || input.name || '';
    }

    function cssEscape(s) {
        return window.CSS && CSS.escape ? CSS.escape(s) : String(s).replace(/["\\]/g, '\\$&');
    }

    // ------------------------------------------------------------------ slider

    widgets.slider = function (input) {
        var min = num(input.getAttribute('min'), 0);
        var max = num(input.getAttribute('max'), 100);
        var step = input.getAttribute('step') || '1';
        var suffix = data(input, 'suffix', '');
        var range = h('input', {type: 'range', min: min, max: max, step: step, cls: 'jrui-range',
            'aria-label': labelOf(input)});
        var out = h('output', {cls: 'jrui-range-value'});
        var box = h('div', {cls: 'jrui-slider'}, [range, out]);
        hide(input);
        function show() {
            out.textContent = input.value === '' ? '\u2013' : input.value + suffix;
        }
        range.value = input.value === '' ? String(min) : input.value;
        range.disabled = input.disabled || input.readOnly;
        range.addEventListener('input', function () {
            input.value = range.value;
            show();
            fire(input);
        });
        input.addEventListener('change', function () {
            if (input.value !== '') {
                range.value = input.value;
            }
            show();
        });
        after(input, box);
        invalidGoesTo(input, box, range);
        show();
    };

    // ------------------------------------------------------------------ money

    widgets.money = function (input) {
        var symbol = data(input, 'currency', '$');
        var box = h('div', {cls: 'jrui-money'}, [h('span', {cls: 'jrui-money-symbol', text: symbol, 'aria-hidden': 'true'})]);
        input.parentNode.insertBefore(box, input);
        box.appendChild(input);
        input.classList.add('jrui-money-input');
        if (!input.getAttribute('step')) {
            input.setAttribute('step', '0.01');
        }
        input.setAttribute('inputmode', 'decimal');
        function format() {
            if (input.value !== '' && !isNaN(parseFloat(input.value))) {
                input.value = parseFloat(input.value).toFixed(2);
            }
        }
        input.addEventListener('blur', format);
        format();
    };

    // ------------------------------------------------------------------ tags

    widgets.tags = function (input) {
        var list = [];
        var box = h('div', {cls: 'jrui-tags'});
        var typing = h('input', {type: 'text', cls: 'jrui-tags-input', 'aria-label': labelOf(input),
            placeholder: input.getAttribute('placeholder') || 'Type and press Enter'});
        var max = Math.round(num(input.getAttribute('maxlength'), 0));
        hide(input);
        function read() {
            list = input.value.split(',').map(function (s) { return s.trim(); }).filter(Boolean);
        }
        function write() {
            input.value = list.join(', ');
            fire(input);
        }
        function draw() {
            Array.prototype.slice.call(box.querySelectorAll('.jrui-tag')).forEach(function (t) { t.remove(); });
            list.forEach(function (t, i) {
                var chip = h('span', {cls: 'jrui-tag'}, [t, h('button', {type: 'button', cls: 'jrui-tag-x',
                    'aria-label': 'Remove ' + t, text: '\u00d7', onclick: function () {
                        list.splice(i, 1);
                        write();
                        draw();
                        typing.focus();
                    }})]);
                box.insertBefore(chip, typing);
            });
        }
        function add(text) {
            text.split(',').map(function (s) { return s.trim(); }).filter(Boolean).forEach(function (t) {
                var lower = list.map(function (x) { return x.toLowerCase(); });
                if (lower.indexOf(t.toLowerCase()) < 0 && (!max || (list.concat([t]).join(', ')).length <= max)) {
                    list.push(t);
                }
            });
            write();
            draw();
        }
        typing.addEventListener('keydown', function (e) {
            if (e.key === 'Enter' || e.key === ',') {
                e.preventDefault();
                if (typing.value.trim()) {
                    add(typing.value);
                    typing.value = '';
                }
            } else if (e.key === 'Backspace' && typing.value === '' && list.length) {
                list.pop();
                write();
                draw();
            }
        });
        typing.addEventListener('blur', function () {
            if (typing.value.trim()) {
                add(typing.value);
                typing.value = '';
            }
        });
        box.addEventListener('click', function (e) {
            if (e.target === box) {
                typing.focus();
            }
        });
        typing.disabled = input.disabled || input.readOnly;
        box.appendChild(typing);
        after(input, box);
        invalidGoesTo(input, box, typing);
        input.addEventListener('change', function () {
            read();
            draw();
        });
        read();
        draw();
    };

    // ------------------------------------------------------------------ mask

    /** 9 = a digit, A = a letter, * = a letter or digit; anything else is typed for you. */
    widgets.mask = function (input) {
        var mask = data(input, 'mask', '');
        if (!mask) {
            return;
        }
        if (/^[^A*]*$/.test(mask)) {
            input.setAttribute('inputmode', 'numeric');
        }
        if (!input.getAttribute('placeholder')) {
            input.setAttribute('placeholder', mask.replace(/[9A*]/g, '_'));
        }
        input.setAttribute('maxlength', String(mask.length));
        function apply(raw) {
            var out = '';
            var chars = raw.replace(/[^A-Za-z0-9]/g, '');
            var k = 0;
            for (var i = 0; i < mask.length && k < chars.length; i++) {
                var m = mask.charAt(i);
                var c = chars.charAt(k);
                if (m === '9' || m === 'A' || m === '*') {
                    var ok = m === '9' ? /\d/.test(c) : m === 'A' ? /[A-Za-z]/.test(c) : true;
                    if (!ok) {
                        k++;
                        i--;
                        continue;
                    }
                    out += c;
                    k++;
                } else {
                    out += m;
                    if (c === m) {
                        k++;
                    }
                }
            }
            return out;
        }
        function check() {
            var done = input.value === '' || input.value.length === mask.length;
            input.setCustomValidity(done ? '' : 'Use the format ' + mask.replace(/9/g, '0'));
        }
        input.addEventListener('input', function () {
            var v = apply(input.value);
            if (v !== input.value) {
                input.value = v;
            }
            check();
        });
        input.value = apply(input.value);
        check();
    };

    // ------------------------------------------------------------------ searchable select

    widgets.search = function (select) {
        var many = select.multiple;
        var box = h('div', {cls: 'jrui-search' + (many ? ' jrui-search-many' : '')});
        var button = h('button', {type: 'button', cls: 'jrui-search-button', 'aria-haspopup': 'listbox',
            'aria-expanded': 'false', 'aria-label': labelOf(select)});
        var panel = h('div', {cls: 'jrui-search-panel', hidden: true});
        var filter = h('input', {type: 'search', cls: 'jrui-search-filter', placeholder: 'Search...',
            'aria-label': 'Search ' + labelOf(select)});
        var list = h('ul', {cls: 'jrui-search-list', role: 'listbox', 'aria-multiselectable': many ? 'true' : null});
        var active = -1;
        hide(select);
        panel.appendChild(filter);
        panel.appendChild(list);
        box.appendChild(button);
        box.appendChild(panel);
        after(select, box);

        function options() {
            return Array.prototype.slice.call(select.options);
        }
        function placeholder() {
            var first = select.options[0];
            return !many && first && first.value === '' ? first.textContent : 'Choose...';
        }
        function drawButton() {
            button.textContent = '';
            var chosen = options().filter(function (o) { return o.selected && o.value !== ''; });
            if (!chosen.length) {
                button.appendChild(h('span', {cls: 'jrui-muted', text: placeholder()}));
            } else if (!many) {
                button.appendChild(document.createTextNode(chosen[0].textContent));
            } else {
                chosen.forEach(function (o) {
                    button.appendChild(h('span', {cls: 'jrui-tag'}, [o.textContent, h('span', {cls: 'jrui-tag-x',
                        role: 'button', 'aria-label': 'Remove ' + o.textContent, text: '\u00d7', onclick: function (e) {
                            e.stopPropagation();
                            o.selected = false;
                            fire(select);
                            drawButton();
                            drawList();
                        }})]));
                });
            }
        }
        function shown() {
            var q = filter.value.trim().toLowerCase();
            return options().filter(function (o) {
                return (many || o.value !== '' || o.index === 0) && (!q || o.textContent.toLowerCase().indexOf(q) >= 0);
            });
        }
        function drawList() {
            list.textContent = '';
            var items = shown();
            if (!items.length) {
                list.appendChild(h('li', {cls: 'jrui-search-empty', text: 'No matches'}));
            }
            items.forEach(function (o, i) {
                var li = h('li', {cls: 'jrui-search-item' + (o.selected && o.value !== '' ? ' chosen' : '')
                    + (i === active ? ' active' : ''), role: 'option', 'aria-selected': String(o.selected),
                    text: (many ? (o.selected ? '\u2611 ' : '\u2610 ') : '') + o.textContent});
                li.addEventListener('mousedown', function (e) {
                    e.preventDefault();
                    e.stopPropagation(); // the list is drawn again: the item is gone when the page sees the click
                    pick(o);
                });
                list.appendChild(li);
            });
        }
        function pick(o) {
            if (many) {
                o.selected = !o.selected;
            } else {
                select.value = o.value;
                close();
                button.focus();
            }
            fire(select);
            drawButton();
            drawList();
        }
        function open() {
            if (select.disabled) {
                return;
            }
            panel.hidden = false;
            button.setAttribute('aria-expanded', 'true');
            filter.value = '';
            active = -1;
            drawList();
            filter.focus();
        }
        function close() {
            panel.hidden = true;
            button.setAttribute('aria-expanded', 'false');
        }
        button.addEventListener('click', function () {
            if (panel.hidden) {
                open();
            } else {
                close();
            }
        });
        button.addEventListener('keydown', function (e) {
            if (e.key === 'ArrowDown' || e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                open();
            }
        });
        filter.addEventListener('input', function () {
            active = 0;
            drawList();
        });
        filter.addEventListener('keydown', function (e) {
            var items = shown();
            if (e.key === 'ArrowDown') {
                active = Math.min(items.length - 1, active + 1);
            } else if (e.key === 'ArrowUp') {
                active = Math.max(0, active - 1);
            } else if (e.key === 'Enter') {
                e.preventDefault();
                if (items[active]) {
                    pick(items[active]);
                }
                return;
            } else if (e.key === 'Escape') {
                close();
                button.focus();
                return;
            } else {
                return;
            }
            e.preventDefault();
            drawList();
            var el = list.children[active];
            if (el && el.scrollIntoView) {
                el.scrollIntoView({block: 'nearest'});
            }
        });
        document.addEventListener('mousedown', function (e) {
            if (e.target.isConnected && !box.contains(e.target)) {
                close();
            }
        });
        select.addEventListener('change', drawButton);
        invalidGoesTo(select, box, button);
        drawButton();
    };

    // ------------------------------------------------------------------ password strength

    widgets.strength = function (input) {
        var wrap = h('div', {cls: 'jrui-password'});
        input.parentNode.insertBefore(wrap, input);
        wrap.appendChild(input);
        var eye = h('button', {type: 'button', cls: 'jrui-eye', text: 'Show', 'aria-pressed': 'false'});
        wrap.appendChild(eye);
        var bar = h('div', {cls: 'jrui-meter'}, [h('span')]);
        var says = h('div', {cls: 'jrui-meter-text', 'aria-live': 'polite'});
        after(wrap, says);
        after(wrap, bar);
        eye.addEventListener('click', function () {
            var show = input.type === 'password';
            input.type = show ? 'text' : 'password';
            eye.textContent = show ? 'Hide' : 'Show';
            eye.setAttribute('aria-pressed', String(show));
        });
        function score(v) {
            var s = 0;
            if (v.length >= 8) {
                s++;
            }
            if (v.length >= 12) {
                s++;
            }
            if (/[a-z]/.test(v) && /[A-Z]/.test(v)) {
                s++;
            }
            if (/\d/.test(v)) {
                s++;
            }
            if (/[^A-Za-z0-9]/.test(v)) {
                s++;
            }
            return v.length < 8 ? Math.min(s, 1) : s;
        }
        var words = ['Too short', 'Weak', 'Fair', 'Good', 'Strong', 'Very strong'];
        function show() {
            var v = input.value;
            var s = score(v);
            bar.className = 'jrui-meter s' + (v ? s : 0);
            bar.firstChild.style.width = (v ? Math.max(10, s * 20) : 0) + '%';
            says.textContent = v ? words[s] : '';
        }
        input.addEventListener('input', show);
        show();
    };

    // ------------------------------------------------------------------ drop zone (file)

    widgets.dropzone = function (input) {
        var zone = h('div', {cls: 'jrui-dropzone', tabindex: '0', role: 'button',
            'aria-label': labelOf(input) + ': drop files here or choose them'});
        var hint = h('div', {cls: 'jrui-dropzone-hint', text: input.multiple ? 'Drop files here or click to choose them'
            : 'Drop a file here or click to choose it'});
        var previews = h('div', {cls: 'jrui-previews'});
        zone.appendChild(hint);
        zone.appendChild(previews);
        hide(input);
        after(input, zone);
        function draw() {
            previews.textContent = '';
            Array.prototype.forEach.call(input.files || [], function (f) {
                var item = h('div', {cls: 'jrui-preview'});
                if (/^image\//.test(f.type) && window.URL && URL.createObjectURL) {
                    var img = h('img', {alt: '', src: URL.createObjectURL(f)});
                    img.addEventListener('load', function () { URL.revokeObjectURL(img.src); });
                    item.appendChild(img);
                } else {
                    item.appendChild(h('div', {cls: 'jrui-preview-file', text: (f.name.split('.').pop() || 'file')
                        .toUpperCase()}));
                }
                item.appendChild(h('div', {cls: 'jrui-preview-name', text: f.name + ' (' + bytes(f.size) + ')'}));
                previews.appendChild(item);
            });
        }
        zone.addEventListener('click', function () { input.click(); });
        zone.addEventListener('keydown', function (e) {
            if (e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                input.click();
            }
        });
        ['dragenter', 'dragover'].forEach(function (ev) {
            zone.addEventListener(ev, function (e) {
                e.preventDefault();
                zone.classList.add('over');
            });
        });
        ['dragleave', 'drop'].forEach(function (ev) {
            zone.addEventListener(ev, function () { zone.classList.remove('over'); });
        });
        zone.addEventListener('drop', function (e) {
            e.preventDefault();
            var files = e.dataTransfer && e.dataTransfer.files;
            if (!files || !files.length) {
                return;
            }
            try {
                var dt = new DataTransfer();
                Array.prototype.forEach.call(files, function (f, i) {
                    if (input.multiple || i === 0) {
                        dt.items.add(f);
                    }
                });
                input.files = dt.files;
                fire(input);
            } catch (err) {
                input.click();
            }
        });
        input.addEventListener('change', draw);
        invalidGoesTo(input, zone, zone);
        draw();
    };

    // ------------------------------------------------------------------ markdown

    /** Markdown to HTML for the preview: the text is escaped first, so it cannot add HTML of its own. */
    function markdown(src) {
        function esc(s) {
            return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
        }
        function inline(s) {
            return s
                .replace(/`([^`]+)`/g, '<code>$1</code>')
                .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
                .replace(/(^|[^*])\*([^*]+)\*/g, '$1<em>$2</em>')
                .replace(/\[([^\]]+)\]\(([^)\s]+)\)/g, function (m, text, url) {
                    return /^(https?:\/\/|mailto:|\/|#)/i.test(url) ? '<a href="' + url + '" rel="noopener">' + text + '</a>'
                        : text;
                });
        }
        var lines = esc(src || '').split(/\r?\n/);
        var html = [];
        var list = null;
        var code = false;
        lines.forEach(function (line) {
            if (/^```/.test(line)) {
                html.push(code ? '</code></pre>' : '<pre><code>');
                code = !code;
                return;
            }
            if (code) {
                html.push(line + '\n');
                return;
            }
            var m;
            var item = /^\s*([-*]|\d+\.)\s+(.*)$/.exec(line);
            if (item) {
                var tag = /\d/.test(item[1]) ? 'ol' : 'ul';
                if (list !== tag) {
                    if (list) {
                        html.push('</' + list + '>');
                    }
                    html.push('<' + tag + '>');
                    list = tag;
                }
                html.push('<li>' + inline(item[2]) + '</li>');
                return;
            }
            if (list) {
                html.push('</' + list + '>');
                list = null;
            }
            if ((m = /^(#{1,4})\s+(.*)$/.exec(line))) {
                html.push('<h' + (m[1].length + 2) + '>' + inline(m[2]) + '</h' + (m[1].length + 2) + '>');
            } else if ((m = /^&gt;\s?(.*)$/.exec(line))) {
                html.push('<blockquote>' + inline(m[1]) + '</blockquote>');
            } else if (line.trim() !== '') {
                html.push('<p>' + inline(line) + '</p>');
            }
        });
        if (list) {
            html.push('</' + list + '>');
        }
        if (code) {
            html.push('</code></pre>');
        }
        return html.join('');
    }

    widgets.markdown = function (area) {
        var box = h('div', {cls: 'jrui-markdown'});
        var bar = h('div', {cls: 'jrui-md-bar', role: 'toolbar', 'aria-label': 'Format'});
        var view = h('div', {cls: 'jrui-md-preview', hidden: true});
        var write = h('button', {type: 'button', cls: 'jrui-md-tab on', text: 'Write'});
        var look = h('button', {type: 'button', cls: 'jrui-md-tab', text: 'Preview'});
        area.parentNode.insertBefore(box, area);
        box.appendChild(bar);
        box.appendChild(area);
        box.appendChild(view);
        function wrap(before, afterText, placeholder) {
            var s = area.selectionStart;
            var e = area.selectionEnd;
            var chosen = area.value.substring(s, e) || placeholder;
            area.value = area.value.substring(0, s) + before + chosen + afterText + area.value.substring(e);
            area.focus();
            area.setSelectionRange(s + before.length, s + before.length + chosen.length);
            fire(area);
        }
        function lineStart(prefix) {
            var s = area.selectionStart;
            var start = area.value.lastIndexOf('\n', s - 1) + 1;
            area.value = area.value.substring(0, start) + prefix + area.value.substring(start);
            area.focus();
            area.setSelectionRange(s + prefix.length, s + prefix.length);
            fire(area);
        }
        [['B', 'Bold', function () { wrap('**', '**', 'bold text'); }],
            ['I', 'Italic', function () { wrap('*', '*', 'italic text'); }],
            ['H', 'Heading', function () { lineStart('## '); }],
            ['\u2022', 'List', function () { lineStart('- '); }],
            ['1.', 'Numbered list', function () { lineStart('1. '); }],
            ['\u201c', 'Quote', function () { lineStart('> '); }],
            ['</>', 'Code', function () { wrap('`', '`', 'code'); }],
            ['Link', 'Link', function () { wrap('[', '](https://)', 'link text'); }]].forEach(function (b) {
            bar.appendChild(h('button', {type: 'button', cls: 'jrui-md-btn', title: b[1], 'aria-label': b[1], text: b[0],
                onclick: b[2]}));
        });
        bar.appendChild(h('span', {cls: 'jrui-md-space'}));
        bar.appendChild(write);
        bar.appendChild(look);
        write.addEventListener('click', function () {
            view.hidden = true;
            area.hidden = false;
            write.classList.add('on');
            look.classList.remove('on');
            area.focus();
        });
        look.addEventListener('click', function () {
            view.innerHTML = markdown(area.value) || '<p class="jrui-muted">Nothing to preview.</p>';
            view.style.minHeight = area.offsetHeight + 'px';
            view.hidden = false;
            area.hidden = true;
            look.classList.add('on');
            write.classList.remove('on');
        });
        area.addEventListener('keydown', function (e) {
            if ((e.ctrlKey || e.metaKey) && (e.key === 'b' || e.key === 'i')) {
                e.preventDefault();
                if (e.key === 'b') {
                    wrap('**', '**', 'bold text');
                } else {
                    wrap('*', '*', 'italic text');
                }
            }
        });
    };

    // ------------------------------------------------------------------ signature

    widgets.signature = function (area) {
        var height = Math.round(num(data(area, 'height', 160), 160));
        var canvas = h('canvas', {cls: 'jrui-signature-pad', height: height, 'aria-label': labelOf(area) + ': sign here',
            role: 'img'});
        var clear = h('button', {type: 'button', cls: 'jrui-btn', text: 'Clear'});
        var box = h('div', {cls: 'jrui-signature'}, [canvas, h('div', {cls: 'jrui-signature-bar'}, [
            h('span', {cls: 'jrui-muted', text: 'Sign with the mouse, a pen or a finger'}), clear])]);
        var ctx = canvas.getContext('2d');
        var drawing = false;
        var drawn = false;
        var last = null;
        hide(area);
        after(area, box);
        function size() {
            var w = Math.max(200, box.clientWidth || 400);
            var keep = drawn ? canvas.toDataURL('image/png') : '';
            canvas.width = w;
            canvas.height = height;
            ctx.lineWidth = 2.2;
            ctx.lineCap = 'round';
            ctx.lineJoin = 'round';
            ctx.strokeStyle = '#111827';
            if (keep) {
                load(keep);
            } else if (/^data:image\/png;base64,/.test(area.value)) {
                load(area.value);
            }
        }
        function load(url) {
            var img = new Image();
            img.onload = function () {
                ctx.drawImage(img, 0, 0);
                drawn = true;
            };
            img.src = url;
        }
        function point(e) {
            var r = canvas.getBoundingClientRect();
            return {x: (e.clientX - r.left) * (canvas.width / r.width), y: (e.clientY - r.top) * (canvas.height / r.height)};
        }
        function save() {
            area.value = drawn ? canvas.toDataURL('image/png') : '';
            fire(area);
        }
        canvas.addEventListener('pointerdown', function (e) {
            if (area.disabled || area.readOnly) {
                return;
            }
            drawing = true;
            last = point(e);
            canvas.setPointerCapture && canvas.setPointerCapture(e.pointerId);
            e.preventDefault();
        });
        canvas.addEventListener('pointermove', function (e) {
            if (!drawing) {
                return;
            }
            var p = point(e);
            ctx.beginPath();
            ctx.moveTo(last.x, last.y);
            ctx.lineTo(p.x, p.y);
            ctx.stroke();
            last = p;
            drawn = true;
        });
        ['pointerup', 'pointercancel', 'pointerleave'].forEach(function (ev) {
            canvas.addEventListener(ev, function () {
                if (drawing) {
                    drawing = false;
                    save();
                }
            });
        });
        clear.addEventListener('click', function () {
            ctx.clearRect(0, 0, canvas.width, canvas.height);
            drawn = false;
            save();
        });
        invalidGoesTo(area, box, canvas);
        size();
        if (window.ResizeObserver) {
            var lastW = box.clientWidth;
            new ResizeObserver(function () {
                if (Math.abs(box.clientWidth - lastW) > 20) {
                    lastW = box.clientWidth;
                    size();
                }
            }).observe(box);
        }
    };

    // ------------------------------------------------------------------ accordion and steps

    function sections(box) {
        return Array.prototype.slice.call(box.children).filter(function (c) {
            return c.classList.contains('jrui-section');
        });
    }

    function titleOf(sec, i) {
        var t = sec.querySelector('.jrui-section-title');
        return t ? t.textContent.trim() : sec.getAttribute('data-jrui-title') || 'Step ' + (i + 1);
    }

    widgets.accordion = function (box) {
        var secs = sections(box);
        var many = data(box, 'many', '') === '1';
        secs.forEach(function (sec, i) {
            var title = sec.querySelector('.jrui-section-title');
            var body = sec.querySelector('.jrui-section-body');
            if (!title || !body) {
                return;
            }
            var btn = h('button', {type: 'button', cls: 'jrui-section-toggle', 'aria-expanded': String(i === 0),
                text: titleOf(sec, i)});
            title.textContent = '';
            title.appendChild(btn);
            body.hidden = i !== 0;
            btn.addEventListener('click', function () {
                var open = body.hidden;
                if (!many) {
                    secs.forEach(function (s) {
                        var b = s.querySelector('.jrui-section-body');
                        var t = s.querySelector('.jrui-section-toggle');
                        if (b && t) {
                            b.hidden = true;
                            t.setAttribute('aria-expanded', 'false');
                        }
                    });
                }
                body.hidden = !open;
                btn.setAttribute('aria-expanded', String(open));
            });
            // a field with an error opens its section
            body.addEventListener('invalid', function () {
                body.hidden = false;
                btn.setAttribute('aria-expanded', 'true');
            }, true);
        });
        openWithErrors(box, secs, function (i) {
            var b = secs[i].querySelector('.jrui-section-body');
            var t = secs[i].querySelector('.jrui-section-toggle');
            b.hidden = false;
            t.setAttribute('aria-expanded', 'true');
        });
    };

    /** The section holding the first field with a server error (data-jrui-errors lists their names). */
    function openWithErrors(box, secs, open) {
        var names = (box.getAttribute('data-jrui-errors') || '').split(',').map(function (s) { return s.trim(); })
            .filter(Boolean);
        for (var i = 0; i < secs.length; i++) {
            for (var k = 0; k < names.length; k++) {
                var base = names[k].split('.')[0];
                if (secs[i].querySelector('[name="' + cssEscape(base) + '"],[name="' + cssEscape(base) + '[]"]')) {
                    open(i);
                    return true;
                }
            }
        }
        return false;
    }

    widgets.steps = function (box) {
        var secs = sections(box);
        if (!secs.length) {
            return;
        }
        var form = box.closest('form');
        var current = 0;
        var head = h('ol', {cls: 'jrui-steps-head'});
        var back = h('button', {type: 'button', cls: 'jrui-btn', text: 'Back'});
        var next = h('button', {type: 'button', cls: 'jrui-btn jrui-btn-main', text: 'Next'});
        var nav = h('div', {cls: 'jrui-steps-nav'}, [back, next]);
        // the form's save buttons show on the last step only
        var submits = form ? Array.prototype.slice.call(form.querySelectorAll('button[type="submit"],input[type="submit"]'))
            : [];
        box.insertBefore(head, box.firstChild);
        box.appendChild(nav);
        secs.forEach(function (sec, i) {
            var t = sec.querySelector('.jrui-section-title');
            if (t) {
                t.hidden = true;
            }
            head.appendChild(h('li', {cls: 'jrui-step'}, [h('button', {type: 'button', cls: 'jrui-step-btn',
                onclick: function () { go(i, i > current); }}, [h('span', {cls: 'jrui-step-n', text: String(i + 1)}),
                h('span', {text: titleOf(sec, i)})])]));
        });
        function valid(i) {
            var bad = null;
            Array.prototype.forEach.call(secs[i].querySelectorAll('input,select,textarea'), function (el) {
                if (!bad && el.willValidate && !el.checkValidity()) {
                    bad = el;
                }
            });
            if (bad) {
                bad.reportValidity();
                return false;
            }
            return true;
        }
        function go(i, checking) {
            if (checking) {
                for (var k = current; k < i; k++) {
                    if (!valid(k)) {
                        show(k);
                        return;
                    }
                }
            }
            show(i);
        }
        function show(i) {
            current = Math.max(0, Math.min(secs.length - 1, i));
            secs.forEach(function (s, k) { s.hidden = k !== current; });
            Array.prototype.forEach.call(head.children, function (li, k) {
                li.classList.toggle('on', k === current);
                li.classList.toggle('done', k < current);
                li.firstChild.setAttribute('aria-current', k === current ? 'step' : 'false');
            });
            back.hidden = current === 0;
            next.hidden = current === secs.length - 1;
            submits.forEach(function (b) { b.hidden = current !== secs.length - 1; });
        }
        back.addEventListener('click', function () { show(current - 1); });
        next.addEventListener('click', function () { go(current + 1, true); });
        if (form) {
            // a field the browser refuses on submit shows its step
            form.addEventListener('invalid', function (e) {
                for (var k = 0; k < secs.length; k++) {
                    if (secs[k].contains(e.target)) {
                        if (k !== current) {
                            show(k);
                        }
                        break;
                    }
                }
            }, true);
        }
        if (!openWithErrors(box, secs, show)) {
            show(0);
        }
    };

    // ------------------------------------------------------------------ table

    widgets.table = function (box) {
        var table = box.querySelector('table');
        var body = table && table.tBodies[0];
        if (!body) {
            return;
        }
        var perPage = Math.max(0, Math.round(num(data(box, 'page', 10), 10)));
        var name = data(box, 'csv', 'table') + '.csv';
        var heads = Array.prototype.slice.call(table.tHead ? table.tHead.rows[0].cells : []);
        var rows = Array.prototype.slice.call(body.rows).filter(function (r) {
            return !(r.cells.length === 1 && r.cells[0].colSpan > 1);
        });
        var shown = rows.slice();
        var page = 0;
        var sortCol = -1;
        var sortDir = 1;
        var q = h('input', {type: 'search', cls: 'jrui-input', placeholder: 'Search', 'aria-label': 'Search the table'});
        var csv = h('button', {type: 'button', cls: 'jrui-btn', text: 'CSV'});
        var count = h('span', {cls: 'jrui-muted'});
        var prev = h('button', {type: 'button', cls: 'jrui-btn', text: '\u2039', 'aria-label': 'Previous page'});
        var nextB = h('button', {type: 'button', cls: 'jrui-btn', text: '\u203a', 'aria-label': 'Next page'});
        var tools = h('div', {cls: 'jrui-table-tools'}, [q, h('span', {cls: 'jrui-md-space'}), csv]);
        var pager = h('div', {cls: 'jrui-table-pager'}, [count, h('span', {cls: 'jrui-md-space'}), prev, nextB]);
        box.insertBefore(tools, box.firstChild);
        box.appendChild(pager);
        function cellText(r, i) {
            var c = r.cells[i];
            return c ? c.textContent.trim() : '';
        }
        function compare(a, b) {
            var x = cellText(a, sortCol);
            var y = cellText(b, sortCol);
            var nx = parseFloat(x.replace(/[^0-9.\-]/g, ''));
            var ny = parseFloat(y.replace(/[^0-9.\-]/g, ''));
            if (/^[\s$\u20ac\u00a3\-0-9.,%]+$/.test(x) && /^[\s$\u20ac\u00a3\-0-9.,%]+$/.test(y) && !isNaN(nx) && !isNaN(ny)) {
                return (nx - ny) * sortDir;
            }
            return x.localeCompare(y, undefined, {numeric: true, sensitivity: 'base'}) * sortDir;
        }
        function draw() {
            var term = q.value.trim().toLowerCase();
            shown = rows.filter(function (r) { return !term || r.textContent.toLowerCase().indexOf(term) >= 0; });
            if (sortCol >= 0) {
                shown.sort(compare);
            }
            var pages = perPage ? Math.max(1, Math.ceil(shown.length / perPage)) : 1;
            page = Math.min(page, pages - 1);
            rows.forEach(function (r) { r.hidden = true; });
            var from = perPage ? page * perPage : 0;
            var to = perPage ? from + perPage : shown.length;
            shown.forEach(function (r, i) {
                body.appendChild(r);
                r.hidden = i < from || i >= to;
            });
            count.textContent = shown.length ? (from + 1) + '\u2013' + Math.min(to, shown.length) + ' of ' + shown.length
                : 'No matches';
            prev.disabled = page === 0;
            nextB.disabled = page >= pages - 1;
            prev.hidden = nextB.hidden = !perPage;
        }
        heads.forEach(function (th, i) {
            if (!th.textContent.trim()) {
                return;
            }
            th.classList.add('jrui-sortable');
            th.tabIndex = 0;
            th.setAttribute('aria-sort', 'none');
            function sort() {
                sortDir = sortCol === i ? -sortDir : 1;
                sortCol = i;
                heads.forEach(function (x) { x.setAttribute('aria-sort', 'none'); });
                th.setAttribute('aria-sort', sortDir > 0 ? 'ascending' : 'descending');
                draw();
            }
            th.addEventListener('click', sort);
            th.addEventListener('keydown', function (e) {
                if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    sort();
                }
            });
        });
        q.addEventListener('input', function () {
            page = 0;
            draw();
        });
        prev.addEventListener('click', function () {
            page--;
            draw();
        });
        nextB.addEventListener('click', function () {
            page++;
            draw();
        });
        csv.addEventListener('click', function () {
            function cell(s) {
                s = String(s);
                if (/^[=+\-@\t\r]/.test(s)) {
                    s = "'" + s; // a spreadsheet must not run it as a formula
                }
                return /[",\n;]/.test(s) ? '"' + s.replace(/"/g, '""') + '"' : s;
            }
            var lines = [heads.map(function (th) { return cell(th.textContent.trim()); }).join(',')];
            shown.forEach(function (r) {
                lines.push(Array.prototype.map.call(r.cells, function (c) { return cell(c.textContent.trim()); }).join(','));
            });
            var blob = new Blob(['\ufeff' + lines.join('\r\n')], {type: 'text/csv;charset=utf-8'});
            var a = h('a', {href: URL.createObjectURL(blob), download: name});
            document.body.appendChild(a);
            a.click();
            setTimeout(function () {
                URL.revokeObjectURL(a.href);
                a.remove();
            }, 500);
        });
        draw();
    };

    // ------------------------------------------------------------------ calendar

    widgets.calendar = function (box) {
        var events = [];
        var json = box.querySelector('script[type="application/json"]');
        try {
            events = JSON.parse(json ? json.textContent : '[]') || [];
        } catch (e) {
            events = [];
        }
        var mondayFirst = data(box, 'start', 'sunday') === 'monday';
        var byDay = {};
        events.forEach(function (ev) {
            var day = String(ev.date || '').substring(0, 10);
            if (/^\d{4}-\d{2}-\d{2}$/.test(day)) {
                (byDay[day] = byDay[day] || []).push(ev);
            }
        });
        var today = new Date();
        var month = new Date(today.getFullYear(), today.getMonth(), 1);
        var startAt = data(box, 'month', '');
        if (/^\d{4}-\d{2}$/.test(startAt)) {
            month = new Date(Number(startAt.substring(0, 4)), Number(startAt.substring(5, 7)) - 1, 1);
        }
        var title = h('div', {cls: 'jrui-cal-title', 'aria-live': 'polite'});
        var prev = h('button', {type: 'button', cls: 'jrui-btn', text: '\u2039', 'aria-label': 'Previous month'});
        var next = h('button', {type: 'button', cls: 'jrui-btn', text: '\u203a', 'aria-label': 'Next month'});
        var now = h('button', {type: 'button', cls: 'jrui-btn', text: 'Today'});
        var grid = h('div', {cls: 'jrui-cal-grid', role: 'grid'});
        var cal = h('div', {cls: 'jrui-calendar'}, [h('div', {cls: 'jrui-cal-head'}, [prev, title, next, now]), grid]);
        box.appendChild(cal);
        var dayNames = [];
        for (var d = 0; d < 7; d++) {
            var base = new Date(2023, 0, 1 + d + (mondayFirst ? 1 : 0)); // 2023-01-01 was a Sunday
            dayNames.push(base.toLocaleDateString(undefined, {weekday: 'short'}));
        }
        function draw() {
            grid.textContent = '';
            title.textContent = month.toLocaleDateString(undefined, {month: 'long', year: 'numeric'});
            dayNames.forEach(function (n) { grid.appendChild(h('div', {cls: 'jrui-cal-dayname', text: n})); });
            var first = new Date(month.getFullYear(), month.getMonth(), 1);
            var shift = (first.getDay() - (mondayFirst ? 1 : 0) + 7) % 7;
            var start = new Date(first.getFullYear(), first.getMonth(), 1 - shift);
            for (var i = 0; i < 42; i++) {
                var day = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i);
                var key = isoDate(day);
                var cell = h('div', {cls: 'jrui-cal-day' + (day.getMonth() !== month.getMonth() ? ' other' : '')
                    + (key === isoDate(today) ? ' today' : ''), role: 'gridcell'},
                    [h('div', {cls: 'jrui-cal-num', text: String(day.getDate())})]);
                var list = byDay[key] || [];
                list.slice(0, 3).forEach(function (ev) {
                    var hm = String(ev.date || '').substring(11, 16);
                    var time = /^\d\d:\d\d$/.test(hm) && hm !== '00:00' ? hm + ' ' : ''; // a date without a time shows none
                    var label = time + (ev.title || '');
                    var safe = ev.url && /^(https?:\/\/|\/)/i.test(String(ev.url));
                    cell.appendChild(safe ? h('a', {cls: 'jrui-cal-event', href: ev.url, title: label, text: label})
                        : h('div', {cls: 'jrui-cal-event', title: label, text: label}));
                });
                if (list.length > 3) {
                    cell.appendChild(h('div', {cls: 'jrui-cal-more', text: '+' + (list.length - 3) + ' more',
                        title: list.slice(3).map(function (ev) { return ev.title; }).join('\n')}));
                }
                if (i === 35 && day.getMonth() !== month.getMonth()) {
                    break; // no sixth week made only of the next month
                }
                grid.appendChild(cell);
            }
        }
        prev.addEventListener('click', function () {
            month = new Date(month.getFullYear(), month.getMonth() - 1, 1);
            draw();
        });
        next.addEventListener('click', function () {
            month = new Date(month.getFullYear(), month.getMonth() + 1, 1);
            draw();
        });
        now.addEventListener('click', function () {
            month = new Date(today.getFullYear(), today.getMonth(), 1);
            draw();
        });
        draw();
    };

    // ------------------------------------------------------------------ file manager

    widgets.files = function (box) {
        var url = data(box, 'url', '');
        var token = data(box, 'token', '') || (document.querySelector('meta[name="csrf-token"]') || {}).content || '';
        var canUpload = data(box, 'upload', '1') === '1';
        var canDelete = data(box, 'delete', '1') === '1';
        var accept = data(box, 'accept', '');
        var maxKb = Math.round(num(data(box, 'max', 10240), 10240));
        if (!url) {
            return;
        }
        var input = h('input', {type: 'file', multiple: true, cls: 'jrui-sr', tabindex: '-1', accept: accept || null});
        var upload = h('button', {type: 'button', cls: 'jrui-btn jrui-btn-main', text: 'Upload files'});
        var find = h('input', {type: 'search', cls: 'jrui-input', placeholder: 'Search files', 'aria-label': 'Search files'});
        var msg = h('div', {cls: 'jrui-files-msg', 'aria-live': 'polite'});
        var drop = h('div', {cls: 'jrui-dropzone jrui-files-drop', text: 'Drop files here to upload them'});
        var tbody = h('tbody');
        var table = h('table', {cls: 'jrui-files-table'}, [h('thead', null, [h('tr', null, [h('th', {text: 'Name'}),
            h('th', {text: 'Size'}), h('th', {text: 'Changed'}), h('th', {text: ''})])]), tbody]);
        var files = [];
        box.appendChild(h('div', {cls: 'jrui-files'}, [h('div', {cls: 'jrui-table-tools'}, [find,
            h('span', {cls: 'jrui-md-space'}), canUpload ? upload : null, input]), canUpload ? drop : null, msg,
            h('div', {cls: 'jrui-files-wrap'}, [table])]));

        function say(text, bad) {
            msg.textContent = text || '';
            msg.className = 'jrui-files-msg' + (bad ? ' bad' : '');
        }
        function request(method, target, body) {
            var headers = {'Accept': 'application/json', 'X-Requested-With': 'XMLHttpRequest'};
            if (method !== 'GET') {
                headers['X-CSRF-TOKEN'] = token;
            }
            return fetch(target, {method: method, headers: headers, body: body || null, credentials: 'same-origin'})
                .then(function (r) {
                    return r.json().catch(function () { return {}; }).then(function (j) {
                        if (!r.ok) {
                            var first = j.errors ? j.errors[Object.keys(j.errors)[0]] : null;
                            throw new Error((first && first[0]) || j.message || ('Error ' + r.status));
                        }
                        return j;
                    });
                });
        }
        function withName(base, name) {
            return base + (base.indexOf('?') < 0 ? '?' : '&') + 'name=' + encodeURIComponent(name);
        }
        function draw() {
            var term = find.value.trim().toLowerCase();
            tbody.textContent = '';
            var shown = files.filter(function (f) { return !term || f.name.toLowerCase().indexOf(term) >= 0; });
            if (!shown.length) {
                tbody.appendChild(h('tr', null, [h('td', {colspan: '4', cls: 'jrui-muted',
                    text: files.length ? 'No files match.' : 'No files yet.'})]));
            }
            shown.forEach(function (f) {
                var actions = h('td', {cls: 'jrui-files-actions'}, [h('a', {href: withName(url + '/download', f.name),
                    cls: 'jrui-btn', text: 'Download'})]);
                if (canDelete) {
                    actions.appendChild(h('button', {type: 'button', cls: 'jrui-btn jrui-btn-danger', text: 'Delete',
                        onclick: function () {
                            if (!window.confirm('Delete ' + f.name + '?')) {
                                return;
                            }
                            request('DELETE', withName(url, f.name)).then(function () {
                                say(f.name + ' deleted.');
                                load();
                            }).catch(function (e) { say(e.message, true); });
                        }}));
                }
                tbody.appendChild(h('tr', null, [h('td', {text: f.name}), h('td', {text: bytes(f.size)}),
                    h('td', {text: f.modified ? new Date(f.modified * 1000).toLocaleString() : ''}), actions]));
            });
        }
        function load() {
            return request('GET', url).then(function (j) {
                files = j.files || [];
                draw();
            }).catch(function (e) { say(e.message, true); });
        }
        function send(list) {
            var form = new FormData();
            var n = 0;
            Array.prototype.forEach.call(list, function (f) {
                if (f.size > maxKb * 1024) {
                    say(f.name + ' is larger than ' + bytes(maxKb * 1024) + '.', true);
                    return;
                }
                form.append('files[]', f);
                n++;
            });
            if (!n) {
                return;
            }
            say('Uploading ' + n + ' file' + (n === 1 ? '' : 's') + '...');
            request('POST', url, form).then(function (j) {
                say((j.saved || []).length + ' file' + ((j.saved || []).length === 1 ? '' : 's') + ' uploaded.');
                load();
            }).catch(function (e) { say(e.message, true); });
        }
        upload.addEventListener('click', function () { input.click(); });
        input.addEventListener('change', function () {
            send(input.files);
            input.value = '';
        });
        find.addEventListener('input', draw);
        ['dragenter', 'dragover'].forEach(function (ev) {
            drop.addEventListener(ev, function (e) {
                e.preventDefault();
                drop.classList.add('over');
            });
        });
        ['dragleave', 'drop'].forEach(function (ev) {
            drop.addEventListener(ev, function () { drop.classList.remove('over'); });
        });
        drop.addEventListener('drop', function (e) {
            e.preventDefault();
            if (e.dataTransfer && e.dataTransfer.files.length) {
                send(e.dataTransfer.files);
            }
        });
        load();
    };

    // ------------------------------------------------------------------ start

    function init(root) {
        root = root || document;
        var list = [];
        if (root.nodeType === 1 && root.hasAttribute('data-jrui')) {
            list.push(root);
        }
        if (root.querySelectorAll) {
            list = list.concat(Array.prototype.slice.call(root.querySelectorAll('[data-jrui]')));
        }
        list.forEach(function (el) {
            var name = el.getAttribute('data-jrui');
            if (el.__jrui || !widgets[name]) {
                return;
            }
            el.__jrui = true;
            try {
                widgets[name](el);
            } catch (err) {
                if (window.console) {
                    console.error('jrui: ' + name, err);
                }
            }
        });
    }

    function start() {
        init(document);
        if (window.MutationObserver && document.body) {
            new MutationObserver(function (changes) {
                changes.forEach(function (c) {
                    Array.prototype.forEach.call(c.addedNodes, function (n) {
                        if (n.nodeType === 1) {
                            init(n);
                        }
                    });
                });
            }).observe(document.body, {childList: true, subtree: true});
        }
    }

    window.JrUI = {
        version: VERSION,
        init: init,
        markdown: markdown,
        register: function (name, fn) {
            widgets[name] = fn;
            init(document);
        }
    };

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', start);
    } else {
        start();
    }
})();
