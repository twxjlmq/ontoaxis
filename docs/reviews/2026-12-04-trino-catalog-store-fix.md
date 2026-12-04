# Trino 484 动态 catalog 启动修复复查

## 根因与修改

用户提供的实际启动日志报告 catalog.config-dir、catalog.read-only 未使用。
核对 Trino 484 的 CatalogStoreManager 与 FileCatalogStoreFactory 源码：动态文件存储从独立的 etc/catalog-store.properties 加载配置，而非主引擎配置。
先前仅做 Compose 解析及配置值断言未覆盖 Trino 实际配置绑定，错误放置了两项参数。

将两项参数从 config.properties 移入新增的 trino/catalog-store.properties，并在 Compose 单独只读挂载到 /etc/trino/catalog-store.properties；保留 dynamic、file 和可写 catalog 目录。
README 已补充配置文件职责。旧动态 catalog 静态复查记录不再作为可运行性依据。

## 配置检查

- 通过：Compose 解析及主配置/存储配置分离断言。
- 通过：仅重建本项目 Trino；启动日志出现 SERVER STARTED，原先的 unused property 错误消失。

## 动态 catalog 运行检查

- 通过：目标镜像 Trino 484 运行，健康检查通过。
- 通过：SHOW SCHEMAS FROM ontoaxis 查询实际 PostgreSQL，返回 public 等 schema。
- 通过：CREATE CATALOG ontoaxis_verify_20261204 USING tpch，文件出现在宿主 catalog 目录。
- 通过：查询临时 catalog 的 tiny.nation 行数为 25；重启 Trino 后相同查询仍返回 25。
- 通过：DROP 临时 catalog 后对应文件消失；再次重启后查询 system.metadata.catalogs，临时名称计数为 0。
- 临时 catalog 已清理，默认 ontoaxis catalog 未删除。本次未调整其他服务。

官方源码：
- https://github.com/trinodb/trino/blob/484/core/trino-main/src/main/java/io/trino/connector/CatalogStoreManager.java
- https://github.com/trinodb/trino/blob/484/core/trino-main/src/main/java/io/trino/connector/FileCatalogStoreFactory.java
