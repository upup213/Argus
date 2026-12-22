# 独立 Compose 部署与依赖链路验收

2026-12-21，压测机 AGENT_IP 上的独立 Docker Compose 项目。完整服务栈使用隔离数据库、Redis、Milvus、Prometheus、Loki 和 Alertmanager，未触及正式 `/opt/argus` 项目。验收脚本在 [verify_standalone_compose.py](../../../verify_standalone_compose.py)，机器结果见 [result.json](result.json)。

## 结果

| 项目 | 结果 |
|---|---|
| 镜像与候选包 | 7 个服务均健康。JAR SHA-256 为 `0e457983f758da3632524187a2e4a80d7ca664af58fe469976e1f03135a8c201` |
| 网络与端口 | 服务只连项目专属 Compose 网络，无发布到宿主机的端口。Redis 会话网和 Milvus 向量网为 internal 网络 |
| 普通聊天资产请求 | 返回 200，模型、Planner、Executor、Prometheus、Loki 调用数均为 0，终态唯一 |
| SSE 资产请求 | 返回 200，五类调用数均为 0，异步终态唯一且保留原请求 ID |
| Prometheus | 独立调查真实访问 Prometheus 一次，读取 `36` 个样本 |
| Redis | 验证会话状态和预置 embedding cache 命中 |
| Milvus | 上传任务成功，向量写入并从 Milvus 读回 |
| 告警和 Loki | Alertmanager 正常送达隔离 Webhook，模型分析成功，Loki 命中 1 条合成日志，事件恢复到原事件 ID `33ad37a3-0747-4287-9699-b36584058e77` |
| 应用重建 | 强制重建应用容器后，Redis 会话和 Milvus 向量仍可读，告警事件仍为 resolved |

普通聊天和 SSE 请求证据：

```text
compose-web-3a2998700fd542bc9559b22a3d492891 model=0 planner=0 executor=0 prometheus=0 loki=0 async_worker=false
compose-web-58b135f188dc4f0ba68cbc0514ef2919 model=0 planner=0 executor=0 prometheus=0 loki=0 async_worker=true
```

告警证据为 `trace_id=alert-33ad37a3-0747-4287-9699-b36584058e77-1 path=alert-analysis route=ALERT http_status=0 outcome=RETURNED async_worker=false model=1 planner=0 executor=0 prometheus=0 loki=1`。告警分析状态为 `succeeded`，恢复与 firing 记录对应同一事件。

## 配置修正

统一单机部署使用 `deploy/alerting/compose.yaml` 与 `standalone.yaml`。应用接入 default、session、vectors 三个网络，Redis 只接入 session，Milvus 只接入 vectors。Prometheus 和 Loki 在 default 网络供应用访问。隔离验收覆盖层不发布应用或 Prometheus 端口。

Prometheus 和规则文件需容器可读。Alertmanager 以 UID 65534 运行，因此 token 文件采用 UID/GID 65534、权限 600。Redis 健康检查通过 `REDISCLI_AUTH` 传递认证，不把密码放入命令行。

首轮发现 Prometheus 配置文件权限和 Alertmanager token 属主问题，修正后完整复跑通过。脚本使用每轮唯一的资产 ID，可重复执行。正式部署保持未改动。

## 清理

验收完成后按精确 Compose 项目名执行 `down -v`，验证本轮容器、网络和卷均已移除，并删除该项目的 `/tmp` 临时目录。正式项目和既有数据卷未清理。
