<div style="display:none" id="models">
    <div class="d-flex flex-column">
        <button class="standard-button mb-2" onclick="ModelCatalogView.instance().open()">
            <i class="fas fa-cloud-arrow-down"></i> <@spring.message "models.addFromCatalog" />
        </button>
        <button class="standard-button mb-3" onclick="AddEditModelMenu.instance().showAddMenu()">
            <@spring.message "models.add" />
        </button>
        <div class="d-flex flex-column" id="models-list"></div>
    </div>
</div>
