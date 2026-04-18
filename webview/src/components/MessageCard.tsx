import React, { forwardRef } from 'react';
import ReactMarkdown from 'react-markdown';
import { Prism as SyntaxHighlighter } from 'react-syntax-highlighter';
import { vscDarkPlus } from 'react-syntax-highlighter/dist/esm/styles/prism';
import { ConversationMessage, ToolUseBlock } from '../types';
import { TaskToolCard } from './TaskToolCard';
import { ToolInvocationBadge } from '@threadbase/ui';

const TASK_TOOL_NAMES = new Set(['Task', 'TodoWrite', 'TodoRead']);

interface Props {
    message: ConversationMessage;
}

export const MessageCard = forwardRef<HTMLDivElement, Props>(({ message }, ref) => {
    const roleLabel = message.type === 'user' ? 'You' : 'Claude';
    const meta = message.metadata;
    const hasMetadata = meta && (meta.model || meta.inputTokens != null || meta.outputTokens != null || meta.stopReason);

    // Separate Task/TodoWrite/TodoRead tool blocks from other tool blocks
    const taskBlocks = meta?.toolUseBlocks?.filter((b: ToolUseBlock) => TASK_TOOL_NAMES.has(b.name)) ?? [];
    const otherBlocks = meta?.toolUseBlocks?.filter((b: ToolUseBlock) => !TASK_TOOL_NAMES.has(b.name)) ?? [];

    return (
        <div className="message-card" data-role={message.type} ref={ref}>
            <div className="message-role-label">{roleLabel}</div>
            {taskBlocks.map((block: ToolUseBlock, i: number) => (
                <TaskToolCard key={block.id || i} block={block} />
            ))}
            {otherBlocks.length > 0 && (
                <ToolInvocationBadge blocks={otherBlocks} />
            )}
            {message.content ? (
                <ReactMarkdown
                    components={{
                        code({ node, className, children, ...props }: any) {
                            const match = /language-(\w+)/.exec(className || '');
                            return match ? (
                                <SyntaxHighlighter
                                    style={vscDarkPlus as any}
                                    language={match[1]}
                                    PreTag="div"
                                >
                                    {String(children).replace(/\n$/, '')}
                                </SyntaxHighlighter>
                            ) : (
                                <code className={className} {...props}>{children}</code>
                            );
                        }
                    }}
                >
                    {message.content}
                </ReactMarkdown>
            ) : null}
            {hasMetadata && (
                <div className="message-metadata-footer">
                    {meta.model && (
                        <span className="metadata-model" title={meta.model}>
                            {meta.model.length > 30 ? meta.model.substring(0, 30) + '…' : meta.model}
                        </span>
                    )}
                    {meta.inputTokens != null && (
                        <span className="metadata-tokens">in: {meta.inputTokens.toLocaleString()}</span>
                    )}
                    {meta.outputTokens != null && (
                        <span className="metadata-tokens">out: {meta.outputTokens.toLocaleString()}</span>
                    )}
                    {meta.stopReason && (
                        <span className="metadata-stop-reason">{meta.stopReason}</span>
                    )}
                </div>
            )}
        </div>
    );
});

MessageCard.displayName = 'MessageCard';
