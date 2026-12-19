<template>
    <div class="ont-observation-mode">
        <el-radio-group
            :model-value="mode"
            aria-label="观测视图"
            @change="switchMode">
            <el-radio-button
                v-for="(name, key) in views"
                :key="key"
                :value="key">
                {{ name }}
            </el-radio-button>
        </el-radio-group>
        <el-button
            :aria-label="'刷新' + views[mode]"
            @click="emit('refresh')">
            <ont-icon name="lucide:refresh-cw" />
            刷新
        </el-button>
    </div>
</template>
<script setup lang="ts">
import { OntIcon } from '@ontoaxis/ui'
import { ElButton, ElRadioButton, ElRadioGroup } from 'element-plus'
import { views, type ObservationModeKey } from './execution'
defineProps<{ mode: ObservationModeKey }>()
const emit = defineEmits<{ change: [mode: ObservationModeKey]; refresh: [] }>()
function switchMode(key: unknown) {
    if (
        key === 'history' ||
        key === 'chains' ||
        key === 'logs' ||
        key === 'performance'
    )
        emit('change', key)
}
</script>
<style scoped>
.ont-observation-mode {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    width: 100%;
    flex-wrap: wrap;
}
</style>
