export type MessageRole = 'human' | 'assistant';

export interface ConversationMeta {
    id: string;
    projectPath: string;
    firstHumanMessage: string | null;
    lastModified: number;       // epoch ms
    messageCount: number;
    model: string | null;
    sessionId: string;
    account: string | null;
}

// ContentBlock variants — match Kotlin sealed class @SerialName values
export type ContentBlock =
    | { type: 'text'; text: string }
    | { type: 'tool_use'; id: string; name: string; input: Record<string, unknown> }
    | { type: 'tool_result'; toolUseId: string; content: string | null; isError: boolean };

export interface ConversationMessage {
    role: MessageRole;
    content: ContentBlock[];
    timestamp: number | null;
}

export interface Conversation {
    meta: ConversationMeta;
    messages: ConversationMessage[];
}
