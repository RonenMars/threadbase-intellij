// Bridge initialization race condition: Kotlin injects window.pluginBridge only in
// onLoadEnd(), which fires after React modules have already loaded. Reading
// window.pluginBridge at module load time always sees undefined. Instead, read it
// lazily at call time so that when App.tsx calls bridge.onMessage() on mount it
// registers window.__pluginMessageCallback directly (which Kotlin calls after injection),
// and bridge.postMessage('ready') works after onLoadEnd fires.

export const bridge = {
    postMessage: (type: string, data?: unknown) => {
        const b = (window as any).pluginBridge;
        if (b) {
            b.postMessage(type, data);
        } else if ((window as any).acquireVsCodeApi) {
            // VSCode environment — backward compatibility
            const vscode = (window as any).acquireVsCodeApi();
            vscode.postMessage({ type, ...(typeof data === 'object' ? data : { data }) });
        } else {
            console.log('[bridge] postMessage:', type, data);
        }
    },
    onMessage: (callback: (message: { type: string; [key: string]: unknown }) => void) => {
        // Register the callback as window.__pluginMessageCallback so Kotlin can call it
        // directly after onLoadEnd() injects window.pluginBridge
        (window as any).__pluginMessageCallback = callback;

        // VSCode environment — backward compatibility
        if ((window as any).acquireVsCodeApi) {
            window.addEventListener('message', (e) => callback(e.data));
        }
    }
};
