import React from 'react';
import ReactMarkdown from 'react-markdown';
import { Prism as SyntaxHighlighter } from 'react-syntax-highlighter';
import { vscDarkPlus } from 'react-syntax-highlighter/dist/esm/styles/prism';
import { ConversationMessage, ContentBlock } from '../types';
import { ToolCallCard } from './ToolCallCard';

interface Props {
    message: ConversationMessage;
}

export function MessageCard({ message }: Props) {
    const roleLabel = message.role === 'human' ? 'You' : 'Claude';

    return (
        <div className="message-card" data-role={message.role}>
            <div className="message-role-label">{roleLabel}</div>
            {message.content.map((block, i) => (
                <ContentBlockView key={i} block={block} />
            ))}
        </div>
    );
}

function ContentBlockView({ block }: { block: ContentBlock }) {
    switch (block.type) {
        case 'text':
            return (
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
                    {block.text}
                </ReactMarkdown>
            );
        case 'tool_use':
        case 'tool_result':
            return <ToolCallCard block={block} />;
        default:
            return null;
    }
}
