import { provide } from 'vue'
import { mcpResourcesKey } from '@ontoaxis/access'

/** 仅向授权页提供可浏览资源的展示名和稳定版本标识。 */
export function provideMcpResources() {
    provide(mcpResourcesKey, async (kind, q, page, signal) => {
        if (kind === 'FUNCTION') {
            const { logicWorkshopBindings } = await import('@ontoaxis/logic')
            const { items, total } = await logicWorkshopBindings.fetchFunctions(
                q,
                page,
                signal
            )
            return {
                items: items
                    .filter((row) => row.release > 0)
                    .map((row) => ({
                        key: kind + ':' + row.id + ':' + row.release,
                        name: row.name + ' · V' + row.release,
                    })),
                total,
                pageSize: 20,
            }
        }
        if (kind === 'KNOWLEDGE') {
            const { fetchWikiArticles } = await import('@ontoaxis/wiki')
            const { items, total } = await fetchWikiArticles(
                { q, published: 'true' },
                page,
                signal
            )
            return {
                items: items
                    .filter((row) => row.release > 0)
                    .map((row) => ({
                        key: kind + ':' + row.id + ':' + row.release,
                        name: row.title + ' · V' + row.release,
                    })),
                total,
                pageSize: 20,
            }
        }
        const { objectWorkshopBindings } = await import('@ontoaxis/object')
        if (kind === 'LINK') {
            const { items, total } = await objectWorkshopBindings.fetchLinks(
                q,
                page,
                signal
            )
            return {
                items: items.map((row) => ({
                    key: kind + ':' + row.id,
                    name:
                        row.definition.forwardName +
                        ' · ' +
                        row.definition.code,
                })),
                total,
                pageSize: 20,
            }
        }
        const { items, total } = await objectWorkshopBindings.listTypes(
            q,
            page,
            signal
        )
        return {
            items: items.map((row) => ({
                key: kind + ':' + row.id,
                name: row.name + ' · ' + row.code,
            })),
            total,
            pageSize: 50,
        }
    })
}
