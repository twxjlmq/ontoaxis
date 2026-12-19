<template>
    <component
        :is="target === '评估集' ? SuiteCatalog : EvalTargets"
        :key="target"
        :initial="initial"
        :logic="target === 'AIP Logic'"
        :register-leave-guard="registerLeaveGuard">
        <el-segmented
            v-if="!logicOnly"
            aria-label="评估目标类型"
            v-model="target"
            :options="
                can('aip:logic:read')
                    ? ['评估集', '助手', 'AIP Logic']
                    : ['评估集', '助手']
            " />
    </component>
</template>
<script setup lang="ts">
import { ref } from 'vue'
import { ElSegmented } from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import SuiteCatalog from '../suites/suite-catalog.vue'
import EvalTargets from './eval-targets.vue'
defineOptions({ name: 'AipEvals' })
const { logicOnly, initial } = defineProps<{
    initial?: { id: string; release: number; run: string }
    logicOnly?: boolean
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
}>()
const { can } = usePermissions()
const target = ref(
    logicOnly ? 'AIP Logic' : initial?.release ? '助手' : '评估集'
)
</script>
