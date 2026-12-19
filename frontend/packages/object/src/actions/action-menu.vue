<template>
    <el-button @click="visible = true">
        <template #icon><ont-icon name="lucide:zap" /></template>
        动作
        <ont-icon name="lucide:chevron-down" />
    </el-button>
    <ont-management-dialog
        v-if="visible && !selected"
        :title="instance ? '对所选对象执行动作' : '选择动作'"
        :description="instance?.title || model.name"
        @close="visible = false">
        <action-choices
            :type-id="typeId"
            :policy="policy"
            :for-instance="!!instance"
            @choose="selected = $event" />
        <template #footer>
            <el-button @click="visible = false">取消</el-button>
        </template>
    </ont-management-dialog>
    <action-form
        v-if="selected"
        :action="selected"
        :instance="instance"
        :model="model"
        :policy="policy"
        @back="selected = undefined"
        @close="finish" />
</template>
<script lang="ts" setup>
import { ref } from 'vue'
import { ElButton } from 'element-plus'
import { OntIcon, OntManagementDialog } from '@ontoaxis/ui'
import type { Instance, ExplorerSchema } from '../explorer/api'
import type { Definition } from '../types/api'
import type { Action } from './api'
import ActionChoices from './action-choices.vue'
import ActionForm from './action-form.vue'
defineProps<{
    typeId: string
    model: Definition
    instance?: Instance
    policy: ExplorerSchema
}>()
const emit = defineEmits<{
    changed: [effect: Action['definition']['effect']]
}>()
const visible = ref(false),
    selected = ref<Action>()
function finish(success: boolean) {
    const choice = selected.value
    visible.value = false
    selected.value = undefined
    if (success && choice) emit('changed', choice.definition.effect)
}
</script>
