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

示例使用测试序列名，接入时请替换为实际序列。

## 授权直接依赖与日志

自动调查通过目录的可选 policies 数组授权。每项 source 填写与 bindings 完全一致的源部署，原秒杀应用使用 application 配置。每项 dependencies 只授权一个目标部署和明确列出的指标，目标必须属于同一个环境，登记了唯一的直接出边，且目标服务只有一个有效部署。默认不授权任何依赖。授权与拓扑取交集，不能跟随第二跳。每轮最多 2 次依赖取证，占用原调查预算。模型只选择候选编号，查询参数由服务端生成。

日志使用源策略或目标依赖中的 logs 开关。开启时仍需配置 Loki，并为部署登记唯一的 loki.job、loki.instance、loki.serviceName。查询固定匹配 environment、job、instance、service_name，筛选错误和超时，最多返回 20 条的统计摘要，日志正文不进入模型。仅已有单环境秒杀流使用 legacyStream，匹配没有 environment 标签的历史流，不适用于共享环境。目标日志始终匹配环境。无记录不能证明系统正常。

业务追踪 ID 已限定范围的事件沿用原追踪查询，不追加跨服务查询。共享部署模式及事件简报模式保持原授权边界。资产、绑定和边需在事发时及执行时版本一致，查询窗口取各自生效时间与事发前 15 分钟的交集。若来源已配置策略但标签冲突或资产失效，将拒绝调查。

在压测机 /opt/argus/monitor 执行 `python3 -B verify_catalog.py --test-host --joint` 会写入并恢复五条演练事件，使用常驻模型和遥测。历史正对照依赖 2026-12-22 10:53:57.785 UTC 的 Prometheus 保留数据。请仅在飞书关闭的测试实例运行。
