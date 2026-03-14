import React from 'react';
import ReactDOM from 'react-dom/client';
import App from './App';

// Apply theme before first render so loading states use the correct colors.
// Kotlin passes ?theme=dark|light in the URL; bridge re-confirms it after onLoadEnd.
const theme = new URLSearchParams(window.location.search).get('theme') ?? 'light';
document.documentElement.setAttribute('data-theme', theme);

ReactDOM.createRoot(document.getElementById('root')!).render(
    <React.StrictMode>
        <App />
    </React.StrictMode>
);
