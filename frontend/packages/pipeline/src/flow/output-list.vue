<template>
    <div>
        <flow-load-error
            v-if="error"
            :message="error"
            @retry="load" />
        <p v-else-if="loading">正在读取输出…</p>
        <p v-else-if="!rows.length">暂无已部署的数据集</p>
        <div
            v-for="row in rows"
            :key="row.id"
            class="ont-output">
            <ont-icon name="lucide:table-2" />
            <span>{{ row.name }} · v{{ row.currentVersion }}</span>
            <el-button
                link
                type="primary"
                :disabled="dirty"
                @click="emit('open', row.id)">
                打开
            </el-button>
        </div>
        <p v-if="dirty && rows.length">保存更改后可打开数据集。</p>
    </div>
</template>
<script lang="ts" setup>
import { ref, onMounted } from 'vue'
import { ElButton } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { fetchOutputs } from './api'
import { useFlowRequest } from './use-flow-request'
import FlowLoadError from './flow-load-error.vue'

const { id, outputId } = defineProps<{
    id: string
    dirty: boolean
    outputId?: string
}>()
const emit = defineEmits<{ open: [id: string] }>()
const rows = ref<Awaited<ReturnType<typeof fetchOutputs>>>([])
const { loading, error, requestLatest } = useFlowRequest()
async function load() {
    const values = await requestLatest((signal) => fetchOutputs(id, signal))
    if (!values) return
    rows.value = outputId
        ? values.filter((item) => item.outputId === outputId)
        : values
}
onMounted(load)
</script>
<style scoped>
.ont-output {
    display: flex;
    gap: 8px;
    align-items: center;
    padding: 12px 0;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
.ont-output span {
    flex: 1;
    overflow-wrap: anywhere;
}
p {
    color: var(--el-text-color-secondary);
    font-size: 13px;
}
</style>
