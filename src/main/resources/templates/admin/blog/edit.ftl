<#import "/spring.ftl" as spring />
<#assign activeAdminPage = "blog" />
<!DOCTYPE html>
<html lang="en">
<head>
    <#include "/parts/links.ftl" />
    <link rel="stylesheet" href="/static/css/admin.css">
    <title>Admin – Edit post</title>
</head>
<body class="admin-body">

<div id="modalOverlay" class="overlay"></div>
<div id="modal" class="modal-menu">
    <div class="modal-header">
        <h3 id="modalTitle"></h3>
        <button class="close-modal"><i class="fas fa-times"></i></button>
    </div>
    <div id="modalContent" class="modal-content"></div>
</div>

<div class="admin-layout">
    <#include "/parts/admin-sidebar.ftl" />
    <main class="admin-content">
        <div class="panel">
            <div id="post-form-container"></div>
        </div>
    </main>
</div>

<script src="/static/js/ui/Modal.js"></script>
<script src="/static/otherJs/blog-edit.js"></script>
