import React, { useEffect, useState } from 'react';
import { bridge } from './bridge';
import { Conversation } from './types';
import { ConversationView } from './components/ConversationView';
import './index.css';

export default function App() {
    const [conversation, setConversation] = useState<Conversation | null>(null);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        bridge.onMessage((message) => {
            if (message.type === 'loadConversation') {
                try {
                    // message.data is a JSON string (Kotlin encodes Conversation as string)
                    const conv: Conversation = JSON.parse(message.data as string);
                    setConversation(conv);
                } catch (e) {
                    setError('Failed to parse conversation data');
                    console.error('[App] loadConversation parse error:', e);
                }
            }
        });

        // Signal to Kotlin that React app is ready; Kotlin will send loadConversation
        // Called after onMessage so the callback is registered before Kotlin can respond
        bridge.postMessage('ready');
    }, []);

    if (error) {
        return (
            <div style={{ padding: '16px', color: 'red' }}>
                <p>Error: {error}</p>
            </div>
        );
    }

    if (!conversation) {
        return (
            <div style={{ padding: '16px', color: 'var(--text-secondary)' }}>
                <p>Loading conversation...</p>
            </div>
        );
    }

    return <ConversationView conversation={conversation} />;
}
