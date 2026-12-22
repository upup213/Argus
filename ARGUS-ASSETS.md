# 5.1 部署查询

启用 alerting.enabled 后，AlertingDatabaseConfiguration 在事件脚本之后幂等执行 db/assets.sql。仅新增 asset_revision 和索引。环境内 ID 唯一且类型固定。每次 PUT 追加完整版本，记录账号、前值、后值和数据库时间。有效区间从写入时刻到下一版本生效前。停用主机或服务会隐藏相关部署。历史查询仍使用当前授权。

回滚应用时保留表即可。需要移除表时先停写并备份核对审计历史，再由 DBA 单独移除 asset_revision。不要删除事件库。

## 接口

保留 X-API-Key，额外传 X-Asset-User 和 X-Asset-Token。每个账号配置独立随机密钥，未配置拒绝。以下仅用于本地隔离环境。

```yaml
argus:
  assets:
    users:
      operator:
        token: ${ASSET_OPERATOR_TOKEN}
        environments: [lab]
        writer: true
```

逐条 PUT /api/assets?env=lab&expected=0 创建。GET /api/assets?env=lab 读取当前版本含停用项。更新时 expected 换成该对象的 revision，提交完整对象，冲突返回 409。active 设为 false 停用，设为 true 恢复。writer 为 false 仅允许读取。

```jsonl
{"id":"host-a","kind":"HOST","name":"测试主机","active":true}
{"id":"svc","kind":"SERVICE","name":"seckill","aliases":["秒杀系统"],"active":true}
{"id":"app-a","kind":"DEPLOYMENT","name":"测试副本","active":true,"host":"host-a","service":"svc","prometheus":{"job":"seckill","instance":"seckill-01"},"loki":{"job":"seckill","instance":"seckill-01","serviceName":"seckill-app"}}
```

标签依据 deploy/alerting/prometheus.yml、PrometheusMetrics 和 LokiLogQueryProvider 的选择器。现有调查工具另有实例白名单，资产登记不会扩大其权限。示例主机和环境为虚构值，正式登记前需核对部署清单、采集目标和日志流。

GET /api/assets/resolve?name=秒杀系统&env=lab 返回 OK、lab/svc、app-a、host-a 及两组标签。省略 env 查询所有授权环境。两个 GET 都可附 at 参数，使用 UTC ISO 时间。服务重名返回 AMBIGUOUS，缺绑定见 missing，未找到为 UNKNOWN，无有效部署为 NO_DEPLOYMENT。

POST /api/chat 或 /api/chat_stream 输入“秒杀系统部署在哪” → 程序匹配后缀 → resolveDeployment 读取请求身份 → 按环境查询最新有效版本 → 返回部署或缺口。模型无选择步骤，失败不回退到现场调查。此工具仅在请求线程直接调用，不加入告警共用工具池。不保存资产回答到聊天历史。现有网页未代传个人凭据。

本地测试 AssetsTest.lifecycle 使用独立 PostgreSQL 临时 schema，需 ARGUS_ASSET_TEST 指向本机测试库，测试角色 argustest。勿连接正式库。
