import React, { useEffect, useState } from 'react';
import { bridge } from './bridge';
import { Conversation } from './types';
import { ConversationView } from './components/ConversationView';
import { FolderListView } from './components/FolderListView';
import './index.css';

function getViewParam(): string {
    return new URLSearchParams(window.location.search).get('view') ?? 'conversation';
}

export default function App() {
    const view = getViewParam();
    const [conversation, setConversation] = useState<Conversation | null>(null);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        bridge.onMessage((message) => {
            if (message.type === 'loadConversation') {
                try {
                    const conv: Conversation = JSON.parse(message.data as string);
                    setConversation(conv);
                } catch (e) {
                    setError('Failed to parse conversation data');
                    console.error('[App] loadConversation parse error:', e);
                }
            }
            // loadFolderList is handled inside FolderListView component directly
        });

        // For conversation view: send ready to trigger Kotlin to send loadConversation
        // For folder-list view: FolderListView sends ready after its own onMessage is set up
        if (view !== 'folder-list') {
            bridge.postMessage('ready');
        }
    }, []);

    if (view === 'folder-list') {
        return <FolderListView />;
    }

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
