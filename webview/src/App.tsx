import React, { useEffect, useRef, useState } from 'react';
import { bridge } from './bridge';
import { Conversation } from './types';
import { ConversationView } from './components/ConversationView';
import './index.css';

export default function App() {
    const [conversation, setConversation] = useState<Conversation | null>(null);
    const [error, setError] = useState<string | null>(null);
    const [navigateToIndex, setNavigateToIndex] = useState<number | null>(null);

    useEffect(() => {
        bridge.onMessage((message) => {
            if (message.type === 'loadConversation') {
                try {
                    const conv: Conversation = JSON.parse(message.data as string);
                    setConversation(conv);
                    setNavigateToIndex(null);
                } catch (e) {
                    setError('Failed to parse conversation data');
                    console.error('[App] loadConversation parse error:', e);
                }
            } else if (message.type === 'navigate') {
                const index = parseInt(message.data as string, 10);
                if (!isNaN(index)) {
                    setNavigateToIndex(index);
                }
            }
        });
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

    return <ConversationView conversation={conversation} navigateToIndex={navigateToIndex} />;
}
