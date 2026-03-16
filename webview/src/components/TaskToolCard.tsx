import React, { useState } from 'react';
import { ToolUseBlock } from '../types';

interface Props {
    block: ToolUseBlock;
}

interface TodoItem {
    id?: string;
    content?: string;
    status?: string;
    priority?: string;
}

/** Render a single task/todo item row */
function TodoRow({ item }: { item: TodoItem }) {
    const isDone = item.status === 'completed' || item.status === 'done';
    const isInProgress = item.status === 'in_progress';
    const statusIcon = isDone ? '✓' : isInProgress ? '⏳' : '○';
    return (
        <div className="task-todo-row" data-status={item.status || 'pending'}>
            <span className="task-status-icon">{statusIcon}</span>
            <span className={`task-content ${isDone ? 'task-done' : ''}`}>
                {item.content ?? '(no content)'}
            </span>
            {item.priority && item.priority !== 'medium' && (
                <span className="task-priority" data-priority={item.priority}>
                    {item.priority}
                </span>
            )}
        </div>
    );
}

/**
 * TaskToolCard renders Task, TodoWrite, and TodoRead tool calls.
 * - TodoWrite: renders the todo list
 * - TodoRead: renders the read todo list (if available)
 * - Task (create/update/complete): renders task state card
 */
export function TaskToolCard({ block }: Props) {
    const [expanded, setExpanded] = useState(true);
    const { name, input } = block;

    const renderTodoWriteCard = () => {
        const todos = input.todos as TodoItem[] | undefined;
        if (!todos || !Array.isArray(todos)) {
            return <div className="task-card-empty">No tasks.</div>;
        }
        const done = todos.filter(t => t.status === 'completed' || t.status === 'done').length;
        return (
            <div className="task-card-body">
                <div className="task-summary">{done}/{todos.length} completed</div>
                {todos.map((item, i) => <TodoRow key={i} item={item} />)}
            </div>
        );
    };

    const renderTodoReadCard = () => {
        const todos = input.todos as TodoItem[] | undefined;
        if (!todos || !Array.isArray(todos) || todos.length === 0) {
            return <div className="task-card-empty">No tasks in list.</div>;
        }
        return (
            <div className="task-card-body">
                {todos.map((item, i) => <TodoRow key={i} item={item} />)}
            </div>
        );
    };

    const renderTaskCard = () => {
        // Detect operation from input fields
        const title = (input.title ?? input.task ?? '') as string;
        const description = (input.description ?? input.content ?? '') as string;
        const status = (input.status ?? '') as string;

        const isCreate = Boolean(title && !status);
        const isComplete = status === 'completed' || status === 'done';
        const isUpdate = Boolean(status) && !isComplete;

        if (isComplete) {
            return (
                <div className="task-card-body">
                    <span className="task-badge task-badge-complete">✓ Completed</span>
                    {title && <div className="task-title">{title}</div>}
                </div>
            );
        }
        if (isCreate) {
            return (
                <div className="task-card-body">
                    <span className="task-badge task-badge-create">+ Created</span>
                    {title && <div className="task-title">{title}</div>}
                    {description && <div className="task-description">{description}</div>}
                </div>
            );
        }
        if (isUpdate) {
            return (
                <div className="task-card-body">
                    <span className="task-badge task-badge-update">↻ Updated</span>
                    {title && <div className="task-title">{title}</div>}
                    <div className="task-status-line">Status: <strong>{status}</strong></div>
                    {description && <div className="task-description">{description}</div>}
                </div>
            );
        }
        // Fallback: show raw input
        return (
            <div className="task-card-body">
                <pre className="task-raw">{JSON.stringify(input, null, 2)}</pre>
            </div>
        );
    };

    const headerLabel = name === 'TodoWrite' ? 'TodoWrite' :
                        name === 'TodoRead'  ? 'TodoRead'  : 'Task';

    return (
        <div className="task-tool-card">
            <div className="task-tool-header" onClick={() => setExpanded(!expanded)}>
                <span className="task-tool-icon">📋</span>
                <span className="task-tool-name">{headerLabel}</span>
                <span className="task-tool-toggle">{expanded ? '▾' : '▸'}</span>
            </div>
            {expanded && (
                <div className="task-tool-body">
                    {name === 'TodoWrite' ? renderTodoWriteCard() :
                     name === 'TodoRead'  ? renderTodoReadCard()  :
                     renderTaskCard()}
                </div>
            )}
        </div>
    );
}
