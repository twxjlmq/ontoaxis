import assert from 'node:assert/strict'
import { test } from 'node:test'
import { parseRecordAudit } from '../src/validation.ts'

test('创建审计允许缺少修改记录，不能用创建信息伪造修改人', () => {
    assert.equal(parseRecordAudit(null), undefined)
    assert.equal(parseRecordAudit(undefined), undefined)
    const creation = {
        creatorId: '10000000000000000001',
        creator: '李四',
        createTime: '2026-12-18T00:00:00Z',
    }
    assert.deepEqual(parseRecordAudit(creation), {
        ...creation,
        updaterId: null,
        updater: null,
        updateTime: null,
    })
})

test('拒绝格式错误的审计数据，不在错误中输出字段内容', () => {
    assert.throws(() => parseRecordAudit([]), /^Error: Invalid response$/)
    assert.throws(
        () => parseRecordAudit({ updater: { username: '错误值' } }),
        /^Error: Invalid string$/
    )
})
