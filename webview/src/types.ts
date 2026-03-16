export type MessageRole = 'user' | 'assistant';

export interface ToolUseBlock {
    id: string;
    name: string;
    input: Record<string, unknown>;
}

export interface MessageMetadata {
    model: string | null;
    stopReason: string | null;
    inputTokens: number | null;
    outputTokens: number | null;
    cacheReadTokens: number | null;
    cacheCreationTokens: number | null;
    gitBranch: string | null;
    version: string | null;
    toolUses: string[] | null;
    toolUseBlocks: ToolUseBlock[] | null;
}

export interface ConversationMessage {
    type: MessageRole;
    content: string;
    timestamp: string;
    uuid: string | null;
    isToolResult: boolean | null;
    metadata: MessageMetadata | null;
}

export interface Conversation {
    id: string;
    filePath: string;
    projectPath: string;
    projectName: string;
    sessionId: string;
    sessionName: string;
    messages: ConversationMessage[];
    fullText: string;
    timestamp: string;
    messageCount: number;
    account: string;
}
