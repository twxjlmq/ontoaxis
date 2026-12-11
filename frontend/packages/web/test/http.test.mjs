import assert from 'node:assert/strict'
import { createServer } from 'node:http'
import { after, before, test } from 'node:test'

let origin
let csrfStatus = 200
let csrfCount = 0
const requests = []
const events = []
const transport = []
const originalFetch = globalThis.fetch
const originalWindow = globalThis.window
const server = createServer(async (request, response) => {
    let body = ''
    for await (const chunk of request) body += chunk
    requests.push({
        path: request.url,
        method: request.method,
        headers: request.headers,
        body,
    })
    response.setHeader('Content-Type', 'application/json')
    if (request.url === '/api/session/csrf') {
        csrfCount++
        response.statusCode = csrfStatus
        response.end(
            JSON.stringify({
                code: 200,
                msg: '成功',
                data: {
                    headerName: 'X-CSRF-TOKEN',
                    parameterName: '_csrf',
                    token: `token-${csrfCount}`,
                },
            })
        )
    } else if (request.url === '/api/redirect') {
        response.writeHead(302, { Location: '/api/redirect-target' }).end()
    } else if (request.url === '/api/slow') {
        const timer = setTimeout(() => response.end('{}'), 200)
        response.on('close', () => clearTimeout(timer))
    } else if (request.url === '/api/unwrapped') {
        response.end('{"ok":true}')
    } else if (request.url === '/api/string-code') {
        response.end('{"code":"200","msg":"成功"}')
    } else if (request.url === '/api/fractional-code') {
        response.end('{"code":200.5,"msg":"成功"}')
    } else if (request.url === '/api/base') {
        response.end('{"code":200,"msg":"成功"}')
    } else if (request.url === '/api/business-rejected') {
        response.end('{"code":403,"msg":"不允许"}')
    } else if (request.url === '/api/invalid-json') {
        response.end('SECRET_NOT_JSON')
    } else if (request.url === '/api/401' || request.url === '/api/403') {
        response.statusCode = Number(request.url.slice(-3))
        response.end('SECRET_ERROR_RESPONSE')
    } else {
        response.end(
            JSON.stringify({ code: 200, msg: '成功', data: { ok: true } })
        )
    }
})
let requestJson
let HttpError
before(async () => {
    await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve))
    origin = `http://127.0.0.1:${server.address().port}`
    globalThis.window = Object.assign(new EventTarget(), {
        location: { origin },
    })
    window.addEventListener('ont-session-invalid', (event) =>
        events.push(event.detail)
    )
    globalThis.fetch = (request, options) => {
        transport.push({
            credentials: request.credentials,
            redirect: request.redirect,
            cache: request.cache,
        })
        return originalFetch(request, options)
    }
    ;({ requestJson, HttpError } = await import('../src/http.ts'))
})
after(async () => {
    globalThis.fetch = originalFetch
    globalThis.window = originalWindow
    server.closeAllConnections()
    await new Promise((resolve) => server.close(resolve))
})

test('GET与POST统一经Axios，同源凭据、拒绝重定向和no-store；写入重新取CSRF', async () => {
    assert.deepEqual(await requestJson('/api/read'), { ok: true })
    await requestJson('/api/write', { name: '本枢' })
    await requestJson('/api/write', '{}')
    const writes = requests.filter((request) => request.path === '/api/write')
    assert.equal(writes.length, 2)
    assert.equal(writes[0].headers['x-csrf-token'], 'token-1')
    assert.equal(writes[1].headers['x-csrf-token'], 'token-2')
    assert.equal(writes[0].body, JSON.stringify({ name: '本枢' }))
    assert.equal(writes[1].body, JSON.stringify('{}'))
    assert.ok(
        transport.every(
            (request) =>
                request.credentials === 'same-origin' &&
                request.redirect === 'error' &&
                request.cache === 'no-store'
        )
    )
})

test('401/403只发一次会话事件，错误不携带Axios配置和服务器原文', async () => {
    for (const status of [401, 403]) {
        const start = events.length
        await assert.rejects(requestJson(`/api/${status}`), (error) => {
            assert.ok(error instanceof HttpError)
            assert.equal(error.status, status)
            assert.equal(error.config, undefined)
            assert.equal(error.response, undefined)
            assert.ok(!String(error).includes('SECRET'))
            return true
        })
        assert.deepEqual(events.slice(start), [status])
    }
})

test('CSRF失败不发送写入，也不重复发会话事件', async () => {
    const start = requests.length
    const eventStart = events.length
    csrfStatus = 403
    try {
        await assert.rejects(
            requestJson('/api/blocked-write', {}),
            (error) => error.status === 403
        )
        assert.ok(
            !requests
                .slice(start)
                .some((request) => request.path === '/api/blocked-write')
        )
        assert.deepEqual(events.slice(eventStart), [403])
    } finally {
        csrfStatus = 200
    }
})

test('超时和取消不重试、不误触发会话失效，取消可阻止CSRF后的写入', async () => {
    const eventStart = events.length
    const start = requests.length
    await assert.rejects(
        requestJson('/api/slow', undefined, { timeoutMs: 20 }),
        /timed out/
    )
    assert.equal(
        requests.slice(start).filter((request) => request.path === '/api/slow')
            .length,
        1
    )
    const controller = new AbortController()
    controller.abort()
    await assert.rejects(
        requestJson('/api/cancelled-write', {}, { signal: controller.signal }),
        /cancelled/
    )
    assert.ok(
        !requests.some((request) => request.path === '/api/cancelled-write')
    )
    assert.equal(events.length, eventStart)
})

test('禁止API重定向，严格拒绝非法JSON且不泄漏原文', async () => {
    await assert.rejects(requestJson('/api/redirect'), /Request failed/)
    assert.ok(
        !requests.some((request) => request.path === '/api/redirect-target')
    )
    await assert.rejects(
        requestJson('/api/invalid-json'),
        /^Error: Invalid JSON response$/
    )
})

test('拒绝跨源、路径逃逸及无界超时，验证失败不产生网络请求', async () => {
    const count = requests.length
    for (const path of [
        'https://example.invalid/api/read',
        '//example.invalid/api/read',
        '/api/../logout',
    ]) {
        await assert.rejects(requestJson(path), /Invalid API path/)
    }
    for (const timeoutMs of [0, -1, Infinity, 300001]) {
        await assert.rejects(
            requestJson('/api/read', undefined, { timeoutMs }),
            /Invalid request timeout/
        )
    }
    assert.equal(requests.length, count)
})

test('统一响应只在出口解包；基础响应无data，拒绝裸数据和HTTP200业务失败', async () => {
    assert.equal(await requestJson('/api/base'), undefined)
    await assert.rejects(
        requestJson('/api/string-code'),
        /Invalid API response/
    )
    await assert.rejects(
        requestJson('/api/fractional-code'),
        /Invalid API response/
    )
    await assert.rejects(requestJson('/api/unwrapped'), /Invalid API response/)
    await assert.rejects(
        requestJson('/api/business-rejected'),
        /Request rejected/
    )
})
