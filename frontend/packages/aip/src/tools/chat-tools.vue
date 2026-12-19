<template>
    <el-button
        v-if="options.length"
        :disabled="busy"
        text
        @click="selected = options[0].key">
        <template #icon><ont-icon name="lucide:wrench" /></template>
        工具
    </el-button>
    <ont-management-dialog
        v-if="selected && options.some((o) => o.key === selected)"
        title="会话工具"
        description="结果仅在此处展示，不写入会话，也不会发送给模型。"
        width="min(94vw,780px)"
        @close="selected = ''">
        <el-radio-group
            v-model="selected"
            aria-label="选择工具">
            <el-radio-button
                v-for="option in options"
                :key="option.key"
                :value="option.key">
                {{ option.label }}
            </el-radio-button>
        </el-radio-group>
        <function-tool
            v-if="selected === 'function'"
            :session="session" />
        <query-tool
            v-else
            :key="selected"
            :session="session"
            :relationship="selected === 'links'" />
        <template #footer>
            <el-button @click="selected = ''">关闭</el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import { ElButton, ElRadioGroup, ElRadioButton } from 'element-plus'
import { OntIcon, OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import QueryTool from './query-tool.vue'
import FunctionTool from './function-tool.vue'
defineProps<{ session: string; busy: boolean }>()
const { can } = usePermissions()
const selected = ref('')
const options = computed(() => {
    const items = []
    if (can('object:type:read') && can('object:instance:read')) {
        items.push({ key: 'objects', label: '对象查询' })
        if (can('object:link:read'))
            items.push({ key: 'links', label: '关联查询' })
    }
    if (can('logic:function:read') && can('logic:function:execute'))
        items.push({ key: 'function', label: '运行函数' })
    return items
})
</script>
