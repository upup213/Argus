# 2026-12-22 真实依赖联合验收

**限定场景通过。** 压测机独立应用使用同一候选，真实调用 Qwen、DeepSeek、Prometheus、Loki、Ollama，完成降级保存与同事件恢复。跨服务验收采用真实依赖关系和合成告警。常驻部署、业务机、告警路由未修改，未压测、未向业务注入故障、未发送外部通知。

- 应用提交 `c8849178fb6f1f568f09f809a8653eb7a2f11811`，由常驻包复制，SHA-256 为 `554ad382206d8b8dd91bdf6fed35f76f46eab6ae5dc704db6c151416db72c227`。[构建记录](../20261222-investigation/summary.md)
- [最终联合轨迹](joint.txt) 与 [拓扑回放](topology.txt) 只保留阶段、状态、动作、数量。收尾复核常驻应用 UP，重启计数 0，JAR 摘要一致，告警共 19 条。临时模型容器、测试数据库、网络和远端验收目录已清理。

## 调查与切换

1. 以合成演练事件 AvailabilityCheck 触发独立 Worker。事件时间为 2026-12-22 04:16:00 UTC，读取此前 15 分钟的历史窗口。内部文档查询不可用，无手册绑定。Qwen Plus 选择 UP，真实 Prometheus 返回一条时间序列，执行状态 OK。
2. 隔离代理对第二轮主端请求返回 401，真实 DeepSeek Flash 选择 logs，真实 Loki 返回一个日志流，执行状态 OK。两个动作均通过 Planner 校验。第三轮主端冷却，代理对备用端返回 429。云端不可用信号均由测试端产生，真实供应商未发生已知故障。
3. 计划停止，未追加指标或日志查询。真实 Ollama qwen2.5:0.5b 接收统计，生成带降级标记的简报。仅一次持久化成功，恢复沿用原事件 ID。
4. 为避免将历史业务内容发到云端，客户端仅使用动作候选和已执行动作重建合成提示，明确要求按 UP、logs 顺序检查。验证范围是切换、上下文传递、工具执行和恢复。不能由此判断开放式自主选工具或根因定位的准确率。
5. 首次使用当前窗口，Loki 为空且备用决策未通过校验，默认策略接手，恢复通知等待超时。后续改用有样本的历史窗口，收紧合成提示，隔离 Prometheus 设置 5 秒重发间隔，修复目标列表尚为空时过早读取的问题。最终脚本复跑通过。

## 独立监控

隔离 Prometheus 3.5.0 真实抓取独立应用的 /actuator/prometheus，队列采样年龄小于 60 秒，[三条规则](../../../alerting/argus-worker.rules.yml) 评估健康。单独的限时测试规则 ArgusDeliveryFixture 经隔离 Alertmanager 0.28.1 发送到本地接收器，依次收到 firing、resolved。隔离库仍仅有一条业务演练事件，未自循环。未制造真实积压、未分别触发三条规则，未验证外部通知。常驻 Prometheus 只抓取 seckill，未启用独立监控。

## 拓扑边界

业务机 Compose 显示 seckill-app 依赖健康的 Redis、RabbitMQ 和 MySQL。使用独立应用通过资产接口登记相同的三条边、模拟部署绑定和一个无关服务。投递五条合成告警，秒杀服务得到三条建议，每个依赖仅反向查到秒杀服务，无关服务为空，越权被拒，自动合并数为零。常驻资产库和监控没有覆盖其他三项服务，19 条历史告警均为 seckill。真实多服务告警命中及误报率仍待验。

## 复现

1. 在测试机权限受限的全新目录准备 candidate.jar、[数据库夹具](../../../pg16_boot_fixture.py)、[联合脚本](../../../verify_joint_investigation.py)、[依赖脚本](../../../verify_incident_dependencies.py)，将上述规则复制为 worker.yml。需要与本次同名的常驻监控容器、已有镜像及临时 Ollama 容器，预装 qwen2.5:0.5b。用 docker exec 验证模型存在。临时目录会写入一次性抓取配置，验收后清理。
2. 在测试机运行 `python3 verify_incident_dependencies.py --seckill`。另选择监控保留期内确有指标和日志的 15 分钟窗口。用受信客户端环境提供 DASHSCOPE_API_KEY 和 DEEPSEEK_API_KEY，真实调用计费。使用 [客户端](../../../joint_cloud_client.py) 执行下列命令，替换主机别名、路径、容器名和窗口结束时间。不要单独把联合脚本输出重定向成离线日志，它需要客户端往返交互。本次用已有主机指纹校验的 SSH 通道调用同一个 relay 函数。

```sh
python deploy/joint_cloud_client.py ssh TEST_HOST 'cd PRIVATE_DIR && python3 -u verify_joint_investigation.py OLLAMA_CONTAINER 2026-12-22T04:16:00Z'
```
