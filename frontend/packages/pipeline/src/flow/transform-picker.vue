<template>
    <aside class="ont-library">
        <el-input
            v-model="query"
            placeholder="搜索转换或函数"
            aria-label="搜索转换或函数"
            clearable>
            <template #prefix><ont-icon name="lucide:search" /></template>
        </el-input>
        <div class="ont-library-list">
            <section
                v-for="group in groups"
                :key="group.title">
                <strong>{{ group.title }}</strong>
                <el-button
                    v-for="item in group.items"
                    :key="item.op"
                    text
                    :disabled
                    @click="choose(group.title, item.op)">
                    <template #icon>
                        <ont-icon
                            :name="
                                group.title === table.title
                                    ? stepIcon(item.op)
                                    : 'lucide:square-function'
                            " />
                    </template>
                    {{ item.name }}
                    <small>{{ item.op }}</small>
                </el-button>
            </section>
            <p v-if="!groups.length">未找到匹配项</p>
        </div>
    </aside>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import { ElInput, ElButton } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import {
    createStep,
    functions,
    operations,
    stepIcon,
    type Step,
} from './transform-functions'

const { disabled } = defineProps<{ disabled: boolean }>()
const emit = defineEmits<{ add: [step: Step] }>()
const query = ref('')
const table = { title: '表转换', items: operations }
const groups = computed(() => {
    const filter = query.value.trim().toLowerCase()
    return [table, ...functions]
        .map((group) => ({
            title: group.title,
            items: group.items.filter((f) =>
                (group.title + f.name + f.op).toLowerCase().includes(filter)
            ),
        }))
        .filter((group) => group.items.length)
})
function choose(title: string, op: string) {
    emit(
        'add',
        title === table.title ? createStep(op) : createStep('DERIVE', op)
    )
}
</script>
<style scoped>
.ont-library {
    display: flex;
    flex-direction: column;
    background: var(--el-bg-color);
    padding: 12px;
    gap: 10px;
    min-height: 0;
}
.ont-library-list {
    min-height: 0;
    overflow: auto;
}
strong {
    display: block;
    padding: 10px 6px 6px;
    color: var(--el-text-color-secondary);
    font-size: 12px;
}
.ont-library-list button {
    margin: 0;
    width: 100%;
    justify-content: flex-start;
    padding-inline: 6px;
}
small {
    white-space: normal;
    overflow-wrap: anywhere;
    margin-inline-start: 8px;
    font-size: 11px;
    color: var(--el-text-color-secondary);
}
</style>
