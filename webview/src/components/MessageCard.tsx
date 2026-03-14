import React from 'react';
import ReactMarkdown from 'react-markdown';
import { Prism as SyntaxHighlighter } from 'react-syntax-highlighter';
import { vscDarkPlus } from 'react-syntax-highlighter/dist/esm/styles/prism';
import { ConversationMessage } from '../types';

interface Props {
    message: ConversationMessage;
}

export function MessageCard({ message }: Props) {
    const roleLabel = message.type === 'user' ? 'You' : 'Claude';

    return (
        <div className="message-card" data-role={message.type}>
            <div className="message-role-label">{roleLabel}</div>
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
        </div>
    );
}
