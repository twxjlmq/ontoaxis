<template>
    <fieldset>
        <legend>变量依赖关系</legend>
        <div class="ont-lineage">
            <div>
                <small>上游变量</small>
                <button
                    type="button"
                    v-for="v in upstream"
                    :key="v.id"
                    @click="focus = v.id">
                    {{ v.name }}
                </button>
                <span v-if="!upstream.length">无</span>
            </div>
            <ont-icon name="lucide:arrow-right" />
            <div>
                <small>
                    {{
                        active.transform
                            ? operations[active.transform.kind][0]
                            : variables[active.kind]
                    }}
                </small>
                <strong>{{ active.name || '当前变量' }}</strong>
            </div>
            <ont-icon name="lucide:arrow-right" />
            <div>
                <small>下游引用</small>
                <template
                    v-for="entry in downstream"
                    :key="entry.id">
                    <button
                        type="button"
                        v-if="nodes.some((v) => v.id === entry.id)"
                        @click="focus = entry.id">
                        {{ entry.name }}
                    </button>
                    <span v-else>{{ entry.name }}</span>
                </template>
                <span v-if="!downstream.length">无</span>
            </div>
        </div>
        <el-button
            v-if="active.id !== draft.id"
            text
            type="primary"
            @click="focus = ''">
            返回当前变量
        </el-button>
        <small v-if="locations.length">
            所在页面 · {{ locations.join('、') }}
        </small>
    </fieldset>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import { ElButton } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { variables, type Variable, type Definition } from './api'
import { references } from './layout'
import { linkedInputs } from './widget-library'
import { operations } from './transforms'

const { definition, draft } = defineProps<{
    definition: Definition
    draft: Variable
}>()
const nodes = computed(() => [
    ...definition.variables.filter((v) => v.id !== draft.id),
    draft,
])
const focus = ref('')
const active = computed(
    () => nodes.value.find((v) => v.id === focus.value) ?? draft
)
const linked = computed(() => linkedInputs(definition).get(active.value.id))
const upstream = computed(() =>
    nodes.value.filter(
        (v) =>
            v.id === active.value.transform?.left ||
            v.id === active.value.transform?.right ||
            linked.value?.has(v.id)
    )
)
const downstream = computed(() =>
    references({ ...definition, variables: nodes.value }, active.value)
)
const locations = computed(() => {
    const ids = new Set(downstream.value.map((entry) => entry.id))
    return definition.pages
        .filter((p) =>
            p.sections.some(
                (s) => ids.has(s.id) || s.widgets.some((w) => ids.has(w.id))
            )
        )
        .map((p) => p.name)
})
</script>
<style scoped>
fieldset {
    min-width: 0;
    padding: 10px;
    margin: 0 0 10px;
    border: 1px solid var(--el-border-color-lighter);
    border-radius: var(--el-border-radius-base);
}
.ont-lineage {
    display: grid;
    align-items: center;
    grid-template-columns: 1fr auto 1fr auto 1fr;
    gap: 4px;
    font-size: 12px;
    margin-bottom: 6px;
    max-height: 156px;
    overflow: auto;
}
.ont-lineage div {
    display: grid;
    text-align: center;
    gap: 4px;
    overflow-wrap: anywhere;
}
small {
    color: var(--el-text-color-secondary);
}
strong,
button,
span {
    padding: 6px;
    border-radius: var(--el-border-radius-base);
    background: var(--el-fill-color-light);
    border: 0;
    color: inherit;
}
strong {
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
}
button {
    cursor: pointer;
    font: inherit;
    overflow-wrap: anywhere;
}
button:hover {
    color: var(--el-color-primary);
}
</style>
