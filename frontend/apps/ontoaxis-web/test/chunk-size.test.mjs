import assert from 'node:assert/strict'
import test from 'node:test'
import { build } from 'vite'

// 使用应用的真实 Vite 配置，在检查前精确设置入口和异步分块的 UTF-8 字节数。
function buildSample(extra) {
    return build({
        logLevel: 'silent',
        build: {
            write: false,
            rolldownOptions: {
                input: 'virtual:entry',
                output: {
                    entryFileNames: 'entry.js',
                    chunkFileNames: 'lazy.js',
                },
            },
        },
        plugins: [
            {
                name: 'chunk-size-sample',
                resolveId(id) {
                    if (id.startsWith('virtual:')) return '\0' + id
                },
                load(id) {
                    if (id === '\0virtual:entry')
                        return "import('virtual:lazy')"
                    if (id === '\0virtual:lazy') return 'console.log(1)'
                },
                generateBundle(_options, bundle) {
                    const boundary = '//' + '图'.repeat(166666)
                    bundle['entry.js'].code = boundary + extra
                    bundle['lazy.js'].code = boundary + extra
                    this.emitFile({
                        type: 'asset',
                        fileName: 'worker.mjs',
                        source: 'x'.repeat(500001),
                    })
                },
            },
        ],
    })
}

test('允许恰好 500 kB 的分块和较大的独立静态资源', async () => {
    await buildSample('')
})

test('超过一个字节即失败，列出所有超限的入口和异步分块', async () => {
    await assert.rejects(buildSample('x'), (error) => {
        assert.match(error.message, /entry\.js +500001 B，超出 1 B/)
        assert.match(error.message, /lazy\.js +500001 B，超出 1 B/)
        assert.doesNotMatch(error.message, /worker\.mjs/)
        return true
    })
})

test('当前应用的生产分块符合体积限制', async () => {
    await build({ build: { write: false } })
})
