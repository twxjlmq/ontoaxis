<template>
    <div class="ont-step">
        <label>{{ number }} · {{ name }}</label>
        <el-select
            :model-value="chosen?.key"
            clearable
            @clear="emit('clear')"
            :loading="loading"
            :aria-label="'第' + number + '跳'"
            placeholder="选择关联方向"
            filterable
            remote
            :remote-method="search"
            @change="select">
            <el-option
                v-for="option in options"
                :key="option.key"
                :value="option.key"
                :label="option.label" />
            <template #footer>
                <el-pagination
                    size="small"
                    layout="prev,slot,next"
                    :total="total"
                    :current-page="page"
                    :page-size="20"
                    @current-change="load">
                    {{ page }}
                </el-pagination>
            </template>
        </el-select>
        <el-alert
            v-if="error"
            :closable="false"
            type="error"
            :title="error">
            <el-button
                link
                @click="load(page)">
                重试
            </el-button>
        </el-alert>
    </div>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import {
    ElSelect,
    ElOption,
    ElPagination,
    ElAlert,
    ElButton,
} from 'element-plus'
import { useObjectPage } from '../use-object-page'
import { fetchLinks, type LinkType } from './api'
const { typeId, name, number, picked } = defineProps<{
    typeId: string
    name: string
    number: number
    picked?: { row: LinkType; reverse: boolean }
}>()
const emit = defineEmits<{
    clear: []
    choose: [row: LinkType, reverse: boolean]
}>()
let keyword = ''
const { load, rows, error, total, page, loading } = useObjectPage((p, signal) =>
    fetchLinks(keyword, p, signal, typeId)
)
function search(query: string) {
    keyword = query.trim()
    void load()
}
function direction(row: LinkType, reverse: boolean) {
    return {
        key: row.id + (reverse ? 'r' : 'f'),
        label: reverse
            ? row.definition.reverseName + ' → ' + row.sourceTypeName
            : row.definition.forwardName + ' → ' + row.targetTypeName,
        row,
        reverse,
    }
}
const chosen = computed(() =>
    picked ? direction(picked.row, picked.reverse) : undefined
)
const options = computed(() => {
    const found = rows.value.flatMap((row) => [
        ...(row.definition.sourceTypeId === typeId
            ? [direction(row, false)]
            : []),
        ...(row.definition.targetTypeId === typeId
            ? [direction(row, true)]
            : []),
    ])
    const previous = chosen.value
    return previous && !found.some((o) => o.key === previous.key)
        ? [previous, ...found]
        : found
})
function select(key: string) {
    const item = options.value.find((o) => o.key === key)
    if (item) {
        emit('choose', item.row, item.reverse)
    }
}
</script>
<style scoped>
.ont-step {
    display: grid;
    gap: 6px;
    min-width: 0;
}
label {
    font-size: 13px;
    color: var(--el-text-color-secondary);
}
</style>
