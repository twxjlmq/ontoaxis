# Trino 动态 catalog 复查

范围：Trino 配置、Compose catalog 挂载、生成文件忽略规则和部署说明。
依据：用户要求支持动态创建 catalog；Trino 484 官方 catalog management、CREATE/DROP CATALOG 文档；项目验证规范。

## 配置检查

- 通过：`docker compose --env-file .env.example config --quiet`。
- 通过：解析 Compose JSON 与 Trino properties，断言 dynamic、file、read-only=false，catalog.config-dir 与可写挂载目标一致。
- 通过：动态生成的配置文件已忽略，保留受版本管理的初始 ontoaxis.properties；说明 DROP 会移除对应文件，默认 catalog 不用于删除验证。
- 通过：说明 Linux 目录写权限、宿主机文件持久化、备份、容器重建方式和凭据环境引用，给出创建、查询、重启保留、删除及再次重启的验收步骤。
- 通过：官方标记的实验状态、CREATE SQL 日志可见性和正式接入的管理权限限制已记录。

## 运行检查

未验证：本机目标 Trino 484 镜像不存在，前次拉取未完成；未执行 CREATE/DROP、连接查询及重启持久化验收，不使用其他镜像版本代替目标版本验证。

本次只调整部署配置，未改应用契约、Java 或 Vue，不执行应用构建。
