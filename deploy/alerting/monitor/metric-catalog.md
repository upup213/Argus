# 为自动告警调查接入新资产

适用范围为常驻测试环境的自主告警调查。共享部署授权调查仍仅执行既有可用性检查，事件简报模式不扩大权限。秒杀应用继续使用原有计算指标和日志工具。新目录用于按部署查询直接采集的单条时间序列。

模型在每次决策时直接收到当前可选指标的编号和含义。程序从资产版本确定范围，执行通用 queryMetricRange。目录发现由 listMetrics 在请求内完成，无需模型额外调用。模型不能填写 PromQL 或替换实例。报告由实际样本汇总生成，last 指窗口内最后一个有效样本，采样缺失期间不能推断健康。

## 新增中间件

1. 让 Prometheus 采集所需指标，每个指标在 environment、service、job、instance 四个标签下只能匹配一条序列。多分区指标可先使用 Prometheus 记录规则聚合。新的采集协议可能需要额外 exporter。
2. 在相同环境登记主机、服务和部署，绑定 Prometheus 的 job 和 instance。告警必须携带四个匹配标签。部署、主机、服务必须在告警发生时和查询时有效，版本一致。若存在同环境重复映射，查询会被拒绝。
3. 复制[内置目录](../../../src/main/resources/metric-catalog.json)，将下面示例的 profile 和 binding 分别并入 profiles、bindings。外部配置替换整个目录，需保留仍在用的条目。

```json
{
  "profiles": {
    "stream": [
      {"id":"LAG","series":"consumer_lag","description":"消费滞后消息数"}
    ]
  },
  "bindings": [
    {"profile":"stream","environment":"lab","service":"queue","deployment":"node","job":"kafka","instance":"k1"}
  ]
}
```

4. 将完整 JSON 只读挂载到应用容器，设置 `ARGUS_METRICS_CATALOG=file:/etc/argus/metric-catalog.json` 并重建应用容器。使用受信任的运维配置，每个 profile 支持 1 至 32 个指标，series 只能是指标名。启动时校验配置，变更后需要重启。保留旧文件便于回退。
5. 确认告警轨迹出现 tools/catalog，检查 decision/model 选项、executor/OK 样本数、supervisor/valid 和恢复事件 ID。窗口最长为告警前 15 分钟，且不早于当前绑定的生效时间。只有取得有效指标样本且报告与实际证据一致才能通过。该路径不调用应用日志、数据库诊断或任意外部工具。

示例使用测试序列名，接入时请替换为实际序列。若要读日志、执行专用诊断或跨服务取证，还需要对应数据源和独立授权。
