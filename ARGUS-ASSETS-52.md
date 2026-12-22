# Argus 5.2 资产依赖与候选审核

本轮在 5.1 资产基础上增加依赖、候选审核和轻量管理页。5.1 的 E2E-05 与 REG-03 已在独立实例复验通过，见[本轮定向复验报告](deploy/evidence/asset-uat/20261218-175019/summary.md)。5.2 原隔离验收记录保持不变，尚未正式部署。

## 管理与查询

打开 /assets-admin.html，填入现有 API Key、个人资产账号、令牌和环境。页面不保存凭据。可查看资产、载入当前版本编辑、使用 active 停用或恢复、查询历史和依赖、提交候选并审批。

依赖是同环境内两个稳定服务 ID 之间的有向关系，可把数据库等中间件登记为服务，并用已有部署关联到另一台主机。

~~~json
{"id":"seckill-db","kind":"DEPENDENCY","name":"订单数据库","active":true,"service":"svc-seckill","targetService":"svc-db"}
~~~

通过现有 PUT /api/assets 创建或修改。GET /api/assets/dependencies?env=lab&service=svc-seckill 使用服务 ID 查询，不经过别名，也不调用现场工具。可附 at 查看历史目标部署。停用边或任一端服务后当前查询排除该边。目标服务仍有效但没有有效部署时，返回 NO_DEPLOYMENT。

## 候选审批

POST /api/assets/candidates?env=lab，提交 {source, expected, asset}。source 是不含凭据的来源编号，例如 manifest:release-01 或 prometheus:snapshot-01。expected 填 0 创建对象，更新用当前 revision。

GET /api/assets/candidates?env=lab 查看最近 200 项，包含来源、提交人、拟应用资产、预期版本和审批结果。POST /api/assets/candidates/{id}/review?env=lab&approve=true 应用；approve=false 拒绝。候选仅向该环境写账号开放，当前复用现有写权限，允许同一账号提交和审批。提交本身不影响查询。审批复用资产校验和乐观锁，写入与记录审批结果在同一事务。冲突返回 409，候选保持待审，可拒绝原候选后以新版本重新提交。

已有管理 API 可直接修改资产。候选适合需要保留来源和人工审核的导入。支持用户提供的部署清单 JSON 和 Prometheus targets 快照。定时拉取、独立审批角色、Git 与错误码仍待实现。

### 离线导入、批量审批和历史恢复

1. POST /api/assets/imports/preview?env=lab。部署清单格式为 `{"source":"manifest:release-02","assets":[...]}`，assets 使用管理 API 的完整资产对象。预览返回 CREATE、UPDATE、UNCHANGED 或 CONFLICT，以及当前值和带 expected 的候选草稿。省略对象不会自动删除或停用。
2. Prometheus 快照格式为 `{"source":"prometheus:snapshot-02","prometheus":{"status":"success","data":{"activeTargets":[...]}},"targets":[{"deployment":"app-a","job":"seckill","instance":"seckill-01"}]}`。每条映射需要明确指定已登记的有效部署。只采用唯一且健康的目标，缺失、重复或不健康会提示并跳过。只读最终 labels 中的 job 和 instance，忽略抓取地址，保留原 Loki 绑定。
3. POST /api/assets/candidates/batch?env=lab 提交预览中的 CREATE 和 UPDATE 草稿数组，返回待审 UUID。任何预期版本已变化都会拒绝整个提交。最多 200 条。
4. POST /api/assets/candidates/review-batch?env=lab&approve=true，提交待审 UUID 数组。先应用主机和服务，再应用部署及依赖。任一候选失败时，整批回滚，包括审批状态。拒绝批次使用 approve=false。不同环境的候选无法混审。
5. GET /api/assets/history/{id}?env=lab 读取写账号有权查看的历史，最多 100 条，可用 before 传较旧页的起始 revision。POST /api/assets/history/{id}/restore-candidate?env=lab&revision=123 将历史版本存为新候选，审批成功才追加版本，不抹掉审计记录。

管理页提供差异预览、批量审核、历史记录和恢复入口。部署清单是约定的资产 JSON，接入 Kubernetes、任意 Docker Compose YAML 或 Git 仓库解析仍属于后续工作。

## 迁移及下一轮验收

启动时幂等创建 asset_candidate，沿用 asset_revision 记录依赖历史。首条 DEPENDENCY 写入前备份资产库。5.1 应用无法读取 DEPENDENCY 类型的资产版本。若需要回滚到 5.1，先冻结写入，再使用已验证的部署前数据库备份或由 DBA 制定保留审计的兼容迁移，避免直接让旧程序读取新版资产数据。不要丢弃切换后产生的告警记录。

在隔离环境验证跨机依赖、目标迁移的现状及历史、待审不生效、越权、陈旧版本冲突、拒绝及重复审批。另验证 IMP-01 至 IMP-04 的清单预览、引用顺序、整批回滚、Prometheus 重复目标和历史恢复。再用浏览器验证页面操作和 API 权限。联合补验 5.1 的两个远端请求级零调用用例。

## 回退演练结果

见[隔离回退演练](deploy/evidence/asset-uat/20261218-rollback/summary.md)。写入依赖前可切回 5.1 并读取旧资产和告警。依赖生效后直接切回 5.1 会使资产列表返回 HTTP 500，切回 5.2 后原库数据仍可读取。需要保留原库仅换包回退能力时，发布初期须暂停依赖生效写入。生产备份恢复和兼容迁移仍待验证。
