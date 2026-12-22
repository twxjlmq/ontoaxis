-- 旧版本把关联节点的空右表前缀解释为 r_，发布快照与数据集计划均按该语义生成。
-- 仅在不可变发布快照中把历史的空前缀固定为 r_，使既有数据集继续与已编译计划一致；
-- 新草稿和新发布保留空前缀的新语义。
update ont_pipeline_release r
set nodes = (
    select jsonb_agg(
        case
            when node ->> 'kind' = 'JOIN' and coalesce(node ->> 'target', '') = ''
                then jsonb_set(node, '{target}', to_jsonb('r_'::text), true)
            else node
        end
        order by position
    )
    from jsonb_array_elements(r.nodes) with ordinality as item(node, position)
)
where exists (
    select 1
    from jsonb_array_elements(r.nodes) node
    where node ->> 'kind' = 'JOIN' and coalesce(node ->> 'target', '') = ''
);
