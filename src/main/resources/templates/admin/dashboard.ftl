<#import "/spring.ftl" as spring />
<#assign activeAdminPage = "dashboard" />
<!DOCTYPE html>
<html lang="en">
<head>
    <#include "/parts/links.ftl" />
    <link rel="stylesheet" href="/static/css/admin.css">
    <title>Admin – Dashboard</title>
</head>
<body class="admin-body">

<div class="admin-layout">
    <#include "/parts/admin-sidebar.ftl" />
    <main class="admin-content" id="admin-dashboard">

        <section class="dash-kpi">
            <div class="kpi-card"><div class="kpi-label">Chats</div><div class="kpi-value" id="kpi-chats">—</div></div>
            <div class="kpi-card"><div class="kpi-label">Models</div><div class="kpi-value" id="kpi-models">—</div></div>
            <div class="kpi-card"><div class="kpi-label">Shared keys</div><div class="kpi-value" id="kpi-keys">—</div></div>
            <div class="kpi-card"><div class="kpi-label">Nodes online</div><div class="kpi-value" id="kpi-nodes">—</div></div>
            <div class="kpi-card"><div class="kpi-label">Total requests</div><div class="kpi-value" id="kpi-requests">—</div></div>
            <div class="kpi-card"><div class="kpi-label">Total tokens</div><div class="kpi-value" id="kpi-tokens">—</div></div>
        </section>

        <div class="dash-grid-2">
            <div class="panel">
                <div class="panel-header"><h2>Requests per node</h2></div>
                <div class="chart-wrap"><canvas id="chart-node-requests"></canvas></div>
            </div>
            <div class="panel">
                <div class="panel-header"><h2>Tokens per node</h2></div>
                <div class="chart-wrap"><canvas id="chart-node-tokens"></canvas></div>
            </div>
        </div>

        <div class="dash-grid-2">
            <div class="panel">
                <div class="panel-header"><h2>Nodes status</h2></div>
                <div class="chart-wrap"><canvas id="chart-node-status"></canvas></div>
            </div>
            <div class="panel">
                <div class="panel-header"><h2>Models by provider</h2></div>
                <div class="chart-wrap"><canvas id="chart-model-providers"></canvas></div>
            </div>
        </div>

        <div class="panel">
            <div class="panel-header"><h2>Shared key usage by provider</h2></div>
            <div class="chart-wrap"><canvas id="chart-key-usage"></canvas></div>
        </div>

        <div class="panel">
            <div class="panel-header"><h2>Top IPs (24h)</h2></div>
            <table class="admin-table">
                <thead>
                <tr>
                    <th>IP Address</th>
                    <th>Requests</th>
                </tr>
                </thead>
                <tbody id="ips-table-body">
                <tr><td colspan="2" class="text-secondary">Loading…</td></tr>
                </tbody>
            </table>
        </div>

    </main>
</div>

<script src="https://cdn.jsdelivr.net/npm/chart.js@4.4.1/dist/chart.umd.min.js"></script>
<script src="/static/otherJs/DashboardView.js"></script>
</body>
</html>