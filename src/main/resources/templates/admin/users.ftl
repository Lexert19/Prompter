<#import "/spring.ftl" as spring />
<#assign activeAdminPage = "users" />
<!DOCTYPE html>
<html lang="en">
<head>
    <#include "/parts/links.ftl" />
    <link rel="stylesheet" href="/static/css/admin.css">
    <title>Admin – Users</title>
</head>
<body class="admin-body">

<div class="admin-layout">
    <#include "/parts/admin-sidebar.ftl" />
    <main class="admin-content">
        <div class="panel">
            <h2 style="text-align: center; margin-bottom: 1.5rem;">Users</h2>
            <table class="admin-table">
                <thead>
                <tr>
                    <th>ID</th>
                    <th>Email</th>
                    <th>Roles</th>
                    <th>Actions</th>
                </tr>
                </thead>
                <tbody>
                <#list users as user>
                <tr>
                    <td>${user.id}</td>
                    <td>${user.email}</td>
                    <td><#list user.roles as role>${role}<#sep>, </#list></td>
                    <td class="admin-actions">
                        <form action="/admin/users/${user.id}/role" method="post" class="d-flex">
                            <select name="role" class="me-2">
                                <#list availableRoles as r>
                                <option value="${r}" <#if user.roles?seq_contains(r)>selected</#if>>${r}</option>
                        </#list>
                        </select>
                        <button type="submit" class="btn-small">Change</button>
                        </form>
                        <form action="/admin/users/${user.id}/delete"
                              method="post"
                              style="display: inline-block"
                              onsubmit="return confirm('Are you sure you want to delete this user?');">
                            <button type="submit" class="btn-small btn-danger">Delete</button>
                        </form>
                    </td>
                </tr>
                </#list>
                <#if users?size == 0>
                <tr>
                    <td colspan="4" style="text-align: center; padding: 20px;">No users.</td>
                </tr>
            </#if>
            </tbody>
            </table>
        </div>
    </main>
</div>
