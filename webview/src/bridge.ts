// Two-channel bridge:
//   React → Kotlin: window.__sendToKotlin(json)  — injected by Kotlin in onLoadEnd()
//   Kotlin → React: window.pluginBridge.postMessage(type, data) → window.__pluginMessageCallback
//
// postMessage retries until __sendToKotlin is available, covering the gap between
// React mount (useEffect) and Kotlin's onLoadEnd() injection.

export const bridge = {
    postMessage: (type: string, data?: unknown) => {
        const tryPost = () => {
            const sendToKotlin = (window as any).__sendToKotlin;
            if (sendToKotlin) {
                sendToKotlin(JSON.stringify({ type, data }));
            } else if ((window as any).acquireVsCodeApi) {
                // VSCode environment — backward compatibility
                const vscode = (window as any).acquireVsCodeApi();
                vscode.postMessage({ type, ...(typeof data === 'object' ? data : { data }) });
            } else {
                // Bridge not yet injected by Kotlin's onLoadEnd — retry in 50ms
                setTimeout(tryPost, 50);
            }
        };
        tryPost();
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
