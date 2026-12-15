import { ref } from 'vue'
import { failureMessage } from '@ontoaxis/web'
import { fetchDepartments } from './api'

/** 成员筛选和数据范围共用同一棵实时部门树，分别使用对应的管理权限。 */
export function useDepartmentTree(usage: 'member' | 'scope' | 'directory') {
    const departmentError = ref('')
    const treeVersion = ref(0)
    const treeProps = { label: 'name', children: 'children', isLeaf: 'isLeaf' }

    async function loadDepartmentNodes(
        node: { level: number; data: Record<string, unknown> },
        resolve: (items: Record<string, unknown>[]) => void,
        reject?: () => void
    ) {
        const version = treeVersion.value
        try {
            const items = await fetchDepartments(
                node.level === 0 ? undefined : String(node.data.id),
                usage
            )
            if (version !== treeVersion.value) return
            resolve(
                items.map((item) => ({ ...item, isLeaf: !item.hasChildren }))
            )
        } catch (e) {
            if (version !== treeVersion.value) return
            departmentError.value = `部门目录不可用：${failureMessage(e)}`
            reject?.()
        }
    }

    function retryDepartments() {
        departmentError.value = ''
        treeVersion.value++
    }

    return {
        departmentError,
        treeVersion,
        treeProps,
        loadDepartmentNodes,
        retryDepartments,
    }
}
