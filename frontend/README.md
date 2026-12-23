# Argus 工作台

使用 Node 24、npm 和 Chrome。在此目录执行以下命令，开发服务器将 API 代理到本机 9900 端口。

```sh
npm ci --ignore-scripts
npm run dev
```

压测机采用[独立 Nginx 部署](../deploy/alerting/web/README.md)。发布前执行下列命令。测试使用替代 API，不连接业务环境。将构建好的 dist 作为单独的发布产物。

```sh
npm run build
npm test
```

独立后端使用 `mvn clean package -Papi-only`，无需 Node。仅保留兼容的合包部署时，才执行 `npm run sync` 同步到 Spring Boot 静态目录，再用默认 Maven 构建。切换打包方式时用干净的构建目录，避免复用旧包。

部署时使用 HTTPS 或 SSH 本地转发。系统设置中仅提供 API Key 可进入聊天，管理功能还需资产账号和令牌。默认仅保留内存会话。系统设置可以启用加密存档，按站点、账号、环境分区，最多保存最近 50 条会话。刷新后重新连接并点击启用恢复。凭据变化后不能解密旧存档，清除浏览器站点数据会丢失存档。服务端会话仍按原过期策略处理。请求记录依赖 argus.observability.request-evidence 开关，仅覆盖五个已埋点入口，最多展示 100 次。依赖拓扑按需加载 ECharts，交互控件使用 Vue 和原生表单。

## 工作台管理

启用 alerting.enabled 并配置 PostgreSQL。用服务端的 argus.assets.users 定义账号、令牌、环境以及 writer 和 investigate 上限。通过 argus.workspace.admins 指定已有管理员账号名，多个名称用逗号分隔，默认无人可管理。管理员可管理全局策略，不受动态权限限制，仍受自身资产配置约束。变更管理员名单前核对授权，重启生效。

- 在系统设置连接管理员账号，加载管理配置。可对非管理员启停、收窄环境、写入和调查权限，无法创建账号、修改令牌或超过配置上限。更新冲突时重新加载再编辑。
- 告警供应商通过服务端 alerting.analysis.failover=true 开启。配置 primary-url、primary-model 和 DASHSCOPE_API_KEY。第二家兼容接口使用同一 alerting.analysis 前缀下的 backup-url、backup-model、backup-key，本地简报使用 ollama-url、ollama-model。云端使用 HTTPS，密钥留在服务端。页面可分别选择后续自主调查和报告的首选项，仍保留故障回退。Ollama 仅接收简报证据。普通聊天和向量化不受此策略影响。
- 在告警事件中提交经验，由同环境另一名有写权限的用户在知识中心审批。确认、纠正、撤销都要复核。旧的直接变更接口仅接受 MERGE 和 SPLIT，直接修改经验返回 HTTP 409。客户端应先读取 GET /api/workspace/events/{event}/knowledge，再 POST /api/workspace/proposals/{event}，由其他人 POST /api/workspace/proposals/{id}/review，带 env 和审批参数 approve。
- 共享上传使用应用 API Key，文件跨环境共享。上传成功后可用响应中的 taskId 查询 GET /api/index/tasks/{taskId}，以 SUCCESS 判断索引完成。
- 新增 workspace_policy 和 workspace_proposal。回退旧 JAR 前先将必要的动态限制同步到静态授权，暂停审批并保留新表。旧版不执行动态授权和双人审批。恢复整库会覆盖备份后的变更。
