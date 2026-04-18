# Phase 11 Plan: Message Navigation + Token/Model Metadata

## Goal
JCEF viewer gains prev/next message navigation buttons and per-message token/model metadata display.

## Kotlin Changes
- ConversationWebViewPanel: Added Prev/Next AnAction buttons using AllIcons.Actions.Back/Forward
- Added navigation label (e.g. "1 / 47") between buttons — clicking opens InputDialog for direct-index jump
- navigateTo(index): updates currentIndex, refreshes label, sends navigate JS to JCEF via executeJavaScript
- messageCount tracked when conversation loads (set on EDT after loadConversation returns)

## React Changes
- App.tsx: handles `navigate` message type, passes navigateToIndex to ConversationView
- ConversationView.tsx: useEffect on navigateToIndex scrolls to message + adds highlight class
- MessageCard.tsx: forwardRef to expose DOM ref; renders metadata footer when usage/model present
- index.css: @keyframes highlightPulse + .message-highlight; .message-metadata-footer styling

## Design Decisions
- Navigate message sends 0-based index as string, React parses with parseInt
- Highlight pulse uses CSS animation (1.2s ease-out) with accent-color border
- Metadata footer shows: model name (truncated to 30 chars), input tokens, output tokens, stop reason
- Styling uses CSS vars from JCEF theme bridge (--text-secondary, --border-color, --accent-color)
