import React from 'react';
import { Conversation } from '../types';
import { MessageCard } from './MessageCard';

interface Props {
    conversation: Conversation;
}

export function ConversationView({ conversation }: Props) {
    return (
        <div className="conversation-container">
            {conversation.messages.map((message, index) => (
                <MessageCard key={index} message={message} />
            ))}
        </div>
    );
}
