<#import "/spring.ftl" as spring />
<#assign activeAdminPage = "media" />
<!DOCTYPE html>
<html lang="en">
<head>
    <#include "/parts/links.ftl" />
    <link rel="stylesheet" href="/static/css/admin.css">
    <link rel="stylesheet" href="/static/css/media.css">
    <title>Admin – Media</title>
</head>
<body class="admin-body">

<div class="admin-layout">
    <#include "/parts/admin-sidebar.ftl" />
    <main class="admin-content">
        <div class="panel">
            <h2 style="color: var(--accent); margin-bottom: 1rem;">Media</h2>

            <div class="upload-section mb-4">
                <h4>Upload a new image</h4>
                <form id="uploadForm" enctype="multipart/form-data">
                    <input type="file" id="fileInput" name="file" accept="image/*" required>
                    <button type="submit" class="btn btn-primary">Upload</button>
                </form>
                <div id="uploadResult" style="display: none;">
                    <p>Image URL:</p>
                    <input type="text" id="imageUrl" readonly onclick="this.select()">
                    <button onclick="copyUrl()">Copy</button>
                </div>
            </div>

            <h4>Image list</h4>
            <div id="mediaGrid" class="media-grid"></div>
        </div>
    </main>
</div>

<script src="/static/otherJs/media.js"></script>
