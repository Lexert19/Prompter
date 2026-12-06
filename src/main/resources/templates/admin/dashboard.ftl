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

    <main class="admin-content">

        <div class="admin-stats-grid">
            <div class="panel admin-stat-card">
                <i class="fas fa-newspaper stat-icon"></i>
                <div>
                    <div class="stat-value" id="stat-posts">–</div>
                    <div class="stat-label">Blog posts</div>
                </div>
            </div>
            <div class="panel admin-stat-card">
                <i class="fas fa-images stat-icon"></i>
                <div>
                    <div class="stat-value" id="stat-media">–</div>
                    <div class="stat-label">Media</div>
                </div>
            </div>
            <div class="panel admin-stat-card">
                <i class="fas fa-clipboard-list stat-icon"></i>
                <div>
                    <div class="stat-value" id="stat-audit">–</div>
                    <div class="stat-label">Audit entries</div>
                </div>
            </div>
            <div class="panel admin-stat-card">
                <i class="fas fa-key stat-icon"></i>
                <div>
                    <div class="stat-value" id="stat-keys">–</div>
                    <div class="stat-label">Shared keys</div>
                </div>
            </div>
        </div>

        <div class="admin-dashboard-row">
            <div class="panel">
                <h3 class="panel-title">Requests / hour (24h)</h3>
                <div id="hourly-chart" class="mini-chart"></div>
            </div>
            <div class="panel">
                <h3 class="panel-title">Top IPs (last hour)</h3>
                <table class="admin-table">
                    <thead>
                    <tr><th>IP</th><th>Hits</th></tr>
                    </thead>
                    <tbody id="top-ips">
                    <tr><td colspan="2">Loading…</td></tr>
                    </tbody>
                </table>
            </div>
        </div>

        <div class="admin-dashboard-row">
            <div class="panel">
                <h3 class="panel-title">Recent activity</h3>
                <table class="admin-table">
                    <thead>
                    <tr>
                        <th>Time</th>
                        <th>User</th>
                        <th>Action</th>
                        <th>Result</th>
                    </tr>
                    </thead>
                    <tbody id="recent-audit">
                    <tr><td colspan="4">Loading…</td></tr>
                    </tbody>
                </table>
            </div>
            <div class="panel">
                <h3 class="panel-title">Recent posts</h3>
                <ul id="recent-posts" class="admin-kv">
                    <li><span>Loading…</span></li>
                </ul>
            </div>
        </div>

    </main>
</div>

<script src="/static/otherJs/admin-dashboard.js"></script>
