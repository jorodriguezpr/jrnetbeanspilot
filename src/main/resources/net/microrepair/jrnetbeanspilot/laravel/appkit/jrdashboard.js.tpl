/*!
 * The dashboard of JR NetBeans Pilot (public/vendor/jrpilot/jrdashboard.js): draws the charts of
 * window.JrDashboardData with Chart.js (loaded by the page from the CDN). Without Chart.js (offline), the charts
 * are shown as simple bars. Written once, change it freely.
 */
(function () {
    'use strict';
    var MAX_SLICES = 8;

    function css(root, name) {
        return getComputedStyle(root).getPropertyValue(name).trim();
    }

    function fmt(v, format) {
        var n = Number(v);
        if (!isFinite(n)) {
            return String(v);
        }
        var digits = format === 'money' || format === 'decimal' ? 2 : (Math.round(n) === n ? 0 : 2);
        return n.toLocaleString(undefined, {minimumFractionDigits: digits, maximumFractionDigits: digits}) + (format === 'percent' ? '%' : '');
    }

    /** Pie slices past the eighth fold into "Other" (a ninth color is never made up). */
    function fold(w) {
        if ((w.chart !== 'pie' && w.chart !== 'doughnut') || w.labels.length <= MAX_SLICES) {
            return {labels: w.labels, values: w.values};
        }
        var labels = w.labels.slice(0, MAX_SLICES - 1), values = w.values.slice(0, MAX_SLICES - 1);
        labels.push(w.otherLabel || 'Other');
        values.push(w.values.slice(MAX_SLICES - 1).reduce(function (a, b) { return a + Number(b); }, 0));
        return {labels: labels, values: values};
    }

    function draw(root, canvas, w) {
        var d = fold(w), round = w.chart === 'pie' || w.chart === 'doughnut';
        var series = [];
        for (var i = 1; i <= 8; i++) {
            series.push(css(root, '--series-' + i));
        }
        if (d.labels.length > MAX_SLICES - 1 && round) {
            series[MAX_SLICES - 1] = css(root, '--series-other');
        }
        var surface = css(root, '--surface-1'), text = css(root, '--text-secondary'), grid = css(root, '--border');
        var ds = {label: w.label, data: d.values};
        if (round) {
            ds.backgroundColor = d.labels.map(function (x, i) { return series[i]; });
            ds.borderColor = surface;
            ds.borderWidth = 2;
        } else if (w.chart === 'line') {
            ds.borderColor = series[0];
            ds.backgroundColor = series[0];
            ds.borderWidth = 2;
            ds.pointRadius = 4;
            ds.pointHoverRadius = 6;
            ds.tension = 0.25;
        } else {
            ds.backgroundColor = series[0];
            ds.borderRadius = {topLeft: 4, topRight: 4};
            ds.borderSkipped = 'start';
            ds.maxBarThickness = 36;
        }
        return new window.Chart(canvas, {
            type: w.chart === 'line' ? 'line' : round ? w.chart : 'bar',
            data: {labels: d.labels, datasets: [ds]},
            options: {
                responsive: true,
                maintainAspectRatio: false,
                interaction: {mode: round ? 'nearest' : 'index', intersect: round},
                plugins: {
                    legend: {display: round, position: 'right', labels: {color: text, boxWidth: 12}},
                    tooltip: {callbacks: {label: function (c) { return ' ' + (round ? c.label + ': ' : '') + fmt(c.parsed.y !== undefined && !round ? c.parsed.y : c.raw, w.format); }}}
                },
                scales: round ? {} : {
                    x: {grid: {display: false}, ticks: {color: text}, border: {color: grid}},
                    y: {beginAtZero: true, grid: {color: grid}, border: {display: false}, ticks: {color: text, callback: function (v) { return fmt(v, w.format); }}}
                }
            }
        });
    }

    /** Without Chart.js: one bar per value. */
    function bars(canvas, w) {
        var max = Math.max.apply(null, w.values.map(Number).concat([0])) || 1;
        var ul = document.createElement('ul');
        ul.className = 'jrdash-bars';
        w.labels.forEach(function (l, i) {
            var li = document.createElement('li'), name = document.createElement('span'), bar = document.createElement('span'), v = document.createElement('span');
            name.textContent = l;
            bar.className = 'bar';
            bar.style.width = Math.max(0, Number(w.values[i]) / max * 100) + '%';
            v.className = 'v';
            v.textContent = fmt(w.values[i], w.format);
            li.append(name, bar, v);
            ul.appendChild(li);
        });
        canvas.parentNode.replaceWith(ul);
    }

    function start() {
        var root = document.querySelector('.jrdash');
        var data = window.JrDashboardData || [];
        if (!root) {
            return;
        }
        data.forEach(function (w) {
            var canvas = root.querySelector('canvas[data-widget="' + w.id + '"]');
            if (!canvas || !w.labels) {
                return;
            }
            if (window.Chart) {
                draw(root, canvas, w);
            } else {
                bars(canvas, w);
            }
        });
        root.setAttribute('data-ready', window.Chart ? 'charts' : 'bars');
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', start);
    } else {
        start();
    }
})();
