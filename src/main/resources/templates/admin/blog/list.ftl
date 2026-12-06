<#import "/spring.ftl" as spring />
<#assign activeAdminPage = "blog" />
<!DOCTYPE html>
<html lang="en">
<head>
    <#include "/parts/links.ftl" />
    <link rel="stylesheet" href="/static/css/admin.css">
    <title>Admin – Blog posts</title>
</head>
<body class="admin-body">

<div class="admin-layout">
    <#include "/parts/admin-sidebar.ftl" />
    <main class="admin-content">
        <div class="panel">
            <div class="d-flex justify-content-between align-items-center mb-3">
                <h2 style="color: var(--accent); margin: 0;">Blog posts</h2>
                <a href="/admin/blog/new"
                   class="open_chat rounded-pill px-3 py-2 text-decoration-none">
                    <i class="fas fa-plus"></i> New post
                </a>
            </div>
            <table class="admin-table">
                <thead>
                <tr>
                    <th>Thumbnail</th>
                    <th>Title</th>
                    <th>Date</th>
                    <th style="width: 10%">Actions</th>
                </tr>
                </thead>
                <tbody id="posts-table-body"></tbody>
            </table>
        </div>
    </main>
</div>

<script src="/static/otherJs/blog-admin.js"></script>
