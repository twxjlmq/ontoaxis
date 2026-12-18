UPDATE sys_menu m SET name='审批'
FROM sys_menu_route r WHERE m.id=r.menu_id AND r.route_path='/automation/approvals'
    AND m.name IN ('动作审核','动作审批');
