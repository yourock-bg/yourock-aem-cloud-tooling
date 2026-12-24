(function (document, window) {
    'use strict';

    const FORM_SELECTOR = '#content-publish-form';
    const OUTPUT_SELECTOR = '#sse-events-output';
    const ACTION_SELECT_SELECTOR = 'coral-select[name="action"]';
    const FILTER_CHECKBOX_NAMES = ['onlyActivated', 'ignoreDeactivated', 'onlyModified', 'dryRun'];
    const ACTION_INVALIDATE = 'invalidate';
    const DEFAULT_SERVLET_PATH = '/bin/tree/replication';

    function externalize(path) {
        return window.Granite && window.Granite.HTTP
            ? window.Granite.HTTP.externalize(path)
            : path;
    }

    function getTargetPage(form) {
        const formData = new FormData(form);
        const submittedPages = formData.getAll('targetPage')
            .map(function (value) { return String(value).trim(); })
            .filter(Boolean);

        if (submittedPages.length > 0) {
            return submittedPages[0];
        }

        const pageField = form.querySelector('#custom-pagefield');
        if (!pageField) {
            return '';
        }

        if (Array.isArray(pageField.values) && pageField.values.length > 0) {
            return String(pageField.values[0]).trim();
        }

        if (pageField.value) {
            return String(pageField.value).trim();
        }

        const textInput = pageField.querySelector('input:not([type="hidden"])');
        return textInput && textInput.value ? textInput.value.trim() : '';
    }

    function getReplicationAction(form) {
        const select = form.querySelector(ACTION_SELECT_SELECTOR);
        if (select) {
            if (select.value) {
                return String(select.value).trim();
            }
            if (select.selectedItem && select.selectedItem.value) {
                return String(select.selectedItem.value).trim();
            }
        }

        const formData = new FormData(form);
        const action = formData.get('action');
        return action ? String(action).trim() : '';
    }

    function setFilterCheckboxesVisibility(form, hidden) {
        for (const name of FILTER_CHECKBOX_NAMES) {
            const checkbox = form.querySelector('coral-checkbox[name="' + name + '"]');
            if (!checkbox) {
                continue;
            }
            const wrapper = checkbox.closest('.coral-Form-fieldwrapper') || checkbox;
            wrapper.hidden = hidden;
            wrapper.style.display = hidden ? 'none' : '';
        }
    }

    function isCheckboxChecked(form, name) {
        const checkbox = form.querySelector('coral-checkbox[name="' + name + '"]');
        if (checkbox) {
            return Boolean(checkbox.checked);
        }
        const input = form.querySelector('input[name="' + name + '"]');
        return input ? Boolean(input.checked) : false;
    }

    function clearEventsOutput(outputEl) {
        if (!outputEl) {
            return;
        }
        outputEl.textContent = '';
    }

    function formatEventSummary(eventName, data) {
        if (data && typeof data === 'object') {
            if (eventName === 'batch-published') {
                return 'Published ' + (data.publishedCount || 0) + ' items (batch size: ' + (data.batchSize || 0) + ')';
            }
            if (eventName === 'skipped') {
                const paths = Array.isArray(data) ? data : data.paths;
                const count = Array.isArray(paths) ? paths.length : 0;
                return 'Skipped ' + count + ' items';
            }
            if (eventName === 'complete') {
                return 'Completed ' + (data.rootPath || '') +
                    ' — published: ' + (data.published || 0) +
                    ', skipped: ' + (data.skipped || 0) +
                    ', failed: ' + (data.failed || 0);
            }
            if (eventName === 'error' && data.error) {
                return data.error;
            }
            return JSON.stringify(data);
        }
        return String(data);
    }

    function appendEventToOutput(outputEl, eventName, data) {
        if (!outputEl) {
            return;
        }

        const isNearBottom = outputEl.scrollHeight - outputEl.clientHeight - outputEl.scrollTop <= 24;

        const item = document.createElement('div');
        let modifier = '';
        if (eventName === 'complete') {
            modifier = ' sse-event-item--complete';
        } else if (eventName === 'error') {
            modifier = ' sse-event-item--error';
        } else if (eventName === 'info') {
            modifier = ' sse-event-item--info';
        } else if (eventName === 'skipped') {
            modifier = ' sse-event-item--skipped';
        }
        item.className = 'sse-event-item' + modifier;

        const header = document.createElement('div');
        header.className = 'sse-event-header';

        const badge = document.createElement('span');
        badge.className = 'sse-event-badge';
        badge.textContent = eventName;

        const summary = document.createElement('span');
        summary.textContent = formatEventSummary(eventName, data);

        header.appendChild(badge);
        header.appendChild(summary);
        item.appendChild(header);

        if (data && typeof data === 'object' && Array.isArray(data.paths) && data.paths.length > 0) {
            const pathList = document.createElement('ul');
            pathList.className = 'sse-event-paths';
            for (const path of data.paths) {
                const li = document.createElement('li');
                li.textContent = path;
                pathList.appendChild(li);
            }
            item.appendChild(pathList);
        }

        outputEl.appendChild(item);

        if (isNearBottom) {
            outputEl.scrollTop = outputEl.scrollHeight;
        }
    }

    function handleSseBlock(block, outputEl) {
        const lines = block.split('\n');
        let eventName = 'message';
        const dataLines = [];

        for (const line of lines) {
            if (!line || line.charAt(0) === ':') {
                continue;
            }
            if (line.indexOf('event:') === 0) {
                eventName = line.slice(6).trim() || 'message';
            } else if (line.indexOf('data:') === 0) {
                let value = line.slice(5);
                if (value.charAt(0) === ' ') {
                    value = value.slice(1);
                }
                dataLines.push(value);
            }
        }

        if (dataLines.length === 0) {
            return;
        }

        const rawData = dataLines.join('\n');
        let parsedData = rawData;
        try {
            parsedData = JSON.parse(rawData);
        } catch (e) {
            // Keep raw string when payload is not JSON
        }
        console.log('SSE event [' + eventName + ']:', parsedData);
        appendEventToOutput(outputEl, eventName, parsedData);
    }

    function readSseStream(response, outputEl) {
        const reader = response.body.getReader();
        const decoder = new TextDecoder('utf-8');
        let buffer = '';

        function processEvents(flush) {
            const normalized = buffer.replace(/\r\n/g, '\n').replace(/\r/g, '\n');
            const blocks = normalized.split('\n\n');
            buffer = flush ? '' : (blocks.pop() || '');

            for (const block of blocks) {
                if (block.trim()) {
                    handleSseBlock(block, outputEl);
                }
            }
        }

        function pump() {
            return reader.read().then(function (result) {
                if (result.done) {
                    buffer += decoder.decode();
                    processEvents(true);
                    return;
                }
                buffer += decoder.decode(result.value, { stream: true });
                processEvents(false);
                return pump();
            });
        }

        return pump();
    }

    function streamTreeReplication(endpoint, params, outputEl) {
        return fetch(externalize('/libs/granite/csrf/token.json'), {
            credentials: 'same-origin'
        })
            .then(function (csrfRes) {
                if (!csrfRes.ok) {
                    throw new Error('Failed to fetch CSRF token: ' + csrfRes.status);
                }
                return csrfRes.json();
            })
            .then(function (csrfData) {
                return fetch(externalize(endpoint), {
                    method: 'POST',
                    credentials: 'same-origin',
                    headers: {
                        'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8',
                        'Accept': 'text/event-stream',
                        'CSRF-Token': csrfData.token
                    },
                    body: params.toString()
                });
            })
            .then(function (response) {
                if (!response.ok || !response.body) {
                    return response.text().then(function (errorBody) {
                        throw new Error('HTTP error! status: ' + response.status + (errorBody ? ' - ' + errorBody : ''));
                    });
                }
                return readSseStream(response, outputEl);
            });
    }

    function initContentPublishForm() {
        const form = document.querySelector(FORM_SELECTOR);
        if (!form) {
            return;
        }

        const submitBtn = form.querySelector('#activateTreeBtn');
        const outputEl = document.querySelector(OUTPUT_SELECTOR);
        const actionSelect = form.querySelector(ACTION_SELECT_SELECTOR);

        function syncFilterCheckboxesVisibility() {
            setFilterCheckboxesVisibility(form, getReplicationAction(form) === ACTION_INVALIDATE);
        }

        if (actionSelect) {
            actionSelect.addEventListener('change', syncFilterCheckboxesVisibility);
            if (window.Coral && window.Coral.commons && typeof window.Coral.commons.ready === 'function') {
                window.Coral.commons.ready(actionSelect, syncFilterCheckboxesVisibility);
            }
        }
        syncFilterCheckboxesVisibility();

        form.addEventListener('submit', function (evt) {
            evt.preventDefault();

            const targetPage = getTargetPage(form);
            if (!targetPage) {
                const msg = 'Please select a target page before running tree replication.';
                console.error(msg);
                clearEventsOutput(outputEl);
                appendEventToOutput(outputEl, 'error', { error: msg });
                return;
            }

            const action = getReplicationAction(form);
            if (!action) {
                const msg = 'Please select a replication type before running.';
                console.error(msg);
                clearEventsOutput(outputEl);
                appendEventToOutput(outputEl, 'error', { error: msg });
                return;
            }

            const params = new URLSearchParams();
            params.set('action', action);
            params.set('targetPage', targetPage);
            if (action !== ACTION_INVALIDATE) {
                for (const name of FILTER_CHECKBOX_NAMES) {
                    params.set(name, String(isCheckboxChecked(form, name)));
                }
            }

            const actionLabel = action === ACTION_INVALIDATE ? 'invalidation' : 'activation';
            clearEventsOutput(outputEl);
            appendEventToOutput(outputEl, 'info', 'Starting ' + actionLabel + ' for ' + targetPage + '...');

            const endpoint = form.getAttribute('action') || DEFAULT_SERVLET_PATH;
            if (submitBtn) {
                submitBtn.disabled = true;
            }

            streamTreeReplication(endpoint, params, outputEl)
                .then(function () {
                    if (submitBtn) {
                        submitBtn.disabled = false;
                    }
                }, function (error) {
                    if (submitBtn) {
                        submitBtn.disabled = false;
                    }
                    console.error('Tree replication SSE request failed:', error);
                    appendEventToOutput(outputEl, 'error', { error: error.message || String(error) });
                });
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initContentPublishForm);
    } else {
        initContentPublishForm();
    }
})(document, window);
