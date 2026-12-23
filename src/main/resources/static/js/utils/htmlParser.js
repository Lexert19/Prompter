class HtmlParser {
    constructor() {
        this.elements = [];
        this.bufferedText = "";
        this.blocks = [];
        this.previousBlocks = [];
        this.lines = [];
        this.blockElements = new Map();
        this.randomId = Math.floor(Math.random() * 1000000);
        this.nextBlockId = 0;
        this.processedLength = 0;
        this.incompleteLine = '';
        this.lastProcessedLine = 0;
        this._collapsedElements = new WeakSet();

        HtmlParser._installDelegatedClick();
    }

    static _installDelegatedClick() {
        if (HtmlParser._delegatedInstalled) return;
        HtmlParser._delegatedInstalled = true;

        let downPos = null;
        let isDrag = false;

        document.addEventListener('mousedown', (e) => {
            downPos = { x: e.clientX, y: e.clientY };
            isDrag = false;
        }, true);

        document.addEventListener('mousemove', (e) => {
            if (!downPos) return;
            if (Math.abs(e.clientX - downPos.x) > 5 ||
                Math.abs(e.clientY - downPos.y) > 5) {
                isDrag = true;
            }
        }, true);

        document.addEventListener('click', (e) => {
            if (isDrag) return;

            const copyBtn = e.target.closest('.code-copy-btn');
            if (copyBtn) {
                e.preventDefault();
                const codeEl = copyBtn.closest('.code-block')?.querySelector('pre code');
                if (codeEl) HtmlParser._copyCode(codeEl.textContent, copyBtn);
                return;
            }

            const thinkingEl = e.target.closest('.thinking');
            if (!thinkingEl) return;
            const contentEl = thinkingEl.querySelector('.thinking-content');
            if (!contentEl) return;

            const parser = ChatClient.instance?.().parser;
            if (!parser) return;
            parser.toggleThinkingBlock(null, contentEl);
        });
    }

    setRootElement(rootElement) {
        this.rootElement = rootElement;
    }

    clear() {
        this.lines = [];
        this.bufferedText = "";
        this.blocks = [];
        this.blockElements.clear();
        this.previousBlocks = [];
        this.nextBlockId = 0;
        this.processedLength = 0;
        this.incompleteLine = '';
        this.lastProcessedLine = 0;
    }

    parse(textFragment) {
        this.bufferedText += textFragment;

        const newData = this.bufferedText.slice(this.processedLength);
        this.processedLength = this.bufferedText.length;

        this.incompleteLine += newData;
        const parts = this.incompleteLine.split('\n');
        this.incompleteLine = parts.pop() || '';

        for (const text of parts) {
            const prev = this.lines[this.lines.length - 1] || { text: "", mode: "", fenceStack: [] };
            const { mode, fenceStack } = this.getLineState(prev, text);
            this.lines.push({ text, mode, fenceStack });
        }

        this.updateBlocks();
        this.renderChanges();
    }

    readLines() {
        const parts = this.bufferedText.split('\n');
        this.lines = [];
        for (let i = 0; i < parts.length; i++) {
            const text = parts[i];
            const prev = i === 0
                ? { text: "", mode: "", fenceStack: [] }
                : this.lines[i - 1];
            const { mode, fenceStack } = this.getLineState(prev, text);
            this.lines.push({ text, mode, fenceStack });
        }
        this.incompleteLine = '';
    }

    getLineMode(prevMode, text) {
        return this.getLineState({ mode: prevMode, fenceStack: [] }, text).mode;
    }

    getLineState(prev, text) {
        const prevMode = prev?.mode || "";
        const prevStack = prev?.fenceStack || [];
        const trimmed = text.trim();

        const fenceMatch = text.match(/^ *(`{3,})(.*)$/);
        const inCode = prevStack.length > 0;
        const inThinking = prevMode === 'START_THINKING' || prevMode === 'THINKING';

        if (inCode) {
            if (fenceMatch) {
                const tickLen = fenceMatch[1].length;
                const info = fenceMatch[2].trim();
                const topLen = prevStack[prevStack.length - 1];

                if (info === '' && tickLen >= topLen) {
                    const nextStack = [...prevStack];
                    while (nextStack.length > 0 && nextStack[nextStack.length - 1] < tickLen) {
                        nextStack.pop();
                    }
                    if (nextStack.length > 0 && nextStack[nextStack.length - 1] <= tickLen) {
                        nextStack.pop();
                    }

                    return nextStack.length === 0
                        ? { mode: "STOP_CODE", fenceStack: [] }
                        : { mode: "CODE", fenceStack: nextStack };
                }

                if (info !== '' && !info.includes('`')) {
                    return { mode: "CODE", fenceStack: [...prevStack, tickLen] };
                }
            }
            return { mode: "CODE", fenceStack: prevStack };
        }

        if (inThinking) {
            if (/^<\/think>\s*$/.test(trimmed)) {
                return { mode: "STOP_THINKING", fenceStack: [] };
            }
            return { mode: "THINKING", fenceStack: [] };
        }

        if (/^<think>\s*$/.test(trimmed)) {
            return { mode: "START_THINKING", fenceStack: [] };
        }

        if (fenceMatch && !fenceMatch[2].includes('`')) {
            return { mode: "START_CODE", fenceStack: [fenceMatch[1].length] };
        }

        let mode = "NORMAL";
        if (text.startsWith("###") || text.startsWith("##")) mode = "HEADER3";
        else if (text.startsWith("---")) mode = "LINE";
        else if (text.startsWith("|")) mode = "ROW";
        else if (text.startsWith("        *") || text.startsWith("        -")) mode = "LISTITEM3";
        else if (text.startsWith("    *") || text.startsWith("    -")) mode = "LISTITEM2";
        else if (text.startsWith("     -")) mode = "LISTITEM3DEEPSEEK";
        else if (text.startsWith("   -")) mode = "LISTITEM2DEEPSEEK";
        else if (text.startsWith("* ") || text.startsWith("- ")) mode = "LISTITEM";

        return { mode, fenceStack: [] };
    }

    updateBlocks() {
        this.blocks = [];
        this.nextBlockId = 0;

        for (let i = 0; i < this.lines.length; i++) {
            this._applyLine(this.lines[i], false);
        }

        if (this.incompleteLine) {
            const prev = this.lines[this.lines.length - 1] || { text: "", mode: "", fenceStack: [] };
            const { mode: pendingMode } = this.getLineState(prev, this.incompleteLine);
            this._applyLine({ text: this.incompleteLine, mode: pendingMode }, true);
        }

        this.lastProcessedLine = this.lines.length;
    }

    _applyLine(line, isPending) {
        const currentBlock = this.blocks[this.blocks.length - 1];
        switch (line.mode) {
            case 'START_THINKING':
                this.blocks.push({ id: this.nextBlockId++, type: 'THINKING', content: '', closed: false });
                break;

            case 'STOP_THINKING':
                if (currentBlock && currentBlock.type === 'THINKING' && !isPending) {
                    currentBlock.closed = true;
                }
                break;

            case 'START_CODE':
                this.blocks.push({
                    id: this.nextBlockId++,
                    type: 'CODE',
                    content: '',
                    language: line.text.replace(/^ *`+/, '').trim() || null,
                    closed: false
                });
                break;

            case 'STOP_CODE':
                if (currentBlock && currentBlock.type === 'CODE' && !isPending) {
                    currentBlock.closed = true;
                }
                break;

            case 'CODE':
                if (currentBlock && currentBlock.type === 'CODE' && !isPending) {
                    currentBlock.content += line.text + "\n";
                }
                break;

            case 'THINKING':
                if (currentBlock && currentBlock.type === 'THINKING') {
                    if (isPending) currentBlock.content += line.text;
                    else currentBlock.content += line.text + "\n";
                }
                break;

            case 'NORMAL':
                if (line.text) {
                    this.blocks.push({
                        id: this.nextBlockId++,
                        type: 'NORMAL',
                        content: line.text,
                        closed: !isPending
                    });
                }
                break;

            case 'ROW':
            case 'LISTITEM':
            case 'LISTITEM2':
            case 'LISTITEM2DEEPSEEK':
            case 'LISTITEM3':
            case 'LISTITEM3DEEPSEEK':
            case 'LINE':
            case 'HEADER2':
            case 'HEADER3':
                this.blocks.push({
                    id: this.nextBlockId++,
                    type: line.mode,
                    content: line.text,
                    closed: !isPending
                });
                break;
        }
    }

    renderStrongs(content) {
        const withoutHtmlContent = this.escapeHtml(content);
        let formattedContent = withoutHtmlContent.replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>');
        formattedContent = formattedContent.replace(/\*(.*?)\*/g, '<em>$1</em>');
        return formattedContent;
    }

    renderBlock(block) {
        return `<div id="block-${block.id}">${this.renderBlockToHtmlString(block)}</div>`;
    }

    renderBlockToHtmlString(block) {
        let content = "";
        let withoutHtmlContent = "";
        switch (block.type) {
            case 'NORMAL':
                withoutHtmlContent = this.escapeHtml(block.content);
                content = this.renderStrongs(block.content)
                return `<p>${content}</p>`;
            case 'RAW':
                withoutHtmlContent = this.escapeHtml(block.content);
                return `${withoutHtmlContent}`;
            case 'THINKING': {
                const domId = `${this.randomId}-${block.id}`;
                return `<div class="thinking" style="cursor:pointer"><button class="clear-button p-0 bg-transparent" data-thinking-toggle="${block.id}"><h4>Thinking:</h4></button><p class="thinking-content" id="thinkingContent-${domId}" style="max-height:70px">${this.escapeHtml(block.content)}</p></div>\n`;
            }
            case 'CODE': {
                const langClass = block.language ? ` class="language-${block.language}"` : '';
                const copyLabel = (typeof t !== 'undefined' && t.t) ? t.t('copy') : 'Copy';
                return `<div class="code-block">
                    <button class="code-copy-btn" type="button" title="${copyLabel}">
                        <i class="fas fa-copy" aria-hidden="true"></i>
                        <span class="code-copy-label">${copyLabel}</span>
                    </button>
                    <pre><code${langClass}>${this.escapeHtml(block.content)}</code></pre>
                </div>\n`;
            }
            case 'HEADER2':
                return `<h2>${this.escapeHtml(block.content.substring(3).trim())}</h2>\n`;
            case 'HEADER3':
                content = this.renderStrongs(block.content.substring(3).trim())
                return `<h3>${content}</h3>`;
            case 'LISTITEM':
                content = this.renderStrongs(block.content.substring(2).trim())
                return `<li class="ml-1">${content}</li>`;
            case 'LISTITEM2':
                content = this.renderStrongs(block.content.substring(5).trim())
                return `<li class="ml-2">${content}</li>`;
            case 'LISTITEM2DEEPSEEK':
                content = this.renderStrongs(block.content.substring(4).trim())
                return `<li class="ml-2">${content}</li>`;
            case 'LISTITEM3':
                content = this.renderStrongs(block.content.substring(9).trim())
                return `<li class="ml-3">${content}</li>`;
            case 'LISTITEM3DEEPSEEK':
                content = this.renderStrongs(block.content.substring(6).trim())
                return `<li class="ml-3">${content}</li>`;
            case 'LINE':
                return `<div class="line"></div>`;
            case 'ROW':
                let rowContent = block.content.trim();
                if (rowContent.startsWith('|') && rowContent.endsWith('|')) {
                    rowContent = rowContent.substring(1, rowContent.length - 1);
                }

                let cells = rowContent.split('|').map(cell => cell.trim());
                cells = cells.filter(cell => !cell.includes('---'));

                const cellHtml = cells.map(cell => `<div class="border-blue p-1 w-100 text-break">${this.renderStrongs(cell)}</div>`).join('');

                return `<div class="d-flex">${cellHtml}</div>`;
            default:
                return '';
        }
    }

    toggleThinkingBlock(blockId, contentElOverride) {
        const el = contentElOverride;
        if (!el) return;

        const isCollapsed = !el.classList.contains("show");

        if (isCollapsed) {
            this._collapsedElements.delete(el);
            el.classList.add("show");
            el.style.maxHeight = el.scrollHeight + "px";
            el.addEventListener("transitionend", (e) => {
                if (e.propertyName !== "max-height") return;
                if (this._collapsedElements.has(el)) return;
                el.style.maxHeight = "none";
            }, { once: true });
        } else {
            this._collapsedElements.add(el);
            if (el.style.maxHeight === "none" || el.style.maxHeight === "") {
                el.style.maxHeight = el.scrollHeight + "px";
            }
            void el.offsetHeight;
            el.classList.remove("show");
            el.style.maxHeight = "70px";
        }
    }

    _removeStaleBlocks(newBlockMap) {
        for (const [id, element] of this.blockElements.entries()) {
            if (!newBlockMap.has(id)) {
                element.remove();
                this.blockElements.delete(id);
            }
        }
    }

    _highlightCodeBlock(parentElement) {
        const codeElement = parentElement.querySelector('pre code');
        if (codeElement) {
            delete codeElement.dataset.highlighted;
            hljs.highlightElement(codeElement);
        }
    }

    _updateExistingBlock(existingElement, newBlock, oldBlock) {
        if (!oldBlock || oldBlock.content !== newBlock.content || oldBlock.type !== newBlock.type) {
            if (newBlock.type === 'THINKING') {
                const contentEl = existingElement.querySelector('.thinking-content');
                if (contentEl) {
                    const isCollapsed = !contentEl.classList.contains("show");
                    contentEl.innerHTML = this.escapeHtml(newBlock.content);

                    if (isCollapsed) {
                        contentEl.classList.remove("show");
                        contentEl.style.maxHeight = "70px";
                    } else {
                        if (contentEl.style.maxHeight !== "none" && contentEl.style.maxHeight !== "") {
                            contentEl.style.maxHeight = contentEl.scrollHeight + "px";
                        }
                    }
                    return;
                }
            }
            existingElement.innerHTML = this.renderBlockToHtmlString(newBlock);
            if (newBlock.type === 'CODE') {
                this._highlightCodeBlock(existingElement);
            }
        }
    }

    _createNewBlockElement(newBlock) {
        const newElement = document.createElement('div');
        newElement.id = `block-${newBlock.id}`;
        newElement.innerHTML = this.renderBlockToHtmlString(newBlock);
        return newElement;
    }

    _handleNewBlock(newBlock, currentDomNode) {
        const newElement = this._createNewBlockElement(newBlock);
        this.rootElement.insertBefore(newElement, currentDomNode);
        this.blockElements.set(newBlock.id, newElement);

        if (newBlock.type === 'CODE') {
            this._highlightCodeBlock(newElement);
        }
        return newElement.nextSibling;
    }

    _handleExistingBlock(existingElement, newBlock, oldBlock, currentDomNode) {
        this._updateExistingBlock(existingElement, newBlock, oldBlock);
        if (currentDomNode !== existingElement) {
            this.rootElement.insertBefore(existingElement, currentDomNode);
        }
        return existingElement.nextSibling;
    }

    renderChanges() {
        if (!this.rootElement) return;
        const chatContainer = document.getElementById('chatMessages') || this.rootElement.closest('.chat-messages');

        const newMap = new Map(this.blocks.map(b => [b.id, b]));
        this._removeStaleBlocks(newMap);

        let node = this.rootElement.firstChild;
        for (let i = 0; i < this.blocks.length; i++) {
            const block = this.blocks[i];
            const old = this.previousBlocks.find(b => b.id === block.id);
            let el = this.blockElements.get(block.id);

            if (el && block.closed && old && old.content === block.content) {
                node = el.nextSibling;
                continue;
            }
            if (el) {
                this._updateExistingBlock(el, block, old);
                if (node !== el) this.rootElement.insertBefore(el, node);
                node = el.nextSibling;
            } else {
                el = this._createNewBlockElement(block);
                this.rootElement.insertBefore(el, node);
                this.blockElements.set(block.id, el);
                if (block.type === 'CODE' && block.closed) this._highlightCodeBlock(el);
            }
        }
        this.previousBlocks = this.blocks.map(b => ({ ...b }));

        const shouldScroll = ChatView.instance().shouldAutoScroll;
        requestAnimationFrame(() => {
            if (!shouldScroll) {
                chatContainer.scrollTop = chatContainer.scrollHeight;
            }
        });
    }

    restoreHighlights() {
        if (!this.rootElement) return;
        this.rootElement.querySelectorAll('pre code').forEach(code => {
            delete code.dataset.highlighted;
            hljs.highlightElement(code);
        });
    }

    escapeHtml(text) {
        return text
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#039;");
    }

    parseToHtml(fullText) {
        this.clear();
        this.bufferedText = fullText;
        this.readLines();
        this.processedLength = this.bufferedText.length;
        this.updateBlocks();

        const htmlResult = this.blocks.map(block => {
            return this.renderBlockToHtmlString(block);
        }).join('');

        return htmlResult;
    }

    static _copyCode(text, button) {
        const labelEl = button.querySelector('.code-copy-label') || button;
        const original = labelEl.textContent;

        const markCopied = () => {
            const copiedLabel = (typeof t !== 'undefined' && t.t) ? t.t('copied') : 'Copied!';
            labelEl.textContent = copiedLabel;
            button.classList.add('copied');
            setTimeout(() => {
                labelEl.textContent = original;
                button.classList.remove('copied');
            }, 1500);
        };

        if (navigator.clipboard?.writeText) {
            navigator.clipboard.writeText(text)
                .then(markCopied)
                .catch(err => {
                    console.warn('[HtmlParser] clipboard.writeText failed', err);
                    if (HtmlParser._fallbackCopy(text)) markCopied();
                });
        } else if (HtmlParser._fallbackCopy(text)) {
            markCopied();
        }
    }

    static _fallbackCopy(text) {
        try {
            const ta = document.createElement('textarea');
            ta.value = text;
            ta.style.cssText = 'position:fixed;top:0;left:0;opacity:0;';
            document.body.appendChild(ta);
            ta.focus();
            ta.select();
            const ok = document.execCommand('copy');
            document.body.removeChild(ta);
            return ok;
        } catch (_) { return false; }
    }
}