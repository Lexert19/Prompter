class Settings {
    static _instance = null;

    static instance() {
        if (!Settings._instance) {
            Settings._instance = new Settings();
        }
        return Settings._instance;
    }

    constructor() {
        if (Settings._instance) {
            return Settings._instance;
        }
        Settings._instance = this;

        this.memory = false;
        this.temperature = 0.0;
        this.system = "";
        this.systemSwitch = false;
        this.project = "";
        this.projectsSwitch = false;
        this.activeHistory = false;
        this.thinkingEffort = "normal"
        this.useSharedKeys = false;
        this.openRouterProviderOrder = "";
        this.openRouterAllowFallbacks = true;
        this.includeAdvancedParams = false;
        this.useTools = false;
        this.enabledTools = [];
        this.communityNodeId = null;
        this.keyNames = new Set();

        this.provider = "OPENAI";
        this.providerStrategy = "OPENAI";
        this.url = "https://api.openai.com/v1/chat/completions";
        this.model = "gpt-4o-mini";
        this.type = "";

        this.key = "";
        this.models = [

        ];
        this.keys = "";

        this.load();
        this.loadKeys();

        this.initModels();
        this.initUI();
    }

    save() {
        const settingsToSave = {
            memory: this.memory,
            temperature: this.temperature,
            provider: this.provider,
            providerStrategy: this.providerStrategy,
            url: this.url,
            model: this.model,
            type: this.type,
            system: this.system,
            systemSwitch: this.systemSwitch,
            project: this.project,
            projectSwitch: this.projectSwitch,
            activeHistory: this.activeHistory,
            thinkingEffort: this.thinkingEffort,
            useSharedKeys: this.useSharedKeys,
            openRouterProviderOrder: this.openRouterProviderOrder,
            openRouterAllowFallbacks: this.openRouterAllowFallbacks,
            includeAdvancedParams: this.includeAdvancedParams,
            useTools: this.useTools,
            enabledTools: this.enabledTools,
            communityNodeId: this.communityNodeId,
        };
        localStorage.setItem("appSettings", JSON.stringify(settingsToSave));
    }

    load() {
        const savedSettings = JSON.parse(
            localStorage.getItem("appSettings") || "{}"
        );
        Object.assign(this, savedSettings);
    }

    change(event) {
        switch (event.target.name) {
            case "memory":
                Settings.instance().memory = event.target.checked;
                break;
            case "systemSwitch":
                Settings.instance().systemSwitch = event.target.checked;
                break;
            case "chatHistoryInput":
                Settings.instance().activeHistory = event.target.checked;
                break;
            case "projectSwitch":
                Settings.instance().projectSwitch = event.target.checked;
                break;
            case "system":
                Settings.instance().system = event.target.value;
                break;
            case "project":
                Settings.instance().project = event.target.value;
                break;
            case "temperature":
                Settings.instance().temperature = event.target.value / 100;
                break;
            case "useSharedKeys":
                Settings.instance().useSharedKeys = event.target.checked;
                break;
            case "openRouterProviderOrder":
                this.openRouterProviderOrder = event.target.value;
                break;
            case "openRouterAllowFallbacks":
                this.openRouterAllowFallbacks = event.target.checked;
                break;
        }

        this.save();
    }

    // changeModel(event) {
    //     const selectedModel = Settings.instance().models.find(
    //         (model) => model.name === event.target.value
    //     );
    //     if (selectedModel) {
    //         Settings.instance().model = selectedModel.name;
    //         Settings.instance().provider = selectedModel.provider;
    //         Settings.instance().providerStrategy = selectedModel.providerStrategy || selectedModel.provider;
    //         Settings.instance().url = selectedModel.url;
    //         Settings.instance().type = selectedModel.type;
    //         Settings.instance().key = Settings.instance().keys[selectedModel.provider];
    //     }
    //     this.save();
    // }



    initModels() {
        this.chatSettings = document.getElementById("chatSettings");
        this.chatSettings.classList.add("active");
        fetchWithAuth('/api/models/all-models', {
            method: 'GET',
            headers: {
                'Content-Type': 'application/json'
            },
            credentials: 'include'
        })
            .then(response => response.json())
            .then(models => {
            this.models = [...this.models, ...models.map(model => ({
                name: model.name,
                text: model.text || model.name,
                provider: model.provider,
                providerStrategy: model.providerStrategy || model.provider,
                url: model.url,
                type: model.type
            }))];
            const uniqueModels = [...new Map(this.models.map(model => [model.name, model])).values()];
            this.models = uniqueModels;
            this.models.sort((a, b) => a.text.localeCompare(b.text));
        })
            .catch(error => console.error('Error loading models:', error));
    }

    initUI() {
        document.getElementById("memory").checked = this.memory;
        //document.getElementById("chatHistoryInput").checked = this.activeHistory;
        document.getElementById("temperature").value = this.temperature * 100;
        document.getElementById("useSharedKeys").checked = this.useSharedKeys;
    }

    // loadKeys() {
    //     fetchWithAuth("/api/account/keys", {
    //         method: "GET",
    //         headers: {
    //             "Content-Type": "application/json",
    //         },
    //         credentials: "include",
    //     })
    //         .then((response) => {
    //         if (!response.ok) {
    //             throw new Error("Failed to fetch keys: " + response.statusText);
    //         }
    //         return response.json();
    //     })
    //         .then((keys) => {
    //         this.keys = Object.fromEntries(
    //             Object.entries(keys).map(([providerName, apiToken]) => [providerName.toUpperCase(), apiToken])
    //         );
    //
    //         this.key = this.provider ? (this.keys[this.provider.toUpperCase()] || "") : "";
    //     })
    //         .catch((error) => {
    //         console.error("Error loading keys:", error);
    //     });
    // }
    loadKeys() {
        fetchWithAuth("/api/account/keys", {
            method: "GET",
            credentials: "include",
        })
            .then((response) => {
                if (!response.ok) {
                    throw new Error("Failed to fetch keys: " + response.statusText);
                }
                return response.json();
            })
            .then((names) => {
                this.keyNames = new Set(names.map(n => n.toUpperCase()));
            })
            .catch((error) => {
                console.error("Error loading keys:", error);
            });
    }

    hasKeyFor(provider) {
        return !!provider && this.keyNames.has(provider.toUpperCase());
    }
}

document.addEventListener('DOMContentLoaded', function() {
    Settings.instance();
});
