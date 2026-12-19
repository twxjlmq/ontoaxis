<template>
    <el-card
        v-for="edit in edits"
        :key="edit.block"
        class="ont-edit"
        shadow="never">
        <template #header>
            <strong>{{ edit.actionName }}</strong>
            <el-tag
                size="small"
                :type="
                    edit.effect === 'DELETE' || edit.effect === 'UNLINK'
                        ? 'danger'
                        : 'primary'
                ">
                {{ effects[edit.effect] }}
            </el-tag>
        </template>
        <small>步骤 {{ edit.block }}</small>
        <div v-if="edit.objectId">对象 {{ edit.objectId }}</div>
        <div v-if="edit.targetId">目标 {{ edit.targetId }}</div>
        <div v-if="edit.linkId">关联 {{ edit.linkId }}</div>
        <dl v-if="fields(edit).length">
            <template
                v-for="name in fields(edit)"
                :key="name">
                <dt>{{ name }}</dt>
                <dd>
                    <del v-if="Object.hasOwn(edit.before, name)">
                        {{ edit.before[name] || '（空文本）' }}
                    </del>
                    <span
                        v-if="
                            Object.hasOwn(edit.before, name) &&
                            Object.hasOwn(edit.after, name)
                        ">
                        →
                    </span>
                    <ins v-if="Object.hasOwn(edit.after, name)">
                        {{ edit.after[name] || '（空文本）' }}
                    </ins>
                </dd>
            </template>
        </dl>
    </el-card>
</template>
<script setup lang="ts">
import { ElCard, ElTag } from 'element-plus'
import { effects, type Edit } from './api'
defineProps<{ edits: Edit[] }>()

function fields(edit: Edit) {
    const keys = new Set([
        ...Object.keys(edit.before),
        ...Object.keys(edit.after),
    ])
    return [...keys].filter((key) => edit.before[key] !== edit.after[key])
}
</script>
<style scoped>
.ont-edit {
    --el-card-padding: 10px;
    margin: 10px 0;
    line-height: 1.65;
    overflow-wrap: anywhere;
}
.ont-edit :deep(.el-card__header) {
    display: flex;
    gap: 6px;
    flex-wrap: wrap;
    justify-content: space-between;
    align-items: center;
}
small,
dt {
    color: var(--el-text-color-secondary);
}
dl {
    border-top: 1px solid var(--el-border-color-lighter);
    padding-top: 6px;
    margin: 6px 0 0;
}
dd {
    margin: 0;
    white-space: pre-wrap;
}
del {
    color: var(--el-color-danger);
}
ins {
    color: var(--el-color-success);
}
</style>
