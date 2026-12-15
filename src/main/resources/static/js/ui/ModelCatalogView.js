class ModelCatalogView {
    static _instance = null;

    static instance() {
        if (!ModelCatalogView._instance) {
            ModelCatalogView._instance = new ModelCatalogView();
        }
        return ModelCatalogView._instance;
    }

    constructor() {
        if (ModelCatalogView._instance) {
            return ModelCatalogView._instance;
        }
        ModelCatalogView._instance = this;

        this.searchTimer = null;
        this.requestSeq = 0;
        this.adding = new Set();
    }

    open() {
        const html = `
            <div class="model-selector-modal-wrapper model-catalog-wrapper">
                ${this.renderKeyHint()}
                <div class="model-search-container mb-3">
                    <input type="text" id="catalogSearchInput" class="model-search-input"
                           autocomplete="off"
                           placeholder="${t.t('catalog.searchPlaceholder')}">
                </div>
                <div class="model-list" id="catalogResults">
                    <p class="catalog-state">${t.t('catalog.loading')}</p>
                </div>
            </div>
        `;

        Modal.instance().open(t.t('catalog.title'), html, null, ['modal-wide']);

        const searchInput = document.getElementById('catalogSearchInput');
        if (searchInput) {
            searchInput.addEventListener('input', (event) => {
                this.scheduleSearch(event.target.value);
            });
            setTimeout(() => searchInput.focus(), 100);
        }

        this.search('');
    }

    renderKeyHint() {
        if (typeof Settings !== 'undefined' && Settings.instance().hasKeyFor('OPENROUTER')) {
            return '';
        }
        return `
            <div class="catalog-key-hint">
                <i class="fas fa-triangle-exclamation"></i>
                <span>${t.t('catalog.missingKey')}</span>
            </div>
        `;
    }

    scheduleSearch(query) {
        clearTimeout(this.searchTimer);
        this.searchTimer = setTimeout(() => this.search(query), 250);
    }

    async search(query) {
        const requestId = ++this.requestSeq;

        try {
            const params = new URLSearchParams({ query: query || '', limit: '25' });
            const response = await fetchWithAuth(`/api/models/catalog?${params}`, {
                credentials: 'include'
            });
            if (!response.ok) {
                throw new Error(`HTTP ${response.status}`);
            }

            const models = await response.json();
            if (requestId !== this.requestSeq) {
                return;
            }
            this.renderResults(models);
        } catch (error) {
            if (requestId !== this.requestSeq) {
                return;
            }
            console.error('[ModelCatalogView] search failed', error);
            this.renderState(t.t('catalog.loadError'), 'catalog-state-error');
        }
    }

    renderResults(models) {
        const container = document.getElementById('catalogResults');
        if (!container) {
            return;
        }

        if (!models || models.length === 0) {
            this.renderState(t.t('catalog.empty'));
            return;
        }

        container.innerHTML = models.map((model) => this.renderRow(model)).join('');

        container.querySelectorAll('.catalog-add-button').forEach((button) => {
            button.addEventListener('click', (event) => {
                event.stopPropagation();
                this.addModel(button.dataset.catalogId, button);
            });
        });
    }

    renderState(message, modifierClass) {
        const container = document.getElementById('catalogResults');
        if (!container) {
            return;
        }
        const extraClass = modifierClass ? ` ${modifierClass}` : '';
        container.innerHTML = `<p class="catalog-state${extraClass}">${message}</p>`;
    }

    renderRow(model) {
        const contextLength = Number(model.contextLength || 0).toLocaleString();

        const pointsIn = model.pointsPerInput ?? model.promptPrice ?? 0;
        const pointsOut = model.pointsPerOutput ?? model.completionPrice ?? 0;

        const isVision = model.type === 'vision' || (Array.isArray(model.inputModalities) && model.inputModalities.includes('image'));
        const visionBadge = isVision ? `<span class="badge badge-vision" style="margin-left:6px; font-size:10px; background:#4f46e5; color:#fff; padding:2px 6px; border-radius:4px;">Vision</span>` : '';

        return `
            <div class="model-item-selectable">
                <div class="catalog-item-info">
                    <div class="catalog-item-head">
                        <span class="model-item-name">${escapeHtml(model.name || model.id)}</span>
                        ${visionBadge}
                        <span class="model-item-provider">${escapeHtml(model.id)}</span>
                    </div>
                    <div class="catalog-item-meta">
                        <span>${t.t('catalog.context')}: ${contextLength}</span>
                        <span>${t.t('catalog.pointsIn')}: ${pointsIn}</span>
                        <span>${t.t('catalog.pointsOut')}: ${pointsOut}</span>
                    </div>
                </div>
                <button type="button" class="catalog-add-button"
                        data-catalog-id="${escapeHtml(model.id)}"
                        title="${t.t('catalog.add')}">
                    <i class="fas fa-plus"></i>
                </button>
            </div>
        `;
    }

    async addModel(catalogId, button) {
        if (this.adding.has(catalogId)) {
            return;
        }
        this.adding.add(catalogId);
        button.disabled = true;

        try {
            const response = await fetchWithAuth('/api/models/catalog', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                credentials: 'include',
                body: JSON.stringify({ catalogId: catalogId })
            });

            if (!response.ok) {
                const message = await response.text();
                throw new Error(message || `HTTP ${response.status}`);
            }

            button.innerHTML = '<i class="fas fa-check"></i>';
            button.classList.add('catalog-add-button-done');

            if (typeof ModelsView !== 'undefined' && ModelsView.instance) {
                ModelsView.instance().renderUserModels();
            }
            if (typeof ModelSelector !== 'undefined' && ModelSelector.instance) {
                ModelSelector.instance().syncModels();
            }
        } catch (error) {
            console.error('[ModelCatalogView] add failed', error);
            button.disabled = false;
            alert(`${t.t('catalog.addError')}: ${error.message}`);
        } finally {
            this.adding.delete(catalogId);
        }
    }
}

document.addEventListener('DOMContentLoaded', () => {
    ModelCatalogView.instance();
});