<template>
    <ol
        v-if="steps?.length"
        aria-label="转换路径伪代码"
        class="ont-transform-code">
        <li
            v-for="(step, index) in steps"
            :key="index">
            <code>
                <strong>{{ step.kind.toLowerCase() }}</strong>
                {{ describe(step) }}
            </code>
        </li>
    </ol>
    <el-empty
        v-else
        description="暂无转换步骤"
        :image-size="52" />
</template>

<script lang="ts" setup>
import { ElEmpty } from 'element-plus'
import type { Expression, Step } from './transform-functions'

defineProps<{ steps?: Step[] }>()

// 只展示已配置的值和列，不解析文本，也不将显示内容发给执行器。
function column(value?: string) {
    return value ? '[' + value.replaceAll(']', ']]') + ']' : '…'
}

function expression(item?: Expression): string {
    if (!item) return '…'
    const { op, value, args } = item
    switch (op) {
        case 'COLUMN':
            return column(value)
        case 'PARAMETER':
            return '$' + (value || '…')
        case 'REUSE':
            return 'reuse(' + column(value) + ')'
        case 'STRING':
            return JSON.stringify(value ?? '')
        case 'NUMBER':
        case 'BOOLEAN':
            return value || '…'
        default:
            return (
                op.toLowerCase() +
                '(' +
                (args ?? []).map(expression).join(', ') +
                ')'
            )
    }
}

function describe(step: Step) {
    const { kind, field, fields, target, operator } = step
    const source = column(field)
    const result = column(target)
    const cols = fields?.map(column).join(', ')
    const by = cols ? ' by ' + cols : ''
    const expr = expression(step.expression)
    const fn = operator?.toLowerCase() ?? '…'
    switch (kind) {
        case 'DERIVE':
            return result + ' = ' + expr
        case 'FILTER':
            return expr
        case 'RENAME':
        case 'EXPLODE':
            return source + ' → ' + result
        case 'SELECT':
        case 'DROP':
            return cols || '…'
        case 'AGGREGATE':
            return result + ' = ' + fn + '(' + source + ')' + by
        case 'PIVOT':
            return (
                source +
                ' = ' +
                JSON.stringify(target ?? '') +
                ' → ' +
                fn +
                '(' +
                expr +
                ')' +
                by
            )
        case 'UNPIVOT':
            return (cols || '…') + ' → ' + source + ', ' + result
        case 'WINDOW':
            return (
                result +
                ' = ' +
                fn +
                '(' +
                (step.expression ? expr : '') +
                ')' +
                by +
                ' order by ' +
                source
            )
        case 'REUSE':
            return source
        default:
            return ''
    }
}
</script>

<style scoped>
.ont-transform-code {
    padding: 12px 12px 12px 44px;
    margin: 0;
    background: var(--el-fill-color-lighter);
    border: 1px solid var(--el-border-color-light);
    border-radius: var(--el-border-radius-base);
    font:
        13px/1.8 ui-monospace,
        monospace;
    overflow-wrap: anywhere;
    color: var(--el-text-color-primary);
}
li::marker {
    color: var(--el-text-color-secondary);
}
li + li {
    margin-top: 6px;
}
strong {
    color: var(--el-color-primary);
}
</style>
