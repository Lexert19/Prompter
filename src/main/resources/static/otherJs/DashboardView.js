class AdminDashboard {
    static _instance = null;
    static instance() {
        if (!AdminDashboard._instance) AdminDashboard._instance = new AdminDashboard();
        return AdminDashboard._instance;
    }
    constructor() {
        if (AdminDashboard._instance) return AdminDashboard._instance;
        AdminDashboard._instance = this;
        this.charts = {};
        this.colors = ['#6366f1','#10b981','#f59e0b','#ef4444','#06b6d4','#a855f7','#8b5cf6','#84cc16'];
    }

    init() {
        if (!document.getElementById('admin-dashboard')) return;
        this.load();
    }

    async _json(url) {
        const r = await fetch(url, { credentials: 'include' });
        if (!r.ok) throw new Error(`HTTP ${r.status} ${url}`);
        return r.json();
    }

    async load() {
        const [chats, models, keys, myNodes, pubNodes] = await Promise.allSettled([
            this._json('/api/history/chats?page=0&size=1'),
            this._json('/api/models/all-models'),
            this._json('/api/admin/shared-keys'),
            this._json('/api/nodes'),
            this._json('/api/nodes/public')
        ]);

        const chatCount   = chats.status  === 'fulfilled' ? chats.value.totalElements : null;
        const modelsData  = models.status === 'fulfilled' ? models.value : [];
        const keysData    = keys.status   === 'fulfilled' ? keys.value : [];

        const nodeMap = new Map();
        [...(myNodes.status  === 'fulfilled' ? myNodes.value  : []),
            ...(pubNodes.status === 'fulfilled' ? pubNodes.value : [])]
            .forEach(n => nodeMap.set(n.id, n));
        const nodes = [...nodeMap.values()];

        this.renderKpis(chatCount, modelsData, keysData, nodes);
        this.barChart('chart-node-requests', nodes.map(n => n.nodeName || '—'),
            'Requests', nodes.map(n => n.totalRequests || 0), '#10b981');
        this.barChart('chart-node-tokens',   nodes.map(n => n.nodeName || '—'),
            'Tokens',   nodes.map(n => n.totalTokens || 0),   '#6366f1');
        this.nodesStatusChart(nodes);
        this.modelsChart(modelsData);
        this.keysChart(keysData);
        this.loadIpTable();
    }

    _fmt(n) { return n == null ? '—' : Number(n).toLocaleString(); }
    _set(id, v) { const el = document.getElementById(id); if (el) el.textContent = this._fmt(v); }

    renderKpis(chatCount, models, keys, nodes) {
        const totalReq = nodes.reduce((s, n) => s + (n.totalRequests || 0), 0);
        const totalTok = nodes.reduce((s, n) => s + (n.totalTokens   || 0), 0);
        const online   = nodes.filter(n => n.status === 'ONLINE').length;

        this._set('kpi-chats', chatCount);
        this._set('kpi-models', models.length);
        this._set('kpi-keys', keys.length);
        this._set('kpi-nodes', `${online} / ${nodes.length}`);
        this._set('kpi-requests', totalReq);
        this._set('kpi-tokens', totalTok);
    }

    _destroy(id) {
        if (this.charts[id]) { this.charts[id].destroy(); delete this.charts[id]; }
    }

    barChart(id, labels, label, data, color) {
        const canvas = document.getElementById(id);
        if (!canvas || !window.Chart) return;
        this._destroy(id);
        this.charts[id] = new Chart(canvas, {
            type: 'bar',
            data: { labels, datasets: [{ label, data, backgroundColor: color, borderRadius: 6 }] },
            options: {
                responsive: true, maintainAspectRatio: false,
                plugins: { legend: { display: false } },
                scales: {
                    x: { ticks: { color: '#999', autoSkip: false, maxRotation: 40, minRotation: 0 }, grid: { color: '#2f2f2f' } },
                    y: { beginAtZero: true, ticks: { color: '#999' }, grid: { color: '#2f2f2f' } }
                }
            }
        });
    }

    doughnutChart(id, labels, data) {
        const canvas = document.getElementById(id);
        if (!canvas || !window.Chart) return;
        this._destroy(id);
        this.charts[id] = new Chart(canvas, {
            type: 'doughnut',
            data: { labels, datasets: [{ data, backgroundColor: this.colors, borderWidth: 0 }] },
            options: {
                responsive: true, maintainAspectRatio: false,
                plugins: { legend: { position: 'bottom', labels: { color: '#ccc', boxWidth: 10 } } }
            }
        });
    }

    nodesStatusChart(nodes) {
        const online  = nodes.filter(n => n.status === 'ONLINE').length;
        const offline = nodes.length - online;
        const canvas  = document.getElementById('chart-node-status');
        if (!canvas || !window.Chart) return;
        this._destroy('chart-node-status');
        this.charts['chart-node-status'] = new Chart(canvas, {
            type: 'doughnut',
            data: {
                labels: ['Online', 'Offline'],
                datasets: [{ data: [online, offline], backgroundColor: ['#10b981','#ef4444'], borderWidth: 0 }]
            },
            options: {
                responsive: true, maintainAspectRatio: false,
                plugins: { legend: { position: 'bottom', labels: { color: '#ccc', boxWidth: 10 } } }
            }
        });
    }

    modelsChart(models) {
        const map = {};
        for (const m of models) {
            const p = m.provider || 'UNKNOWN';
            map[p] = (map[p] || 0) + 1;
        }
        this.doughnutChart('chart-model-providers', Object.keys(map), Object.values(map));
    }

    keysChart(keys) {
        const map = {};
        for (const k of keys) {
            const p = k.provider || 'UNKNOWN';
            map[p] = (map[p] || 0) + (k.usageCount || 0);
        }
        this.barChart('chart-key-usage', Object.keys(map), 'Usage', Object.values(map), '#f59e0b');
    }

    async loadIpTable() {
        const el = document.getElementById('ips-table-body');
        if (!el) return;

        try {
            const ipsMap = await this._json('/api/admin/ip-hits/top?range=24h&limit=10');

            const entries = Object.entries(ipsMap);
            if (!entries || entries.length === 0) {
                el.innerHTML = '<tr><td colspan="2" class="text-secondary">No data</td></tr>';
                return;
            }

            el.innerHTML = entries.map(([ip, count]) => `
                <tr>
                    <td>${ip}</td>
                    <td>${count}</td>
                </tr>
            `).join('');
        } catch (e) {
            console.error('[AdminDashboard] IP table failed', e);
            el.innerHTML = '<tr><td colspan="2" class="text-danger">Failed to load</td></tr>';
        }
    }
}

function __bootAdminDashboard() {
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', () => AdminDashboard.instance().init());
    } else {
        AdminDashboard.instance().init();
    }
}
__bootAdminDashboard();