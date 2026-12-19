<template>
    <el-input
        v-model="keyword"
        clearable
        placeholder="搜索动作"
        aria-label="搜索动作"
        @input="search" />
    <el-skeleton
        v-if="loading"
        :rows="2"
        animated />
    <el-alert
        v-else-if="error"
        :title="error"
        type="error"
        :closable="false">
        <el-button
            link
            @click="load(page)">
            重试
        </el-button>
    </el-alert>
    <el-empty
        v-else-if="!items.length"
        :description="
            total > 20
                ? '本页没有适用的动作，请翻页或搜索动作名称'
                : '没有可用动作，请检查类型和动作定义'
        "
        :image-size="76" />
    <template v-else>
        <button
            type="button"
            class="ont-choice"
            v-for="row in items"
            :key="row.id"
            @click="emit('choose', row)">
            <ont-icon name="lucide:zap" />
            <span>
                {{ row.definition.name }}
                <small v-if="!policy.protectedType">
                    {{ row.definition.description }}
                </small>
            </span>
            <el-tag effect="plain">{{ effects[row.definition.effect] }}</el-tag>
        </button>
    </template>
    <el-pagination
        v-if="total > 20"
        :total="total"
        :current-page="page"
        layout="prev,pager,next"
        :page-size="20"
        @current-change="load" />
</template>
<script lang="ts" setup>
import { ref, computed, onBeforeUnmount } from 'vue'
import {
    ElInput,
    ElTag,
    ElButton,
    ElEmpty,
    ElAlert,
    ElSkeleton,
    ElPagination,
} from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { useObjectPage } from '../use-object-page'
import { fetchAvailableActions, effects, type Action } from './api'
import type { ExplorerSchema } from '../explorer/api'
const { typeId, forInstance, policy } = defineProps<{
    typeId: string
    forInstance: boolean
    policy: ExplorerSchema
}>()
const emit = defineEmits<{ choose: [action: Action] }>()
const keyword = ref('')
const { rows, page, total, load, loading, error } = useObjectPage((p, s) =>
    fetchAvailableActions(keyword.value.trim(), p, s, typeId)
)
const items = computed(() =>
    rows.value.filter(
        (r) =>
            r.definition.status !== 'DEPRECATED' &&
            r.definition.typeId === typeId &&
            (!policy.protectedType ||
                (policy.operations.includes(r.definition.effect) &&
                    r.definition.parameters.every((code) =>
                        policy.editable.includes(code)
                    ))) &&
            (!forInstance || r.definition.effect !== 'CREATE')
    )
)
let timer: ReturnType<typeof setTimeout>
function search() {
    clearTimeout(timer)
    timer = setTimeout(() => void load(), 220)
}
onBeforeUnmount(() => clearTimeout(timer))
</script>
<style scoped>
.ont-choice {
    display: grid;
    gap: 12px;
    grid-template-columns: auto minmax(0, 1fr) auto;
    align-items: center;
    width: 100%;
    text-align: left;
    cursor: pointer;
    font: inherit;
    color: var(--el-text-color-primary);
    border: none;
    border-radius: 6px;
    padding: 14px 10px;
    background: transparent;
    overflow-wrap: anywhere;
    margin-top: 6px;
}
.ont-choice:hover,
.ont-choice:focus-visible {
    background: var(--el-fill-color-light);
    color: var(--el-color-primary);
}
small {
    display: block;
    margin-top: 3px;
    color: var(--el-text-color-secondary);
}
</style>
