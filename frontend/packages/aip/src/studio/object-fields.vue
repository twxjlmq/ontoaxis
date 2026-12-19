<template>
    <el-form
        label-position="top"
        @submit.prevent>
        <p>
            默认只向模型发送数量。每个范围最多发送 5 个对象的 10
            个所选属性，标识和标题仅用于页面引用。
        </p>
        <el-form-item
            v-for="s in sources"
            :key="s.name"
            :label="s.name + ' · 额外属性'">
            <el-select
                :model-value="selection[s.name] ?? []"
                multiple
                filterable
                clearable
                :multiple-limit="10"
                :loading="!fields.has(s.typeId)"
                :disabled="!fields.get(s.typeId)?.length"
                placeholder="不发送额外属性"
                @update:model-value="set(s.name, $event)">
                <el-option
                    v-for="f in fields.get(s.typeId)"
                    :key="f.code"
                    :value="f.code"
                    :label="f.name + ' · ' + f.code" />
            </el-select>
            <small v-if="fields.has(s.typeId) && !fields.get(s.typeId)?.length">
                当前没有可选属性。
            </small>
        </el-form-item>
    </el-form>
</template>
<script setup lang="ts">
import { ref, onScopeDispose } from 'vue'
import { ElForm, ElFormItem, ElSelect, ElOption } from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import { useTools } from '../tools/bindings'
import { visibleFields } from './visible-fields'
const props = defineProps<{ sources: { name: string; typeId: string }[] }>()
const selection = defineModel<Record<string, string[]>>({ required: true })
const { can } = usePermissions()
const tools = useTools()
const fields = ref(new Map<string, { code: string; name: string }[]>())
const controller = new AbortController()
function set(name: string, values: string[]) {
    selection.value = { ...selection.value, [name]: values }
}
async function load(typeId: string) {
    if (!can('object:type:read') || !can('object:instance:read')) return
    fields.value.set(
        typeId,
        await visibleFields(tools, typeId, controller.signal)
    )
}
async function loadAll() {
    for (const id of new Set(props.sources.map((s) => s.typeId))) {
        if (controller.signal.aborted) return
        try {
            await load(id)
        } catch {
            if (controller.signal.aborted) return
        }
        if (!fields.value.has(id)) fields.value.set(id, [])
    }
}
onScopeDispose(() => controller.abort())
void loadAll()
</script>
