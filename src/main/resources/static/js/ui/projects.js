class Projects {
    static _instance = null;

    static instance() {
        if (!Projects._instance) {
            Projects._instance = new Projects();
        }
        return Projects._instance;
    }

    constructor() {
        if (Projects._instance) {
            return Projects._instance;
        }
        Projects._instance = this;

        this.controllerUrl = '/api/projects';
        this.projectSelect = document.getElementById('project-select');
        this.createButton = document.getElementById('btn-create');
        this.projectDetails = document.querySelector('.project-details');
        this.projectNameDisplay = document.querySelector('.project-name-display');
        this.fileGrid = document.querySelector('.file-grid');
        this.addFileButton = document.getElementById('btn-add-file');
        this.errorMessages = document.querySelector('.error-messages');
        this.currentProjectId = null;
        this.errorTimeout = null;

        this.initialize();
    }

    initialize() {
        this.loadProjects();
        this.setupEventListeners();
    }

    setupEventListeners() {
        if (this.createButton) {
            this.createButton.addEventListener('click', () => this.createProject());
        }
        if (this.projectSelect) {
            this.projectSelect.addEventListener('change', () => this.loadProjectDetails());
        }
        if (this.addFileButton) {
            this.addFileButton.addEventListener('click', () => this.handleFileUpload());
        }
    }

    populateProjectSelect(projects) {
        if (!this.projectSelect) return;
        this.projectSelect.innerHTML = `<option value="">${t.t("selectProject")}</option>`;
        projects.forEach(project => {
            const option = document.createElement('option');
            option.value = project.id;
            option.textContent = project.name;
            this.projectSelect.appendChild(option);
        });
    }

    async createProject() {
        const projectName = prompt(t.t("enterProjectName"));
        if (!projectName || !projectName.trim()) return;

        try {
            const response = await fetchWithAuth(`${this.controllerUrl}/create`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                },
                credentials: 'include',
                body: JSON.stringify({ name: projectName.trim() })
            });

            if (!response.ok) throw new Error('Failed to create project');

            const newProject = await response.json();

            await this.loadProjects();
            if (this.projectSelect) {
                this.projectSelect.value = newProject.id;
                await this.loadProjectDetails();
            }
        } catch (error) {
            this.showError(t.t("createProjectFailed"));
            console.error('Error:', error);
        }
    }

    async loadProjectDetails() {
        const projectId = this.projectSelect ? this.projectSelect.value : null;

        if (!projectId) {
            this.currentProjectId = null;
            if (this.projectNameDisplay) this.projectNameDisplay.textContent = '';
            if (this.fileGrid) this.fileGrid.innerHTML = '';
            return;
        }

        try {
            const response = await fetchWithAuth(`${this.controllerUrl}/${projectId}`, {
                headers: {
                    'Content-Type': 'application/json',
                },
                credentials: 'include'
            });
            if (!response.ok) throw new Error('Project not found');

            const project = await response.json();
            this.displayProjectDetails(project);
        } catch (error) {
            this.showError(t.t("projectNotExist"));
            console.error('Error:', error);
        }
    }

    displayProjectDetails(project) {
        this.currentProjectId = project.id;
        if (this.projectNameDisplay) {
            this.projectNameDisplay.textContent = project.name;
        }
        this.displayFiles(project.files || []);
    }

    async loadProjects() {
        try {
            const response = await fetchWithAuth(`${this.controllerUrl}`, {
                headers: {
                    'Content-Type': 'application/json',
                },
                credentials: 'include'
            });
            if (!response.ok) throw new Error('Failed to fetch projects');

            const projects = await response.json();
            this.populateProjectSelect(projects);
        } catch (error) {
            this.showError(t.t("noAccessToProject"));
            console.error('Error:', error);
        }
    }

    displayFiles(files) {
        if (!this.fileGrid) return;
        this.fileGrid.innerHTML = '';
        files.forEach(file => {
            const fileItem = new FileItem(file.id, this.currentProjectId);
            fileItem.createHtmlItem(file, this.fileGrid);
        });
    }

    async handleFileUpload() {
        const projectId = this.currentProjectId || (this.projectSelect ? this.projectSelect.value : null);
        if (!projectId) {
            this.showError(t.t("selectProject"));
            return;
        }

        const fileInput = document.createElement('input');
        fileInput.type = 'file';
        fileInput.onchange = async (e) => {
            const file = e.target.files[0];
            if (!file) return;

            const formData = new FormData();
            formData.append('file', file);

            try {
                const response = await fetchWithAuth('/api/files/upload', {
                    method: 'POST',
                    body: formData,
                    credentials: 'include'
                });

                if (!response.ok) throw new Error('Upload failed');

                const uploadedFileData = await response.json();
                await this.addFileToProject(uploadedFileData.id);

            } catch (error) {
                this.showError(t.t("addFileFailed"));
                console.error('Error:', error);
            }
        };
        fileInput.click();
    }

    async addFileToProject(fileId) {
        const projectId = this.currentProjectId || (this.projectSelect ? this.projectSelect.value : null);
        if (!projectId) return;

        try {
            const response = await fetchWithAuth(`${this.controllerUrl}/${projectId}/files`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                credentials: 'include',
                body: JSON.stringify({ fileId: fileId })
            });

            if (!response.ok) throw new Error('Failed to add file');

            const updatedProject = await response.json();
            this.displayFiles(updatedProject.files || []);
        } catch (error) {
            this.showError(t.t("addFileFailed"));
            console.error('Error:', error);
        }
    }

    async loadProjectFiles(projectId) {
        try {
            const response = await fetchWithAuth(`${this.controllerUrl}/${projectId}/files`, {
                headers: {
                    'Content-Type': 'application/json',
                },
                credentials: 'include'
            });
            if (!response.ok) throw new Error('Failed to fetch files');

            const files = await response.json();
            this.displayFiles(files || []);
        } catch (error) {
            this.showError(t.t("loadFilesFailed"));
            console.error('Error:', error);
        }
    }

    showError(message) {
        if (!this.errorMessages) return;

        if (this.errorTimeout) {
            clearTimeout(this.errorTimeout);
        }

        this.errorMessages.style.display = 'block';
        this.errorMessages.textContent = message;

        this.errorTimeout = setTimeout(() => {
            this.errorMessages.style.display = 'none';
        }, 3000);
    }

    async showFileContent(projectId, fileId) {
        try {
            const response = await fetchWithAuth(`/api/projects/${projectId}/files/${fileId}`, {
                credentials: 'include'
            });

            if (!response.ok) {
                throw new Error('Failed to download file');
            }

            const blob = await response.blob();
            const url = URL.createObjectURL(blob);
            window.open(url, '_blank');

            setTimeout(() => URL.revokeObjectURL(url), 60000);
        } catch (error) {
            this.showError(t.t("loadFilesFailed"));
            console.error('Error:', error);
        }
    }
}

Projects.instance();