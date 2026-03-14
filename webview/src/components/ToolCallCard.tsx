import React, { useState } from 'react';
import { ContentBlock } from '../types';

interface Props {
    block: ContentBlock & { type: 'tool_use' | 'tool_result' };
}

// Tool names that map to recognizable display names
const TOOL_DISPLAY_NAMES: Record<string, string> = {
    'bash': 'Bash',
    'read_file': 'Read File',
    'write_file': 'Write File',
    'str_replace_editor': 'Edit File',
    'str_replace': 'Edit File',
    'list_directory': 'List Directory',
};

export function ToolCallCard({ block }: Props) {
    const [resultExpanded, setResultExpanded] = useState(false);

    if (block.type === 'tool_use') {
        const displayName = TOOL_DISPLAY_NAMES[block.name] ?? block.name;
        const inputStr = JSON.stringify(block.input, null, 2);

        return (
            <div className="tool-call-card">
                <div className="tool-call-header">
                    <span>⚡</span>
                    <span>{displayName}</span>
                </div>
                <div className="tool-call-body">{inputStr}</div>
            </div>
        );
    }

    // tool_result — collapsed by default (VIEW-05)
    const hasContent = block.content && block.content.length > 0;
    const label = block.isError ? '✗ Error' : '✓ Result';

    return (
        <div className="tool-result-card">
            <div
                className="tool-result-header"
                onClick={() => setResultExpanded(!resultExpanded)}
                role="button"
                aria-expanded={resultExpanded}
            >
                <span>{resultExpanded ? '▾' : '▸'}</span>
                <span>{label}</span>
                {!hasContent && <span>(empty)</span>}
            </div>
            {resultExpanded && hasContent && (
                <div className="tool-result-body">{block.content}</div>
            )}
        </div>
    );
}
