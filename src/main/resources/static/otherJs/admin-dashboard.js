document.addEventListener('DOMContentLoaded', () => {
    loadCounts();
    loadHourly();
    loadTopIps();
    loadRecentAudit();
    loadRecentPosts();
});

async function loadCounts() {
    try {
        const r = await fetchWithAuth('/api/admin/blog/posts', { credentials: 'include' });
        const posts = await r.json();
        setText('stat-posts', posts.length);
    } catch (e) { setText('stat-posts', '!'); }

    try {
        const r = await fetchWithAuth('/api/admin/media', { credentials: 'include' });
        const media = await r.json();
        setText('stat-media', media.length);
    } catch (e) { setText('stat-media', '!'); }

    try {
        const r = await fetchWithAuth('/api/admin/audit/stats', { credentials: 'include' });
        const stats = await r.json();
        setText('stat-audit', stats.total);
    } catch (e) { setText('stat-audit', '!'); }

    try {
        const r = await fetchWithAuth('/api/admin/shared-keys', { credentials: 'include' });
        const keys = await r.json();
        setText('stat-keys', keys.length);
    } catch (e) { setText('stat-keys', '!'); }
}

async function loadHourly() {
    try {
        const r = await fetchWithAuth('/api/admin/ip-hits/hourly?range=24h', { credentials: 'include' });
        const data = await r.json();
        renderBarChart('hourly-chart', data);
    } catch (e) {
        document.getElementById('hourly-chart').textContent = 'Failed to load.';
    }
}

function renderBarChart(id, data) {
    const el = document.getElementById(id);
    if (!el) return;
    el.innerHTML = '';
    if (!data || data.length === 0) {
        el.textContent = 'No data.';
        return;
    }
    const max = Math.max(1, ...data.map(d => d[1]));
    el.style.display = 'flex';
    el.style.alignItems = 'flex-end';
    el.style.gap = '3px';
    el.style.height = '160px';
    data.forEach(([ts, hits]) => {
        const bar = document.createElement('div');
        bar.style.flex = '1';
        bar.style.height = (hits / max * 100) + '%';
        bar.style.background = 'var(--accent)';
        bar.style.borderRadius = '2px 2px 0 0';
        bar.title = `${new Date(ts).toLocaleString()} — ${hits} hits`;
        el.appendChild(bar);
    });
}

async function loadTopIps() {
    const tbody = document.getElementById('top-ips');
    try {
        const r = await fetchWithAuth('/api/admin/ip-hits/top?range=1h&limit=10', { credentials: 'include' });
        const data = await r.json();
        const rows = Object.entries(data);
        tbody.innerHTML = rows.length
            ? rows.map(([ip, hits]) =>
                `<tr><td>${escapeHtml(ip)}</td><td>${hits}</td></tr>`).join('')
            : '<tr><td colspan="2">No traffic.</td></tr>';
    } catch (e) {
        tbody.innerHTML = '<tr><td colspan="2">Failed to load.</td></tr>';
    }
}

async function loadRecentAudit() {
    const tbody = document.getElementById('recent-audit');
    try {
        const r = await fetchWithAuth(
            '/api/admin/audit/logs?size=8&sort=timestamp,desc',
            { credentials: 'include' });
        const page = await r.json();
        const rows = page.content || [];
        tbody.innerHTML = rows.length
            ? rows.map(l => `
                <tr>
                    <td>${formatTime(l.timestamp)}</td>
                    <td>${escapeHtml(l.username || '—')}</td>
                    <td>${escapeHtml(l.action || '—')}</td>
                    <td>${escapeHtml(l.result || '—')}</td>
                </tr>`).join('')
            : '<tr><td colspan="4">No activity.</td></tr>';
    } catch (e) {
        tbody.innerHTML = '<tr><td colspan="4">Failed to load.</td></tr>';
    }
}

async function loadRecentPosts() {
    const ul = document.getElementById('recent-posts');
    try {
        const r = await fetchWithAuth('/api/admin/blog/posts', { credentials: 'include' });
        const posts = await r.json();
        const recent = posts
            .sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))
            .slice(0, 5);
        ul.innerHTML = recent.length
            ? recent.map(p => `
                <li>
                    <span>${escapeHtml(p.title)}</span>
                    <strong>${formatTime(p.createdAt)}</strong>
                </li>`).join('')
            : '<li><span>No posts.</span></li>';
    } catch (e) {
        ul.innerHTML = '<li><span>Failed to load.</span></li>';
    }
}

function setText(id, val) {
    const el = document.getElementById(id);
    if (el) el.textContent = val;
}
function formatTime(ts) {
    if (!ts) return '—';
    return new Date(ts).toLocaleString('en-GB', {
        day: '2-digit', month: '2-digit', year: 'numeric',
        hour: '2-digit', minute: '2-digit'
    });
}
function escapeHtml(s) {
    return String(s).replace(/[&<>"']/g, c => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#039;'
    }[c]));
}