import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
    plugins: [vue()],
    build: {
        outDir: 'dist',
        emptyOutDir: true,
    },
    server: {
        proxy: Object.fromEntries(
            ['/api', '/oauth2', '/login/oauth2', '/logout'].map((path) => [
                path,
                {
                    target:
                        process.env.ONTOAXIS_BACKEND_URL ||
                        'http://localhost:8082',
                    changeOrigin: false,
                },
            ])
        ),
    },
})
