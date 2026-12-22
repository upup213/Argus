# 连接池告警的日志检索

在 Agent 机的 Compose 项目根目录放置 evidence-cli 目录。构建与启动命令如下。将 evidence-cli/compose.yaml 追加到原有 COMPOSE_FILE，保留已有文件顺序。

```sh
docker build -t argus-log-cli:1 evidence-cli
install -d -m 0700 -o 65532 -g 65532 evidence-cli/ipc
docker compose up -d --no-deps log-cli
docker compose up -d --no-deps --force-recreate app
docker run --rm --network none --user 65532:65532 --read-only --tmpfs /tmp:size=4m -v "$PWD/evidence-cli:/tests:ro" -w /tests argus-log-cli:1 python -B test_worker.py
```

应用通过 Unix socket 连接，当前应用容器以 root 运行。若改用普通用户，需同步配置 socket 权限。工作进程在无网络的非 root 容器运行，仅挂载脚本和 socket 目录。临时文件系统 32 MiB，单次写入最多 4 MiB，最多 12,000 行，保留 30 分钟，容器重建即清空。文件名由事件 UUID 与每次调查随机 UUID 组成。工作进程共享临时目录，隔离依赖应用绑定的随机标识，未对每个事件单独起容器。

自动告警 Supervisor 路径在工具结果写入执行历史前压缩 Loki 样本。沿用现有脱敏和每条 400 字符上限，自动 queryLogs 每页 1,000 行，最多 20 页、12,000 行或估算 3 MB，分页预算 3.5 秒。页尾相同时间戳整组重读，单个时间戳占满一页时停止并标记 PARTIAL。手动查询最多 12 行，业务 trace 查询最多 30 行。模型没有路径、命令文本或任意文件写入权限。手动对话和独立的 eventOnly 路径不在此改动范围内。

连接池告警的非空未分类样本增加一轮检索预算。Planner 在 exceptions、timeouts、failures、context 中选一项。context 提取首个异常及前后各一行的状态码和整数毫秒值。jq 提取消息，grep 匹配，异常按 sort、uniq 和 head 统计前五项，其他操作只给出命中数量和前五个样本行号。行号从 1 开始，按 Loki 返回的时间倒序排列。命中次数仅代表样本内文本出现次数。空结果、存储失败或 12 行以内已明确 Hikari 超时不追加检索。工作区不可用仍保留摘要，不回传原文。

## 隔离回放

使用原 db-lab-01 演练的 15 分钟查询窗口，复用真实 Loki 和 Prometheus，独立 PostgreSQL，关闭飞书和现场 MySQL。每组仅运行一次，时间包含模型波动。日志时间为 UTC。用量按 usage/reported 相加。baseline.txt 是同版摘要模式的对照，不是将日志正文直接送入模型。

| 模式 | 模型输入 / 输出 Token | 工具次数 | 分析耗时 |
| --- | --- | --- | --- |
| 关闭工作区，仅摘要 | 650 / 10 | 6 | 2297 ms |
| 每次非空都检索，初版 | 980 / 11 | 7 | 2617 ms |

两组都检出 HIKARI_TIMEOUT。初版在 1628 字符的原始工具 JSON 上返回 63 字符摘要和 80 字符统计，但额外模型调用增加了 330 输入 Token。replay.txt 还包含空日志对照。根据实测，最终版遇到已识别 Hikari 超时跳过重复检索。

最终版回放见 [final.txt](final.txt)。0481b632 对应同一超时窗口，输入 650、输出 10、6 次工具、2281 ms。2bf3b7cf 为 seckill-01 未分类样本，输入 817、输出 12、7 次工具、1802 ms，模型选择 timeouts，检索未命中。对照记录见 [baseline.txt](baseline.txt) 和 [replay.txt](replay.txt)。未验证大规模采集或相对旧版的账单节省。
## 2026-12-17 千条访问日志回放

北京时间 21:13:31 至 21:15:09，服务机本地 k6 通过临时回环代理请求真实订单查询接口。复用 order-drill.js，将第三段改为 55 秒升至 60 RPS。缺失订单预期返回 404 和业务码 40400。2,989 次检查通过，无丢弃，P95 为 3.54 ms。此数值包含代理开销，不代表跨机性能。

代理只记录演练标记、序号、状态码和耗时。独立 Alloy 实例采集到 Loki 的 access-93bc 标签。含一次探测共 2,990 行，回查序号 0 至 2989 完整且均为 404。这批数据来自访问代理，不能用于证明应用异常栈采集能力。

隔离库合成 SeckillPoolWaiting 事件的[完整轨迹](k6-access-trace.txt)中，前四轮由策略指定。独立标签没有对应的 Prometheus 指标。第 4 轮只落盘 12 行，第 5 轮模型选择 timeouts 且无命中。随后模型选择 5xx 比例和 P99，均无数据。策略在第 7 轮结束，报告保存成功。三次模型调用合计输入 664、输出 12 token。

## 2026-12-17 万行检索验收

压测机回环代理转发至真实只读订单接口。复用 order-drill.js，前两段不变，随后 15 秒升至 60 RPS、保持 150 秒，10 秒降到零。代理对第 5000 至 5002 次请求设置 0.1 毫秒超时，其余 1.5 秒。共 10,290 次 k6 请求，3 次预期注入的 504，零丢弃，P95 为 4.45 毫秒。加上一次探测，按代理时间戳直接导入 Loki 独立实例 bulk-93d。绕过 Alloy，未模拟数据库故障。

[完整轨迹](k6-bulk-trace.txt)来自隔离库合成告警，关闭飞书。Loki 计数 10,291，超时 3。自动 queryLogs 11 页完整读入 10,291 行，序列化结果 688,861 字符，压缩后 85 字符。模型选择 timeouts，命中倒序第 5290、5291、5292 行，随后查 P99 和 5xx。独立实例无指标，不能推断业务影响。耗时 3,559 毫秒，三次模型调用共输入 822、输出 12 token。两次演练数据不同，不能计算节省比例。
