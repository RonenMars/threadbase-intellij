import React, { useEffect } from 'react';
import { bridge } from './bridge';

export default function App() {
    useEffect(() => {
        bridge.onMessage((message) => {
            console.log('[App] received message:', message.type);
        });
        // Send 'ready' after registering the callback so Kotlin knows
        // window.__pluginMessageCallback is set before it sends loadConversation
        bridge.postMessage('ready');
    }, []);

    return (
        <div style={{ padding: '16px', fontFamily: 'sans-serif' }}>
            <p>Claude Conversation Viewer — loading...</p>
        </div>
    );
}
