# Argus 5.3 错误码查询

本轮交付首个可用切片。运维人员指定环境和部署 ID 后，可以按部署修订查精确错误码，返回定义、HTTP 状态、逻辑仓库名、完整 Git 提交、源码相对路径和行号。可先使用 5.1 的资产解析接口从服务别名获得部署 ID。存在多部署时，由调用方明确指定目标。

## 导入和查询

1. 从发布清单核实实际部署使用的完整 Git 提交。仅在获准访问的本地仓库执行导出。服务端不会接收 Git 凭据，也不会连接仓库。
2. 核对导出结果后，使用环境内的资产写入身份调用 `PUT /api/assets/{deployment}/error-dictionary?env={env}&revision={revision}`，请求体为导出的 JSON，成功返回 HTTP 204。来源字段由导入人提供，应用校验格式并记录导入人和时间，实际部署与提交的对应关系需由导入人核实。
3. 使用资产读取身份调用 `GET /api/assets/{deployment}/error-codes/40400?env={env}`。两个接口均沿用应用 API Key 和资产身份。历史查询可加 `at`，值为带时区的 ISO 8601 时间。

```powershell
python deploy/export_asset_error_codes.py --repo $authorizedRepo --repository seckill --commit $deployedCommit --path common/src/main/java/com/seckilllab/common/result/ErrorCode.java
```

导出读取提交内的文件，不受工作区修改影响。当前支持 `SYMBOL(数字, "消息", HTTP状态)` 形式的连续 Java 枚举常量，遇到不支持的语法或重复定义会拒绝整份导出。

## 发布同步与审核

从发布记录取得 Git 提交、部署资产修订和实际产物 SHA-256 后，可给导出命令加 `--revision $assetRevision --artifact-sha256 $artifactHash`。将生成的审核包提交到 `POST /api/assets/{deployment}/error-sync?env={env}`，返回待审 UUID。相同包重提返回同一 UUID。用该部署的 `GET /api/assets/{deployment}/error-sync?env={env}` 检查候选及审计，然后调用 `POST /api/assets/error-sync/{id}/review?env={env}&approve=true` 批准，或传 `approve=false` 拒绝。

待审包对查码不可见。批准时校验部署修订仍为当前版本，词典入库和审核状态同事务提交。冲突保留待审状态，拒绝不生效。提交、列表和审批沿用环境写权限，记录提交人、审核人和时间。同一写入者可审批，现有直接人工导入 API 也继续可用。产物摘要和 Git 提交由发布记录证明，应用不会据摘要猜测源码版本。

也可在 `/assets-admin.html` 输入部署 ID，在“错误码词典”区粘贴审核包，再提交、查看、批准、拒绝或撤回。已通过本地隔离 [Chrome 验收](deploy/evidence/asset-uat/20261218-error-admin-browser/result.json)。

## 对话查询

普通聊天和 SSE 支持明确的查码问法，例如“秒杀系统的 40400 是什么意思？”。遇到多部署时，可追加 `环境=uat-a 部署=replica-a`。支持服务别名。返回结果包含当前部署修订和定义的 Git 来源。没有权限、无法确定部署或未登记词典时，明确提示原因。

两个入口共用请求级 `lookupErrorCode` 只读工具实现。工具从已认证请求获取环境授权，不接受调用者传入的授权范围。明确查码问法由程序分流，可用 `route=ERROR_CODE` 的请求证据核对现场调用。更自由的问法和多轮指代不在本轮支持范围。

## 版本和回退

- 一个部署修订只接受一份词典。相同内容重试仍返回 HTTP 204。改写已绑定内容或使用陈旧修订返回 HTTP 409。
- 发布新版本时先登记新部署修订，再导入对应提交的完整词典。未导入词典或该版没有目标码时返回 HTTP 404。旧版定义可通过历史时间查询。
- 应用版本回退时，登记反映实际回退的新部署修订，再为该修订同步旧提交的完整词典。旧修订和审计数据保留。旧应用可保留新增表，5.2 依赖数据的回退限制仍适用。
- 发现词典来源或定义错误时，有环境写权限的人员可调用 `POST /api/assets/{deployment}/error-dictionary/revoke?env={env}&revision={revision}`，提交 `{"reason":"错误来源说明"}`。撤回后，当前和历史查码都会忽略这份错误词典。词典和原审核记录保留，重复撤回返回首次审计。修正时登记并同步新部署修订。
- 本轮没有后台定时同步或部署清单自动关联。实仓样例来自本地秒杀 Git 提交，正式部署提交核验见 [双机只读报告](deploy/evidence/asset-uat/20261218-error-sync/deployment-commit.md)。
