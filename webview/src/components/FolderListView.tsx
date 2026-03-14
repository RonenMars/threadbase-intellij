import React, { useEffect, useState } from 'react';
import { bridge } from '../bridge';
import { FolderListEntry } from '../types';

function formatRelativeDate(timestamp: string): string {
    const diffMs = Date.now() - new Date(timestamp).getTime();
    const diffMin = Math.floor(diffMs / 60_000);
    if (diffMin < 1) return 'just now';
    if (diffMin < 60) return `${diffMin}m ago`;
    const diffHr = Math.floor(diffMin / 60);
    if (diffHr < 24) return `${diffHr}h ago`;
    return `${Math.floor(diffHr / 24)}d ago`;
}

export function FolderListView() {
    const [entries, setEntries] = useState<FolderListEntry[]>([]);

    useEffect(() => {
        bridge.onMessage((message) => {
            if (message.type === 'loadFolderList') {
                try {
                    const list: FolderListEntry[] = JSON.parse(message.data as string);
                    setEntries(list);
                } catch (e) {
                    console.error('[FolderListView] parse error:', e);
                }
            }
        });
        // Register handler first, then signal ready so Kotlin sends data
        bridge.postMessage('ready');
    }, []);

    const openConversation = (sessionId: string) => {
        bridge.postMessage('openConversation', { sessionId });
    };

    if (entries.length === 0) {
        return (
            <div style={{ padding: '16px', color: 'var(--text-secondary)' }}>
                <p>No conversations in this folder.</p>
            </div>
        );
    }

    return (
        <div className="folder-list-container" style={{ overflow: 'auto', height: '100%' }}>
            {entries.map((entry) => (
                <div
                    key={entry.meta.sessionId}
                    className={`folder-list-row${entry.isActive ? ' folder-list-row--active' : ''}`}
                    onClick={() => openConversation(entry.meta.sessionId)}
                    style={{
                        padding: '10px 14px',
                        borderBottom: '1px solid var(--border-color)',
                        cursor: 'pointer',
                        display: 'flex',
                        flexDirection: 'column',
                        gap: '4px',
                    }}
                >
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                        <span
                            className="row-title"
                            style={{
                                color: 'var(--text-primary)',
                                fontWeight: 500,
                                overflow: 'hidden',
                                textOverflow: 'ellipsis',
                                whiteSpace: 'nowrap',
                                maxWidth: '70%',
                            }}
                        >
                            {entry.meta.preview.slice(0, 60) || '(no preview)'}
                        </span>
                        <span style={{ display: 'flex', alignItems: 'center', gap: '6px' }}>
                            {entry.isActive && (
                                <span
                                    className="active-indicator"
                                    title="Active terminal session"
                                    style={{
                                        width: '8px',
                                        height: '8px',
                                        borderRadius: '50%',
                                        backgroundColor: '#4caf50',
                                        display: 'inline-block',
                                    }}
                                />
                            )}
                            <span className="row-date" style={{ color: 'var(--text-secondary)', fontSize: '0.8em' }}>
                                {formatRelativeDate(entry.meta.timestamp)}
                            </span>
                        </span>
                    </div>
                    <span className="row-count" style={{ color: 'var(--text-secondary)', fontSize: '0.75em' }}>
                        {entry.meta.messageCount} messages
                    </span>
                </div>
            ))}
        </div>
    );
}
