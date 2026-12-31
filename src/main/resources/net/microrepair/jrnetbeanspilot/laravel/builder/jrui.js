/*!
 * jrui 1.5.0 - UI components for pages made with the Visual Builder of JR NetBeans Pilot.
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

    var VERSION = '1.5.0';
    // the Visual Builder loads this script with data-jrui-noauto (its page allows no inline script to say so)
    if (document.currentScript && document.currentScript.hasAttribute('data-jrui-noauto')) {
        window.JrUINoAuto = true;
    }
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
                // the browser then focuses the (hidden) input it checked: the widget takes the focus back
                setTimeout(function () {
                    if (document.activeElement === input) {
                        focusEl.focus();
                    }
                }, 0);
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

    // ------------------------------------------------------------------ server events and data sources (1.1.0)

    function csrf() {
        var t = document.querySelector('[data-jrui-token]');
        var m = document.querySelector('meta[name="csrf-token"]');
        return (t && t.getAttribute('data-jrui-token')) || (m && m.content) || '';
    }

    /** A message at the corner of the page (info, success, warning, danger). */
    function toast(text, kind) {
        if (!text) {
            return;
        }
        var box = document.querySelector('.jrui-toasts');
        if (!box) {
            box = h('div', {cls: 'jrui-toasts', 'aria-live': 'polite'});
            document.body.appendChild(box);
        }
        var t = h('div', {cls: 'jrui-toast ' + (kind || 'info'), role: kind === 'danger' ? 'alert' : 'status', text: text});
        box.appendChild(t);
        setTimeout(function () {
            t.classList.add('out');
            setTimeout(function () { t.remove(); }, 400);
        }, kind === 'danger' ? 7000 : 3500);
    }

    function send(url, form) {
        busy(1);
        return fetch(url, {method: 'POST', body: form, credentials: 'same-origin', headers: {'Accept': 'application/json',
            'X-Requested-With': 'XMLHttpRequest', 'X-CSRF-TOKEN': csrf()}}).then(function (r) {
            return r.json().catch(function () { return {}; }).then(function (j) {
                if (!r.ok) {
                    var e = new Error(j.message || ('The server answered ' + r.status));
                    e.errors = j.errors || null;
                    e.status = r.status;
                    throw e;
                }
                return j;
            });
        }).then(function (j) {
            busy(-1);
            return j;
        }, function (e) {
            busy(-1);
            throw e;
        });
    }

    /** The parts named so: a field by its name (name or name[]), any other part by its id. */
    function named(name) {
        var list = Array.prototype.slice.call(document.querySelectorAll('[name="' + cssEscape(name) + '"],[name="'
            + cssEscape(name) + '[]"]'));
        if (!list.length) {
            var byId = document.getElementById(name);
            if (byId) {
                list.push(byId);
            }
        }
        return list.filter(function (e) {
            // a checkbox's hidden 0 is not the field
            return !(e.type === 'hidden' && list.some(function (o) { return o !== e && o.type === 'checkbox'; }));
        });
    }

    function isControl(e) {
        return /^(INPUT|SELECT|TEXTAREA)$/.test(e.tagName);
    }

    function setValue(list, v) {
        if (!list.length) {
            return;
        }
        var first = list[0];
        if (first.type === 'radio') {
            list.forEach(function (r) { r.checked = String(r.value) === String(v); });
        } else if (first.type === 'checkbox' && list.length > 1 || first.name && first.name.slice(-2) === '[]' && first.type === 'checkbox') {
            var vals = (Array.isArray(v) ? v : String(v == null ? '' : v).split(',')).map(String);
            list.forEach(function (c) { c.checked = vals.indexOf(String(c.value)) >= 0; });
        } else if (first.type === 'checkbox') {
            first.checked = v === true || v === 1 || v === '1' || v === 'true' || v === 'on';
        } else if (first.tagName === 'SELECT' && first.multiple) {
            var many = (Array.isArray(v) ? v : (v == null || v === '' ? [] : [v])).map(String);
            Array.prototype.forEach.call(first.options, function (o) { o.selected = many.indexOf(String(o.value)) >= 0; });
        } else if (first.type === 'file') {
            return;
        } else {
            var s = v == null ? '' : String(v);
            if (first.type === 'date') {
                s = s.substring(0, 10);
            } else if (first.type === 'datetime-local') {
                s = s.replace(' ', 'T').substring(0, 16);
            } else if (first.type === 'time') {
                s = s.substring(0, 5);
            }
            first.value = s;
        }
        fire(first);
    }

    /** Hides or shows a part: a field goes with its label (the element that holds both). */
    function wrapOf(e) {
        if (!isControl(e)) {
            return e;
        }
        var p = e.parentElement;
        while (p && p !== document.body && p.querySelectorAll('input:not([type="hidden"]),select,textarea').length > (e.type
            === 'radio' || e.type === 'checkbox' ? 50 : 1)) {
            p = null;
        }
        return p && p.querySelector('label') ? p : e;
    }

    function change(c) {
        var list = named(c.name);
        if (!list.length) {
            if (window.console) {
                console.warn('jrui: no part named ' + c.name);
            }
            return;
        }
        var e = list[0];
        switch (c.prop) {
            case 'value':
                setValue(list, c.value);
                break;
            case 'text':
                if (isControl(e)) {
                    setValue(list, c.value);
                } else {
                    e.textContent = c.value == null ? '' : String(c.value);
                }
                break;
            case 'html':
                e.innerHTML = c.value == null ? '' : String(c.value);
                break;
            case 'visible':
                list.forEach(function (x) { wrapOf(x).hidden = !c.value; });
                break;
            case 'enabled':
                list.forEach(function (x) {
                    if (isControl(x) || x.tagName === 'BUTTON' || x.tagName === 'FIELDSET') {
                        x.disabled = !c.value;
                    } else {
                        x.classList.toggle('jrui-disabled', !c.value);
                        Array.prototype.forEach.call(x.querySelectorAll('input,select,textarea,button'), function (y) {
                            y.disabled = !c.value;
                        });
                    }
                });
                break;
            case 'checked':
                list.forEach(function (x) { x.checked = !!c.value; });
                fire(e);
                break;
            case 'readonly':
                list.forEach(function (x) { x.readOnly = !!c.value; });
                break;
            case 'options':
                if (e.tagName === 'SELECT') {
                    var keep = Array.prototype.filter.call(e.options, function (o) { return o.selected; }).map(function (o) {
                        return o.value;
                    });
                    var blank = !e.multiple && e.options[0] && e.options[0].value === '' ? e.options[0] : null;
                    e.textContent = '';
                    if (blank) {
                        e.appendChild(blank);
                    }
                    (c.value || []).forEach(function (o) {
                        var opt = h('option', {value: o[0], text: o[1]});
                        opt.selected = keep.indexOf(String(o[0])) >= 0;
                        e.appendChild(opt);
                    });
                    fire(e);
                }
                break;
            case 'addClass':
                list.forEach(function (x) { String(c.value).split(/\s+/).filter(Boolean).forEach(function (k) { x.classList.add(k); }); });
                break;
            case 'removeClass':
                list.forEach(function (x) { String(c.value).split(/\s+/).filter(Boolean).forEach(function (k) { x.classList.remove(k); }); });
                break;
            default:
        }
    }

    /** Makes what a server event answered: changes, messages, focus, data sources to load again, another page. */
    function answer(j) {
        (j.changes || []).forEach(change);
        (j.messages || []).forEach(function (m) { toast(m.text, m.kind); });
        (j.refresh || []).forEach(function (s) {
            if (sources[s]) {
                sources[s].reload();
            }
        });
        if (j.focus) {
            var f = named(j.focus)[0];
            if (f && f.focus) {
                f.focus();
            }
        }
        if (j.redirect && /^(https?:\/\/|\/)/i.test(j.redirect)) {
            window.location.href = j.redirect;
        }
    }

    /** Field errors under their fields (removed at the next try). */
    function showErrors(errors, scope) {
        Array.prototype.forEach.call((scope || document).querySelectorAll('.jrui-error'), function (e) { e.remove(); });
        Array.prototype.forEach.call(document.querySelectorAll('[aria-invalid="true"][data-jrui-marked]'), function (e) {
            e.removeAttribute('aria-invalid');
            e.removeAttribute('data-jrui-marked');
        });
        if (!errors) {
            return;
        }
        var firstBad = null;
        Object.keys(errors).forEach(function (k) {
            var list = named(k.split('.')[0]);
            var e = list[list.length - 1];
            if (!e) {
                toast(errors[k][0], 'danger');
                return;
            }
            e.setAttribute('aria-invalid', 'true');
            e.setAttribute('data-jrui-marked', '1');
            var at = e;
            while (at.nextElementSibling && /\bjrui-/.test(at.nextElementSibling.className)
                && !at.nextElementSibling.classList.contains('jrui-error')) {
                at = at.nextElementSibling; // after the component jrui drew for the field
            }
            if (at.parentElement && at.parentElement.classList.contains('jrui-money') || at.parentElement
                && at.parentElement.classList.contains('jrui-password') || at.parentElement
                && at.parentElement.classList.contains('jrui-markdown')) {
                at = at.parentElement;
            }
            at.parentNode.insertBefore(h('p', {cls: 'jrui-error', role: 'alert', text: errors[k][0]}), at.nextSibling);
            firstBad = firstBad || e;
        });
        if (firstBad && firstBad.focus) {
            firstBad.focus();
        }
    }

    /** The values of the page's fields, as a form sends them (no files). */
    function pageValues() {
        var fd = new FormData();
        Array.prototype.forEach.call(document.querySelectorAll('input[name],select[name],textarea[name]'), function (e) {
            if (e.disabled || e.type === 'file' || e.name === '_token' || e.name === '_method' || e.closest('[data-jrui="files"]')) {
                return;
            }
            if ((e.type === 'checkbox' || e.type === 'radio') && !e.checked) {
                return;
            }
            if (e.tagName === 'SELECT' && e.multiple) {
                Array.prototype.forEach.call(e.selectedOptions, function (o) { fd.append(e.name, o.value); });
                return;
            }
            fd.append(e.name, e.value);
        });
        return fd;
    }

    /** data-jrui-server="click change" + data-jrui-server-click="url": the event runs PHP on the server. */
    function serverEvents(el) {
        if (el.__jruiServer) {
            return;
        }
        el.__jruiServer = true;
        (el.getAttribute('data-jrui-server') || '').split(/\s+/).filter(Boolean).forEach(function (ev) {
            var url = el.getAttribute('data-jrui-server-' + ev);
            if (!url) {
                return;
            }
            var busy = false;
            // a group of radio buttons or check boxes: every one of them starts the event
            var group = (el.type === 'radio' || el.type === 'checkbox' && /\[\]$/.test(el.name || '')) ? named(el.name.replace(/\[\]$/, ''))
                : [el];
            group.forEach(function (one) { one.addEventListener(ev, run); });
            var again = false;
            function run(e) {
                if (e && ev === 'click' && (el.tagName === 'A' || el.type === 'submit')) {
                    e.preventDefault();
                }
                if (busy) {
                    // a click while one runs is a double click; a change runs again with the newest values
                    again = ev !== 'click';
                    return;
                }
                busy = true;
                el.classList.add('jrui-busy');
                el.setAttribute('aria-busy', 'true');
                var fd = pageValues();
                fd.append('_jrui_sender', el.name ? el.name.replace(/\[\]$/, '') : el.id || '');
                fd.append('_jrui_event', ev);
                send(url, fd).then(function (j) {
                    showErrors(null);
                    answer(j);
                }).catch(function (err) {
                    if (err.errors) {
                        showErrors(err.errors);
                    } else {
                        toast(err.message, 'danger');
                    }
                }).then(function () {
                    busy = false;
                    el.classList.remove('jrui-busy');
                    el.removeAttribute('aria-busy');
                    if (again) {
                        again = false;
                        run(null);
                    }
                });
            }
        });
    }

    var sources = {};

    /** A data source: one record at a time for the fields bound to it (data-jrui-bind) and its navigators. */
    widgets.datasource = function (el) {
        var name = el.getAttribute('data-jrui-name');
        if (!name) {
            return;
        }
        var urls = {record: data(el, 'record', ''), save: data(el, 'save', ''), remove: data(el, 'delete', ''),
            image: data(el, 'image', '')};
        var st = {id: null, position: -1, count: 0, dirty: false, busy: false, adding: false, action: '', record: null};
        var master = data(el, 'master', '');
        var masterId = null;
        var filling = false;
        function fields() {
            return Array.prototype.slice.call(document.querySelectorAll('[data-jrui-bind="' + cssEscape(name) + '"]'));
        }
        function names() {
            var out = [];
            fields().forEach(function (f) {
                var n = (f.name || '').replace(/\[\]$/, '');
                if (n && out.indexOf(n) < 0) {
                    out.push(n);
                }
            });
            return out;
        }
        function tell() {
            document.dispatchEvent(new CustomEvent('jrui:source', {detail: {name: name, state: st}}));
        }
        /** Bound texts and images: the record's columns, shown (not sent). */
        function show(record) {
            Array.prototype.forEach.call(document.querySelectorAll('[data-jrui-bind="' + cssEscape(name) + '"]'), function (e) {
                if (isControl(e)) {
                    return;
                }
                var v = record ? record[e.getAttribute('data-jrui-field')] : null;
                if (e.getAttribute('data-jrui') === 'dbimage') {
                    e.__jruiShow && e.__jruiShow(v, record !== null && st.id !== null);
                } else if (e.hasAttribute('data-jrui-show')) {
                    e.textContent = formatValue(v, e.getAttribute('data-jrui-format'), e.getAttribute('data-jrui-decimals'));
                }
            });
        }
        function fill(record) {
            filling = true;
            names().forEach(function (n) { setValue(named(n), record ? record[n] : ''); });
            st.record = record;
            show(record);
            filling = false;
            st.dirty = false;
            showErrors(null);
        }
        function take(j, action) {
            st.action = action || 'move';
            st.id = j.id === undefined ? null : j.id;
            st.position = j.position;
            st.count = j.count;
            st.adding = false;
            fill(j.record || null);
            if (j.message) {
                toast(j.message, 'success');
            }
            tell();
        }
        function okToLeave() {
            return !st.dirty || window.confirm('Leave the changes of this record without saving them?');
        }
        function call(url, fd, action) {
            st.busy = true;
            st.action = 'busy';
            tell();
            fd.append('_jrui_source', name);
            if (master) {
                fd.append('_jrui_master', masterId === null ? '' : String(masterId));
            }
            return send(url, fd).then(function (j) { take(j, action); }).catch(function (err) {
                if (err.errors) {
                    showErrors(err.errors);
                    toast('Check the fields marked in red.', 'danger');
                } else {
                    toast(err.message, 'danger');
                }
            }).then(function () {
                st.busy = false;
                tell();
                st.action = '';
            });
        }
        function go(where, extra) {
            if (!okToLeave()) {
                return Promise.resolve();
            }
            var fd = new FormData();
            fd.append('go', where);
            fd.append('position', String(Math.max(0, st.position)));
            Object.keys(extra || {}).forEach(function (k) { fd.append(k, extra[k]); });
            return call(urls.record, fd);
        }
        var api = {
            name: name,
            state: st,
            first: function () { return go('first'); },
            prior: function () { return go('prior'); },
            next: function () { return go('next'); },
            last: function () { return go('last'); },
            find: function (id) { return go('id', {id: id}); },
            reload: function () {
                st.dirty = false;
                return st.id === null ? go('first') : go('id', {id: st.id});
            },
            add: function () {
                if (master && masterId === null) {
                    toast('Choose the ' + master + ' record first.', 'warning');
                    return;
                }
                if (!okToLeave()) {
                    return;
                }
                fill(null);
                st.id = null;
                st.adding = true;
                tell();
                var f = fields()[0];
                if (f && f.focus) {
                    f.focus();
                }
            },
            save: function () {
                // the browser's own checks first (required, email ...), as a form's Save button does
                var bad = fields().filter(function (f) { return f.willValidate && !f.checkValidity(); })[0];
                if (bad) {
                    bad.reportValidity();
                    return Promise.resolve();
                }
                var fd = new FormData();
                names().forEach(function (n) {
                    var list = named(n);
                    var first = list[0];
                    if (!first) {
                        return;
                    }
                    if (first.type === 'checkbox' && list.length === 1) {
                        fd.append(n, first.checked ? '1' : '0');
                    } else if (first.type === 'radio') {
                        var on = list.filter(function (r) { return r.checked; })[0];
                        fd.append(n, on ? on.value : '');
                    } else if (first.type === 'checkbox') {
                        list.filter(function (c) { return c.checked; }).forEach(function (c) { fd.append(n + '[]', c.value); });
                    } else if (first.tagName === 'SELECT' && first.multiple) {
                        Array.prototype.forEach.call(first.selectedOptions, function (o) { fd.append(n + '[]', o.value); });
                    } else {
                        fd.append(n, first.value);
                    }
                });
                if (st.id !== null && !st.adding) {
                    fd.append('_jrui_id', String(st.id));
                }
                return call(urls.save, fd, 'save');
            },
            remove: function () {
                if (st.id === null || st.adding) {
                    return api.reload();
                }
                if (!window.confirm('Delete this record?')) {
                    return Promise.resolve();
                }
                var fd = new FormData();
                fd.append('_jrui_id', String(st.id));
                return call(urls.remove, fd, 'delete');
            },
            /** A new picture for a bound image's column (the record must be saved first). */
            upload: function (column, file) {
                if (st.id === null || st.adding) {
                    toast('Save the record first, then add its picture.', 'warning');
                    return Promise.resolve();
                }
                var fd = new FormData();
                fd.append('_jrui_id', String(st.id));
                fd.append('column', column);
                fd.append('file', file);
                return call(urls.image, fd, 'save');
            },
            /** The fields of the record as the grid's cell saved them. */
            took: function (j) {
                take(j, 'save');
            },
            masterId: function () {
                return masterId;
            },
            hasMaster: function () {
                return !!master;
            }
        };
        sources[name] = api;
        document.addEventListener('input', function (e) {
            if (!filling && e.target.getAttribute && e.target.getAttribute('data-jrui-bind') === name) {
                if (!st.dirty) {
                    st.dirty = true;
                    tell();
                }
            }
        });
        document.addEventListener('change', function (e) {
            if (!filling && e.target.getAttribute && e.target.getAttribute('data-jrui-bind') === name && !st.dirty) {
                st.dirty = true;
                tell();
            }
        });
        // a form bound to the source saves through it (no page reload)
        Array.prototype.forEach.call(document.querySelectorAll('form[data-jrui-source="' + cssEscape(name) + '"]'), function (f) {
            f.addEventListener('submit', function (e) {
                e.preventDefault();
                api.save();
            });
        });
        if (master) {
            // a detail follows its master's current record
            document.addEventListener('jrui:source', function (e) {
                if (e.detail.name !== master || e.detail.state.busy) {
                    return;
                }
                var id = e.detail.state.adding ? null : e.detail.state.id;
                if (id === masterId && st.position !== -2) {
                    return;
                }
                masterId = id;
                st.dirty = false;
                st.position = 0;
                api.first();
            });
            st.position = -2;
            if (sources[master] && !sources[master].state.busy && sources[master].state.position >= 0) {
                masterId = sources[master].state.id;
                api.first();
            }
            return;
        }
        var wanted = new URLSearchParams(window.location.search).get(data(el, 'param', 'record'));
        if (wanted) {
            api.find(wanted);
        } else {
            api.first();
        }
    };

    /** A value for a bound text: number, money (2 decimals) or date, as the browser's language writes them. */
    function formatValue(v, format, decimals) {
        if (v === null || v === undefined || v === '') {
            return '';
        }
        if (Array.isArray(v)) {
            return v.join(', ');
        }
        var d = decimals === null || decimals === undefined || decimals === '' ? null : Number(decimals);
        if ((format === 'number' || format === 'money') && !isNaN(Number(v))) {
            var digits = format === 'money' ? (d === null ? 2 : d) : d;
            return Number(v).toLocaleString(undefined, digits === null ? {} : {minimumFractionDigits: digits,
                maximumFractionDigits: digits});
        }
        if (format === 'date') {
            var t = new Date(String(v).length <= 10 ? v + 'T00:00:00' : String(v));
            if (!isNaN(t.getTime())) {
                return String(v).length <= 10 ? t.toLocaleDateString() : t.toLocaleString();
            }
        }
        if (v === true || v === false) {
            return v ? 'Yes' : 'No';
        }
        return String(v);
    }

    /** A bound image: the picture whose path (or address) is in a column of the current record, and Change picture. */
    widgets.dbimage = function (el) {
        var img = el.querySelector('img') || el.appendChild(h('img', {alt: ''}));
        var empty = h('div', {cls: 'jrui-dbimage-empty', text: 'No picture'});
        var base = (data(el, 'base', '') || '').replace(/\/$/, '');
        var width = data(el, 'width', '');
        if (width) {
            img.style.maxWidth = width + 'px';
        }
        el.insertBefore(empty, img.nextSibling);
        var column = el.getAttribute('data-jrui-field');
        var name = el.getAttribute('data-jrui-bind');
        if (data(el, 'upload', '') === '1') {
            var input = h('input', {type: 'file', accept: 'image/*', cls: 'jrui-sr', tabindex: '-1'});
            var btn = h('button', {type: 'button', cls: 'jrui-btn', text: 'Change picture'});
            btn.addEventListener('click', function () { input.click(); });
            input.addEventListener('change', function () {
                var s = sources[name];
                if (s && input.files[0]) {
                    s.upload(column, input.files[0]);
                }
                input.value = '';
            });
            el.appendChild(h('div', {cls: 'jrui-dbimage-bar'}, [btn, input]));
        }
        el.__jruiShow = function (v) {
            var path = v === null || v === undefined ? '' : String(v);
            var url = !path ? '' : /^(https?:\/\/|\/)/i.test(path) ? path : base + '/' + path.replace(/^\/+/, '');
            if (url && !/^(https?:\/\/|\/)/i.test(url)) {
                url = '';
            }
            img.hidden = !url;
            empty.hidden = !!url;
            if (url) {
                img.src = url;
            } else {
                img.removeAttribute('src');
            }
        };
        el.__jruiShow(null);
    };

    /** A data grid of a data source: pages, search and sorting by the server; a row opens its record; cells can change. */
    widgets.datagrid = function (el) {
        var name = data(el, 'source', '');
        var cols = [];
        try {
            cols = JSON.parse(el.getAttribute('data-jrui-columns') || '[]');
        } catch (e) {
            cols = [];
        }
        var per = Math.max(1, Math.round(num(data(el, 'page', 10), 10)));
        var state = {page: 1, q: '', sort: '', dir: 'asc', rows: [], total: 0, pages: 1};
        var find = h('input', {type: 'search', cls: 'jrui-input', placeholder: 'Search', 'aria-label': 'Search the records'});
        var tools = h('div', {cls: 'jrui-table-tools'}, [data(el, 'search', '1') === '1' ? find : null]);
        var fbox = null;
        if (data(el, 'filter', '0') === '1') {
            var fbtn = h('button', {type: 'button', cls: 'jrui-btn', text: '\u29e9 Filter', 'aria-expanded': 'false'});
            fbox = h('div', {cls: 'jrui-fb', hidden: true});
            var ffields = cols.filter(function (c) { return c.f.indexOf('.') < 0; }).map(function (c) { return [c.f, c.l]; });
            if (ffields.length) {
                filterBuilder(fbox, ffields, function (f) {
                    state.filter = f;
                    state.page = 1;
                    fbtn.classList.toggle('jrui-on', !!f);
                    fbtn.textContent = '\u29e9 Filter' + (f ? ' (on)' : '');
                    load();
                });
                fbtn.addEventListener('click', function () {
                    fbox.hidden = !fbox.hidden;
                    fbtn.setAttribute('aria-expanded', String(!fbox.hidden));
                });
                tools.appendChild(fbtn);
            }
        }
        var thead = h('tr');
        var tbody = h('tbody');
        var table = h('table', {cls: 'jrui-grid-table'}, [h('thead', null, [thead]), tbody]);
        var info = h('span', {cls: 'jrui-muted'});
        var prev = h('button', {type: 'button', cls: 'jrui-btn', text: '\u2039', 'aria-label': 'Previous page'});
        var next = h('button', {type: 'button', cls: 'jrui-btn', text: '\u203a', 'aria-label': 'Next page'});
        el.appendChild(h('div', {cls: 'jrui-grid'}, [tools, fbox, h('div', {cls: 'jrui-files-wrap'}, [table]),
            h('div', {cls: 'jrui-table-pager'}, [info, h('span', {cls: 'jrui-md-space'}), prev, next])]));
        function source() {
            return sources[name];
        }
        cols.forEach(function (c) {
            var th = h('th', {cls: c.f.indexOf('.') < 0 ? 'jrui-sortable' : '', text: c.l, tabindex: c.f.indexOf('.') < 0 ? '0' : null,
                'aria-sort': 'none'});
            if (c.f.indexOf('.') < 0) {
                var sort = function () {
                    state.dir = state.sort === c.f && state.dir === 'asc' ? 'desc' : 'asc';
                    state.sort = c.f;
                    Array.prototype.forEach.call(thead.children, function (x) { x.setAttribute('aria-sort', 'none'); });
                    th.setAttribute('aria-sort', state.dir === 'asc' ? 'ascending' : 'descending');
                    load();
                };
                th.addEventListener('click', sort);
                th.addEventListener('keydown', function (e) {
                    if (e.key === 'Enter') {
                        sort();
                    }
                });
            }
            thead.appendChild(th);
        });
        function mark() {
            var s = source();
            var id = s ? s.state.id : null;
            Array.prototype.forEach.call(tbody.children, function (tr) {
                tr.classList.toggle('jrui-current', id !== null && String(tr.getAttribute('data-id')) === String(id));
            });
        }
        function draw() {
            tbody.textContent = '';
            if (!state.rows.length) {
                tbody.appendChild(h('tr', null, [h('td', {colspan: String(cols.length || 1), cls: 'jrui-muted',
                    text: state.q ? 'No records match.' : 'No records.'})]));
            }
            state.rows.forEach(function (r) {
                var tr = h('tr', {'data-id': String(r.id), tabindex: '0'});
                cols.forEach(function (c) {
                    var td = h('td', {text: formatValue(r.cells[c.f], c.fmt || '', null)});
                    if (c.edit) {
                        td.classList.add('jrui-editable');
                        td.title = 'Double-click to change it';
                        td.addEventListener('dblclick', function (e) {
                            e.stopPropagation();
                            edit(td, r, c);
                        });
                    }
                    tr.appendChild(td);
                });
                tr.addEventListener('click', function () {
                    var s = source();
                    if (s && String(s.state.id) !== String(r.id)) {
                        s.find(r.id);
                    }
                });
                tr.addEventListener('keydown', function (e) {
                    if (e.key === 'Enter') {
                        tr.click();
                    }
                });
                tbody.appendChild(tr);
            });
            var from = state.total ? (state.page - 1) * per + 1 : 0;
            info.textContent = state.total ? from + '\u2013' + Math.min(state.total, from + state.rows.length - 1) + ' of '
                + state.total : '';
            prev.disabled = state.page <= 1;
            next.disabled = state.page >= state.pages;
            mark();
        }
        var asked = 0;
        function load() {
            var s = source();
            var mine = ++asked; // only the newest answer is drawn (a quick second click must win)
            var fd = new FormData();
            fd.append('page', String(state.page));
            fd.append('per', String(per));
            fd.append('q', state.q);
            fd.append('sort', state.sort);
            fd.append('dir', state.dir);
            if (state.filter) {
                fd.append('filter', JSON.stringify(state.filter));
            }
            if (s && s.hasMaster()) {
                fd.append('_jrui_master', s.masterId() === null ? '' : String(s.masterId()));
            }
            return send(data(el, 'list', ''), fd).then(function (j) {
                if (mine !== asked) {
                    return;
                }
                state.rows = j.rows || [];
                state.total = j.total || 0;
                state.pages = j.pages || 1;
                state.page = j.page || 1;
                draw();
            }).catch(function (err) { toast(err.message, 'danger'); });
        }
        function edit(td, r, c) {
            if (td.querySelector('input')) {
                return;
            }
            var old = r.cells[c.f];
            var input = h('input', {cls: 'jrui-cell-input', value: old === null || old === undefined ? '' : String(old),
                type: c.type || 'text'});
            td.textContent = '';
            td.appendChild(input);
            input.focus();
            input.select && input.select();
            var done = false;
            function finish(save) {
                if (done) {
                    return;
                }
                done = true;
                if (!save || input.value === (old === null || old === undefined ? '' : String(old))) {
                    td.textContent = formatValue(old, c.fmt || '', null);
                    return;
                }
                var fd = new FormData();
                fd.append('_jrui_id', String(r.id));
                fd.append('field', c.edit);
                fd.append('value', input.value);
                var s = source();
                if (s && s.hasMaster()) {
                    fd.append('_jrui_master', s.masterId() === null ? '' : String(s.masterId()));
                }
                td.classList.add('jrui-busy');
                send(data(el, 'cell', ''), fd).then(function (j) {
                    r.cells[c.f] = j.record ? j.record[c.edit] : input.value;
                    td.textContent = formatValue(r.cells[c.f], c.fmt || '', null);
                    toast('Saved.', 'success');
                    if (s && String(s.state.id) === String(r.id) && !s.state.dirty) {
                        s.took(j);
                    }
                }).catch(function (err) {
                    td.textContent = formatValue(old, c.fmt || '', null);
                    toast(err.errors ? err.errors[Object.keys(err.errors)[0]][0] : err.message, 'danger');
                }).then(function () { td.classList.remove('jrui-busy'); });
            }
            input.addEventListener('keydown', function (e) {
                if (e.key === 'Enter') {
                    e.preventDefault();
                    finish(true);
                } else if (e.key === 'Escape') {
                    finish(false);
                }
            });
            input.addEventListener('blur', function () { finish(true); });
        }
        var timer = null;
        find.addEventListener('input', function () {
            clearTimeout(timer);
            timer = setTimeout(function () {
                state.q = find.value.trim();
                state.page = 1;
                load();
            }, 300);
        });
        prev.addEventListener('click', function () {
            state.page--;
            load();
        });
        next.addEventListener('click', function () {
            state.page++;
            load();
        });
        // reload after a save or a delete, or when a detail's master record changed; else mark the current row
        var lastMaster = 'start';
        document.addEventListener('jrui:source', function (e) {
            if (e.detail.name !== name || e.detail.state.busy) {
                return;
            }
            var st = e.detail.state;
            var s = source();
            var m = s && s.hasMaster() ? String(s.masterId()) : '';
            if (st.action === 'save' || st.action === 'delete' || m !== lastMaster) {
                lastMaster = m;
                load();
            } else {
                mark();
            }
        });
    };

    /** A navigator: first, prior, next, last, new, save, delete, refresh, for a data source. */
    widgets.navigator = function (el) {
        var name = data(el, 'source', '');
        var want = data(el, 'buttons', 'first,prior,next,last,new,save,delete,refresh').split(',');
        var labels = {first: ['\u23ee', 'First record'], prior: ['\u25c0', 'Previous record'], next: ['\u25b6', 'Next record'],
            last: ['\u23ed', 'Last record'], 'new': ['+', 'New record'], save: ['\u2713', 'Save the record'],
            'delete': ['\u2715', 'Delete the record'], refresh: ['\u21bb', 'Load the record again (cancel the changes)']};
        var buttons = {};
        var where = h('span', {cls: 'jrui-nav-where', 'aria-live': 'polite'});
        var bar = h('div', {cls: 'jrui-navigator', role: 'toolbar', 'aria-label': 'Records of ' + name});
        function source() {
            return sources[name];
        }
        want.forEach(function (k, i) {
            k = k.trim();
            if (!labels[k]) {
                return;
            }
            var b = h('button', {type: 'button', cls: 'jrui-nav-btn jrui-nav-' + k, title: labels[k][1],
                'aria-label': labels[k][1], text: labels[k][0]});
            b.addEventListener('click', function () {
                var s = source();
                if (!s) {
                    return;
                }
                ({first: s.first, prior: s.prior, next: s.next, last: s.last, 'new': s.add, save: s.save,
                    'delete': s.remove, refresh: s.reload})[k]();
            });
            buttons[k] = b;
            bar.appendChild(b);
            if (k === 'last' || i === 3 && !buttons.last) {
                bar.appendChild(where);
            }
        });
        if (!where.parentNode) {
            bar.appendChild(where);
        }
        el.appendChild(bar);
        function draw(st) {
            var atStart = st.position <= 0;
            var atEnd = st.position >= st.count - 1;
            var none = st.count === 0 || st.adding;
            ['first', 'prior'].forEach(function (k) {
                if (buttons[k]) {
                    buttons[k].disabled = st.busy || none || atStart;
                }
            });
            ['next', 'last'].forEach(function (k) {
                if (buttons[k]) {
                    buttons[k].disabled = st.busy || none || atEnd;
                }
            });
            if (buttons['delete']) {
                buttons['delete'].disabled = st.busy || st.id === null || st.adding;
            }
            if (buttons.save) {
                buttons.save.disabled = st.busy;
                buttons.save.classList.toggle('jrui-nav-dirty', st.dirty);
            }
            if (buttons['new']) {
                buttons['new'].disabled = st.busy;
            }
            where.textContent = st.adding ? 'New record' : st.count === 0 ? 'No records' : (st.position + 1) + ' of ' + st.count
                + (st.dirty ? ' \u2022 changed' : '');
        }
        document.addEventListener('jrui:source', function (e) {
            if (e.detail.name === name) {
                draw(e.detail.state);
            }
        });
        if (source()) {
            draw(source().state);
        } else {
            draw({position: -1, count: 0, busy: true});
        }
    };

    // ------------------------------------------------------------------ charts and gauges (1.3.0, SVG)

    var SVGNS = 'http://www.w3.org/2000/svg';
    var COLORS = ['#4f46e5', '#06b6d4', '#f59e0b', '#10b981', '#ef4444', '#8b5cf6', '#ec4899', '#84cc16', '#0ea5e9', '#f97316'];

    function sv(tag, attrs, kids) {
        var el = document.createElementNS(SVGNS, tag);
        Object.keys(attrs || {}).forEach(function (k) {
            if (attrs[k] !== null && attrs[k] !== undefined) {
                if (k === 'text') {
                    el.textContent = attrs[k];
                } else {
                    el.setAttribute(k, String(attrs[k]));
                }
            }
        });
        (kids || []).forEach(function (c) {
            if (c) {
                el.appendChild(c);
            }
        });
        return el;
    }

    function tip(el, text) {
        el.appendChild(sv('title', {text: text}));
        return el;
    }

    function fmt(v) {
        var n = Number(v);
        if (isNaN(n)) {
            return String(v);
        }
        return Math.abs(n) >= 1000 ? n.toLocaleString(undefined, {maximumFractionDigits: 0}) : n.toLocaleString(undefined,
            {maximumFractionDigits: 2});
    }

    /** Round numbers for an axis: 0 .. top in a few steps. */
    function nice(max, steps) {
        if (!(max > 0)) {
            return {top: 1, step: 0.25};
        }
        var raw = max / (steps || 5);
        var mag = Math.pow(10, Math.floor(Math.log10(raw)));
        var step = [1, 2, 2.5, 5, 10].map(function (m) { return m * mag; }).filter(function (s) { return s >= raw; })[0];
        return {top: Math.ceil(max / step) * step, step: step};
    }

    function color(i) {
        return COLORS[i % COLORS.length];
    }

    function arc(cx, cy, r, a0, a1) {
        var x0 = cx + r * Math.cos(a0);
        var y0 = cy + r * Math.sin(a0);
        var x1 = cx + r * Math.cos(a1);
        var y1 = cy + r * Math.sin(a1);
        return 'M' + x0 + ' ' + y0 + ' A' + r + ' ' + r + ' 0 ' + (a1 - a0 > Math.PI ? 1 : 0) + ' 1 ' + x1 + ' ' + y1;
    }

    function slice(cx, cy, r, inner, a0, a1) {
        if (a1 - a0 >= Math.PI * 2 - 1e-6) {
            a1 = a0 + Math.PI * 2 - 1e-4;
        }
        var p = arc(cx, cy, r, a0, a1);
        if (inner > 0) {
            return p + ' L' + (cx + inner * Math.cos(a1)) + ' ' + (cy + inner * Math.sin(a1)) + ' A' + inner + ' ' + inner + ' 0 '
                + (a1 - a0 > Math.PI ? 1 : 0) + ' 0 ' + (cx + inner * Math.cos(a0)) + ' ' + (cy + inner * Math.sin(a0)) + ' Z';
        }
        return p + ' L' + cx + ' ' + cy + ' Z';
    }

    function legend(box, labels, values, total) {
        var ul = h('ul', {cls: 'jrui-chart-legend'});
        labels.forEach(function (l, i) {
            ul.appendChild(h('li', null, [h('span', {cls: 'jrui-chart-key', style: 'background:' + color(i)}),
                l + ' \u2014 ' + fmt(values[i]) + (total ? ' (' + Math.round(values[i] / total * 100) + '%)' : '')]));
        });
        box.appendChild(ul);
    }

    var CHARTS = {
        bar: function (s, w, hgt, d) { axes(s, w, hgt, d, 'bar'); },
        line: function (s, w, hgt, d) { axes(s, w, hgt, d, 'line'); },
        area: function (s, w, hgt, d) { axes(s, w, hgt, d, 'area'); },
        pie: function (s, w, hgt, d, box) { pie(s, w, hgt, d, box, 0); },
        donut: function (s, w, hgt, d, box) { pie(s, w, hgt, d, box, 0.58); },
        funnel: function (s, w, hgt, d) {
            var pairs = d.labels.map(function (l, i) { return [l, Number(d.values[i]) || 0]; }).sort(function (a, b) { return b[1] - a[1]; });
            var max = pairs.length ? pairs[0][1] || 1 : 1;
            var rowH = (hgt - 8) / Math.max(1, pairs.length);
            pairs.forEach(function (p, i) {
                var top = p[1] / max * (w - 20);
                var bottom = (pairs[i + 1] ? pairs[i + 1][1] : p[1] * 0.7) / max * (w - 20);
                var y = 4 + i * rowH;
                var cx = w / 2;
                s.appendChild(tip(sv('path', {d: 'M' + (cx - top / 2) + ' ' + y + ' L' + (cx + top / 2) + ' ' + y + ' L' + (cx + bottom / 2)
                    + ' ' + (y + rowH - 3) + ' L' + (cx - bottom / 2) + ' ' + (y + rowH - 3) + ' Z', fill: color(i), 'class': 'jrui-mark'}),
                    p[0] + ': ' + fmt(p[1])));
                s.appendChild(sv('text', {x: cx, y: y + rowH / 2 + 4, 'text-anchor': 'middle', 'class': 'jrui-chart-in',
                    text: p[0] + ' ' + fmt(p[1])}));
            });
        },
        polar: function (s, w, hgt, d) {
            var n = d.labels.length;
            var cx = w / 2;
            var cy = hgt / 2;
            var r = Math.min(w, hgt) / 2 - 28;
            var top = nice(Math.max.apply(null, d.values.concat([0]))).top;
            [0.25, 0.5, 0.75, 1].forEach(function (f) {
                var pts = [];
                for (var i = 0; i < n; i++) {
                    var a = -Math.PI / 2 + i * 2 * Math.PI / n;
                    pts.push((cx + r * f * Math.cos(a)) + ',' + (cy + r * f * Math.sin(a)));
                }
                s.appendChild(sv('polygon', {points: pts.join(' '), fill: 'none', 'class': 'jrui-chart-grid'}));
            });
            var pts = [];
            d.labels.forEach(function (l, i) {
                var a = -Math.PI / 2 + i * 2 * Math.PI / n;
                var v = (Number(d.values[i]) || 0) / top;
                s.appendChild(sv('line', {x1: cx, y1: cy, x2: cx + r * Math.cos(a), y2: cy + r * Math.sin(a), 'class': 'jrui-chart-grid'}));
                s.appendChild(sv('text', {x: cx + (r + 14) * Math.cos(a), y: cy + (r + 14) * Math.sin(a) + 4, 'text-anchor': 'middle',
                    'class': 'jrui-chart-axis', text: l}));
                pts.push([cx + r * v * Math.cos(a), cy + r * v * Math.sin(a), l, d.values[i]]);
            });
            s.appendChild(sv('polygon', {points: pts.map(function (p) { return p[0] + ',' + p[1]; }).join(' '), fill: color(0),
                'fill-opacity': '.25', stroke: color(0), 'stroke-width': 2}));
            pts.forEach(function (p) {
                s.appendChild(tip(sv('circle', {cx: p[0], cy: p[1], r: 3.5, fill: color(0), 'class': 'jrui-mark'}), p[2] + ': ' + fmt(p[3])));
            });
        },
        bullet: function (s, w, hgt, d) {
            var min = Number(d.min || 0);
            var max = Number(d.max || nice(Math.max(Number(d.value) || 0, Number(d.target) || 0) * 1.2).top);
            var x = function (v) { return 8 + (Math.max(min, Math.min(max, v)) - min) / (max - min || 1) * (w - 16); };
            var y = hgt / 2 - 14;
            [[max, '#e5e7eb'], [min + (max - min) * 0.75, '#d1d5db'], [min + (max - min) * 0.45, '#c4c9d2']].forEach(function (r) {
                s.appendChild(sv('rect', {x: 8, y: y, width: x(r[0]) - 8, height: 28, fill: r[1]}));
            });
            s.appendChild(tip(sv('rect', {x: 8, y: y + 9, width: Math.max(1, x(Number(d.value) || 0) - 8), height: 10, fill: color(0),
                'class': 'jrui-mark'}), 'Value: ' + fmt(d.value)));
            if (d.target !== undefined && d.target !== null && d.target !== '') {
                s.appendChild(tip(sv('rect', {x: x(Number(d.target)) - 1.5, y: y + 3, width: 3, height: 22, fill: '#111827'}),
                    'Target: ' + fmt(d.target)));
            }
            s.appendChild(sv('text', {x: 8, y: y + 46, 'class': 'jrui-chart-axis', text: fmt(min)}));
            s.appendChild(sv('text', {x: w - 8, y: y + 46, 'text-anchor': 'end', 'class': 'jrui-chart-axis', text: fmt(max)}));
            s.appendChild(sv('text', {x: w / 2, y: y - 8, 'text-anchor': 'middle', 'class': 'jrui-chart-value', text: fmt(d.value)}));
        },
        sparkline: function (s, w, hgt, d) {
            var vals = (d.values || []).map(Number);
            var max = Math.max.apply(null, vals.concat([0]));
            var min = Math.min.apply(null, vals.concat([0]));
            var pad = 4;
            var right = 56;
            var pts = vals.map(function (v, i) {
                return [pad + i * (w - right - pad) / Math.max(1, vals.length - 1), hgt - pad - (v - min) / (max - min || 1) * (hgt - pad * 2)];
            });
            s.appendChild(sv('polyline', {points: pts.map(function (p) { return p.join(','); }).join(' '), fill: 'none', stroke: color(0),
                'stroke-width': 2}));
            if (pts.length) {
                var last = pts[pts.length - 1];
                s.appendChild(sv('circle', {cx: last[0], cy: last[1], r: 3, fill: color(0)}));
                s.appendChild(sv('text', {x: w - 4, y: hgt / 2 + 5, 'text-anchor': 'end', 'class': 'jrui-chart-value',
                    text: fmt(vals[vals.length - 1])}));
            }
        },
        treemap: function (s, w, hgt, d) {
            var items = d.labels.map(function (l, i) { return {l: l, v: Math.max(0, Number(d.values[i]) || 0), i: i}; })
                .filter(function (x) { return x.v > 0; }).sort(function (a, b) { return b.v - a.v; });
            var total = items.reduce(function (t, x) { return t + x.v; }, 0) || 1;
            squarify(items, {x: 0, y: 0, w: w, h: hgt}, total).forEach(function (r) {
                s.appendChild(tip(sv('rect', {x: r.x + 1, y: r.y + 1, width: Math.max(0, r.w - 2), height: Math.max(0, r.h - 2),
                    fill: color(r.item.i), rx: 3, 'class': 'jrui-mark'}), r.item.l + ': ' + fmt(r.item.v)));
                if (r.w > 50 && r.h > 26) {
                    s.appendChild(sv('text', {x: r.x + 7, y: r.y + 18, 'class': 'jrui-chart-in jrui-left', text: r.item.l}));
                    s.appendChild(sv('text', {x: r.x + 7, y: r.y + 33, 'class': 'jrui-chart-in jrui-left', text: fmt(r.item.v)}));
                }
            });
        },
        gauge: function (s, w, hgt, d) {
            var min = Number(d.min || 0);
            var max = Number(d.max || 100);
            var v = Math.max(min, Math.min(max, Number(d.value) || 0));
            var cx = w / 2;
            var r = Math.min(w / 2, hgt * 0.62) - 14;
            var cy = r + 18;
            var a0 = Math.PI * 0.8;
            var a1 = Math.PI * 2.2;
            var at = a0 + (v - min) / (max - min || 1) * (a1 - a0);
            s.appendChild(sv('path', {d: arc(cx, cy, r, a0, a1), fill: 'none', stroke: '#e5e7eb', 'stroke-width': 16, 'stroke-linecap': 'round'}));
            s.appendChild(tip(sv('path', {d: arc(cx, cy, r, a0, Math.max(a0 + 0.001, at)), fill: 'none', stroke: color(0),
                'stroke-width': 16, 'stroke-linecap': 'round', 'class': 'jrui-mark'}), fmt(v)));
            if (d.target !== undefined && d.target !== null && d.target !== '') {
                var ta = a0 + (Math.max(min, Math.min(max, Number(d.target))) - min) / (max - min || 1) * (a1 - a0);
                s.appendChild(tip(sv('line', {x1: cx + (r - 12) * Math.cos(ta), y1: cy + (r - 12) * Math.sin(ta), x2: cx + (r + 12)
                    * Math.cos(ta), y2: cy + (r + 12) * Math.sin(ta), stroke: '#111827', 'stroke-width': 3}), 'Target: ' + fmt(d.target)));
            }
            s.appendChild(sv('text', {x: cx, y: cy + 8, 'text-anchor': 'middle', 'class': 'jrui-gauge-value', text: fmt(v)}));
            s.appendChild(sv('text', {x: cx + r * Math.cos(a0), y: cy + r * Math.sin(a0) + 22, 'text-anchor': 'middle',
                'class': 'jrui-chart-axis', text: fmt(min)}));
            s.appendChild(sv('text', {x: cx + r * Math.cos(a1), y: cy + r * Math.sin(a1) + 22, 'text-anchor': 'middle',
                'class': 'jrui-chart-axis', text: fmt(max)}));
        },
        bargauge: function (s, w, hgt, d, box) {
            var max = Number(d.max || nice(Math.max.apply(null, d.values.concat([0]))).top);
            var cx = w / 2;
            var cy = hgt / 2 + 6;
            var outer = Math.min(w, hgt) / 2 - 8;
            var band = Math.min(18, (outer * 0.6) / Math.max(1, d.values.length));
            var a0 = Math.PI * 0.75;
            var a1 = Math.PI * 2.25;
            d.values.forEach(function (v, i) {
                var r = outer - i * (band + 4);
                s.appendChild(sv('path', {d: arc(cx, cy, r, a0, a1), fill: 'none', stroke: '#eef0f3', 'stroke-width': band}));
                s.appendChild(tip(sv('path', {d: arc(cx, cy, r, a0, a0 + Math.max(0.001, Math.min(1, (Number(v) || 0) / (max || 1)))
                    * (a1 - a0)), fill: 'none', stroke: color(i), 'stroke-width': band, 'class': 'jrui-mark'}), d.labels[i] + ': ' + fmt(v)));
            });
            legend(box, d.labels, d.values, 0);
        },
        lineargauge: function (s, w, hgt, d) {
            var min = Number(d.min || 0);
            var max = Number(d.max || 100);
            var x = function (v) { return 10 + (Math.max(min, Math.min(max, v)) - min) / (max - min || 1) * (w - 20); };
            var y = hgt / 2 - 6;
            s.appendChild(sv('rect', {x: 10, y: y, width: w - 20, height: 12, rx: 6, fill: '#e5e7eb'}));
            s.appendChild(tip(sv('rect', {x: 10, y: y, width: Math.max(1, x(Number(d.value) || 0) - 10), height: 12, rx: 6, fill: color(0),
                'class': 'jrui-mark'}), fmt(d.value)));
            var t = nice(max - min, 5);
            for (var v = min; v <= max + 1e-9; v += t.step) {
                s.appendChild(sv('line', {x1: x(v), y1: y + 16, x2: x(v), y2: y + 22, 'class': 'jrui-chart-grid'}));
                s.appendChild(sv('text', {x: x(v), y: y + 34, 'text-anchor': 'middle', 'class': 'jrui-chart-axis', text: fmt(v)}));
            }
            if (d.target !== undefined && d.target !== null && d.target !== '') {
                s.appendChild(tip(sv('path', {d: 'M' + x(Number(d.target)) + ' ' + (y - 3) + ' l-6 -9 h12 z', fill: '#111827'}),
                    'Target: ' + fmt(d.target)));
            }
            s.appendChild(sv('text', {x: w / 2, y: y - 14, 'text-anchor': 'middle', 'class': 'jrui-chart-value', text: fmt(d.value)}));
        },
        sankey: function (s, w, hgt, d) {
            var links = (d.links || []).filter(function (l) { return Number(l[2]) > 0; });
            var nodes = {};
            var node = function (name) {
                return nodes[name] || (nodes[name] = {name: name, ins: [], outs: [], depth: 0});
            };
            links.forEach(function (l) {
                var a = node(l[0]);
                var b = node(l[1]);
                a.outs.push(l);
                b.ins.push(l);
            });
            var list = Object.keys(nodes).map(function (k) { return nodes[k]; });
            for (var pass = 0; pass < list.length; pass++) {
                links.forEach(function (l) {
                    if (nodes[l[1]].depth <= nodes[l[0]].depth && pass < list.length - 1) {
                        nodes[l[1]].depth = nodes[l[0]].depth + 1;
                    }
                });
            }
            var cols = [];
            list.forEach(function (n) {
                n.value = Math.max(n.ins.reduce(function (t, l) { return t + Number(l[2]); }, 0),
                    n.outs.reduce(function (t, l) { return t + Number(l[2]); }, 0));
                (cols[n.depth] = cols[n.depth] || []).push(n);
            });
            var gap = 10;
            var nodeW = 12;
            var scale = Math.min.apply(null, cols.map(function (c) {
                var tot = c.reduce(function (t, n) { return t + n.value; }, 0);
                return (hgt - 10 - gap * (c.length - 1)) / (tot || 1);
            }).concat([Infinity]));
            cols.forEach(function (c, ci) {
                var y = 5;
                c.forEach(function (n, i) {
                    n.x = 4 + ci * (w - nodeW - 8 - 90) / Math.max(1, cols.length - 1);
                    n.y = y;
                    n.h = Math.max(2, n.value * scale);
                    n.inY = n.y;
                    n.outY = n.y;
                    n.color = color(list.indexOf(n));
                    y += n.h + gap;
                });
            });
            links.forEach(function (l) {
                var a = nodes[l[0]];
                var b = nodes[l[1]];
                var th = Number(l[2]) * scale;
                var x0 = a.x + nodeW;
                var x1 = b.x;
                var y0 = a.outY + th / 2;
                var y1 = b.inY + th / 2;
                a.outY += th;
                b.inY += th;
                var mid = (x0 + x1) / 2;
                s.appendChild(tip(sv('path', {d: 'M' + x0 + ' ' + y0 + ' C' + mid + ' ' + y0 + ' ' + mid + ' ' + y1 + ' ' + x1 + ' ' + y1,
                    fill: 'none', stroke: a.color, 'stroke-opacity': '.35', 'stroke-width': Math.max(1, th), 'class': 'jrui-mark'}),
                    l[0] + ' \u2192 ' + l[1] + ': ' + fmt(l[2])));
            });
            list.forEach(function (n) {
                s.appendChild(tip(sv('rect', {x: n.x, y: n.y, width: nodeW, height: n.h, fill: n.color}), n.name + ': ' + fmt(n.value)));
                s.appendChild(sv('text', {x: n.x + nodeW + 4, y: n.y + n.h / 2 + 4, 'class': 'jrui-chart-axis', text: n.name}));
            });
        }
    };

    /** Bars, lines and areas on axes. */
    function axes(s, w, hgt, d, kind) {
        var vals = d.values.map(function (v) { return Number(v) || 0; });
        var scale = nice(Math.max.apply(null, vals.concat([0])));
        var left = 46;
        var bottom = 30;
        var top = 10;
        var plotW = w - left - 10;
        var plotH = hgt - top - bottom;
        var y = function (v) { return top + plotH - v / scale.top * plotH; };
        for (var t = 0; t <= scale.top + 1e-9; t += scale.step) {
            s.appendChild(sv('line', {x1: left, y1: y(t), x2: w - 10, y2: y(t), 'class': 'jrui-chart-grid'}));
            s.appendChild(sv('text', {x: left - 6, y: y(t) + 4, 'text-anchor': 'end', 'class': 'jrui-chart-axis', text: fmt(t)}));
        }
        var n = vals.length;
        var slot = plotW / Math.max(1, n);
        var every = Math.max(1, Math.ceil(n / Math.max(1, Math.floor(plotW / 60))));
        d.labels.forEach(function (l, i) {
            if (i % every === 0) {
                s.appendChild(sv('text', {x: left + slot * i + slot / 2, y: hgt - 10, 'text-anchor': 'middle', 'class': 'jrui-chart-axis',
                    text: String(l).length > 12 ? String(l).slice(0, 11) + '\u2026' : l}));
            }
        });
        if (kind === 'bar') {
            vals.forEach(function (v, i) {
                var bw = Math.max(2, Math.min(64, slot * 0.62)); // a few groups: bars stay bars
                s.appendChild(tip(sv('rect', {x: left + slot * i + (slot - bw) / 2, y: y(v), width: bw, height: Math.max(0, top + plotH - y(v)),
                    rx: 3, fill: color(0), 'class': 'jrui-mark'}), d.labels[i] + ': ' + fmt(v)));
            });
            return;
        }
        var pts = vals.map(function (v, i) { return [left + slot * i + slot / 2, y(v)]; });
        if (kind === 'area' && pts.length) {
            s.appendChild(sv('path', {d: 'M' + pts[0][0] + ' ' + (top + plotH) + ' L' + pts.map(function (p) { return p.join(' '); })
                .join(' L') + ' L' + pts[pts.length - 1][0] + ' ' + (top + plotH) + ' Z', fill: color(0), 'fill-opacity': '.18'}));
        }
        s.appendChild(sv('polyline', {points: pts.map(function (p) { return p.join(','); }).join(' '), fill: 'none', stroke: color(0),
            'stroke-width': 2.2}));
        pts.forEach(function (p, i) {
            s.appendChild(tip(sv('circle', {cx: p[0], cy: p[1], r: 3.5, fill: '#fff', stroke: color(0), 'stroke-width': 2,
                'class': 'jrui-mark'}), d.labels[i] + ': ' + fmt(vals[i])));
        });
    }

    function pie(s, w, hgt, d, box, hole) {
        var vals = d.values.map(function (v) { return Math.max(0, Number(v) || 0); });
        var total = vals.reduce(function (t, v) { return t + v; }, 0) || 1;
        var r = Math.min(w, hgt) / 2 - 6;
        var cx = w / 2;
        var cy = hgt / 2;
        var a = -Math.PI / 2;
        vals.forEach(function (v, i) {
            var b = a + v / total * Math.PI * 2;
            if (v > 0) {
                s.appendChild(tip(sv('path', {d: slice(cx, cy, r, r * hole, a, b), fill: color(i), stroke: '#fff', 'stroke-width': 1.5,
                    'class': 'jrui-mark'}), d.labels[i] + ': ' + fmt(v) + ' (' + Math.round(v / total * 100) + '%)'));
            }
            a = b;
        });
        if (hole > 0) {
            s.appendChild(sv('text', {x: cx, y: cy + 6, 'text-anchor': 'middle', 'class': 'jrui-gauge-value', text: fmt(total)}));
        }
        legend(box, d.labels, vals, total);
    }

    /** Squarified tree map: rectangles close to squares, in the order of their sizes. */
    function squarify(items, rect, total) {
        var out = [];
        var rest = items.slice();
        var r = {x: rect.x, y: rect.y, w: rect.w, h: rect.h};
        var area = r.w * r.h / total;
        function worst(row, side) {
            var sum = row.reduce(function (t, x) { return t + x.v * area; }, 0);
            var max = Math.max.apply(null, row.map(function (x) { return x.v * area; }));
            var min = Math.min.apply(null, row.map(function (x) { return x.v * area; }));
            return Math.max(side * side * max / (sum * sum), sum * sum / (side * side * min));
        }
        while (rest.length) {
            var side = Math.min(r.w, r.h);
            var row = [rest.shift()];
            while (rest.length && worst(row.concat([rest[0]]), side) <= worst(row, side)) {
                row.push(rest.shift());
            }
            var sum = row.reduce(function (t, x) { return t + x.v * area; }, 0);
            var thick = sum / side;
            var at = 0;
            row.forEach(function (x) {
                var len = x.v * area / thick;
                if (r.w >= r.h) {
                    out.push({x: r.x, y: r.y + at, w: thick, h: len, item: x});
                } else {
                    out.push({x: r.x + at, y: r.y, w: len, h: thick, item: x});
                }
                at += len;
            });
            if (r.w >= r.h) {
                r.x += thick;
                r.w -= thick;
            } else {
                r.y += thick;
                r.h -= thick;
            }
        }
        return out;
    }

    /** Draws a chart in box: kind (bar, line, pie...), d = {labels, values} or {value, min, max, target} or {links}. */
    function chart(box, kind, d, height) {
        box.textContent = '';
        d = d || {};
        d.labels = d.labels || [];
        d.values = d.values || [];
        var draw = CHARTS[kind] || CHARTS.bar;
        var w = Math.max(160, box.clientWidth || 480);
        var short = {sparkline: 48, bullet: 90, lineargauge: 90};
        var hgt = Math.max(kind === 'sparkline' ? 40 : 70, Number(height) || short[kind] || 260);
        var empty = !d.labels.length && d.value === undefined && !(d.links && d.links.length);
        var s = sv('svg', {viewBox: '0 0 ' + w + ' ' + hgt, width: '100%', height: hgt, role: 'img', 'class': 'jrui-chart-svg',
            'aria-label': (box.getAttribute('data-jrui-title') || kind + ' chart')});
        box.appendChild(s);
        if (empty) {
            s.appendChild(sv('text', {x: w / 2, y: hgt / 2, 'text-anchor': 'middle', 'class': 'jrui-chart-axis', text: 'No data yet'}));
            return;
        }
        draw(s, w, hgt, d, box);
        // the numbers, for screen readers
        var table = h('table', {cls: 'jrui-sr'});
        if (d.links) {
            d.links.forEach(function (l) { table.appendChild(h('tr', null, [h('td', {text: l[0] + ' \u2192 ' + l[1]}), h('td', {text: fmt(l[2])})])); });
        } else if (d.labels.length) {
            d.labels.forEach(function (l, i) { table.appendChild(h('tr', null, [h('td', {text: l}), h('td', {text: fmt(d.values[i])})])); });
        } else {
            table.appendChild(h('tr', null, [h('td', {text: 'Value'}), h('td', {text: fmt(d.value)})]));
        }
        box.appendChild(table);
    }

    widgets.chart = function (el) {
        var json = el.querySelector('script[type="application/json"]');
        var d = {};
        try {
            d = JSON.parse(json ? json.textContent : '{}') || {};
        } catch (e) {
            d = {};
        }
        ['min', 'max', 'target'].forEach(function (k) {
            if (el.hasAttribute('data-jrui-' + k) && d[k] === undefined) {
                d[k] = Number(el.getAttribute('data-jrui-' + k));
            }
        });
        var kind = data(el, 'kind', 'bar');
        var height = data(el, 'height', '');
        var holder = h('div', {cls: 'jrui-chart-box'});
        el.appendChild(holder);
        chart(holder, kind, d, height);
        if (window.ResizeObserver) {
            var lastW = holder.clientWidth;
            new ResizeObserver(function () {
                if (Math.abs(holder.clientWidth - lastW) > 30) {
                    lastW = holder.clientWidth;
                    chart(holder, kind, d, height);
                }
            }).observe(holder);
        }
    };

    // ------------------------------------------------------------------ 0.24.0 widgets: shared

    /** Is it drawn in the Visual Builder's canvas (a preview: no popups over the page, no requests)? */
    function inBuilder(el) {
        return !!window.JrUINoAuto && !!(el.closest && el.closest('.canvas'));
    }

    /** A widget's rows: {lines: [...]} typed in the builder, or {key, rows: [...]} read from the model. */
    function payload(el) {
        var sc = null;
        Array.prototype.forEach.call(el.children, function (k) {
            if (k.tagName === 'SCRIPT') {
                sc = k;
            }
        });
        try {
            var d = JSON.parse(sc ? sc.textContent : '{}') || {};
            return {lines: d.lines || [], rows: d.rows || null, key: d.key || 'id'};
        } catch (e) {
            return {lines: [], rows: null, key: 'id'};
        }
    }

    /** The parts a container widget holds (its body, moved into the widget's own markup). */
    function bodyOf(el) {
        var b = null;
        Array.prototype.forEach.call(el.children, function (k) {
            if (k.classList && k.classList.contains('jrui-w-body')) {
                b = k;
            }
        });
        return b || h('div', {cls: 'jrui-w-body'});
    }

    function cells(line) {
        return line.split('|').map(function (x) { return x.trim(); });
    }

    function depthOf(line) {
        var m = /^( *)/.exec(line);
        return Math.floor(m[1].length / 2);
    }

    /** "Label = link": a link is an address, #id, javascript:..., or route:name (not known in the browser: #). */
    function linkOf(text) {
        var i = text.indexOf('=');
        var label = (i < 0 ? text : text.substring(0, i)).trim();
        var href = i < 0 ? '' : text.substring(i + 1).trim();
        if (/^route:/.test(href)) {
            href = '#';
        }
        return {label: label, href: href};
    }

    /** Lines with two spaces a level into a tree: [{line, depth, kids: [...]}]. */
    function indentTree(lines) {
        var root = {kids: []};
        var stack = [root];
        lines.forEach(function (l) {
            if (!l.trim()) {
                return;
            }
            var d = depthOf(l);
            var node = {line: l.trim(), depth: 0, kids: []};
            while (stack.length > d + 1) {
                stack.pop();
            }
            var parent = stack[stack.length - 1];
            node.depth = stack.length - 1;
            parent.kids.push(node);
            stack.push(node);
        });
        return root.kids;
    }

    /** Records with a parent column into a tree (a parent not in the list makes a top row). */
    function rowTree(rows, parentCol, make) {
        var byId = {};
        var top = [];
        rows.forEach(function (r) {
            byId[String(r.id)] = make(r);
        });
        rows.forEach(function (r) {
            var n = byId[String(r.id)];
            var p = parentCol ? r[parentCol] : null;
            if (p !== null && p !== undefined && p !== '' && byId[String(p)] && String(p) !== String(r.id)) {
                byId[String(p)].kids.push(n);
            } else {
                top.push(n);
            }
        });
        (function depth(list, d) {
            list.forEach(function (n) {
                n.depth = d;
                depth(n.kids, d + 1);
            });
        })(top, 0);
        return top;
    }

    /** Sends a widget's change to its route (action, id, values) and gives the answer. */
    function saveTo(el, action, id, values) {
        var url = data(el, 'save', '');
        if (!url) {
            return Promise.resolve({ok: true, local: true});
        }
        var fd = new FormData();
        fd.append('action', action);
        if (id !== null && id !== undefined) {
            fd.append('id', String(id));
        }
        Object.keys(values || {}).forEach(function (k) {
            fd.append('values[' + k + ']', values[k] === null || values[k] === undefined ? '' : String(values[k]));
        });
        return send(url, fd).catch(function (e) {
            toast(e.errors ? Object.keys(e.errors).map(function (k) { return e.errors[k][0]; }).join(' ') : e.message, 'danger');
            throw e;
        });
    }

    /** A date typed in the builder ("2026-01-05 09:30", or "+2 09:30" = in two days) or read from a record. */
    function parseWhen(s) {
        if (s === null || s === undefined || s === '') {
            return null;
        }
        s = String(s).trim();
        var rel = /^\+(-?\d+)(?:\s+(\d{1,2}):(\d{2}))?$/.exec(s) || /^-(\d+)(?:\s+(\d{1,2}):(\d{2}))?$/.exec(s);
        if (rel) {
            var d = new Date();
            d.setHours(rel[2] ? parseInt(rel[2], 10) : 0, rel[3] ? parseInt(rel[3], 10) : 0, 0, 0);
            d.setDate(d.getDate() + (s.charAt(0) === '-' ? -1 : 1) * parseInt(rel[1], 10));
            return d;
        }
        var m = /^(\d{4})-(\d{2})-(\d{2})(?:[T ](\d{1,2}):(\d{2})(?::(\d{2}))?)?/.exec(s);
        if (m) {
            return new Date(+m[1], +m[2] - 1, +m[3], m[4] ? +m[4] : 0, m[5] ? +m[5] : 0, m[6] ? +m[6] : 0);
        }
        var t = new Date(s);
        return isNaN(t.getTime()) ? null : t;
    }

    function sqlDate(d, withTime) {
        return isoDate(d) + (withTime ? ' ' + pad2(d.getHours()) + ':' + pad2(d.getMinutes()) + ':00' : '');
    }

    function hhmm(d) {
        return pad2(d.getHours()) + ':' + pad2(d.getMinutes());
    }

    function dayStart(d) {
        return new Date(d.getFullYear(), d.getMonth(), d.getDate());
    }

    function addDays(d, n) {
        var x = new Date(d.getTime());
        x.setDate(x.getDate() + n);
        return x;
    }

    function daysBetween(a, b) {
        return Math.round((dayStart(b) - dayStart(a)) / 86400000);
    }

    /** A picture's address: a path on the public disk (storage/...) or a full address. */
    function picture(src) {
        if (!src) {
            return '';
        }
        src = String(src);
        return /^(https?:|data:|\/)/.test(src) ? src : '/storage/' + src.replace(/^\/+/, '');
    }

    function human(col) {
        var s = String(col || '').replace(/_id$/, '').replace(/[_.]/g, ' ');
        return s.charAt(0).toUpperCase() + s.slice(1);
    }

    function searchBox(placeholder, onInput) {
        var box = h('input', {type: 'search', cls: 'jrui-input', placeholder: placeholder || 'Search', 'aria-label': placeholder || 'Search'});
        box.addEventListener('input', function () { onInput(box.value.trim().toLowerCase()); });
        return box;
    }

    function titleOfWidget(el) {
        var t = data(el, 'title', '');
        return t ? h('div', {cls: 'jrui-w-title', text: t}) : null;
    }

    // ------------------------------------------------------------------ tree list

    widgets.treelist = function (el) {
        var p = payload(el);
        var model = p.rows !== null;
        var cols = model ? data(el, 'columns', 'name').split(',').map(function (x) { return x.trim(); }).filter(Boolean) : [];
        var parentCol = data(el, 'parent', '');
        var labels = data(el, 'labels', '').split(',').map(function (x) { return x.trim(); }).filter(Boolean);
        var canEdit = model && data(el, 'edit', '0') === '1' && !!data(el, 'save', '') && !inBuilder(el);
        var tree;
        if (model) {
            tree = rowTree(p.rows, parentCol, function (r) {
                return {id: r.id, row: r, cells: cols.map(function (c) { return r[c] === null || r[c] === undefined ? '' : String(r[c]); }), kids: []};
            });
        } else {
            tree = indentTree(p.lines);
            (function fill(list) {
                list.forEach(function (n) {
                    n.cells = cells(n.line);
                    fill(n.kids);
                });
            })(tree);
        }
        var width = 1;
        (function count(list) {
            list.forEach(function (n) {
                width = Math.max(width, n.cells.length);
                count(n.kids);
            });
        })(tree);
        if (model) {
            width = cols.length;
        }
        var heads = [];
        for (var i = 0; i < width; i++) {
            heads.push(labels[i] || (model ? human(cols[i]) : (i === 0 ? 'Name' : 'Column ' + (i + 1))));
        }
        var open = {};
        var openAll = data(el, 'expand', '0') === '1';
        var term = '';
        var sortCol = -1;
        var sortDir = 1;
        var selected = null;
        var tbody = h('tbody');
        var headRow = h('tr');
        heads.forEach(function (t, k) {
            var th = h('th', {cls: 'jrui-sortable', text: t, tabindex: '0', 'aria-sort': 'none'});
            var go = function () {
                sortDir = sortCol === k ? -sortDir : 1;
                sortCol = k;
                Array.prototype.forEach.call(headRow.children, function (x) { x.setAttribute('aria-sort', 'none'); });
                th.setAttribute('aria-sort', sortDir > 0 ? 'ascending' : 'descending');
                draw();
            };
            th.addEventListener('click', go);
            th.addEventListener('keydown', function (e) {
                if (e.key === 'Enter') {
                    go();
                }
            });
            headRow.appendChild(th);
        });
        var tools = h('div', {cls: 'jrui-table-tools'});
        if (data(el, 'search', '1') === '1') {
            tools.appendChild(searchBox('Search', function (v) {
                term = v;
                draw();
            }));
        }
        var expandBtn = h('button', {type: 'button', cls: 'jrui-btn', text: 'Open all'});
        var collapseBtn = h('button', {type: 'button', cls: 'jrui-btn', text: 'Close all'});
        expandBtn.addEventListener('click', function () {
            walkTree(tree, function (n) { open[keyOf(n)] = true; });
            draw();
        });
        collapseBtn.addEventListener('click', function () {
            open = {};
            openAll = false;
            draw();
        });
        tools.appendChild(h('span', {cls: 'jrui-md-space'}));
        if (canEdit) {
            var addTop = h('button', {type: 'button', cls: 'jrui-btn', text: '+ Row'});
            var addKid = h('button', {type: 'button', cls: 'jrui-btn', text: '+ Child'});
            var del = h('button', {type: 'button', cls: 'jrui-btn', text: 'Delete'});
            addTop.addEventListener('click', function () { create(null); });
            addKid.addEventListener('click', function () {
                if (selected) {
                    create(selected);
                } else {
                    toast('Choose a row first.', 'warning');
                }
            });
            del.addEventListener('click', function () {
                if (!selected) {
                    toast('Choose a row first.', 'warning');
                    return;
                }
                if (selected.kids.length) {
                    toast('Delete its rows first.', 'warning');
                    return;
                }
                if (!window.confirm('Delete "' + selected.cells[0] + '"?')) {
                    return;
                }
                saveTo(el, 'delete', selected.id, {}).then(function () {
                    removeNode(tree, selected);
                    selected = null;
                    draw();
                });
            });
            tools.appendChild(addTop);
            tools.appendChild(addKid);
            tools.appendChild(del);
        }
        tools.appendChild(expandBtn);
        tools.appendChild(collapseBtn);
        var wrap = h('div', {cls: 'jrui-files-wrap'}, [h('table', {cls: 'jrui-grid-table jrui-treelist-table', role: 'treegrid'},
            [h('thead', null, [headRow]), tbody])]);
        var hgt = parseInt(data(el, 'height', '0'), 10);
        if (hgt > 0) {
            wrap.style.maxHeight = hgt + 'px';
            wrap.style.overflow = 'auto';
        }
        el.appendChild(h('div', {cls: 'jrui-grid'}, [titleOfWidget(el), tools, wrap]));

        function keyOf(n) {
            return n.id !== undefined ? 'r' + n.id : n.path;
        }
        function walkTree(list, fn) {
            list.forEach(function (n) {
                fn(n);
                walkTree(n.kids, fn);
            });
        }
        (function paths(list, pre) {
            list.forEach(function (n, k) {
                n.path = pre + '/' + k;
                paths(n.kids, n.path);
            });
        })(tree, '');
        function removeNode(list, node) {
            var at = list.indexOf(node);
            if (at >= 0) {
                list.splice(at, 1);
                return true;
            }
            return list.some(function (n) { return removeNode(n.kids, node); });
        }
        function matches(n) {
            return !term || n.cells.some(function (c) { return c.toLowerCase().indexOf(term) >= 0; })
                || n.kids.some(matches);
        }
        function sorted(list) {
            if (sortCol < 0) {
                return list;
            }
            return list.slice().sort(function (a, b) {
                var x = a.cells[sortCol] || '';
                var y = b.cells[sortCol] || '';
                var nx = parseFloat(x);
                var ny = parseFloat(y);
                return (!isNaN(nx) && !isNaN(ny) ? nx - ny : x.localeCompare(y)) * sortDir;
            });
        }
        function create(parent) {
            var values = {};
            values[cols[0]] = 'New';
            if (parent && parentCol) {
                values[parentCol] = parent.id;
            }
            saveTo(el, 'create', null, values).then(function (j) {
                var r = j.row || {id: Date.now()};
                var n = {id: r.id, row: r, cells: cols.map(function (c) { return r[c] === null || r[c] === undefined ? '' : String(r[c]); }),
                    kids: [], depth: parent ? parent.depth + 1 : 0, path: 'n' + r.id};
                (parent ? parent.kids : tree).push(n);
                if (parent) {
                    open[keyOf(parent)] = true;
                }
                selected = n;
                draw();
            });
        }
        function editCell(td, n, k) {
            var input = h('input', {cls: 'jrui-input', value: n.cells[k]});
            td.textContent = '';
            td.appendChild(input);
            input.focus();
            input.select();
            var done = false;
            var finish = function (keep) {
                if (done) {
                    return;
                }
                done = true;
                if (!keep || input.value === n.cells[k]) {
                    draw();
                    return;
                }
                var values = {};
                values[cols[k]] = input.value;
                saveTo(el, 'update', n.id, values).then(function (j) {
                    n.cells[k] = j.row && j.row[cols[k]] !== undefined && j.row[cols[k]] !== null ? String(j.row[cols[k]]) : input.value;
                    draw();
                }, draw);
            };
            input.addEventListener('keydown', function (e) {
                if (e.key === 'Enter') {
                    finish(true);
                } else if (e.key === 'Escape') {
                    finish(false);
                }
            });
            input.addEventListener('blur', function () { finish(true); });
        }
        function draw() {
            tbody.textContent = '';
            var shown = 0;
            (function rows(list) {
                sorted(list).forEach(function (n) {
                    if (!matches(n)) {
                        return;
                    }
                    shown++;
                    var isOpen = openAll || !!term || !!open[keyOf(n)];
                    var tr = h('tr', {tabindex: '0', role: 'row', 'aria-level': String(n.depth + 1),
                        'aria-expanded': n.kids.length ? String(isOpen) : null, cls: selected === n ? 'jrui-current' : ''});
                    for (var k = 0; k < width; k++) {
                        var td = h('td');
                        if (k === 0) {
                            td.style.paddingLeft = (0.5 + n.depth * 1.25) + 'rem';
                            var tog = h('span', {cls: 'jrui-tree-toggle', text: n.kids.length ? (isOpen ? '\u25be' : '\u25b8') : ''});
                            tog.addEventListener('click', function (nn, o) {
                                return function (e) {
                                    e.stopPropagation();
                                    openAll = false;
                                    open[keyOf(nn)] = !o;
                                    draw();
                                };
                            }(n, isOpen));
                            td.appendChild(tog);
                        }
                        td.appendChild(document.createTextNode(n.cells[k] || ''));
                        if (canEdit) {
                            td.classList.add('jrui-editable');
                            td.addEventListener('dblclick', function (nn, kk, cell) {
                                return function (e) {
                                    e.stopPropagation();
                                    editCell(cell, nn, kk);
                                };
                            }(n, k, td));
                        }
                        tr.appendChild(td);
                    }
                    tr.addEventListener('click', function (nn) {
                        return function () {
                            selected = nn;
                            Array.prototype.forEach.call(tbody.children, function (x) { x.classList.remove('jrui-current'); });
                            tr.classList.add('jrui-current');
                        };
                    }(n));
                    tr.addEventListener('keydown', function (nn, o) {
                        return function (e) {
                            if ((e.key === 'ArrowRight' && !o || e.key === 'ArrowLeft' && o || e.key === 'Enter') && nn.kids.length) {
                                openAll = false;
                                open[keyOf(nn)] = !o;
                                draw();
                            }
                        };
                    }(n, isOpen));
                    tbody.appendChild(tr);
                    if (isOpen) {
                        rows(n.kids);
                    }
                });
            })(tree);
            if (!shown) {
                tbody.appendChild(h('tr', null, [h('td', {colspan: String(width), cls: 'jrui-muted', text: term ? 'No rows match.' : 'No rows.'})]));
            }
        }
        draw();
    };

    // ------------------------------------------------------------------ card view

    widgets.cardview = function (el) {
        var p = payload(el);
        var model = p.rows !== null;
        var more = model ? data(el, 'columns', '').split(',').map(function (x) { return x.trim(); }).filter(Boolean) : [];
        var items = model ? p.rows.map(function (r) {
            return {title: r[data(el, 'ctitle', 'name')], sub: r[data(el, 'csub', '')], img: r[data(el, 'cimage', '')],
                more: more.map(function (c) { return [human(c), r[c]]; }), url: r._url || ''};
        }) : p.lines.map(function (l) {
            var c = cells(l);
            return {title: c[0], sub: c[1] || '', img: c[2] || '', more: c[3] ? [['', c[3]]] : [], url: ''};
        });
        items.forEach(function (it) {
            it.title = it.title === null || it.title === undefined ? '' : String(it.title);
            it.text = (it.title + ' ' + (it.sub || '') + ' ' + it.more.map(function (m) { return m[1]; }).join(' ')).toLowerCase();
        });
        var per = Math.max(1, parseInt(data(el, 'page', '12'), 10) || 12);
        var state = {page: 1, term: '', dir: 0};
        var grid = h('div', {cls: 'jrui-cards'});
        var info = h('span', {cls: 'jrui-muted'});
        var prev = h('button', {type: 'button', cls: 'jrui-btn', text: '\u2039', 'aria-label': 'Previous page'});
        var next = h('button', {type: 'button', cls: 'jrui-btn', text: '\u203a', 'aria-label': 'Next page'});
        var tools = h('div', {cls: 'jrui-table-tools'});
        if (data(el, 'search', '1') === '1') {
            tools.appendChild(searchBox('Search', function (v) {
                state.term = v;
                state.page = 1;
                draw();
            }));
        }
        if (data(el, 'sort', '1') === '1') {
            var sort = h('select', {cls: 'jrui-input', 'aria-label': 'Sort'}, [h('option', {value: '0', text: 'As they come'}),
                h('option', {value: '1', text: 'A to Z'}), h('option', {value: '-1', text: 'Z to A'})]);
            sort.addEventListener('change', function () {
                state.dir = parseInt(sort.value, 10);
                draw();
            });
            tools.appendChild(sort);
        }
        prev.addEventListener('click', function () {
            state.page--;
            draw();
        });
        next.addEventListener('click', function () {
            state.page++;
            draw();
        });
        el.appendChild(h('div', {cls: 'jrui-cardview'}, [titleOfWidget(el), tools, grid, h('div', {cls: 'jrui-table-pager'},
            [info, h('span', {cls: 'jrui-md-space'}), prev, next])]));
        function draw() {
            var list = items.filter(function (it) { return !state.term || it.text.indexOf(state.term) >= 0; });
            if (state.dir) {
                list = list.slice().sort(function (a, b) { return a.title.localeCompare(b.title) * state.dir; });
            }
            var pages = Math.max(1, Math.ceil(list.length / per));
            state.page = Math.max(1, Math.min(pages, state.page));
            grid.textContent = '';
            list.slice((state.page - 1) * per, state.page * per).forEach(function (it) {
                var card = h(it.url ? 'a' : 'div', {cls: 'jrui-card-item', href: it.url || null}, [
                    it.img ? h('img', {src: picture(it.img), alt: '', loading: 'lazy'}) : h('div', {cls: 'jrui-card-ph',
                        text: it.title ? it.title.charAt(0).toUpperCase() : '?'}),
                    h('div', {cls: 'jrui-card-body'}, [h('div', {cls: 'jrui-card-title', text: it.title}),
                        it.sub ? h('div', {cls: 'jrui-muted', text: String(it.sub)}) : null].concat(it.more.map(function (m) {
                        return m[1] === null || m[1] === undefined || m[1] === '' ? null : h('div', {cls: 'jrui-card-more',
                            text: (m[0] ? m[0] + ': ' : '') + m[1]});
                    })))]);
                grid.appendChild(card);
            });
            if (!list.length) {
                grid.appendChild(h('p', {cls: 'jrui-muted', text: state.term ? 'No cards match.' : 'No records.'}));
            }
            info.textContent = list.length + (list.length === 1 ? ' card' : ' cards') + (pages > 1 ? ' \u00b7 page ' + state.page + ' of ' + pages : '');
            prev.disabled = state.page <= 1;
            next.disabled = state.page >= pages;
        }
        draw();
    };

    // ------------------------------------------------------------------ pivot grid

    widgets.pivot = function (el) {
        var p = payload(el);
        var recs = [];
        var fields = [];
        if (p.rows !== null) {
            recs = p.rows;
            fields = recs.length ? Object.keys(recs[0]).filter(function (k) { return k !== 'id' && k !== '_url'; }) : [];
        } else if (p.lines.length) {
            fields = p.lines[0].split(',').map(function (x) { return x.trim(); });
            recs = p.lines.slice(1).map(function (l) {
                var v = l.split(',');
                var o = {};
                fields.forEach(function (f, i) { o[f] = (v[i] || '').trim(); });
                return o;
            });
        }
        var cfg = {rows: data(el, 'rows-by', fields[0] || ''), cols: data(el, 'cols-by', fields[1] || ''),
            value: data(el, 'value', fields[2] || ''), measure: data(el, 'measure', 'sum')};
        var totals = data(el, 'totals', '1') === '1';
        var box = h('div', {cls: 'jrui-files-wrap'});
        var chooser = h('div', {cls: 'jrui-pivot-chooser'});
        el.appendChild(h('div', {cls: 'jrui-pivot'}, [titleOfWidget(el), data(el, 'chooser', '1') === '1' ? chooser : null, box]));
        function select(key, title, opts) {
            var s = h('select', {cls: 'jrui-input', 'aria-label': title}, opts.map(function (o) {
                return h('option', {value: o[0], text: o[1]});
            }));
            s.value = cfg[key];
            s.addEventListener('change', function () {
                cfg[key] = s.value;
                draw();
            });
            return h('label', {cls: 'jrui-pivot-field'}, [h('span', {text: title}), s]);
        }
        var fo = [['', '(none)']].concat(fields.map(function (f) { return [f, human(f)]; }));
        chooser.appendChild(select('rows', 'Rows', fo));
        chooser.appendChild(select('cols', 'Columns', fo));
        chooser.appendChild(select('value', 'Value', fo));
        chooser.appendChild(select('measure', 'Measure', [['sum', 'Sum'], ['count', 'How many'], ['avg', 'Average'], ['min', 'Smallest'],
            ['max', 'Largest']]));
        var swap = h('button', {type: 'button', cls: 'jrui-btn', text: '\u21c4 Swap', title: 'Rows become columns'});
        swap.addEventListener('click', function () {
            var t = cfg.rows;
            cfg.rows = cfg.cols;
            cfg.cols = t;
            Array.prototype.forEach.call(chooser.querySelectorAll('select'), function (s, i) {
                s.value = [cfg.rows, cfg.cols, cfg.value, cfg.measure][i];
            });
            draw();
        });
        chooser.appendChild(swap);
        function agg(list) {
            if (cfg.measure === 'count' || !cfg.value) {
                return list.length;
            }
            var nums = list.map(function (r) { return parseFloat(r[cfg.value]); }).filter(function (x) { return !isNaN(x); });
            if (!nums.length) {
                return null;
            }
            switch (cfg.measure) {
                case 'avg': return nums.reduce(function (a, b) { return a + b; }, 0) / nums.length;
                case 'min': return Math.min.apply(null, nums);
                case 'max': return Math.max.apply(null, nums);
                default: return nums.reduce(function (a, b) { return a + b; }, 0);
            }
        }
        function keys(f) {
            if (!f) {
                return [''];
            }
            var seen = {};
            recs.forEach(function (r) { seen[r[f] === null || r[f] === undefined ? '' : String(r[f])] = true; });
            return Object.keys(seen).sort(function (a, b) {
                var x = parseFloat(a);
                var y = parseFloat(b);
                return !isNaN(x) && !isNaN(y) ? x - y : a.localeCompare(b);
            });
        }
        function val(r, f) {
            return f ? (r[f] === null || r[f] === undefined ? '' : String(r[f])) : '';
        }
        function draw() {
            var rk = keys(cfg.rows);
            var ck = keys(cfg.cols);
            var head = h('tr', null, [h('th', {text: (cfg.rows ? human(cfg.rows) : '') + (cfg.cols ? ' \\ ' + human(cfg.cols) : '')})]);
            ck.forEach(function (c) { head.appendChild(h('th', {cls: 'jrui-num', text: cfg.cols ? (c || '(empty)') : human(cfg.measure)})); });
            if (totals && cfg.cols) {
                head.appendChild(h('th', {cls: 'jrui-num', text: 'Total'}));
            }
            var body = h('tbody');
            rk.forEach(function (r) {
                var inRow = recs.filter(function (x) { return val(x, cfg.rows) === r; });
                var tr = h('tr', null, [h('th', {text: cfg.rows ? (r || '(empty)') : 'All'})]);
                ck.forEach(function (c) {
                    var v = agg(inRow.filter(function (x) { return val(x, cfg.cols) === c; }));
                    tr.appendChild(h('td', {cls: 'jrui-num', text: v === null || v === 0 && cfg.measure !== 'count' && !inRow.length ? '' : fmt(v)}));
                });
                if (totals && cfg.cols) {
                    tr.appendChild(h('td', {cls: 'jrui-num jrui-total', text: fmt(agg(inRow))}));
                }
                body.appendChild(tr);
            });
            if (totals && cfg.rows) {
                var tr = h('tr', {cls: 'jrui-total'}, [h('th', {text: 'Total'})]);
                ck.forEach(function (c) {
                    tr.appendChild(h('td', {cls: 'jrui-num', text: fmt(agg(recs.filter(function (x) { return val(x, cfg.cols) === c; })))}));
                });
                if (cfg.cols) {
                    tr.appendChild(h('td', {cls: 'jrui-num', text: fmt(agg(recs))}));
                }
                body.appendChild(tr);
            }
            box.textContent = '';
            box.appendChild(h('table', {cls: 'jrui-grid-table jrui-pivot-table'}, [h('thead', null, [head]), body]));
        }
        draw();
    };

    // ------------------------------------------------------------------ scheduler

    widgets.scheduler = function (el) {
        var p = payload(el);
        var model = p.rows !== null;
        var cT = data(el, 'ctitle', 'title');
        var cS = data(el, 'start', 'starts_at');
        var cE = data(el, 'end', 'ends_at');
        var cC = data(el, 'color', '');
        var canEdit = model && data(el, 'edit', '0') === '1' && !!data(el, 'save', '') && !inBuilder(el);
        var events = (model ? p.rows.map(function (r) {
            return {id: r.id, title: r[cT] === null || r[cT] === undefined ? '' : String(r[cT]), start: parseWhen(r[cS]),
                end: parseWhen(r[cE]), color: cC ? r[cC] : ''};
        }) : p.lines.map(function (l, i) {
            var c = cells(l);
            return {id: 't' + i, start: parseWhen(c[0]), end: parseWhen(c[1]), title: c[2] || '', color: c[3] || ''};
        })).filter(function (e) { return e.start; });
        events.forEach(function (e, i) {
            if (!e.end || e.end <= e.start) {
                e.end = new Date(e.start.getTime() + 3600000);
            }
            e.color = /^#?[A-Za-z0-9]{3,20}$/.test(String(e.color || '')) ? (/^[0-9a-fA-F]{3,8}$/.test(e.color) ? '#' + e.color : e.color) : color(i);
        });
        var view = data(el, 'view', 'week');
        var from = Math.max(0, Math.min(23, parseInt(data(el, 'from-hour', '7'), 10) || 0));
        var to = Math.max(from + 1, Math.min(24, parseInt(data(el, 'to-hour', '20'), 10) || 24));
        var hourPx = 44;
        var at = dayStart(new Date());
        var titleEl = h('strong', {cls: 'jrui-sched-title'});
        var body = h('div', {cls: 'jrui-sched-body'});
        var hgt = parseInt(data(el, 'height', '520'), 10) || 520;
        body.style.maxHeight = hgt + 'px';
        var btn = function (t, fn, label) {
            var b = h('button', {type: 'button', cls: 'jrui-btn', text: t, 'aria-label': label || t});
            b.addEventListener('click', fn);
            return b;
        };
        var viewBtns = h('div', {cls: 'jrui-btngroup'});
        [['day', 'Day'], ['week', 'Week'], ['month', 'Month'], ['agenda', 'Agenda']].forEach(function (v) {
            var b = btn(v[1], function () {
                view = v[0];
                draw();
            });
            b.setAttribute('data-view', v[0]);
            viewBtns.appendChild(b);
        });
        el.appendChild(h('div', {cls: 'jrui-sched'}, [titleOfWidget(el), h('div', {cls: 'jrui-table-tools'}, [
            btn('\u2039', function () { move(-1); }, 'Earlier'), btn('Today', function () {
                at = dayStart(new Date());
                draw();
            }), btn('\u203a', function () { move(1); }, 'Later'), titleEl, h('span', {cls: 'jrui-md-space'}), viewBtns]), body]));
        function move(dir) {
            if (view === 'month') {
                at = new Date(at.getFullYear(), at.getMonth() + dir, 1);
            } else {
                at = addDays(at, dir * (view === 'week' ? 7 : view === 'agenda' ? 30 : 1));
            }
            draw();
        }
        function weekStart(d) {
            var x = dayStart(d);
            return addDays(x, -((x.getDay() + 6) % 7));
        }
        function onDay(day) {
            var a = dayStart(day);
            var b = addDays(a, 1);
            return events.filter(function (e) { return e.start < b && e.end > a; }).sort(function (x, y) { return x.start - y.start; });
        }
        function store(e, values) {
            return saveTo(el, 'update', e.id, values);
        }
        function edit(e) {
            if (!canEdit) {
                return;
            }
            var t = window.prompt('Title (empty deletes it)', e.title);
            if (t === null) {
                return;
            }
            if (t.trim() === '') {
                if (window.confirm('Delete "' + e.title + '"?')) {
                    saveTo(el, 'delete', e.id, {}).then(function () {
                        events.splice(events.indexOf(e), 1);
                        draw();
                    });
                }
                return;
            }
            var v = {};
            v[cT] = t;
            store(e, v).then(function () {
                e.title = t;
                draw();
            });
        }
        function add(start) {
            if (!canEdit) {
                return;
            }
            var t = window.prompt('New appointment at ' + start.toLocaleString([], {weekday: 'short', hour: '2-digit', minute: '2-digit'}) + ': title');
            if (!t) {
                return;
            }
            var end = new Date(start.getTime() + 3600000);
            var v = {};
            v[cT] = t;
            v[cS] = sqlDate(start, true);
            v[cE] = sqlDate(end, true);
            saveTo(el, 'create', null, v).then(function (j) {
                events.push({id: j.row ? j.row.id : 'n' + Date.now(), title: t, start: start, end: end, color: color(events.length)});
                draw();
            });
        }
        function timeGrid(days) {
            var grid = h('div', {cls: 'jrui-sched-grid', style: 'grid-template-columns: 3.2rem repeat(' + days.length + ', 1fr)'});
            grid.appendChild(h('div', {cls: 'jrui-sched-corner'}));
            days.forEach(function (d) {
                var today = daysBetween(new Date(), d) === 0;
                grid.appendChild(h('div', {cls: 'jrui-sched-dayhead' + (today ? ' jrui-today' : ''),
                    text: d.toLocaleDateString([], {weekday: 'short', day: 'numeric', month: days.length === 1 ? 'long' : undefined})}));
            });
            var hours = h('div', {cls: 'jrui-sched-hours'});
            for (var hr = from; hr < to; hr++) {
                hours.appendChild(h('div', {cls: 'jrui-sched-hour', style: 'height:' + hourPx + 'px', text: pad2(hr) + ':00'}));
            }
            grid.appendChild(hours);
            days.forEach(function (d) {
                var col = h('div', {cls: 'jrui-sched-col', style: 'height:' + ((to - from) * hourPx) + 'px'});
                col.addEventListener('dblclick', function (ev) {
                    if (ev.target !== col) {
                        return;
                    }
                    var mins = Math.round((ev.offsetY / hourPx * 60) / 15) * 15;
                    var s = new Date(d.getTime());
                    s.setHours(from, mins, 0, 0);
                    add(s);
                });
                var list = onDay(d);
                var lanes = [];
                list.forEach(function (e) {
                    var lane = 0;
                    while (lanes[lane] && lanes[lane] > e.start) {
                        lane++;
                    }
                    lanes[lane] = e.end;
                    e._lane = lane;
                });
                var n = Math.max(1, lanes.length);
                list.forEach(function (e) {
                    var s = Math.max(0, ((e.start < d ? d : e.start) - d) / 60000 - from * 60);
                    var end = Math.min((to - from) * 60, (Math.min(e.end, addDays(d, 1)) - d) / 60000 - from * 60);
                    if (end <= 0 || s >= (to - from) * 60) {
                        return;
                    }
                    var box = h('div', {cls: 'jrui-sched-ev', tabindex: '0', title: e.title + ' ' + hhmm(e.start) + '\u2013' + hhmm(e.end),
                        style: 'top:' + (s / 60 * hourPx) + 'px;height:' + Math.max(18, (end - s) / 60 * hourPx - 2) + 'px;left:'
                            + (e._lane / n * 100) + '%;width:' + (100 / n) + '%;background:' + e.color}, [
                        h('span', {cls: 'jrui-sched-time', text: hhmm(e.start)}), document.createTextNode(' ' + e.title)]);
                    box.addEventListener('dblclick', function (ev) {
                        ev.stopPropagation();
                        edit(e);
                    });
                    if (canEdit) {
                        var grip = h('div', {cls: 'jrui-sched-grip', title: 'Drag to change the end'});
                        box.appendChild(grip);
                        drag(box, e, d, false);
                        drag(grip, e, d, true);
                    }
                    col.appendChild(box);
                });
                if (daysBetween(new Date(), d) === 0) {
                    var now = new Date();
                    var nm = now.getHours() * 60 + now.getMinutes() - from * 60;
                    if (nm > 0 && nm < (to - from) * 60) {
                        col.appendChild(h('div', {cls: 'jrui-sched-now', style: 'top:' + (nm / 60 * hourPx) + 'px'}));
                    }
                }
                grid.appendChild(col);
            });
            return grid;
        }
        /** Drags an appointment (or its end): 15 minutes a step, to another day of the week too. */
        function drag(handle, e, day, resize) {
            handle.addEventListener('pointerdown', function (ev) {
                if (ev.button !== 0) {
                    return;
                }
                ev.stopPropagation();
                ev.preventDefault();
                var y0 = ev.clientY;
                var x0 = ev.clientX;
                var s0 = e.start;
                var e0 = e.end;
                var box = resize ? handle.parentNode : handle;
                var colW = box.parentNode.getBoundingClientRect().width;
                var moved = false;
                var dm = 0;
                var dd = 0;
                handle.setPointerCapture(ev.pointerId);
                var onMove = function (m) {
                    dm = Math.round(((m.clientY - y0) / hourPx * 60) / 15) * 15;
                    dd = resize || view !== 'week' ? 0 : Math.round((m.clientX - x0) / colW);
                    moved = moved || Math.abs(m.clientY - y0) > 3 || Math.abs(m.clientX - x0) > 3;
                    if (resize) {
                        box.style.height = Math.max(18, (e0 - s0) / 3600000 * hourPx + dm / 60 * hourPx - 2) + 'px';
                    } else {
                        box.style.transform = 'translate(' + (dd * colW) + 'px,' + (dm / 60 * hourPx) + 'px)';
                    }
                };
                var onUp = function () {
                    handle.removeEventListener('pointermove', onMove);
                    handle.removeEventListener('pointerup', onUp);
                    if (!moved || dm === 0 && dd === 0) {
                        draw();
                        return;
                    }
                    var ns = resize ? s0 : new Date(s0.getTime() + dm * 60000 + dd * 86400000);
                    var ne = new Date(e0.getTime() + dm * 60000 + (resize ? 0 : dd * 86400000));
                    if (ne <= ns) {
                        ne = new Date(ns.getTime() + 15 * 60000);
                    }
                    var v = {};
                    v[cS] = sqlDate(ns, true);
                    v[cE] = sqlDate(ne, true);
                    store(e, v).then(function () {
                        e.start = ns;
                        e.end = ne;
                        draw();
                    }, draw);
                };
                handle.addEventListener('pointermove', onMove);
                handle.addEventListener('pointerup', onUp);
            });
        }
        function month() {
            var first = new Date(at.getFullYear(), at.getMonth(), 1);
            var start = weekStart(first);
            var grid = h('div', {cls: 'jrui-sched-month'});
            ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].forEach(function (d) { grid.appendChild(h('div', {cls: 'jrui-sched-dayhead', text: d})); });
            for (var i = 0; i < 42; i++) {
                var d = addDays(start, i);
                var cell = h('div', {cls: 'jrui-sched-cell' + (d.getMonth() !== at.getMonth() ? ' jrui-out' : '')
                    + (daysBetween(new Date(), d) === 0 ? ' jrui-today' : '')}, [h('div', {cls: 'jrui-sched-num', text: String(d.getDate())})]);
                cell.addEventListener('dblclick', function (dd) {
                    return function (ev) {
                        if (ev.target.classList.contains('jrui-sched-chip')) {
                            return;
                        }
                        var s = new Date(dd.getTime());
                        s.setHours(Math.max(from, 9), 0, 0, 0);
                        add(s);
                    };
                }(d));
                if (canEdit) {
                    cell.addEventListener('dragover', function (ev) { ev.preventDefault(); });
                    cell.addEventListener('drop', function (dd) {
                        return function (ev) {
                            ev.preventDefault();
                            var e = events.filter(function (x) { return String(x.id) === ev.dataTransfer.getData('text/plain'); })[0];
                            if (!e) {
                                return;
                            }
                            var shift = daysBetween(e.start, dd) * 86400000;
                            if (!shift) {
                                return;
                            }
                            var ns = new Date(e.start.getTime() + shift);
                            var ne = new Date(e.end.getTime() + shift);
                            var v = {};
                            v[cS] = sqlDate(ns, true);
                            v[cE] = sqlDate(ne, true);
                            store(e, v).then(function () {
                                e.start = ns;
                                e.end = ne;
                                draw();
                            });
                        };
                    }(d));
                }
                var list = onDay(d);
                list.slice(0, 3).forEach(function (e) {
                    var chip = h('div', {cls: 'jrui-sched-chip', draggable: canEdit ? 'true' : null, style: 'border-left-color:' + e.color,
                        text: hhmm(e.start) + ' ' + e.title, title: e.title});
                    chip.addEventListener('dragstart', function (ev) { ev.dataTransfer.setData('text/plain', String(e.id)); });
                    chip.addEventListener('dblclick', function () { edit(e); });
                    cell.appendChild(chip);
                });
                if (list.length > 3) {
                    cell.appendChild(h('div', {cls: 'jrui-muted jrui-sched-more', text: '+' + (list.length - 3) + ' more'}));
                }
                grid.appendChild(cell);
            }
            return grid;
        }
        function agenda() {
            var box = h('div', {cls: 'jrui-sched-agenda'});
            var any = false;
            for (var i = 0; i < 30; i++) {
                var d = addDays(at, i);
                var list = onDay(d);
                if (!list.length) {
                    continue;
                }
                any = true;
                box.appendChild(h('div', {cls: 'jrui-sched-dayhead', text: d.toLocaleDateString([], {weekday: 'long', day: 'numeric', month: 'long'})}));
                list.forEach(function (e) {
                    var row = h('div', {cls: 'jrui-sched-agrow', tabindex: '0'}, [h('span', {cls: 'jrui-sched-dot', style: 'background:' + e.color}),
                        h('span', {cls: 'jrui-sched-time', text: hhmm(e.start) + '\u2013' + hhmm(e.end)}), h('span', {text: e.title})]);
                    row.addEventListener('dblclick', function () { edit(e); });
                    box.appendChild(row);
                });
            }
            if (!any) {
                box.appendChild(h('p', {cls: 'jrui-muted', text: 'Nothing in the next 30 days.'}));
            }
            return box;
        }
        function draw() {
            Array.prototype.forEach.call(viewBtns.children, function (b) {
                b.classList.toggle('jrui-on', b.getAttribute('data-view') === view);
                b.setAttribute('aria-pressed', String(b.getAttribute('data-view') === view));
            });
            body.textContent = '';
            if (view === 'month') {
                titleEl.textContent = at.toLocaleDateString([], {month: 'long', year: 'numeric'});
                body.appendChild(month());
            } else if (view === 'agenda') {
                titleEl.textContent = at.toLocaleDateString([], {day: 'numeric', month: 'short'}) + ' \u2013 '
                    + addDays(at, 29).toLocaleDateString([], {day: 'numeric', month: 'short', year: 'numeric'});
                body.appendChild(agenda());
            } else {
                var days = view === 'day' ? [at] : [0, 1, 2, 3, 4, 5, 6].map(function (k) { return addDays(weekStart(at), k); });
                titleEl.textContent = view === 'day' ? at.toLocaleDateString([], {weekday: 'long', day: 'numeric', month: 'long', year: 'numeric'})
                    : days[0].toLocaleDateString([], {day: 'numeric', month: 'short'}) + ' \u2013 ' + days[6].toLocaleDateString([], {day: 'numeric', month: 'short', year: 'numeric'});
                body.appendChild(timeGrid(days));
            }
            if (canEdit) {
                body.appendChild(h('p', {cls: 'jrui-muted jrui-sched-help', text: 'Double-click an empty time to add; drag to move; drag the bottom edge to change the end; double-click one to rename or delete it.'}));
            }
        }
        draw();
    };

    // ------------------------------------------------------------------ gantt

    widgets.gantt = function (el) {
        var p = payload(el);
        var model = p.rows !== null;
        var cT = data(el, 'ctitle', 'name');
        var cS = data(el, 'start', 'starts_on');
        var cE = data(el, 'end', 'ends_on');
        var cP = data(el, 'progress', '');
        var canEdit = model && data(el, 'edit', '0') === '1' && !!data(el, 'save', '') && !inBuilder(el);
        var tree;
        if (model) {
            tree = rowTree(p.rows, data(el, 'parent', ''), function (r) {
                return {id: r.id, title: r[cT] === null || r[cT] === undefined ? '' : String(r[cT]), start: parseWhen(r[cS]),
                    end: parseWhen(r[cE]), progress: cP ? parseFloat(r[cP]) || 0 : 0, kids: []};
            });
        } else {
            tree = indentTree(p.lines);
            (function fill(list) {
                list.forEach(function (n, i) {
                    var c = cells(n.line);
                    n.id = 't' + Math.random().toString(36).slice(2);
                    n.title = c[0];
                    n.start = parseWhen(c[1]);
                    n.end = parseWhen(c[2]);
                    n.progress = parseFloat(c[3]) || 0;
                    fill(n.kids);
                });
            })(tree);
        }
        var flat = [];
        (function walk(list) {
            list.forEach(function (n) {
                flat.push(n);
                walk(n.kids);
            });
        })(tree);
        function span(n) {
            if (n.kids.length) {
                var s = null;
                var e = null;
                n.kids.forEach(function (k) {
                    var r = span(k);
                    if (r.start && (!s || r.start < s)) {
                        s = r.start;
                    }
                    if (r.end && (!e || r.end > e)) {
                        e = r.end;
                    }
                });
                if (!n.start || !model) {
                    n.start = n.start && n.start < s ? n.start : s || n.start;
                    n.end = n.end && n.end > e ? n.end : e || n.end;
                }
            }
            if (n.start && (!n.end || n.end < n.start)) {
                n.end = n.start;
            }
            return n;
        }
        tree.forEach(span);
        var scale = data(el, 'scale', 'day');
        var dayPx = scale === 'day' ? 30 : scale === 'week' ? 12 : 4;
        var box = h('div', {cls: 'jrui-gantt-box'});
        el.appendChild(h('div', {cls: 'jrui-gantt'}, [titleOfWidget(el), box]));
        function draw() {
            box.textContent = '';
            var dated = flat.filter(function (n) { return n.start; });
            if (!dated.length) {
                box.appendChild(h('p', {cls: 'jrui-muted', text: 'No tasks with dates.'}));
                return;
            }
            var min = dayStart(dated.reduce(function (a, n) { return n.start < a ? n.start : a; }, dated[0].start));
            var max = dayStart(dated.reduce(function (a, n) { return n.end > a ? n.end : a; }, dated[0].end));
            min = addDays(min, -2);
            max = addDays(max, 3);
            var days = Math.max(7, daysBetween(min, max) + 1);
            var width = days * dayPx;
            var left = h('div', {cls: 'jrui-gantt-left'}, [h('div', {cls: 'jrui-gantt-head'}, [h('span', {text: 'Task'}),
                h('span', {text: 'Start'}), h('span', {text: 'End'})])]);
            var head = h('div', {cls: 'jrui-gantt-scale', style: 'width:' + width + 'px'});
            for (var i = 0; i < days; i++) {
                var d = addDays(min, i);
                var label = scale === 'day' ? String(d.getDate()) : scale === 'week' ? (d.getDay() === 1 ? d.toLocaleDateString([], {day: 'numeric', month: 'short'}) : '')
                    : (d.getDate() === 1 ? d.toLocaleDateString([], {month: 'short', year: '2-digit'}) : '');
                if (scale === 'day' || label) {
                    head.appendChild(h('span', {cls: 'jrui-gantt-tick' + (d.getDay() === 0 || d.getDay() === 6 ? ' jrui-weekend' : ''),
                        style: 'left:' + (i * dayPx) + 'px' + (scale === 'day' ? ';width:' + dayPx + 'px' : ''), text: label,
                        title: d.toLocaleDateString()}));
                }
            }
            var right = h('div', {cls: 'jrui-gantt-right'}, [head]);
            var rows = h('div', {cls: 'jrui-gantt-rows', style: 'width:' + width + 'px'});
            var tday = daysBetween(min, new Date());
            if (tday >= 0 && tday < days) {
                rows.appendChild(h('div', {cls: 'jrui-gantt-today', style: 'left:' + (tday * dayPx + dayPx / 2) + 'px', title: 'Today'}));
            }
            flat.forEach(function (n) {
                left.appendChild(h('div', {cls: 'jrui-gantt-row' + (n.kids.length ? ' jrui-gantt-sum' : '')}, [
                    h('span', {style: 'padding-left:' + (n.depth * 1.1) + 'rem', text: n.title, title: n.title}),
                    h('span', {text: n.start ? n.start.toLocaleDateString([], {day: 'numeric', month: 'short'}) : ''}),
                    h('span', {text: n.end ? n.end.toLocaleDateString([], {day: 'numeric', month: 'short'}) : ''})]));
                var line = h('div', {cls: 'jrui-gantt-line'});
                if (n.start) {
                    var x = daysBetween(min, n.start) * dayPx;
                    var w = Math.max(dayPx, (daysBetween(n.start, n.end) + 1) * dayPx);
                    var bar = h('div', {cls: 'jrui-gantt-bar' + (n.kids.length ? ' jrui-gantt-sum' : ''), tabindex: '0',
                        style: 'left:' + x + 'px;width:' + w + 'px', title: n.title + ': ' + n.start.toLocaleDateString() + ' \u2013 '
                            + n.end.toLocaleDateString() + (n.progress ? ' (' + n.progress + '%)' : '')}, [
                        h('span', {cls: 'jrui-gantt-done', style: 'width:' + Math.max(0, Math.min(100, n.progress)) + '%'}),
                        h('span', {cls: 'jrui-gantt-label', text: n.progress ? n.progress + '%' : ''})]);
                    if (canEdit && !n.kids.length) {
                        var grip = h('span', {cls: 'jrui-gantt-grip', title: 'Drag to change the end'});
                        bar.appendChild(grip);
                        dragBar(bar, n, false);
                        dragBar(grip, n, true);
                    }
                    line.appendChild(bar);
                }
                rows.appendChild(line);
            });
            right.appendChild(rows);
            box.appendChild(left);
            box.appendChild(right);
            if (canEdit) {
                box.appendChild(h('p', {cls: 'jrui-muted jrui-gantt-help', text: 'Drag a bar to move the task; drag its right edge to change the end.'}));
            }
        }
        function dragBar(handle, n, resize) {
            handle.addEventListener('pointerdown', function (ev) {
                if (ev.button !== 0) {
                    return;
                }
                ev.stopPropagation();
                ev.preventDefault();
                var x0 = ev.clientX;
                var bar = resize ? handle.parentNode : handle;
                var w0 = bar.offsetWidth;
                var dd = 0;
                handle.setPointerCapture(ev.pointerId);
                var onMove = function (m) {
                    dd = Math.round((m.clientX - x0) / dayPx);
                    if (resize) {
                        bar.style.width = Math.max(dayPx, w0 + dd * dayPx) + 'px';
                    } else {
                        bar.style.transform = 'translateX(' + (dd * dayPx) + 'px)';
                    }
                };
                var onUp = function () {
                    handle.removeEventListener('pointermove', onMove);
                    handle.removeEventListener('pointerup', onUp);
                    if (!dd) {
                        draw();
                        return;
                    }
                    var ns = resize ? n.start : addDays(n.start, dd);
                    var ne = addDays(n.end, dd);
                    if (ne < ns) {
                        ne = ns;
                    }
                    var v = {};
                    v[cS] = sqlDate(ns, false);
                    v[cE] = sqlDate(ne, false);
                    saveTo(el, 'update', n.id, v).then(function () {
                        n.start = ns;
                        n.end = ne;
                        tree.forEach(span);
                        draw();
                    }, draw);
                };
                handle.addEventListener('pointermove', onMove);
                handle.addEventListener('pointerup', onUp);
            });
        }
        draw();
    };

    // ------------------------------------------------------------------ chat

    widgets.chat = function (el) {
        var p = payload(el);
        var model = p.rows !== null;
        var cText = data(el, 'text', 'body');
        var cAuthor = data(el, 'author', 'author');
        var me = data(el, 'me', '');
        var url = data(el, 'save', '');
        var last = 0;
        var seen = {};
        var list = h('div', {cls: 'jrui-chat-list', role: 'log', 'aria-live': 'polite'});
        list.style.height = (parseInt(data(el, 'height', '380'), 10) || 380) + 'px';
        var input = h('textarea', {cls: 'jrui-input jrui-chat-input', rows: '1', placeholder: 'Write a message', 'aria-label': 'Message'});
        var sendBtn = h('button', {type: 'button', cls: 'jrui-btn jrui-btn-solid', text: 'Send'});
        el.appendChild(h('div', {cls: 'jrui-chat'}, [h('div', {cls: 'jrui-w-title', text: data(el, 'title', 'Chat')}), list,
            h('div', {cls: 'jrui-chat-bar'}, [input, sendBtn])]));
        function bubble(m) {
            var mine = m.me || me && m.author === me;
            var when = m.time ? parseWhen(m.time) : null;
            list.appendChild(h('div', {cls: 'jrui-chat-msg' + (mine ? ' jrui-mine' : '')}, [
                mine ? null : h('div', {cls: 'jrui-chat-who', text: m.author || 'Guest'}),
                h('div', {cls: 'jrui-chat-text', text: m.text}),
                when ? h('div', {cls: 'jrui-chat-time', text: when.toLocaleTimeString([], {hour: '2-digit', minute: '2-digit'})}) : null]));
            list.scrollTop = list.scrollHeight;
        }
        function fromRow(r) {
            seen[r.id] = true;
            last = Math.max(last, parseInt(r.id, 10) || 0);
            return {author: r[cAuthor], text: r[cText] === null || r[cText] === undefined ? '' : String(r[cText]), time: r.created_at};
        }
        if (model) {
            p.rows.forEach(function (r) { bubble(fromRow(r)); });
        } else {
            p.lines.forEach(function (l) {
                var i = l.indexOf(':');
                var who = i < 0 ? '' : l.substring(0, i).trim();
                bubble({author: who, text: (i < 0 ? l : l.substring(i + 1)).trim(), me: who.toLowerCase() === 'me'});
            });
        }
        function post() {
            var t = input.value.trim();
            if (!t) {
                return;
            }
            input.value = '';
            if (!model || !url || inBuilder(el)) {
                bubble({text: t, me: true});
                return;
            }
            var v = {};
            v[cText] = t;
            sendBtn.disabled = true;
            saveTo(el, 'create', null, v).then(function (j) {
                if (j.row) {
                    var m = fromRow(j.row);
                    m.me = true;
                    bubble(m);
                }
            }, function () {
                input.value = t;
            }).then(function () { sendBtn.disabled = false; });
        }
        sendBtn.addEventListener('click', post);
        input.addEventListener('keydown', function (e) {
            if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                post();
            }
        });
        if (model && url && !inBuilder(el)) {
            var every = Math.max(2, parseInt(data(el, 'poll', '5'), 10) || 5) * 1000;
            setInterval(function () {
                if (document.hidden) {
                    return;
                }
                var fd = new FormData();
                fd.append('action', 'since');
                fd.append('after', String(last));
                send(url, fd).then(function (j) {
                    (j.rows || []).forEach(function (r) {
                        if (!seen[r.id]) {
                            bubble(fromRow(r));
                        }
                    });
                }, function () { /* tries again later */ });
            }, every);
        }
    };

    // ------------------------------------------------------------------ 0.26.0 buttons

    function linkButton(item, cls) {
        var js = /^javascript:/i.test(item.href);
        var b = h(item.href && !js ? 'a' : 'button', {cls: cls, href: item.href && !js ? item.href : null,
            type: item.href && !js ? null : 'button', text: item.label});
        if (js) {
            b.addEventListener('click', function () {
                try {
                    (new Function(item.href.replace(/^javascript:/i, '')))();
                } catch (e) {
                    if (window.console) {
                        console.error(e);
                    }
                }
            });
        }
        return b;
    }

    widgets.buttongroup = function (el) {
        var choice = data(el, 'mode', 'links') === 'choice';
        var name = data(el, 'name', '');
        var group = h('div', {cls: 'jrui-btngroup' + (data(el, 'look', 'outline') === 'solid' ? ' jrui-solid' : ''), role: choice ? 'radiogroup' : 'group'});
        var hidden = choice && name ? h('input', {type: 'hidden', name: name, value: data(el, 'value', '')}) : null;
        payload(el).lines.forEach(function (l) {
            var it = linkOf(l);
            if (!choice) {
                group.appendChild(linkButton(it, 'jrui-btn'));
                return;
            }
            var v = it.href || it.label;
            var b = h('button', {type: 'button', cls: 'jrui-btn', role: 'radio', 'aria-checked': 'false', text: it.label, 'data-value': v});
            b.addEventListener('click', function () { pick(v); });
            group.appendChild(b);
        });
        function pick(v) {
            Array.prototype.forEach.call(group.children, function (b) {
                var on = b.getAttribute('data-value') === v;
                b.classList.toggle('jrui-on', on);
                b.setAttribute('aria-checked', String(on));
            });
            if (hidden) {
                hidden.value = v;
                fire(hidden);
            }
        }
        el.appendChild(group);
        if (hidden) {
            el.appendChild(hidden);
            if (hidden.value) {
                pick(hidden.value);
            }
        }
    };

    /** A menu that opens under a button: items, separators (-), Escape and the arrows. */
    function dropMenu(button, lines, wrap) {
        var menu = h('div', {cls: 'jrui-menu-pop', role: 'menu', hidden: true});
        lines.forEach(function (l) {
            if (l.trim() === '-') {
                menu.appendChild(h('div', {cls: 'jrui-menu-sep', role: 'separator'}));
                return;
            }
            var it = linkButton(linkOf(l), 'jrui-menu-item');
            it.setAttribute('role', 'menuitem');
            it.addEventListener('click', function () { close(); });
            menu.appendChild(it);
        });
        function close() {
            menu.hidden = true;
            button.setAttribute('aria-expanded', 'false');
        }
        function items() {
            return Array.prototype.slice.call(menu.querySelectorAll('.jrui-menu-item'));
        }
        button.setAttribute('aria-haspopup', 'menu');
        button.setAttribute('aria-expanded', 'false');
        button.addEventListener('click', function (e) {
            e.stopPropagation();
            var open = menu.hidden;
            document.querySelectorAll('.jrui-menu-pop').forEach(function (m) { m.hidden = true; });
            menu.hidden = !open;
            button.setAttribute('aria-expanded', String(open));
            if (open && items()[0]) {
                items()[0].focus();
            }
        });
        menu.addEventListener('keydown', function (e) {
            var list = items();
            var at = list.indexOf(document.activeElement);
            if (e.key === 'Escape') {
                close();
                button.focus();
            } else if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
                e.preventDefault();
                list[(at + (e.key === 'ArrowDown' ? 1 : -1) + list.length) % list.length].focus();
            }
        });
        document.addEventListener('click', function (e) {
            if (!wrap.contains(e.target)) {
                close();
            }
        });
        wrap.appendChild(menu);
        return menu;
    }

    widgets.dropbutton = function (el) {
        var wrap = h('div', {cls: 'jrui-drop'});
        var b = h('button', {type: 'button', cls: 'jrui-btn' + (data(el, 'look', 'solid') === 'solid' ? ' jrui-btn-solid' : ''),
            text: data(el, 'text', 'Actions') + ' \u25be'});
        wrap.appendChild(b);
        dropMenu(b, payload(el).lines, wrap);
        el.appendChild(wrap);
    };

    widgets.fab = function (el) {
        var lines = payload(el).lines;
        var place = data(el, 'place', 'br');
        var wrap = h('div', {cls: 'jrui-fab jrui-fab-' + place + (inBuilder(el) ? ' jrui-fab-here' : '')});
        var href = data(el, 'href', '');
        var main = h(href && !lines.length ? 'a' : 'button', {cls: 'jrui-fab-main', href: href && !lines.length ? href : null,
            type: href && !lines.length ? null : 'button', title: data(el, 'text', ''), 'aria-label': data(el, 'text', 'Actions'),
            text: data(el, 'icon', '+')});
        wrap.appendChild(main);
        if (lines.length) {
            var dial = h('div', {cls: 'jrui-fab-dial', hidden: true});
            lines.forEach(function (l) { dial.appendChild(linkButton(linkOf(l), 'jrui-fab-act')); });
            wrap.insertBefore(dial, main);
            main.setAttribute('aria-expanded', 'false');
            main.addEventListener('click', function () {
                dial.hidden = !dial.hidden;
                wrap.classList.toggle('jrui-open', !dial.hidden);
                main.setAttribute('aria-expanded', String(!dial.hidden));
            });
        }
        el.appendChild(wrap);
    };

    // ------------------------------------------------------------------ busy: load indicator and load panel

    var busyCount = 0;

    function busy(d) {
        busyCount = Math.max(0, busyCount + d);
        document.dispatchEvent(new CustomEvent('jrui:busy', {detail: {busy: busyCount > 0}}));
    }

    function spinner(look, size, text) {
        var mark = look === 'dots' ? h('span', {cls: 'jrui-dots'}, [h('i'), h('i'), h('i')]) : look === 'bar'
            ? h('span', {cls: 'jrui-loadbar'}, [h('i')]) : h('span', {cls: 'jrui-spinner'});
        return h('div', {cls: 'jrui-loading jrui-size-' + (size || 'medium'), role: 'status'}, [mark, text ? h('span', {text: text}) : null]);
    }

    widgets.loading = function (el) {
        var s = spinner(data(el, 'look', 'spinner'), data(el, 'size', 'medium'), data(el, 'text', ''));
        el.appendChild(s);
        if (data(el, 'busy', '0') === '1' && !inBuilder(el)) {
            s.hidden = busyCount === 0;
            document.addEventListener('jrui:busy', function (e) { s.hidden = !e.detail.busy; });
        }
    };

    widgets.loadpanel = function (el) {
        var panel = h('div', {cls: 'jrui-loadpanel' + (inBuilder(el) ? ' jrui-here' : ''), hidden: !inBuilder(el)},
            [h('div', {cls: 'jrui-loadpanel-box'}, [spinner('spinner', 'large', data(el, 'text', 'Please wait...'))])]);
        el.appendChild(panel);
        if (inBuilder(el)) {
            return;
        }
        var timer = null;
        document.addEventListener('jrui:busy', function (e) {
            clearTimeout(timer);
            if (e.detail.busy) {
                timer = setTimeout(function () { panel.hidden = false; }, 300);
            } else {
                panel.hidden = true;
            }
        });
        if (data(el, 'submit', '1') === '1') {
            document.addEventListener('submit', function (e) {
                if (!e.defaultPrevented && !e.target.hasAttribute('wire:submit') && !e.target.hasAttribute('wire:submit.prevent')) {
                    panel.hidden = false;
                }
            });
            window.addEventListener('pageshow', function () { panel.hidden = true; });
        }
    };

    // ------------------------------------------------------------------ 0.26.0 popups

    /** A dialog over the page with the widget's parts inside (Escape and the close button close it). */
    function overlay(cls, title, body, onClose, closeOut) {
        var shade = h('div', {cls: 'jrui-shade ' + cls, hidden: true});
        var x = h('button', {type: 'button', cls: 'jrui-x', 'aria-label': 'Close', text: '\u00d7'});
        var box = h('div', {cls: 'jrui-dialog', role: 'dialog', 'aria-modal': 'true', 'aria-label': title || 'Dialog', tabindex: '-1'},
            [h('div', {cls: 'jrui-dialog-head'}, [h('strong', {text: title || ''}), x]), body]);
        shade.appendChild(box);
        var back = null;
        function close() {
            shade.hidden = true;
            document.body.classList.remove('jrui-noscroll');
            if (back && back.focus) {
                back.focus();
            }
            if (onClose) {
                onClose();
            }
        }
        function open() {
            back = document.activeElement;
            shade.hidden = false;
            document.body.classList.add('jrui-noscroll');
            var f = box.querySelector('input,select,textarea,button:not(.jrui-x),a[href]');
            (f || box).focus();
        }
        x.addEventListener('click', close);
        shade.addEventListener('click', function (e) {
            if (e.target === shade && closeOut !== false) {
                close();
            }
        });
        shade.addEventListener('keydown', function (e) {
            if (e.key === 'Escape') {
                close();
            }
        });
        return {el: shade, box: box, open: open, close: close};
    }

    widgets.popup = function (el) {
        var body = bodyOf(el);
        var trigger = h('button', {type: 'button', cls: 'jrui-btn', text: data(el, 'trigger', 'Open')});
        el.insertBefore(trigger, el.firstChild);
        if (inBuilder(el)) {
            return;
        }
        var o = overlay('jrui-popup', data(el, 'title', ''), body, null, data(el, 'closeout', '1') === '1');
        o.box.style.maxWidth = (parseInt(data(el, 'width', '520'), 10) || 520) + 'px';
        el.appendChild(o.el);
        trigger.addEventListener('click', o.open);
        el.jruiOpen = o.open;
        el.jruiClose = o.close;
        // a popup with errors after sending opens again
        if (data(el, 'open', '0') === '1' || body.querySelector('.is-invalid, .invalid-feedback, [aria-invalid="true"], .text-red-600')) {
            setTimeout(o.open, 0);
        }
    };

    widgets.popover = function (el) {
        var body = bodyOf(el);
        var trigger = h('button', {type: 'button', cls: 'jrui-btn', text: data(el, 'trigger', 'More'), 'aria-expanded': 'false'});
        var pop = h('div', {cls: 'jrui-popover jrui-place-' + data(el, 'place', 'bottom'), role: 'dialog', hidden: true}, [body]);
        pop.style.width = (parseInt(data(el, 'width', '280'), 10) || 280) + 'px';
        var wrap = h('div', {cls: 'jrui-popover-wrap'}, [trigger, pop]);
        el.insertBefore(wrap, el.firstChild);
        if (inBuilder(el)) {
            return;
        }
        trigger.addEventListener('click', function (e) {
            e.stopPropagation();
            pop.hidden = !pop.hidden;
            trigger.setAttribute('aria-expanded', String(!pop.hidden));
        });
        document.addEventListener('click', function (e) {
            if (!wrap.contains(e.target)) {
                pop.hidden = true;
                trigger.setAttribute('aria-expanded', 'false');
            }
        });
        pop.addEventListener('keydown', function (e) {
            if (e.key === 'Escape') {
                pop.hidden = true;
                trigger.focus();
            }
        });
    };

    var tipCount = 0;
    widgets.tooltip = function (el) {
        var id = 'jrui-tip-' + (++tipCount);
        var tipEl = h('span', {cls: 'jrui-tip jrui-place-' + data(el, 'place', 'top'), role: 'tooltip', id: id, text: data(el, 'tip', '')});
        el.appendChild(h('span', {cls: 'jrui-tipwrap', tabindex: '0', 'aria-describedby': id}, [document.createTextNode(data(el, 'text', '')),
            data(el, 'icon', '1') === '1' ? h('span', {cls: 'jrui-tip-icon', 'aria-hidden': 'true', text: ' \u24d8'}) : null, tipEl]));
    };

    widgets.actionsheet = function (el) {
        var trigger = h('button', {type: 'button', cls: 'jrui-btn', text: data(el, 'trigger', 'Share')});
        el.appendChild(trigger);
        if (inBuilder(el)) {
            return;
        }
        var list = h('div', {cls: 'jrui-sheet-list'});
        var o = overlay('jrui-sheet', data(el, 'title', ''), list);
        payload(el).lines.forEach(function (l) {
            var b = linkButton(linkOf(l), 'jrui-sheet-item');
            b.addEventListener('click', function () { o.close(); });
            list.appendChild(b);
        });
        if (data(el, 'cancel', '1') === '1') {
            var c = h('button', {type: 'button', cls: 'jrui-sheet-item jrui-sheet-cancel', text: 'Cancel'});
            c.addEventListener('click', function () { o.close(); });
            list.appendChild(c);
        }
        el.appendChild(o.el);
        trigger.addEventListener('click', o.open);
    };

    widgets.contextmenu = function (el) {
        var lines = payload(el).lines;
        if (inBuilder(el)) {
            el.appendChild(h('div', {cls: 'jrui-muted', text: '\u2630 Right-click menu: ' + lines.filter(function (l) { return l.trim() !== '-'; })
                .map(function (l) { return linkOf(l).label; }).join(', ')}));
            return;
        }
        var menu = h('div', {cls: 'jrui-menu-pop jrui-context', role: 'menu', hidden: true});
        lines.forEach(function (l) {
            if (l.trim() === '-') {
                menu.appendChild(h('div', {cls: 'jrui-menu-sep', role: 'separator'}));
                return;
            }
            var it = linkButton(linkOf(l), 'jrui-menu-item');
            it.setAttribute('role', 'menuitem');
            it.addEventListener('click', function () { menu.hidden = true; });
            menu.appendChild(it);
        });
        document.body.appendChild(menu);
        var targets;
        var kind = data(el, 'target', 'prev');
        if (kind === 'page') {
            targets = [document];
        } else if (kind === 'selector') {
            try {
                targets = Array.prototype.slice.call(document.querySelectorAll(data(el, 'selector', '') || '.jrui-none'));
            } catch (e) {
                targets = [];
            }
        } else {
            var prev = el.previousElementSibling;
            while (prev && (prev.tagName === 'SCRIPT' || prev.tagName === 'STYLE')) {
                prev = prev.previousElementSibling;
            }
            targets = prev ? [prev] : [];
        }
        targets.forEach(function (t) {
            t.addEventListener('contextmenu', function (e) {
                e.preventDefault();
                document.querySelectorAll('.jrui-context').forEach(function (m) { m.hidden = true; });
                menu.hidden = false;
                menu.style.left = Math.min(e.clientX, window.innerWidth - menu.offsetWidth - 8) + 'px';
                menu.style.top = Math.min(e.clientY, window.innerHeight - menu.offsetHeight - 8) + 'px';
                var f = menu.querySelector('.jrui-menu-item');
                if (f) {
                    f.focus();
                }
            });
        });
        document.addEventListener('click', function () { menu.hidden = true; });
        document.addEventListener('keydown', function (e) {
            if (e.key === 'Escape') {
                menu.hidden = true;
            }
        });
    };

    widgets.validation = function (el) {
        var form = el.closest('form') || document.querySelector('form');
        var list = el.querySelector('ul');
        if (data(el, 'client', '1') !== '1' || !form || inBuilder(el)) {
            return;
        }
        var box = el.querySelector('.jrui-validation-box');
        form.addEventListener('submit', function () { collect(); }, true);
        form.addEventListener('invalid', function () {
            clearTimeout(form.__jruiV);
            form.__jruiV = setTimeout(collect, 0);
        }, true);
        function collect() {
            var bad = Array.prototype.filter.call(form.elements, function (f) { return f.willValidate && !f.checkValidity(); });
            if (!bad.length) {
                return;
            }
            if (!box) {
                box = h('div', {cls: 'jrui-validation-box', role: 'alert'}, [h('strong', {text: data(el, 'title', 'Please check these fields:')})]);
                el.appendChild(box);
            }
            if (!list || !box.contains(list)) {
                list = h('ul');
                box.appendChild(list);
            }
            box.hidden = false;
            list.textContent = '';
            bad.forEach(function (f) {
                var lab = labelOf(f) || f.name;
                var a = h('a', {href: '#', text: lab + ': ' + f.validationMessage});
                a.addEventListener('click', function (e) {
                    e.preventDefault();
                    f.focus();
                });
                list.appendChild(h('li', null, [a]));
            });
        }
    };

    // ------------------------------------------------------------------ 0.26.0 navigation

    widgets.menu = function (el) {
        var vertical = data(el, 'orient', 'horizontal') === 'vertical';
        var nav = h('nav', {cls: 'jrui-menu' + (vertical ? ' jrui-vertical' : ''), 'aria-label': 'Menu'});
        function ul(list, top) {
            var u = h('ul', {cls: top ? 'jrui-menu-top' : 'jrui-menu-sub', role: top ? 'menubar' : 'menu'});
            list.forEach(function (n) {
                var it = linkOf(n.line);
                var li = h('li', {role: 'none', cls: n.kids.length ? 'jrui-has-sub' : ''});
                var a = n.kids.length ? h('button', {type: 'button', cls: 'jrui-menu-link', role: 'menuitem', 'aria-haspopup': 'true',
                    'aria-expanded': 'false', text: it.label + (top && !vertical ? ' \u25be' : ' \u25b8')}) : linkButton(it, 'jrui-menu-link');
                a.setAttribute('role', 'menuitem');
                li.appendChild(a);
                if (it.href && location.pathname === it.href) {
                    a.classList.add('jrui-on');
                }
                if (n.kids.length) {
                    var sub = ul(n.kids, false);
                    li.appendChild(sub);
                    a.addEventListener('click', function (e) {
                        e.stopPropagation();
                        var open = !li.classList.contains('jrui-open');
                        Array.prototype.forEach.call(li.parentNode.children, function (x) {
                            x.classList.remove('jrui-open');
                        });
                        li.classList.toggle('jrui-open', open);
                        a.setAttribute('aria-expanded', String(open));
                    });
                }
                u.appendChild(li);
            });
            return u;
        }
        nav.appendChild(ul(indentTree(payload(el).lines), true));
        el.appendChild(nav);
        if (!inBuilder(el)) {
            document.addEventListener('click', function (e) {
                if (!nav.contains(e.target) && !vertical) {
                    nav.querySelectorAll('.jrui-open').forEach(function (x) { x.classList.remove('jrui-open'); });
                }
            });
        }
    };

    widgets.toolbar = function (el) {
        var bar = h('div', {cls: 'jrui-toolbar', role: 'toolbar'});
        var t = data(el, 'title', '');
        if (t) {
            bar.appendChild(h('strong', {cls: 'jrui-toolbar-title', text: t}));
        }
        payload(el).lines.forEach(function (l) {
            var s = l.trim();
            if (s === '|') {
                bar.appendChild(h('span', {cls: 'jrui-toolbar-sep', role: 'separator'}));
            } else if (s === '>>') {
                bar.appendChild(h('span', {cls: 'jrui-md-space'}));
            } else {
                bar.appendChild(linkButton(linkOf(s), 'jrui-btn'));
            }
        });
        el.appendChild(bar);
    };

    widgets.drawer = function (el) {
        var body = bodyOf(el);
        var trigger = h('button', {type: 'button', cls: 'jrui-btn', text: data(el, 'trigger', '\u2630 Menu')});
        el.insertBefore(trigger, el.firstChild);
        if (inBuilder(el)) {
            return;
        }
        var o = overlay('jrui-drawer jrui-side-' + data(el, 'side', 'left'), data(el, 'title', ''), body);
        o.box.style.width = (parseInt(data(el, 'width', '300'), 10) || 300) + 'px';
        el.appendChild(o.el);
        trigger.addEventListener('click', o.open);
    };

    widgets.multiview = function (el) {
        var body = bodyOf(el);
        var panes = Array.prototype.filter.call(body.children, function (k) { return k.classList.contains('jrui-pane'); });
        if (!panes.length) {
            panes = Array.prototype.slice.call(body.children);
        }
        var at = 0;
        var loop = data(el, 'loop', '0') === '1';
        var navKind = data(el, 'nav', 'dots');
        var hgt = parseInt(data(el, 'height', '0'), 10);
        if (hgt > 0) {
            body.style.minHeight = hgt + 'px';
        }
        var nav = h('div', {cls: 'jrui-mv-nav jrui-mv-' + navKind, role: 'tablist'});
        var prev = h('button', {type: 'button', cls: 'jrui-btn', text: '\u2039', 'aria-label': 'Previous'});
        var next = h('button', {type: 'button', cls: 'jrui-btn', text: '\u203a', 'aria-label': 'Next'});
        panes.forEach(function (pn, i) {
            var heading = pn.querySelector('h1,h2,h3,h4,h5,summary,.card-header,.jrui-w-title');
            var b = h('button', {type: 'button', role: 'tab', cls: 'jrui-mv-dot', 'aria-label': 'View ' + (i + 1),
                text: navKind === 'tabs' ? (heading ? heading.textContent.trim() : 'View ' + (i + 1)) : ''});
            b.addEventListener('click', function () { show(i); });
            nav.appendChild(b);
        });
        prev.addEventListener('click', function () { show(at - 1); });
        next.addEventListener('click', function () { show(at + 1); });
        var bar = h('div', {cls: 'jrui-mv-bar'}, navKind === 'arrows' ? [prev, nav, next] : [nav]);
        el.insertBefore(bar, navKind === 'tabs' ? el.firstChild : null);
        if (navKind !== 'tabs') {
            el.appendChild(bar);
        }
        function show(i) {
            if (loop) {
                i = (i + panes.length) % panes.length;
            }
            at = Math.max(0, Math.min(panes.length - 1, i));
            panes.forEach(function (pn, k) { pn.hidden = k !== at; });
            Array.prototype.forEach.call(nav.children, function (b, k) {
                b.classList.toggle('jrui-on', k === at);
                b.setAttribute('aria-selected', String(k === at));
            });
            prev.disabled = !loop && at === 0;
            next.disabled = !loop && at === panes.length - 1;
        }
        var x0 = null;
        body.addEventListener('pointerdown', function (e) { x0 = e.clientX; });
        body.addEventListener('pointerup', function (e) {
            if (x0 !== null && Math.abs(e.clientX - x0) > 60 && !e.target.closest('input,textarea,select')) {
                show(at + (e.clientX < x0 ? 1 : -1));
            }
            x0 = null;
        });
        show(0);
    };

    widgets.list = function (el) {
        var p = payload(el);
        var model = p.rows !== null;
        var cT = data(el, 'ctitle', 'name');
        var cS = data(el, 'csub', '');
        var pos = data(el, 'position', '');
        var items = model ? p.rows.map(function (r) {
            return {id: r.id, title: r[cT] === null || r[cT] === undefined ? '' : String(r[cT]), sub: cS && r[cS] !== null ? String(r[cS]) : '', url: r._url || ''};
        }) : p.lines.map(function (l, i) {
            var c = cells(l);
            return {id: 't' + i, title: c[0], sub: c[1] || '', url: c[2] || ''};
        });
        var term = '';
        var sortable = data(el, 'sortable', '0') === '1' && !inBuilder(el);
        var saves = sortable && model && pos && data(el, 'save', '');
        var ul = h('ul', {cls: 'jrui-list', role: 'list'});
        var hgt = parseInt(data(el, 'height', '0'), 10);
        if (hgt > 0) {
            ul.style.maxHeight = hgt + 'px';
            ul.style.overflow = 'auto';
        }
        el.appendChild(h('div', {cls: 'jrui-listbox'}, [titleOfWidget(el), data(el, 'search', '1') === '1' ? searchBox('Search', function (v) {
            term = v;
            draw();
        }) : null, ul]));
        var dragged = null;
        function draw() {
            ul.textContent = '';
            items.forEach(function (it) {
                if (term && (it.title + ' ' + it.sub).toLowerCase().indexOf(term) < 0) {
                    return;
                }
                var inner = [sortable && !term ? h('span', {cls: 'jrui-list-grip', 'aria-hidden': 'true', text: '\u2807'}) : null,
                    h('span', {cls: 'jrui-list-text'}, [h('span', {cls: 'jrui-list-title', text: it.title}),
                        it.sub ? h('span', {cls: 'jrui-muted', text: it.sub}) : null])];
                var li = h('li', {cls: 'jrui-list-item', draggable: sortable && !term ? 'true' : null},
                    it.url ? [h('a', {href: it.url, cls: 'jrui-list-link'}, inner)] : inner);
                if (sortable && !term) {
                    li.addEventListener('dragstart', function (e) {
                        dragged = it;
                        e.dataTransfer.effectAllowed = 'move';
                        e.dataTransfer.setData('text/plain', it.title);
                        li.classList.add('jrui-dragging');
                    });
                    li.addEventListener('dragend', function () { li.classList.remove('jrui-dragging'); });
                    li.addEventListener('dragover', function (e) {
                        e.preventDefault();
                    });
                    li.addEventListener('drop', function (e) {
                        e.preventDefault();
                        if (!dragged || dragged === it) {
                            return;
                        }
                        var from = items.indexOf(dragged);
                        items.splice(from, 1);
                        items.splice(items.indexOf(it) + (from <= items.indexOf(it) ? 1 : 0), 0, dragged);
                        draw();
                        if (saves) {
                            items.reduce(function (chain, x, i) {
                                return chain.then(function () {
                                    var v = {};
                                    v[pos] = i + 1;
                                    return saveTo(el, 'update', x.id, v);
                                });
                            }, Promise.resolve()).then(function () { toast('The order was saved.', 'success'); }, function () { /* told */ });
                        }
                    });
                }
                ul.appendChild(li);
            });
            if (!ul.children.length) {
                ul.appendChild(h('li', {cls: 'jrui-muted jrui-list-item', text: term ? 'No items match.' : 'No items.'}));
            }
        }
        draw();
    };

    widgets.treeview = function (el) {
        var p = payload(el);
        var model = p.rows !== null;
        var cT = data(el, 'ctitle', 'name');
        var tree = model ? rowTree(p.rows, data(el, 'parent', ''), function (r) {
            return {id: r.id, label: r[cT] === null || r[cT] === undefined ? '' : String(r[cT]), href: r._url || '', kids: []};
        }) : indentTree(p.lines).map(function fill(n) {
            var it = linkOf(n.line);
            n.label = it.label;
            n.href = it.href;
            n.id = it.label;
            n.kids = n.kids.map(fill);
            return n;
        });
        var checks = data(el, 'checks', '0') === '1';
        var name = data(el, 'name', '');
        var term = '';
        var open = {};
        var picked = {};
        var hiddenBox = h('div', {hidden: true});
        var root = h('ul', {cls: 'jrui-tree', role: 'tree'});
        el.appendChild(h('div', {cls: 'jrui-treeview'}, [titleOfWidget(el), data(el, 'search', '0') === '1' ? searchBox('Search', function (v) {
            term = v;
            draw();
        }) : null, root, hiddenBox]));
        var initial = data(el, 'value', '');
        initial.split(',').forEach(function (v) {
            if (v) {
                picked[v] = true;
            }
        });
        function all(n, fn) {
            fn(n);
            n.kids.forEach(function (k) { all(k, fn); });
        }
        function matches(n) {
            return !term || n.label.toLowerCase().indexOf(term) >= 0 || n.kids.some(matches);
        }
        function state(n) {
            if (!n.kids.length) {
                return picked[String(n.id)] ? 1 : 0;
            }
            var s = n.kids.map(state);
            return s.every(function (x) { return x === 1; }) ? 1 : s.some(function (x) { return x !== 0; }) ? 0.5 : 0;
        }
        function sync() {
            hiddenBox.textContent = '';
            if (!name) {
                return;
            }
            Object.keys(picked).forEach(function (k) {
                if (picked[k]) {
                    hiddenBox.appendChild(h('input', {type: 'hidden', name: name + '[]', value: k}));
                }
            });
        }
        function item(n) {
            var isOpen = !!term || !!open[String(n.id)];
            var li = h('li', {role: 'treeitem', 'aria-expanded': n.kids.length ? String(isOpen) : null});
            var row = h('div', {cls: 'jrui-tree-row'});
            var tog = h('span', {cls: 'jrui-tree-toggle', text: n.kids.length ? (isOpen ? '\u25be' : '\u25b8') : ''});
            tog.addEventListener('click', function () {
                open[String(n.id)] = !isOpen;
                draw();
            });
            row.appendChild(tog);
            if (checks) {
                var st = state(n);
                var cb = h('input', {type: 'checkbox', 'aria-label': n.label});
                cb.checked = st === 1;
                cb.indeterminate = st === 0.5;
                cb.addEventListener('change', function () {
                    all(n, function (x) {
                        if (!x.kids.length) {
                            picked[String(x.id)] = cb.checked;
                        }
                    });
                    sync();
                    draw();
                });
                row.appendChild(cb);
            }
            row.appendChild(n.href ? h('a', {href: n.href, text: n.label}) : h('span', {text: n.label, tabindex: '0'}));
            li.appendChild(row);
            if (n.kids.length && isOpen) {
                var sub = h('ul', {role: 'group'});
                n.kids.forEach(function (k) {
                    if (matches(k)) {
                        sub.appendChild(item(k));
                    }
                });
                li.appendChild(sub);
            }
            return li;
        }
        function draw() {
            root.textContent = '';
            tree.forEach(function (n) {
                if (matches(n)) {
                    root.appendChild(item(n));
                }
            });
        }
        sync();
        draw();
    };

    widgets.tileview = function (el) {
        var p = payload(el);
        var size = Math.max(60, parseInt(data(el, 'size', '160'), 10) || 160);
        var items = p.rows !== null ? p.rows.map(function (r) {
            return {title: r[data(el, 'ctitle', 'name')], img: r[data(el, 'cimage', 'photo')], url: r._url || ''};
        }) : p.lines.map(function (l) {
            var c = cells(l);
            return {title: c[0], img: c[1] || '', url: c[2] || ''};
        });
        var grid = h('div', {cls: 'jrui-tiles', style: 'grid-template-columns: repeat(auto-fill, minmax(' + size + 'px, 1fr))'});
        items.forEach(function (it, i) {
            var t = h(it.url ? 'a' : 'div', {cls: 'jrui-tile', href: it.url || null, style: 'height:' + size + 'px;'
                + (it.img ? 'background-image:url("' + picture(it.img).replace(/"/g, '%22') + '")' : 'background:' + color(i))},
                [h('span', {cls: 'jrui-tile-title', text: it.title === null || it.title === undefined ? '' : String(it.title)})]);
            grid.appendChild(t);
        });
        el.appendChild(grid);
    };

    widgets.gallery = function (el) {
        var p = payload(el);
        var items = p.rows !== null ? p.rows.map(function (r) {
            return {img: r[data(el, 'cimage', 'photo')], caption: data(el, 'ctitle', '') ? r[data(el, 'ctitle', '')] : ''};
        }) : p.lines.map(function (l) {
            var c = cells(l);
            return {img: c[0], caption: c[1] || ''};
        });
        var at = 0;
        var stage = h('div', {cls: 'jrui-gallery-stage', style: 'height:' + (parseInt(data(el, 'height', '320'), 10) || 320) + 'px'});
        var dots = h('div', {cls: 'jrui-mv-nav jrui-mv-dots'});
        var prev = h('button', {type: 'button', cls: 'jrui-gallery-arrow jrui-prev', 'aria-label': 'Previous picture', text: '\u2039'});
        var next = h('button', {type: 'button', cls: 'jrui-gallery-arrow jrui-next', 'aria-label': 'Next picture', text: '\u203a'});
        items.forEach(function (it, i) {
            stage.appendChild(h('figure', {cls: 'jrui-slide', hidden: i !== 0}, [it.img ? h('img', {src: picture(it.img), alt: it.caption || '', loading: 'lazy'})
                : h('div', {cls: 'jrui-slide-ph', style: 'background:' + color(i)}), it.caption ? h('figcaption', {text: String(it.caption)}) : null]));
            var d = h('button', {type: 'button', cls: 'jrui-mv-dot', 'aria-label': 'Picture ' + (i + 1)});
            d.addEventListener('click', function () { show(i); });
            dots.appendChild(d);
        });
        stage.appendChild(prev);
        stage.appendChild(next);
        prev.addEventListener('click', function () { show(at - 1); });
        next.addEventListener('click', function () { show(at + 1); });
        el.appendChild(h('div', {cls: 'jrui-gallery'}, [stage, dots]));
        function show(i) {
            if (!items.length) {
                return;
            }
            at = (i + items.length) % items.length;
            Array.prototype.forEach.call(stage.querySelectorAll('.jrui-slide'), function (s, k) { s.hidden = k !== at; });
            Array.prototype.forEach.call(dots.children, function (d, k) { d.classList.toggle('jrui-on', k === at); });
        }
        show(0);
        var every = parseInt(data(el, 'auto', '0'), 10);
        if (every > 0 && !inBuilder(el)) {
            setInterval(function () {
                if (!document.hidden && !el.matches(':hover')) {
                    show(at + 1);
                }
            }, every * 1000);
        }
    };

    // ------------------------------------------------------------------ 0.26.0 layout

    widgets.splitter = function (el) {
        var body = bodyOf(el);
        var vertical = data(el, 'orient', 'horizontal') === 'vertical';
        var panes = Array.prototype.filter.call(body.children, function (k) { return k.classList.contains('jrui-pane'); });
        var sizes = data(el, 'sizes', '').split(',').map(function (x) { return parseFloat(x); });
        body.classList.add('jrui-split', vertical ? 'jrui-split-v' : 'jrui-split-h');
        body.style.height = (parseInt(data(el, 'height', '320'), 10) || 320) + 'px';
        panes.forEach(function (pn, i) {
            pn.style.flexBasis = (sizes[i] > 0 ? sizes[i] : 100 / panes.length) + '%';
            if (i > 0) {
                var g = h('div', {cls: 'jrui-gutter', role: 'separator', tabindex: '0', 'aria-orientation': vertical ? 'horizontal' : 'vertical'});
                body.insertBefore(g, pn);
                gutter(g, panes[i - 1], pn);
            }
        });
        function gutter(g, a, b) {
            function setBy(delta) {
                var total = body.getBoundingClientRect()[vertical ? 'height' : 'width'];
                var pa = parseFloat(a.style.flexBasis);
                var pb = parseFloat(b.style.flexBasis);
                var d = delta / total * 100;
                if (pa + d < 10 || pb - d < 10) {
                    return;
                }
                a.style.flexBasis = (pa + d) + '%';
                b.style.flexBasis = (pb - d) + '%';
            }
            g.addEventListener('pointerdown', function (e) {
                e.preventDefault();
                var last = vertical ? e.clientY : e.clientX;
                g.setPointerCapture(e.pointerId);
                var mv = function (m) {
                    var now = vertical ? m.clientY : m.clientX;
                    setBy(now - last);
                    last = now;
                };
                var up = function () {
                    g.removeEventListener('pointermove', mv);
                    g.removeEventListener('pointerup', up);
                };
                g.addEventListener('pointermove', mv);
                g.addEventListener('pointerup', up);
            });
            g.addEventListener('keydown', function (e) {
                var step = body.getBoundingClientRect()[vertical ? 'height' : 'width'] / 20;
                if (e.key === (vertical ? 'ArrowUp' : 'ArrowLeft')) {
                    setBy(-step);
                } else if (e.key === (vertical ? 'ArrowDown' : 'ArrowRight')) {
                    setBy(step);
                }
            });
        }
    };

    widgets.scrollview = function (el) {
        var body = bodyOf(el);
        body.classList.add('jrui-scroll');
        body.style.maxHeight = (parseInt(data(el, 'height', '240'), 10) || 240) + 'px';
        body.setAttribute('tabindex', '0');
        if (data(el, 'shadow', '1') === '1') {
            var mark = function () {
                el.classList.toggle('jrui-top-shadow', body.scrollTop > 2);
                el.classList.toggle('jrui-bottom-shadow', body.scrollTop + body.clientHeight < body.scrollHeight - 2);
            };
            body.addEventListener('scroll', mark);
            setTimeout(mark, 0);
        }
    };

    widgets.resizable = function (el) {
        var body = bodyOf(el);
        body.classList.add('jrui-resize');
        body.style.resize = {both: 'both', vertical: 'vertical', horizontal: 'horizontal'}[data(el, 'handles', 'both')] || 'both';
        var w = parseInt(data(el, 'width', '0'), 10);
        if (w > 0) {
            body.style.width = w + 'px';
        }
        body.style.height = (parseInt(data(el, 'height', '200'), 10) || 200) + 'px';
    };

    // ------------------------------------------------------------------ 0.26.0 editors (fields)

    widgets.wysiwyg = function (area) {
        var ed = h('div', {cls: 'jrui-rich', contenteditable: 'true', role: 'textbox', 'aria-multiline': 'true', 'aria-label': labelOf(area) || 'Text'});
        ed.innerHTML = area.value;
        ed.style.minHeight = (parseInt(data(area, 'height', '180'), 10) || 180) + 'px';
        var bar = h('div', {cls: 'jrui-md-bar', role: 'toolbar'});
        [['bold', 'B', 'Bold'], ['italic', 'I', 'Italic'], ['underline', 'U', 'Underline'], ['h2', 'H2', 'Heading'], ['p', '\u00b6', 'Paragraph'],
            ['insertUnorderedList', '\u2022', 'List'], ['insertOrderedList', '1.', 'Numbered list'], ['link', 'Link', 'Link'],
            ['unlink', 'Unlink', 'Remove the link'], ['removeFormat', '\u2715', 'Plain text']].forEach(function (c) {
            var b = h('button', {type: 'button', cls: 'jrui-btn', text: c[1], title: c[2], 'aria-label': c[2]});
            b.addEventListener('mousedown', function (e) { e.preventDefault(); });
            b.addEventListener('click', function () {
                ed.focus();
                if (c[0] === 'h2' || c[0] === 'p') {
                    document.execCommand('formatBlock', false, c[0] === 'h2' ? 'H2' : 'P');
                } else if (c[0] === 'link') {
                    var u = window.prompt('Address of the link', 'https://');
                    if (u && /^(https?:|mailto:|\/|#)/i.test(u)) {
                        document.execCommand('createLink', false, u);
                    }
                } else {
                    document.execCommand(c[0], false, null);
                }
                sync();
            });
            bar.appendChild(b);
        });
        function sync() {
            area.value = ed.innerHTML === '<br>' ? '' : ed.innerHTML;
            fire(area);
        }
        ed.addEventListener('input', sync);
        ed.addEventListener('paste', function (e) {
            // pasted as plain text: no styles or scripts from other pages
            e.preventDefault();
            document.execCommand('insertText', false, (e.clipboardData || window.clipboardData).getData('text/plain'));
        });
        hide(area);
        var box = h('div', {cls: 'jrui-md jrui-wysiwyg'}, [bar, ed]);
        after(area, box);
        invalidGoesTo(area, box, ed);
    };

    widgets.daterange = function (input) {
        var parts = (input.value || '').split(/\s+-\s+|\s+to\s+/);
        var a = h('input', {type: 'date', cls: 'jrui-input', value: parts[0] || '', 'aria-label': (labelOf(input) || 'Dates') + ': from'});
        var b = h('input', {type: 'date', cls: 'jrui-input', value: parts[1] || '', 'aria-label': (labelOf(input) || 'Dates') + ': to'});
        function sync() {
            if (a.value && b.value && b.value < a.value) {
                b.value = a.value;
            }
            b.min = a.value || '';
            input.value = a.value || b.value ? (a.value + ' - ' + b.value) : '';
            fire(input);
        }
        a.addEventListener('change', sync);
        b.addEventListener('change', sync);
        hide(input);
        var box = h('div', {cls: 'jrui-daterange'}, [a, h('span', {text: '\u2013'}), b]);
        after(input, box);
        invalidGoesTo(input, box, a);
    };

    widgets.range = function (input) {
        var min = num(data(input, 'min', '0'), 0);
        var max = num(data(input, 'max', '100'), 100);
        var step = num(data(input, 'step', '1'), 1);
        var v = (input.value || '').split(',');
        var lo = h('input', {type: 'range', min: min, max: max, step: step, value: num(v[0], min), 'aria-label': (labelOf(input) || 'Range') + ': low'});
        var hi = h('input', {type: 'range', min: min, max: max, step: step, value: num(v[1], max), 'aria-label': (labelOf(input) || 'Range') + ': high'});
        var out = h('output', {cls: 'jrui-range-val'});
        var fill = h('span', {cls: 'jrui-range-fill'});
        function sync(e) {
            var a = parseFloat(lo.value);
            var b = parseFloat(hi.value);
            if (a > b) {
                if (e && e.target === lo) {
                    hi.value = a;
                    b = a;
                } else {
                    lo.value = b;
                    a = b;
                }
            }
            out.textContent = a + ' \u2013 ' + b;
            fill.style.left = ((a - min) / (max - min) * 100) + '%';
            fill.style.width = ((b - a) / (max - min) * 100) + '%';
            input.value = a + ',' + b;
            if (e) {
                fire(input);
            }
        }
        lo.addEventListener('input', sync);
        hi.addEventListener('input', sync);
        hide(input);
        after(input, h('div', {cls: 'jrui-range2'}, [h('div', {cls: 'jrui-range-track'}, [fill, lo, hi]), out]));
        sync();
    };

    widgets.autocomplete = function (input) {
        var words = data(input, 'list', '').split(/\n/).map(function (x) { return x.trim(); }).filter(Boolean);
        var list = h('ul', {cls: 'jrui-suggest', role: 'listbox', hidden: true, id: 'jrui-ac-' + (++tipCount)});
        input.setAttribute('autocomplete', 'off');
        input.setAttribute('role', 'combobox');
        input.setAttribute('aria-autocomplete', 'list');
        input.setAttribute('aria-controls', list.id);
        input.setAttribute('aria-expanded', 'false');
        var at = -1;
        var wrap = h('div', {cls: 'jrui-suggest-wrap'});
        input.parentNode.insertBefore(wrap, input);
        wrap.appendChild(input);
        wrap.appendChild(list);
        function show() {
            var t = input.value.trim().toLowerCase();
            list.textContent = '';
            at = -1;
            var hits = words.filter(function (w) { return !t || w.toLowerCase().indexOf(t) >= 0; }).slice(0, 8);
            hits.forEach(function (w) {
                var li = h('li', {role: 'option', text: w});
                li.addEventListener('mousedown', function (e) {
                    e.preventDefault();
                    choose(w);
                });
                list.appendChild(li);
            });
            list.hidden = !hits.length || hits.length === 1 && hits[0].toLowerCase() === t;
            input.setAttribute('aria-expanded', String(!list.hidden));
        }
        function choose(w) {
            input.value = w;
            list.hidden = true;
            input.setAttribute('aria-expanded', 'false');
            fire(input);
        }
        input.addEventListener('input', show);
        input.addEventListener('focus', show);
        input.addEventListener('blur', function () {
            list.hidden = true;
            input.setAttribute('aria-expanded', 'false');
        });
        input.addEventListener('keydown', function (e) {
            var items = list.children;
            if (list.hidden || !items.length) {
                return;
            }
            if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
                e.preventDefault();
                at = (at + (e.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length;
                Array.prototype.forEach.call(items, function (li, k) { li.classList.toggle('jrui-on', k === at); });
            } else if (e.key === 'Enter' && at >= 0) {
                e.preventDefault();
                choose(items[at].textContent);
            } else if (e.key === 'Escape') {
                list.hidden = true;
            }
        });
    };

    widgets.speech = function (input) {
        var Rec = window.SpeechRecognition || window.webkitSpeechRecognition;
        var mic = h('button', {type: 'button', cls: 'jrui-btn jrui-mic', text: '\ud83c\udfa4', title: Rec ? 'Speak' : 'This browser cannot listen',
            'aria-label': 'Speak into ' + (labelOf(input) || 'the field'), 'aria-pressed': 'false'});
        var wrap = h('div', {cls: 'jrui-speech'});
        input.parentNode.insertBefore(wrap, input);
        wrap.appendChild(input);
        wrap.appendChild(mic);
        if (!Rec) {
            mic.disabled = true;
            return;
        }
        var rec = null;
        mic.addEventListener('click', function () {
            if (rec) {
                rec.stop();
                return;
            }
            rec = new Rec();
            rec.lang = data(input, 'lang', '') || document.documentElement.lang || navigator.language;
            rec.interimResults = false;
            rec.onresult = function (e) {
                var t = Array.prototype.map.call(e.results, function (r) { return r[0].transcript; }).join(' ').trim();
                input.value = (input.value ? input.value.replace(/\s+$/, '') + ' ' : '') + t;
                fire(input);
            };
            rec.onerror = function (e) {
                toast(e.error === 'not-allowed' ? 'The browser did not allow the microphone.' : 'It could not listen (' + e.error + ').', 'warning');
            };
            rec.onend = function () {
                rec = null;
                mic.classList.remove('jrui-on');
                mic.setAttribute('aria-pressed', 'false');
            };
            mic.classList.add('jrui-on');
            mic.setAttribute('aria-pressed', 'true');
            rec.start();
        });
    };

    widgets.dropdownbox = function (select) {
        var many = select.multiple;
        var head = h('button', {type: 'button', cls: 'jrui-input jrui-ddbox-head', 'aria-haspopup': 'listbox', 'aria-expanded': 'false'});
        var find = h('input', {type: 'search', cls: 'jrui-input', placeholder: 'Search', 'aria-label': 'Search the options'});
        var list = h('div', {cls: 'jrui-ddbox-list', role: 'listbox', 'aria-multiselectable': String(many)});
        var pop = h('div', {cls: 'jrui-ddbox-pop', hidden: true}, [find, list]);
        var wrap = h('div', {cls: 'jrui-ddbox'}, [head, pop]);
        hide(select);
        after(select, wrap);
        function label() {
            var on = Array.prototype.filter.call(select.options, function (o) { return o.selected && o.value !== ''; });
            head.textContent = on.length ? on.map(function (o) { return o.textContent; }).join(', ') : (select.getAttribute('placeholder') || 'Choose...');
        }
        function draw() {
            var t = find.value.trim().toLowerCase();
            list.textContent = '';
            Array.prototype.forEach.call(select.options, function (o) {
                if (o.value === '' || t && o.textContent.toLowerCase().indexOf(t) < 0) {
                    return;
                }
                var box = h('input', {type: many ? 'checkbox' : 'radio', name: 'jrui-dd-' + (select.name || ''), tabindex: '-1'});
                box.checked = o.selected;
                var row = h('label', {cls: 'jrui-ddbox-opt', role: 'option', 'aria-selected': String(o.selected)}, [box, document.createTextNode(' ' + o.textContent)]);
                box.addEventListener('change', function () {
                    if (!many) {
                        Array.prototype.forEach.call(select.options, function (x) { x.selected = false; });
                    }
                    o.selected = box.checked;
                    fire(select);
                    label();
                    if (!many) {
                        close();
                    }
                });
                list.appendChild(row);
            });
        }
        function close() {
            pop.hidden = true;
            head.setAttribute('aria-expanded', 'false');
        }
        head.addEventListener('click', function () {
            pop.hidden = !pop.hidden;
            head.setAttribute('aria-expanded', String(!pop.hidden));
            if (!pop.hidden) {
                draw();
                find.focus();
            }
        });
        find.addEventListener('input', draw);
        wrap.addEventListener('keydown', function (e) {
            if (e.key === 'Escape') {
                close();
                head.focus();
            }
        });
        document.addEventListener('click', function (e) {
            if (!wrap.contains(e.target)) {
                close();
            }
        });
        select.addEventListener('change', label);
        label();
        invalidGoesTo(select, head, head);
    };

    // ------------------------------------------------------------------ 0.24.0 filter builder (data grid)

    var FILTER_OPS = [['=', 'is'], ['!=', 'is not'], ['contains', 'contains'], ['notcontains', 'does not contain'], ['starts', 'starts with'],
        ['ends', 'ends with'], ['<', 'less than'], ['<=', 'at most'], ['>', 'more than'], ['>=', 'at least'], ['empty', 'is empty'],
        ['notempty', 'is not empty']];

    /** Conditions joined by and / or, in groups: {op, rules: [{c, o, v} or a group]}; apply(filter or null). */
    function filterBuilder(box, fields, apply) {
        var root = {op: 'and', rules: []};
        function group(g, depth) {
            var el = h('div', {cls: 'jrui-fb-group'});
            var op = h('select', {cls: 'jrui-input jrui-fb-op', 'aria-label': 'Join the conditions with'}, [h('option', {value: 'and', text: 'All of these (and)'}),
                h('option', {value: 'or', text: 'Any of these (or)'})]);
            op.value = g.op;
            op.addEventListener('change', function () { g.op = op.value; });
            var head = h('div', {cls: 'jrui-fb-head'}, [op]);
            var addRule = h('button', {type: 'button', cls: 'jrui-btn', text: '+ Condition'});
            addRule.addEventListener('click', function () {
                g.rules.push({c: fields[0][0], o: 'contains', v: ''});
                draw();
            });
            head.appendChild(addRule);
            if (depth < 2) {
                var addGroup = h('button', {type: 'button', cls: 'jrui-btn', text: '+ Group'});
                addGroup.addEventListener('click', function () {
                    g.rules.push({op: g.op === 'and' ? 'or' : 'and', rules: [{c: fields[0][0], o: 'contains', v: ''}]});
                    draw();
                });
                head.appendChild(addGroup);
            }
            el.appendChild(head);
            g.rules.forEach(function (r, i) {
                var del = h('button', {type: 'button', cls: 'jrui-btn', text: '\u00d7', 'aria-label': 'Remove'});
                del.addEventListener('click', function () {
                    g.rules.splice(i, 1);
                    draw();
                });
                if (r.rules) {
                    var sub = group(r, depth + 1);
                    sub.insertBefore(del, sub.firstChild);
                    el.appendChild(sub);
                    return;
                }
                var col = h('select', {cls: 'jrui-input', 'aria-label': 'Column'}, fields.map(function (f) { return h('option', {value: f[0], text: f[1]}); }));
                col.value = r.c;
                col.addEventListener('change', function () { r.c = col.value; });
                var o = h('select', {cls: 'jrui-input', 'aria-label': 'Condition'}, FILTER_OPS.map(function (x) { return h('option', {value: x[0], text: x[1]}); }));
                o.value = r.o;
                var v = h('input', {cls: 'jrui-input', value: r.v, 'aria-label': 'Value', hidden: r.o === 'empty' || r.o === 'notempty'});
                o.addEventListener('change', function () {
                    r.o = o.value;
                    v.hidden = r.o === 'empty' || r.o === 'notempty';
                });
                v.addEventListener('input', function () { r.v = v.value; });
                v.addEventListener('keydown', function (e) {
                    if (e.key === 'Enter') {
                        e.preventDefault();
                        go();
                    }
                });
                el.appendChild(h('div', {cls: 'jrui-fb-rule'}, [col, o, v, del]));
            });
            return el;
        }
        var holder = h('div');
        var applyBtn = h('button', {type: 'button', cls: 'jrui-btn jrui-btn-solid', text: 'Apply'});
        var clearBtn = h('button', {type: 'button', cls: 'jrui-btn', text: 'Clear'});
        function go() {
            apply(root.rules.length ? JSON.parse(JSON.stringify(root)) : null);
        }
        applyBtn.addEventListener('click', go);
        clearBtn.addEventListener('click', function () {
            root.rules = [];
            draw();
            apply(null);
        });
        function draw() {
            holder.textContent = '';
            holder.appendChild(group(root, 0));
        }
        box.appendChild(holder);
        box.appendChild(h('div', {cls: 'jrui-fb-actions'}, [applyBtn, clearBtn]));
        root.rules.push({c: fields[0][0], o: 'contains', v: ''});
        draw();
    }

    // ------------------------------------------------------------------ start

    // ------------------------------------------------------------------ 0.29.0 maps

    /**
     * The map tiles: OpenStreetMap's (free for light use: a busy site should use its own tile server or a tile
     * provider), OpenTopoMap's, or an address with {z}, {x} and {y} (and {s} for a, b, c) from the page.
     */
    var MAP_TILES = {
        osm: {url: 'https://tile.openstreetmap.org/{z}/{x}/{y}.png', max: 19,
            attr: '\u00a9 <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a> contributors'},
        topo: {url: 'https://{s}.tile.opentopomap.org/{z}/{x}/{y}.png', max: 17,
            attr: '\u00a9 <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a> contributors, SRTM '
                + '| \u00a9 <a href="https://opentopomap.org" target="_blank" rel="noopener">OpenTopoMap</a> (CC-BY-SA)'}
    };
    var TILE = 256;

    function tileSource(kind, url, attribution) {
        if (kind === 'custom' && /^(https?:)?\/\/[^\s"'<>]+$|^\/[^\s"'<>]*$/.test(url || '') && /\{z\}/.test(url)
                && /\{x\}/.test(url) && /\{y\}/.test(url)) {
            return {url: url, max: 19, text: attribution || ''};
        }
        return MAP_TILES[kind] || MAP_TILES.osm;
    }

    /** "18.46, -66.10" as {lat, lng}, or null. */
    function latLng(s) {
        var m = /^\s*(-?\d+(?:\.\d+)?)\s*[,;\s]\s*(-?\d+(?:\.\d+)?)\s*$/.exec(String(s === null || s === undefined ? '' : s));
        if (!m) {
            return null;
        }
        var lat = parseFloat(m[1]);
        var lng = parseFloat(m[2]);
        return Math.abs(lat) <= 90 && Math.abs(lng) <= 180 ? {lat: lat, lng: lng} : null;
    }

    function fixed6(v) {
        return String(Math.round(v * 1e6) / 1e6);
    }

    /** Web Mercator: a place as pixels of the whole world at zoom z, and back. */
    function project(lat, lng, z) {
        var size = TILE * Math.pow(2, z);
        var s = Math.min(0.9999, Math.max(-0.9999, Math.sin(lat * Math.PI / 180)));
        return {x: (lng + 180) / 360 * size, y: (0.5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI)) * size};
    }

    function unproject(x, y, z) {
        var size = TILE * Math.pow(2, z);
        var lng = x / size * 360 - 180;
        var n = Math.PI - 2 * Math.PI * y / size;
        var lat = 180 / Math.PI * Math.atan(0.5 * (Math.exp(n) - Math.exp(-n)));
        lng = ((lng + 180) % 360 + 360) % 360 - 180;
        return {lat: lat, lng: lng};
    }

    function pinSvg(color) {
        return '<svg viewBox="0 0 24 34" width="26" height="36" aria-hidden="true"><path d="M12 33C12 33 2 19.5 2 12a10 10 0 0 1 20 0'
            + 'c0 7.5-10 21-10 21z" fill="' + color + '" stroke="rgba(0,0,0,.35)" stroke-width="1"/><circle cx="12" cy="12" r="4" '
            + 'fill="#fff"/></svg>';
    }

    function cssColor(v, def) {
        v = String(v === null || v === undefined ? '' : v).trim();
        return /^#[0-9a-f]{3,8}$/i.test(v) || /^[a-z]{3,20}$/i.test(v) ? v : def;
    }

    /**
     * A map in a box: tiles that pan (drag, arrows) and zoom (wheel, double click, pinch, + and -), markers with a popup,
     * markers close together in one circle (cluster), a line through the markers. Returns what the widgets use.
     * opts: height, tiles, tileUrl, attribution, wheel, cluster, line, still (no moving: the builder's canvas), onClick(ll),
     * onMove(marker, ll) (a marker was dragged), drag (markers can be dragged).
     */
    function mapView(holder, opts) {
        opts = opts || {};
        var src = tileSource(opts.tiles, opts.tileUrl, opts.attribution);
        var maxZ = src.max || 19;
        var box = h('div', {cls: 'jrui-map', tabindex: opts.still ? null : '0', role: 'application',
            'aria-label': opts.label || 'Map', style: 'height:' + (opts.height || 400) + 'px'});
        var tiles = h('div', {cls: 'jrui-map-tiles'});
        var svgNS = 'http://www.w3.org/2000/svg';
        var lineSvg = document.createElementNS(svgNS, 'svg');
        lineSvg.setAttribute('class', 'jrui-map-line');
        var poly = document.createElementNS(svgNS, 'polyline');
        lineSvg.appendChild(poly);
        var pins = h('div', {cls: 'jrui-map-pins'});
        var pop = h('div', {cls: 'jrui-map-popup', hidden: true});
        var attr = h('div', {cls: 'jrui-map-attr'});
        if (src.attr) {
            attr.innerHTML = src.attr;
        } else {
            attr.textContent = src.text || '';
        }
        var zin = h('button', {type: 'button', cls: 'jrui-map-btn', 'aria-label': 'Zoom in', title: 'Zoom in', text: '+'});
        var zout = h('button', {type: 'button', cls: 'jrui-map-btn', 'aria-label': 'Zoom out', title: 'Zoom out', text: '\u2212'});
        var fitB = h('button', {type: 'button', cls: 'jrui-map-btn', 'aria-label': 'Show all', title: 'Show all', text: '\u2922'});
        var full = h('button', {type: 'button', cls: 'jrui-map-btn', 'aria-label': 'Full screen', title: 'Full screen', text: '\u26f6'});
        var ctl = h('div', {cls: 'jrui-map-ctl'}, [zin, zout, fitB, box.requestFullscreen ? full : null]);
        box.appendChild(tiles);
        box.appendChild(lineSvg);
        box.appendChild(pins);
        box.appendChild(pop);
        box.appendChild(ctl);
        box.appendChild(attr);
        holder.appendChild(box);

        var z = 2;
        var cx = TILE * 2;
        var cy = TILE * 2;
        var markers = [];
        var cache = {};
        var openOne = null;
        var api;

        function size() {
            return {w: box.clientWidth || 600, h: box.clientHeight || 400};
        }

        function world() {
            return TILE * Math.pow(2, z);
        }

        function clampY() {
            var s = size();
            var wsz = world();
            cy = wsz <= s.h ? wsz / 2 : Math.max(s.h / 2, Math.min(wsz - s.h / 2, cy));
            cx = ((cx % wsz) + wsz) % wsz;
        }

        function tileUrl(x, y) {
            var n = Math.pow(2, z);
            var tx = ((x % n) + n) % n;
            return src.url.replace('{s}', 'abc'.charAt(Math.abs(tx + y) % 3)).replace('{z}', z).replace('{x}', tx).replace('{y}', y);
        }

        /** A place's spot in the box (the world copy closest to the middle). */
        function spot(lat, lng) {
            var p = project(lat, lng, z);
            var wsz = world();
            var s = size();
            var dx = p.x - cx;
            dx -= Math.round(dx / wsz) * wsz;
            return {x: s.w / 2 + dx, y: s.h / 2 + p.y - cy};
        }

        function placeAt(px, py) {
            var s = size();
            return unproject(cx + px - s.w / 2, cy + py - s.h / 2, z);
        }

        function drawTiles() {
            var s = size();
            var left = cx - s.w / 2;
            var top = cy - s.h / 2;
            var n = Math.pow(2, z);
            var keep = {};
            for (var ty = Math.floor(top / TILE); ty <= Math.floor((top + s.h) / TILE); ty++) {
                if (ty < 0 || ty >= n) {
                    continue;
                }
                for (var tx = Math.floor(left / TILE); tx <= Math.floor((left + s.w) / TILE); tx++) {
                    var key = z + '/' + tx + '/' + ty;
                    var img = cache[key];
                    if (!img) {
                        img = h('img', {cls: 'jrui-map-tile', alt: '', draggable: 'false', src: tileUrl(tx, ty)});
                        img.addEventListener('error', function () { this.style.visibility = 'hidden'; });
                        cache[key] = img;
                        tiles.appendChild(img);
                    }
                    img.style.transform = 'translate(' + Math.round(tx * TILE - left) + 'px,' + Math.round(ty * TILE - top) + 'px)';
                    keep[key] = true;
                }
            }
            Object.keys(cache).forEach(function (k) {
                if (!keep[k]) {
                    if (cache[k].parentNode) {
                        cache[k].parentNode.removeChild(cache[k]);
                    }
                    delete cache[k];
                }
            });
        }

        function groups() {
            var shown = markers.filter(function (m) { return !m.hidden; });
            if (!opts.cluster || shown.length < 2) {
                return shown.map(function (m) { return [m]; });
            }
            var cells = {};
            var out = [];
            shown.forEach(function (m) {
                var p = project(m.lat, m.lng, z);
                var key = Math.floor(p.x / 56) + ':' + Math.floor(p.y / 56);
                if (!cells[key]) {
                    cells[key] = [];
                    out.push(cells[key]);
                }
                cells[key].push(m);
            });
            return out;
        }

        function drawPins() {
            pins.textContent = '';
            var s = size();
            groups().forEach(function (g) {
                if (g.length > 1 && z < maxZ) {
                    var lat = 0;
                    var lng = 0;
                    g.forEach(function (m) {
                        lat += m.lat;
                        lng += m.lng;
                    });
                    var at = spot(lat / g.length, lng / g.length);
                    if (at.x < -40 || at.y < -40 || at.x > s.w + 40 || at.y > s.h + 40) {
                        return;
                    }
                    var c = h('button', {type: 'button', cls: 'jrui-map-cluster' + (g.length >= 10 ? ' jrui-big' : ''),
                        'aria-label': g.length + ' places', title: g.length + ' places', text: String(g.length),
                        style: 'left:' + Math.round(at.x) + 'px;top:' + Math.round(at.y) + 'px'});
                    c.addEventListener('click', function (e) {
                        e.stopPropagation();
                        api.fit(g, true);
                    });
                    pins.appendChild(c);
                    return;
                }
                g.forEach(function (m) {
                    var p = spot(m.lat, m.lng);
                    if (p.x < -40 || p.y < -10 || p.x > s.w + 40 || p.y > s.h + 60) {
                        return;
                    }
                    var b = h('button', {type: 'button', cls: 'jrui-map-pin' + (m === openOne ? ' jrui-on' : ''),
                        'aria-label': m.title || 'Place', title: m.title || '',
                        style: 'left:' + Math.round(p.x) + 'px;top:' + Math.round(p.y) + 'px'});
                    b.innerHTML = pinSvg(m.color || 'var(--jrui-accent)');
                    b.addEventListener('click', function (e) {
                        e.stopPropagation();
                        if (b.__moved) {
                            return;
                        }
                        api.open(m);
                    });
                    if (opts.drag && !opts.still) {
                        dragPin(b, m);
                    }
                    pins.appendChild(b);
                });
            });
            if (opts.line) {
                var pts = markers.filter(function (m) { return !m.hidden; }).map(function (m) {
                    var q = spot(m.lat, m.lng);
                    return Math.round(q.x) + ',' + Math.round(q.y);
                });
                poly.setAttribute('points', pts.join(' '));
            }
            drawPopup();
        }

        function drawPopup() {
            if (!openOne) {
                pop.hidden = true;
                return;
            }
            var p = spot(openOne.lat, openOne.lng);
            pop.hidden = false;
            pop.style.left = Math.round(p.x) + 'px';
            pop.style.top = Math.round(p.y - 40) + 'px';
        }

        function draw() {
            clampY();
            drawTiles();
            drawPins();
            zin.disabled = z >= maxZ;
            zout.disabled = z <= 1;
        }

        function zoomAt(nz, px, py) {
            nz = Math.max(1, Math.min(maxZ, nz));
            if (nz === z) {
                return;
            }
            var s = size();
            if (px === undefined) {
                px = s.w / 2;
                py = s.h / 2;
            }
            var ll = placeAt(px, py);
            z = nz;
            var p = project(ll.lat, ll.lng, z);
            cx = p.x - (px - s.w / 2);
            cy = p.y - (py - s.h / 2);
            draw();
        }

        function local(e) {
            var r = box.getBoundingClientRect();
            return {x: e.clientX - r.left, y: e.clientY - r.top};
        }

        function dragPin(b, m) {
            b.addEventListener('pointerdown', function (e) {
                e.stopPropagation();
                if (e.button !== 0) {
                    return;
                }
                var start = local(e);
                var moved = false;
                b.__moved = false;
                b.setPointerCapture(e.pointerId);
                function mv(ev) {
                    var q = local(ev);
                    if (!moved && Math.abs(q.x - start.x) + Math.abs(q.y - start.y) < 4) {
                        return;
                    }
                    moved = true;
                    b.__moved = true;
                    b.classList.add('jrui-dragging');
                    b.style.left = q.x + 'px';
                    b.style.top = q.y + 'px';
                }
                function up(ev) {
                    b.removeEventListener('pointermove', mv);
                    b.removeEventListener('pointerup', up);
                    b.removeEventListener('pointercancel', up);
                    if (!moved) {
                        return;
                    }
                    var q = local(ev);
                    var ll = placeAt(q.x, q.y);
                    var before = {lat: m.lat, lng: m.lng};
                    m.lat = ll.lat;
                    m.lng = ll.lng;
                    draw();
                    if (opts.onMove) {
                        opts.onMove(m, ll, before);
                    }
                    setTimeout(function () { b.__moved = false; }, 0);
                }
                b.addEventListener('pointermove', mv);
                b.addEventListener('pointerup', up);
                b.addEventListener('pointercancel', up);
            });
        }

        if (!opts.still) {
            var down = {};
            var pan = null;
            var pinch = null;
            box.addEventListener('pointerdown', function (e) {
                if (e.target.closest('.jrui-map-ctl, .jrui-map-popup, .jrui-map-attr, .jrui-map-pin, .jrui-map-cluster')) {
                    return;
                }
                down[e.pointerId] = local(e);
                box.setPointerCapture(e.pointerId);
                var ids = Object.keys(down);
                if (ids.length === 1) {
                    pan = {x: down[ids[0]].x, y: down[ids[0]].y, cx: cx, cy: cy, moved: false};
                } else if (ids.length === 2) {
                    var a = down[ids[0]];
                    var b = down[ids[1]];
                    pinch = {d: Math.hypot(a.x - b.x, a.y - b.y) || 1};
                    pan = null;
                }
            });
            box.addEventListener('pointermove', function (e) {
                if (!down[e.pointerId]) {
                    return;
                }
                down[e.pointerId] = local(e);
                var ids = Object.keys(down);
                if (pinch && ids.length === 2) {
                    var a = down[ids[0]];
                    var b = down[ids[1]];
                    var d = Math.hypot(a.x - b.x, a.y - b.y);
                    if (d / pinch.d > 1.6 || d / pinch.d < 0.62) {
                        zoomAt(z + (d > pinch.d ? 1 : -1), (a.x + b.x) / 2, (a.y + b.y) / 2);
                        pinch.d = d;
                    }
                } else if (pan) {
                    var q = down[e.pointerId];
                    if (Math.abs(q.x - pan.x) + Math.abs(q.y - pan.y) > 3) {
                        pan.moved = true;
                        box.classList.add('jrui-panning');
                    }
                    cx = pan.cx - (q.x - pan.x);
                    cy = pan.cy - (q.y - pan.y);
                    draw();
                }
            });
            function lift(e) {
                if (!down[e.pointerId]) {
                    return;
                }
                var q = down[e.pointerId];
                delete down[e.pointerId];
                box.classList.remove('jrui-panning');
                if (pan && !pan.moved && e.type === 'pointerup') {
                    if (opts.onClick) {
                        opts.onClick(placeAt(q.x, q.y));
                    } else if (openOne) {
                        api.close();
                    }
                }
                if (!Object.keys(down).length) {
                    pan = null;
                    pinch = null;
                }
            }
            box.addEventListener('pointerup', lift);
            box.addEventListener('pointercancel', lift);
            box.addEventListener('dblclick', function (e) {
                if (e.target.closest('.jrui-map-ctl, .jrui-map-popup')) {
                    return;
                }
                e.preventDefault();
                var q = local(e);
                zoomAt(z + 1, q.x, q.y);
            });
            if (opts.wheel !== false) {
                var acc = 0;
                var last = 0;
                box.addEventListener('wheel', function (e) {
                    e.preventDefault();
                    acc += e.deltaY * (e.deltaMode === 1 ? 33 : 1);
                    var now = Date.now();
                    if (Math.abs(acc) >= 50 && now - last > 220) {
                        var q = local(e);
                        zoomAt(z + (acc < 0 ? 1 : -1), q.x, q.y);
                        acc = 0;
                        last = now;
                    }
                }, {passive: false});
            }
            box.addEventListener('keydown', function (e) {
                var k = e.key;
                if (e.target !== box) {
                    return;
                }
                if (k === '+' || k === '=') {
                    zoomAt(z + 1);
                } else if (k === '-' || k === '_') {
                    zoomAt(z - 1);
                } else if (/^Arrow/.test(k)) {
                    cx += k === 'ArrowLeft' ? -80 : k === 'ArrowRight' ? 80 : 0;
                    cy += k === 'ArrowUp' ? -80 : k === 'ArrowDown' ? 80 : 0;
                    draw();
                } else if (k === 'Escape' && openOne) {
                    api.close();
                } else {
                    return;
                }
                e.preventDefault();
            });
            zin.addEventListener('click', function () { zoomAt(z + 1); });
            zout.addEventListener('click', function () { zoomAt(z - 1); });
            fitB.addEventListener('click', function () { api.fit(); });
            full.addEventListener('click', function () {
                if (document.fullscreenElement === box) {
                    document.exitFullscreen();
                } else {
                    box.requestFullscreen().catch(function () { /* not allowed */ });
                }
            });
            if (window.ResizeObserver) {
                new ResizeObserver(function () { draw(); }).observe(box);
            } else {
                window.addEventListener('resize', draw);
            }
        } else {
            ctl.hidden = true;
        }

        api = {
            box: box,
            setView: function (lat, lng, zoom) {
                z = Math.max(1, Math.min(maxZ, Math.round(zoom === undefined ? z : zoom)));
                var p = project(lat, lng, z);
                cx = p.x;
                cy = p.y;
                draw();
            },
            /** Shows these markers (all of them when none are given). */
            fit: function (list, closer) {
                list = (list || markers).filter(function (m) { return !m.hidden; });
                if (!list.length) {
                    return false;
                }
                if (list.length === 1) {
                    api.setView(list[0].lat, list[0].lng, Math.max(z, opts.oneZoom || 14));
                    return true;
                }
                var s = size();
                var best = 1;
                for (var zz = maxZ; zz >= 1; zz--) {
                    var xs = [];
                    var ys = [];
                    list.forEach(function (m) {
                        var p = project(m.lat, m.lng, zz);
                        xs.push(p.x);
                        ys.push(p.y);
                    });
                    if (Math.max.apply(null, xs) - Math.min.apply(null, xs) <= s.w - 70
                            && Math.max.apply(null, ys) - Math.min.apply(null, ys) <= s.h - 90) {
                        best = zz;
                        break;
                    }
                }
                var la = 0;
                var lo = 0;
                var minLat = 90;
                var maxLat = -90;
                list.forEach(function (m) {
                    minLat = Math.min(minLat, m.lat);
                    maxLat = Math.max(maxLat, m.lat);
                    lo += m.lng;
                });
                la = (minLat + maxLat) / 2;
                var lngs = list.map(function (m) { return m.lng; });
                var mid = (Math.min.apply(null, lngs) + Math.max.apply(null, lngs)) / 2;
                api.setView(la, isNaN(mid) ? lo / list.length : mid, closer ? Math.max(best, z + 1) : best);
                // the pins point up: give the top ones room
                cy -= 12;
                draw();
                return true;
            },
            setMarkers: function (list) {
                markers = list;
                if (openOne && markers.indexOf(openOne) < 0) {
                    openOne = null;
                }
                draw();
            },
            markers: function () {
                return markers;
            },
            open: function (m) {
                openOne = m;
                pop.textContent = '';
                var close = h('button', {type: 'button', cls: 'jrui-map-x', 'aria-label': 'Close', text: '\u00d7'});
                close.addEventListener('click', function (e) {
                    e.stopPropagation();
                    api.close();
                });
                pop.appendChild(close);
                if (m.title) {
                    pop.appendChild(h('strong', {text: m.title}));
                }
                if (m.text) {
                    pop.appendChild(h('div', {cls: 'jrui-map-text', text: m.text}));
                }
                if (m.url) {
                    pop.appendChild(h('a', {href: m.url, cls: 'jrui-map-link', text: 'Open'}));
                }
                if (!m.title && !m.text && !m.url) {
                    pop.appendChild(h('span', {cls: 'jrui-muted', text: fixed6(m.lat) + ', ' + fixed6(m.lng)}));
                }
                // only as much moving as the popup needs to be seen
                pop.hidden = false;
                var p = spot(m.lat, m.lng);
                var s = size();
                var room = Math.min((pop.offsetHeight || 80) + 50, s.h - 20);
                var half = Math.min((pop.offsetWidth || 180) / 2 + 10, s.w / 2);
                cx += p.x < half ? p.x - half : p.x > s.w - half ? p.x - (s.w - half) : 0;
                cy += p.y < room ? p.y - room : p.y > s.h - 10 ? p.y - (s.h - 10) : 0;
                draw();
                if (opts.onOpen) {
                    opts.onOpen(m);
                }
            },
            close: function () {
                openOne = null;
                draw();
            },
            zoom: function () {
                return z;
            },
            center: function () {
                var s = size();
                return placeAt(s.w / 2, s.h / 2);
            },
            draw: draw
        };
        return api;
    }

    /** The places of a map widget: typed lines ("lat, lng | title | text | link | color") or the model's records. */
    function mapPlaces(el) {
        var p = payload(el);
        var out = [];
        if (p.rows !== null) {
            var cLat = data(el, 'lat', 'latitude');
            var cLng = data(el, 'lng', 'longitude');
            var cT = data(el, 'ctitle', 'name');
            var cS = data(el, 'csub', '');
            var cC = data(el, 'color', '');
            p.rows.forEach(function (r) {
                var lat = parseFloat(r[cLat]);
                var lng = parseFloat(r[cLng]);
                if (isNaN(lat) || isNaN(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180) {
                    return;
                }
                out.push({id: r.id, lat: lat, lng: lng, title: r[cT] === null || r[cT] === undefined ? '' : String(r[cT]),
                    text: cS && r[cS] !== null && r[cS] !== undefined ? String(r[cS]) : '', url: r._url || '',
                    color: cC ? cssColor(r[cC], '') : ''});
            });
        } else {
            p.lines.forEach(function (l, i) {
                var c = cells(l);
                var ll = latLng(c[0]);
                if (ll) {
                    out.push({id: 't' + i, lat: ll.lat, lng: ll.lng, title: c[1] || '', text: c[2] || '',
                        url: c[3] && !/^javascript:/i.test(c[3]) ? c[3] : '', color: cssColor(c[4], '')});
                }
            });
        }
        return out;
    }

    widgets.map = function (el) {
        var still = inBuilder(el);
        var places = mapPlaces(el);
        var saves = !still && data(el, 'edit', '0') === '1' && data(el, 'save', '');
        var cLat = data(el, 'lat', 'latitude');
        var cLng = data(el, 'lng', 'longitude');
        var withList = data(el, 'list', '0') === '1';
        var wrap = h('div', {cls: 'jrui-mapwrap' + (withList ? ' jrui-with-list' : '')});
        var side = withList ? h('div', {cls: 'jrui-map-side'}) : null;
        var ul = withList ? h('ul', {cls: 'jrui-map-list', role: 'list'}) : null;
        var term = '';
        var holder = h('div', {cls: 'jrui-map-main'});
        if (side) {
            if (data(el, 'search', '0') === '1') {
                side.appendChild(searchBox('Search places', function (v) {
                    term = v;
                    filter();
                }));
            }
            side.appendChild(ul);
            wrap.appendChild(side);
        } else if (data(el, 'search', '0') === '1') {
            holder.appendChild(searchBox('Search places', function (v) {
                term = v;
                filter();
            }));
        }
        wrap.appendChild(holder);
        var title = titleOfWidget(el);
        if (title) {
            el.appendChild(title);
        }
        el.appendChild(wrap);
        var view = mapView(holder, {height: parseInt(data(el, 'height', '420'), 10) || 420, tiles: data(el, 'tiles', 'osm'),
            tileUrl: data(el, 'tile-url', ''), attribution: data(el, 'attribution', ''), still: still,
            wheel: data(el, 'wheel', '1') === '1', cluster: data(el, 'cluster', '1') === '1', line: data(el, 'line', '0') === '1',
            drag: data(el, 'edit', '0') === '1', label: data(el, 'title', '') || 'Map',
            onOpen: function (m) { mark(m); },
            onMove: function (m, ll, before) {
                m.lat = Math.round(ll.lat * 1e6) / 1e6;
                m.lng = Math.round(ll.lng * 1e6) / 1e6;
                el.dispatchEvent(new CustomEvent('jrui:moved', {bubbles: true, detail: {id: m.id, lat: m.lat, lng: m.lng}}));
                if (!saves || String(m.id).charAt(0) === 't') {
                    return;
                }
                var v = {};
                v[cLat] = fixed6(m.lat);
                v[cLng] = fixed6(m.lng);
                saveTo(el, 'update', m.id, v).then(function () {
                    toast((m.title || 'The place') + ' was moved.', 'success');
                }, function () {
                    m.lat = before.lat;
                    m.lng = before.lng;
                    view.draw();
                });
            }});
        view.setMarkers(places);
        function filter() {
            places.forEach(function (m) {
                m.hidden = !!term && (m.title + ' ' + m.text).toLowerCase().indexOf(term) < 0;
            });
            view.setMarkers(places);
            drawList();
            if (term) {
                view.fit();
            }
        }
        function mark(m) {
            if (!ul) {
                return;
            }
            Array.prototype.forEach.call(ul.children, function (li) { li.classList.toggle('jrui-on', li.__m === m); });
        }
        function drawList() {
            if (!ul) {
                return;
            }
            ul.textContent = '';
            places.forEach(function (m) {
                if (m.hidden) {
                    return;
                }
                var li = h('li', {cls: 'jrui-list-item', tabindex: '0'}, [h('span', {cls: 'jrui-list-text'}, [
                    h('span', {cls: 'jrui-list-title', text: m.title || fixed6(m.lat) + ', ' + fixed6(m.lng)}),
                    m.text ? h('span', {cls: 'jrui-muted', text: m.text}) : null])]);
                li.__m = m;
                li.addEventListener('click', function () { view.open(m); });
                li.addEventListener('keydown', function (e) {
                    if (e.key === 'Enter') {
                        view.open(m);
                    }
                });
                ul.appendChild(li);
            });
            if (!ul.children.length) {
                ul.appendChild(h('li', {cls: 'jrui-muted jrui-list-item', text: term ? 'No places match.' : 'No places.'}));
            }
        }
        drawList();
        var center = latLng(data(el, 'center', ''));
        var zoom = parseInt(data(el, 'zoom', '12'), 10) || 12;
        function first() {
            if (center && data(el, 'fit', '1') !== '1') {
                view.setView(center.lat, center.lng, zoom);
            } else if (!view.fit()) {
                if (center) {
                    view.setView(center.lat, center.lng, zoom);
                } else {
                    view.setView(20, 0, 2);
                }
            }
        }
        first();
        // drawn before the page laid it out (a hidden tab, a popup): place it again when it shows
        if (!view.box.clientWidth && window.ResizeObserver) {
            var once = new ResizeObserver(function () {
                if (view.box.clientWidth) {
                    once.disconnect();
                    first();
                }
            });
            once.observe(view.box);
        }
        el.__jruiMap = view;
    };

    /**
     * A field shown as a map (ui "location"): a click (or a drag of the pin) picks the place. The value is
     * "lat, lng" in this field, or with data-jrui-pair the latitude here and the longitude in the field of that name.
     * It can search an address (OpenStreetMap's search, sent only when the user asks) and use the device's location.
     */
    widgets.location = function (input) {
        var still = inBuilder(input);
        var pairName = data(input, 'pair', '');
        var form = input.form || input.closest('form');
        var pair = pairName ? (form ? form.querySelector('[name="' + pairName.replace(/"/g, '') + '"]')
            : document.querySelector('[name="' + pairName.replace(/"/g, '') + '"]')) : null;
        var locked = input.readOnly || input.disabled;
        hide(input);
        var wrap = h('div', {cls: 'jrui-location'});
        var bar = h('div', {cls: 'jrui-location-bar'});
        var readout = h('span', {cls: 'jrui-location-at jrui-muted'});
        var clear = h('button', {type: 'button', cls: 'jrui-btn', text: 'Clear'});
        var results = h('ul', {cls: 'jrui-location-results', hidden: true});
        if (!locked && data(input, 'search', '0') === '1') {
            var q = h('input', {type: 'search', cls: 'jrui-input', placeholder: 'Search an address', 'aria-label': 'Search an address'});
            var go = h('button', {type: 'button', cls: 'jrui-btn', text: 'Find'});
            var find = function () {
                var text = q.value.trim();
                if (!text || still) {
                    return;
                }
                go.disabled = true;
                fetch('https://nominatim.openstreetmap.org/search?format=json&limit=5&q=' + encodeURIComponent(text),
                    {headers: {'Accept': 'application/json'}}).then(function (r) { return r.json(); }).then(function (list) {
                    results.textContent = '';
                    (list || []).forEach(function (it) {
                        var li = h('li', {tabindex: '0', text: it.display_name});
                        var pick = function () {
                            set(parseFloat(it.lat), parseFloat(it.lon));
                            view.setView(parseFloat(it.lat), parseFloat(it.lon), 16);
                            results.hidden = true;
                        };
                        li.addEventListener('click', pick);
                        li.addEventListener('keydown', function (e) {
                            if (e.key === 'Enter') {
                                e.preventDefault();
                                pick();
                            }
                        });
                        results.appendChild(li);
                    });
                    if (!results.children.length) {
                        results.appendChild(h('li', {cls: 'jrui-muted', text: 'Nothing found.'}));
                    }
                    results.hidden = false;
                }).catch(function () {
                    toast('The address search did not answer.', 'danger');
                }).then(function () { go.disabled = false; });
            };
            q.addEventListener('keydown', function (e) {
                if (e.key === 'Enter') {
                    e.preventDefault();
                    find();
                }
            });
            go.addEventListener('click', find);
            bar.appendChild(q);
            bar.appendChild(go);
        }
        if (!locked && data(input, 'locate', '1') === '1' && navigator.geolocation) {
            var me = h('button', {type: 'button', cls: 'jrui-btn', text: '\u25ce My location'});
            me.addEventListener('click', function () {
                if (still) {
                    return;
                }
                me.disabled = true;
                navigator.geolocation.getCurrentPosition(function (pos) {
                    me.disabled = false;
                    set(pos.coords.latitude, pos.coords.longitude);
                    view.setView(pos.coords.latitude, pos.coords.longitude, Math.max(view.zoom(), 16));
                }, function () {
                    me.disabled = false;
                    toast('The browser did not give the location.', 'warning');
                }, {enableHighAccuracy: true, timeout: 10000});
            });
            bar.appendChild(me);
        }
        bar.appendChild(readout);
        if (!locked) {
            bar.appendChild(clear);
        }
        wrap.appendChild(bar);
        wrap.appendChild(results);
        after(input, wrap);
        var pin = null;
        var view = mapView(wrap, {height: parseInt(data(input, 'height', '280'), 10) || 280, tiles: data(input, 'tiles', 'osm'),
            tileUrl: data(input, 'tile-url', ''), attribution: data(input, 'attribution', ''), still: still, wheel: true,
            drag: !locked, oneZoom: parseInt(data(input, 'zoom', '15'), 10) || 15, label: 'Pick a place on the map',
            onClick: locked ? null : function (ll) { set(ll.lat, ll.lng); },
            onMove: function (m, ll) { set(ll.lat, ll.lng); }});
        invalidGoesTo(input, wrap, view.box);
        function current() {
            if (pair) {
                var lat = parseFloat(input.value);
                var lng = parseFloat(pair.value);
                return isNaN(lat) || isNaN(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180 ? null : {lat: lat, lng: lng};
            }
            return latLng(input.value);
        }
        function show() {
            var ll = current();
            pin = ll ? {id: 'pin', lat: ll.lat, lng: ll.lng, title: input.getAttribute('aria-label') || ''} : null;
            view.setMarkers(pin ? [pin] : []);
            readout.textContent = ll ? fixed6(ll.lat) + ', ' + fixed6(ll.lng) : (locked ? 'No place' : 'Click the map to pick the place');
            clear.hidden = !ll;
        }
        function set(lat, lng) {
            lng = ((lng + 180) % 360 + 360) % 360 - 180;
            if (pair) {
                input.value = fixed6(lat);
                pair.value = fixed6(lng);
            } else {
                input.value = fixed6(lat) + ', ' + fixed6(lng);
            }
            mine = key();
            if (pair) {
                fire(pair);
            }
            fire(input);
            show();
        }
        clear.addEventListener('click', function () {
            input.value = '';
            if (pair) {
                pair.value = '';
            }
            mine = key();
            fire(input);
            if (pair) {
                fire(pair);
            }
            show();
        });
        // a value set by the page (a data source's navigator, a server event): the pin goes there
        var mine = null;
        function key() {
            return input.value + '|' + (pair ? pair.value : '');
        }
        [input, pair].forEach(function (x) {
            if (x) {
                x.addEventListener('change', function () {
                    if (key() === mine) {
                        return;
                    }
                    mine = key();
                    show();
                    if (pin) {
                        view.setView(pin.lat, pin.lng, Math.max(view.zoom(), zoom));
                    }
                });
            }
        });
        var center = latLng(data(input, 'center', ''));
        var zoom = parseInt(data(input, 'zoom', '15'), 10) || 15;
        show();
        mine = key();
        function first() {
            if (pin) {
                view.setView(pin.lat, pin.lng, zoom);
            } else if (center) {
                view.setView(center.lat, center.lng, Math.min(zoom, 12));
            } else {
                view.setView(20, 0, 2);
            }
        }
        first();
        if (!view.box.clientWidth && window.ResizeObserver) {
            var once = new ResizeObserver(function () {
                if (view.box.clientWidth) {
                    once.disconnect();
                    first();
                }
            });
            once.observe(view.box);
        }
    };

    function init(root) {
        root = root || document;
        var list = [];
        if (root.nodeType === 1 && root.hasAttribute('data-jrui')) {
            list.push(root);
        }
        if (root.querySelectorAll) {
            list = list.concat(Array.prototype.slice.call(root.querySelectorAll('[data-jrui]')));
        }
        if (root.querySelectorAll) {
            var srv = Array.prototype.slice.call(root.querySelectorAll('[data-jrui-server]'));
            if (root.nodeType === 1 && root.hasAttribute('data-jrui-server')) {
                srv.push(root);
            }
            srv.forEach(serverEvents);
        }
        // data sources before the parts that use them
        list.sort(function (a, b) {
            return (a.getAttribute('data-jrui') === 'datasource' ? 0 : 1) - (b.getAttribute('data-jrui') === 'datasource' ? 0 : 1);
        });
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
        toast: toast,
        chart: chart,
        filterBuilder: filterBuilder,
        map: mapView,
        latLng: latLng,
        busy: busy,
        source: function (name) { return sources[name] || null; },
        values: pageValues,
        register: function (name, fn) {
            widgets[name] = fn;
            init(document);
        }
    };

    if (window.JrUINoAuto) {
        return; // the Visual Builder uses the drawing functions only
    }
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', start);
    } else {
        start();
    }
})();
