<template>
    <div class="ont-cards">
        <el-card
            v-for="row in rows"
            :key="row.id"
            class="ont-choice"
            shadow="never"
            :class="{ 'is-active': active(row) }"
            :role="multiple ? 'checkbox' : 'button'"
            :aria-label="'选择 ' + row.title"
            :aria-checked="multiple ? active(row) : undefined"
            :aria-pressed="multiple ? undefined : active(row)"
            :aria-disabled="disabled(row)"
            :tabindex="disabled(row) ? -1 : 0"
            @click="emit('choose', row)"
            @keydown.enter.prevent="emit('choose', row)"
            @keydown.space.prevent="emit('choose', row)">
            <div class="ont-choice-content">
                <ont-icon
                    v-if="multiple || active(row)"
                    :name="active(row) ? 'lucide:check' : 'lucide:square'" />
                <ont-object-properties
                    :fields="fields"
                    :row="row" />
            </div>
        </el-card>
    </div>
</template>
<script lang="ts" setup>
import { ElCard } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { OntObjectProperties } from '@ontoaxis/renderer'
import type { Instance, Property } from './index'

defineOptions({ name: 'WorkshopObjectCards' })
const { selected, multiple = false } = defineProps<{
    rows: Instance[]
    fields: Property[]
    multiple?: boolean
    selected: string[]
}>()
const emit = defineEmits<{ choose: [row: Instance] }>()
function active(row: Instance) {
    return selected.includes(row.id)
}
function disabled(row: Instance) {
    return multiple && selected.length >= 200 && !active(row)
}
</script>
<style scoped>
.ont-cards {
    display: grid;
    gap: 10px;
    grid-template-columns: minmax(0, 1fr);
    grid-auto-rows: max-content;
    max-height: min(420px, 43vh);
    overflow: auto;
}
.ont-choice {
    --el-card-padding: 12px;
    cursor: pointer;
    overflow-wrap: anywhere;
}
.ont-choice[aria-disabled='true'] {
    cursor: not-allowed;
    opacity: 0.65;
}
.ont-choice:hover,
.ont-choice:focus-visible,
.ont-choice.is-active {
    border-color: var(--el-color-primary);
}
.ont-choice.is-active {
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
}
.ont-choice-content {
    display: flex;
    gap: 10px;
    align-items: flex-start;
}
</style>
