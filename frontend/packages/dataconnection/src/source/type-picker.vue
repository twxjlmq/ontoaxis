<template>
    <el-input
        v-model="query"
        aria-label="搜索数据源类型"
        placeholder="搜索数据源类型，如文档、API 或 MySQL"
        clearable>
        <template #prefix><ont-icon name="lucide:search" /></template>
    </el-input>
    <el-empty
        v-if="!groups.size"
        description="未找到匹配的数据源类型"
        :image-size="72" />
    <section
        v-for="[category, entries] in groups"
        :key="category"
        class="ont-source-group">
        <h3>{{ category }}</h3>
        <div class="ont-source-grid">
            <button
                v-for="entry in entries"
                :key="entry.connector"
                type="button"
                @click="emit('select', entry)">
                <span class="ont-source-icon">
                    <ont-icon
                        :name="
                            resourceInfo(entry.connector)?.icon ??
                            'lucide:database'
                        "
                        :size="22" />
                </span>
                <span class="ont-source-caption">
                    <strong>{{ entry.name }}</strong>
                    <small>
                        {{
                            resourceInfo(entry.connector)?.hint ??
                            '默认端口 ' + entry.defaultPort
                        }}
                    </small>
                </span>
                <ont-icon name="lucide:chevron-right" />
            </button>
        </div>
    </section>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElInput, ElEmpty } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { resourceInfo, type SourceType } from './api'

const { types } = defineProps<{ types: SourceType[] }>()
const emit = defineEmits<{ select: [type: SourceType] }>()
const query = ref('')
const groups = computed(() => {
    const keyword = query.value.trim().toLowerCase()
    const result = new Map<string, SourceType[]>()
    for (const type of types) {
        if (
            !type.name.toLowerCase().includes(keyword) &&
            !type.connector.includes(keyword) &&
            !type.category.includes(keyword) &&
            !resourceInfo(type.connector)?.hint.toLowerCase().includes(keyword)
        )
            continue
        const heading = resourceInfo(type.connector) ? '文档与接口' : '数据库'
        const group = result.get(heading)
        if (group) group.push(type)
        else result.set(heading, [type])
    }
    return result
})
</script>
<style scoped>
.ont-source-group h3 {
    margin: 18px 0 10px;
    font-size: var(--el-font-size-base);
    color: var(--el-text-color-regular);
}
.ont-source-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(min(100%, 200px), 1fr));
    gap: 12px;
}
.ont-source-grid button {
    display: flex;
    align-items: center;
    gap: 12px;
    text-align: left;
    padding: 14px;
    font: inherit;
    color: var(--el-text-color-primary);
    background: var(--el-bg-color);
    border-radius: var(--el-border-radius-base);
    border: 1px solid var(--el-border-color);
    cursor: pointer;
}
.ont-source-grid button:is(:hover, :focus-visible) {
    border-color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
}
.ont-source-icon {
    display: grid;
    place-items: center;
    width: 38px;
    height: 38px;
    border-radius: var(--el-border-radius-base);

    color: var(--el-color-primary);
    background: var(--el-color-primary-light-9);
}
.ont-source-caption {
    display: grid;
    flex: 1;
    gap: 4px;
    overflow-wrap: anywhere;
}
.ont-source-caption small {
    font-size: var(--el-font-size-small);
    color: var(--el-text-color-secondary);
}
</style>
