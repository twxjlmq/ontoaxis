import { Buffer } from 'node:buffer'
import { defineConfig, type Plugin } from 'vite'
import vue from '@vitejs/plugin-vue'
import { lucideCatalogPlugin } from '@ontoaxis/ui/lucide-build'

/** 在写入产物前检查最终 JS 代码，独立静态资源不属于构建分块。 */
const chunkSizeGuard: Plugin = {
    name: 'ontoaxis-chunk-size',
    apply: 'build',
    generateBundle: {
        order: 'post',
        handler(_options, bundle) {
            const limitKB = this.environment.config.build.chunkSizeWarningLimit
            const limitBytes = limitKB * 1000
            const oversized = []
            let largest = 0
            let count = 0
            for (const output of Object.values(bundle)) {
                if (output.type !== 'chunk') continue
                const bytes = Buffer.byteLength(output.code)
                count++
                largest = Math.max(largest, bytes)
                if (bytes > limitBytes) {
                    oversized.push(
                        `${output.fileName}  ${bytes} B，超出 ${bytes - limitBytes} B`
                    )
                }
            }
            if (oversized.length) {
                this.error(
                    [
                        `JS 分块超过 ${limitKB} kB（Gzip 前）：`,
                        ...oversized,
                        '请检查静态导入、路由懒加载和大型依赖的加载方式。',
                    ].join('\n')
                )
            }
            this.info(
                `已检查 ${count} 个 JS 分块，最大 ${largest} B，上限 ${limitKB} kB`
            )
        },
    },
}

export default defineConfig({
    plugins: [vue(), lucideCatalogPlugin(), chunkSizeGuard],
    build: {
        outDir: 'dist',
        emptyOutDir: true,
    },
    server: {
        host: 'localhost',
        port: 5175,
        strictPort: true,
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
