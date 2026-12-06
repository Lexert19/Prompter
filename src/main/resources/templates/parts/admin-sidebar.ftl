<aside class="admin-sidebar">
    <h2 class="admin-sidebar-title">
        <i class="fas fa-shield-alt"></i> Admin panel
    </h2>
    <nav class="admin-nav">
        <a href="/admin"
           class="admin-nav-link<#if activeAdminPage! == 'dashboard'> active</#if>">
            <i class="fas fa-gauge-high"></i> Dashboard
        </a>
        <a href="/admin/users"
           class="admin-nav-link<#if activeAdminPage! == 'users'> active</#if>">
            <i class="fas fa-users"></i> Users
        </a>
        <a href="/admin/blog"
           class="admin-nav-link<#if activeAdminPage! == 'blog'> active</#if>">
            <i class="fas fa-newspaper"></i> Blog posts
        </a>
        <a href="/admin/media"
           class="admin-nav-link<#if activeAdminPage! == 'media'> active</#if>">
            <i class="fas fa-images"></i> Media
        </a>
        <div class="admin-nav-divider"></div>
        <a href="/" class="admin-nav-link">
            <i class="fas fa-arrow-left"></i> Back to site
        </a>
    </nav>
</aside>