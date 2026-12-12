class AccountView{
    static _instance = null;

    static instance() {
        if (!AccountView._instance) {
            AccountView._instance = new AccountView();
        }
        return AccountView._instance;
    }


    constructor(){
        if (AccountView._instance) {
            return AccountView._instance;
        }
        AccountView._instance = this;

        document.addEventListener('DOMContentLoaded', () => {
            const select = document.getElementById('languageSelect');
            if (select) {
                const lang = getCookie('lang') || 'pl';
                select.value = lang;
            }
            this.loadUserStats();
        });
    }

    changeLanguage(lang) {
        document.cookie = `lang=${lang}; path=/; max-age=31536000`;
        location.reload();
    }

    async loadUserStats() {
        try {
            const response = await fetchWithAuth('/api/user', { credentials: 'include' });
            if (response.ok) {
                const data = await response.json();
                const pointsSpan = document.getElementById('userPoints');
                if (pointsSpan) {
                    pointsSpan.textContent = data.points;
                }
            }
        } catch (error) {
            console.error('Failed to load points:', error);
        }
    }

    async openAddKeyModal() {
        const content = `
            <div class="d-flex flex-column">
                <label class="mb-2">${t.t("savedKeys")}</label>
                <div id="keysListContainer" class="mb-3">
                    <p class="text-secondary small">${t.t("loadingKeys")}</p>
                </div>
                <hr>
                <form id="keyForm" class="d-flex flex-column" autocomplete="off">
                    <label for="keyName">${t.t("keyName")}</label>
                    <input type="text" id="keyName" name="keyName" class="mb-05" required>
                    <label for="keyValue">${t.t("keyValue")}</label>
                    <input type="text" id="keyValue" name="keyValue" class="mb-05" required>
                    <button class="rounded-1 mt-2 ms-auto" type="submit">${t.t("save")}</button>
                </form>
            </div>
        `;
        Modal.instance().open(t.t("addApiKey"), content, null);

        this.attachKeyFormHandler();
        this.loadKeysIntoModal();
    }

    attachKeyFormHandler() {
        const form = document.getElementById('keyForm');
        if (!form) return;
        form.addEventListener('submit', (e) => {
            e.preventDefault();
            const fd = new FormData(form);
            this.saveKey(fd.get('keyName'), fd.get('keyValue'));
        });
    }

    async loadKeysIntoModal() {
        const container = document.getElementById('keysListContainer');
        if (!container) return;
        try {
            const response = await fetchWithAuth('/api/account/keys', {
                credentials: 'include'
            });
            if (!response.ok) throw new Error(`HTTP ${response.status}`);
            const data = await response.json();

            const names = Array.isArray(data) ? data : Object.keys(data);

            if (!names.length) {
                container.innerHTML = `
                    <p class="text-secondary small">
                        ${t.t("noKeys")}
                    </p>`;
                return;
            }

            container.innerHTML = `
                <ul class="list-unstyled mb-0">
                    ${names.map(n => `
                        <li class="d-flex align-items-center justify-content-between mb-2 p-2 rounded-1"
                            style="background: rgba(255,255,255,0.05);">
                            <span>
                                <i class="fas fa-key me-2"></i>
                                <strong>${escapeHtml(n)}</strong>
                            </span>
                            <button type="button" class="rounded-1"
                                    data-key-name="${escapeHtml(n)}"
                                    onclick="AccountView.instance().deleteKey(this.dataset.keyName)"
                                    title="${t.t("delete")}">
                                <i class="fas fa-trash"></i>
                            </button>
                        </li>
                    `).join('')}
                </ul>
            `;
        } catch (e) {
            console.error('Failed to load key names:', e);
            container.innerHTML = `
                <p class="text-danger small">
                    ${t.t("errorLoadingKeys")}
                </p>`;
        }
    }

    async saveKey(keyName, keyValue) {
        if (!keyName || !keyValue) {
            alert(t.t("fillBothFields"));
            return;
        }
        try {
            const response = await fetchWithAuth(
                `/api/account/save-key/${encodeURIComponent(keyName)}`,
                {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    credentials: 'include',
                    body: keyValue,
                }
            );
            if (!response.ok) throw new Error(`HTTP ${response.status}`);

            Settings.instance().loadKeys();
            this.loadKeysIntoModal();

            const form = document.getElementById('keyForm');
            if (form) form.reset();
            document.getElementById('keyName')?.focus();
        } catch (error) {
            console.error('Error saving key:', error);
            alert((t.t("errorSavingKey")) + error.message);
        }
    }

    async deleteKey(keyName) {
        if (!confirm(`${t.t("confirmDeleteKey")} ${keyName}?`)) return;
        try {
            const response = await fetchWithAuth('/api/account/delete-key', {
                method: 'POST',
                headers: { 'Content-Type': 'text/plain' },
                credentials: 'include',
                body: keyName,
            });
            if (!response.ok) {
                const errText = await response.text().catch(() => '');
                throw new Error(`HTTP ${response.status}${errText ? ' – ' + errText : ''}`);
            }

            Settings.instance().loadKeys();
            this.loadKeysIntoModal();
        } catch (e) {
            console.error('Error deleting key:', e);
            alert((t.t("errorDeletingKey")) + e.message);
        }
    }

    openChangePasswordModal() {
        const content = `
            <form  class="d-flex flex-column" id="passwordForm">
                <label for="newPassword">${t.t("newPassword")}</label>
                <input type="password" id="newPassword" name="newPassword" class="mb-05" required>
                <label for="confirmPassword">${t.t("confirmPassword")}</label>
                <input type="password" id="confirmPassword" name="confirmPassword" class="mb-05" required>
                <button class="rounded-1 mt-2 ms-auto" type="submit">${t.t("changePassword")}</button>
            </form>
        `;
        Modal.instance().open(t.t("changePassword"), content, (formData) => {
            this.setNewPassword(formData.get('newPassword'), formData.get('confirmPassword'));
        });
    }

    openAddSharedKeyModal() {
        const content = `
        <form id="sharedKeyForm" class="d-flex flex-column">
            <label for="sharedKeyProvider">${t.t("provider")}</label>
            <input type="text" id="sharedKeyProvider" name="provider" class="mb-05" required placeholder="np. GROQ, OPENAI">

            <label for="sharedKeyValue">${t.t("keyValue")}</label>
            <input type="text" id="sharedKeyValue" name="keyValue" class="mb-05" required placeholder="klucz API">

            <button class="rounded-1 mt-2 ms-auto" type="submit">${t.t("add")}</button>
        </form>
    `;
        Modal.instance().open(t.t("addSharedApiKey"), content, (formData) => {
            this.saveSharedKey(formData.get('provider'), formData.get('keyValue'));
        });
    }

    async saveSharedKey(provider, keyValue) {
        try {
            const response = await fetchWithAuth('/api/admin/shared-keys', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ provider, keyValue })
            });
            if (!response.ok) throw new Error('Save error');
            const data = await response.json();
            alert(t.t("keySaved"));
            Modal.instance().close();
            if (window.adminSharedKeys) window.adminSharedKeys.loadKeys();
        } catch (error) {
            alert(t.t("errorSavingKey") + error.message);
        }
    }


    saveKey(){
        const keyName = document.getElementById("keyName");
        const keyValue = document.getElementById("keyValue");

        const url = "/api/account/save-key/"+keyName.value;

        fetchWithAuth(url, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
            },
            body: keyValue.value,
        })
            .then(response => {
            if (!response.ok) {
                throw new Error('Network response was not ok');
            }
            return response.text();
        })
            .then(data => {
            console.log(data);
            Settings.instance().loadKeys();
            Modal.instance().close();
        })
            .catch(error => {
            console.error('There was a problem with the fetch operation:', error);
            alert(t.t("errorSavingKey") + error.message);
        });
    }


    setNewPassword(){
        const newPass = document.getElementById('newPassword').value;
        const confirmPass = document.getElementById('confirmPassword').value;

        if (!newPass || !confirmPass) {
            alert(t.t("fillBothFields"));
            return;
        }

        if (newPass !== confirmPass) {
            alert(t.t("passwordsNotMatch"));
            return;
        }

        fetchWithAuth('/api/account/change-password', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
            },
            body: JSON.stringify({
                newPassword: newPass,
                confirmPassword: confirmPass

            }),
            credentials: 'include'
        })
            .then(response => {
            if (!response.ok) {
                return response.text().then(text => { throw new Error(text) });
            }
            return response.text();
        })
            .then(data => {
            alert(t.t("passwordChanged"));
            Modal.instance().close();
            document.getElementById('newPassword').value = '';
            document.getElementById('confirmPassword').value = '';
        })
            .catch(error => {
            console.error("Error:", error);
            alert(`${t.t("passwordChangeError")}${error.message}`);
        });
    }

    async logout() {
        try {
            await fetch('/auth/logout', {
                method: 'POST',
                credentials: 'include'
            });
        } catch (e) {
        }
        localStorage.removeItem('jwt_token');
        window.location.href = '/auth/login';
    }
}

AccountView.instance();