import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
    plugins: [react()],
    base: './',
    build: {
        outDir: '../src/main/resources/webview',
        emptyOutDir: true,
        rollupOptions: {
            output: {
                // Predictable names required — Kotlin resource handler registers exact paths
                entryFileNames: 'assets/main.js',
                chunkFileNames: 'assets/[name].js',
                assetFileNames: 'assets/[name].[ext]'
            }
        }
    }
});
