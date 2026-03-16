import React, { useEffect, useRef } from 'react';
import { Conversation } from '../types';
import { MessageCard } from './MessageCard';

interface Props {
    conversation: Conversation;
    navigateToIndex: number | null;
}

export function ConversationView({ conversation, navigateToIndex }: Props) {
    const messageRefs = useRef<(HTMLDivElement | null)[]>([]);

    useEffect(() => {
        if (navigateToIndex === null) return;
        const el = messageRefs.current[navigateToIndex];
        if (!el) return;
        el.scrollIntoView({ behavior: 'smooth', block: 'start' });
        // Brief highlight pulse
        el.classList.add('message-highlight');
        const timer = setTimeout(() => el.classList.remove('message-highlight'), 1200);
        return () => clearTimeout(timer);
    }, [navigateToIndex]);

    return (
        <div className="conversation-container">
            {conversation.messages.map((message, index) => (
                <MessageCard
                    key={index}
                    message={message}
                    ref={(el) => { messageRefs.current[index] = el; }}
                />
            ))}
        </div>
    );
}
