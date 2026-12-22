# 双机测试环境监控

本目录针对现有 seckill-lab 和 argus 两个 Compose 项目。业务机只有本地 Docker 读操作和主动 HTTPS 推送。压测机沿用带客户端证书校验的 Nginx 入口，新增精确路径 `/argus/telemetry`。bridge 不发布端口，内存只保留最近一次样本。超过 90 秒返回 collected=0，停止输出健康值。容器探针失败持续 1 分钟触发健康告警，采集失败持续 2 分钟触发采样告警。采集失败时无法判断业务健康。

## 部署顺序

两机使用 Python 3.10+，压测机需 PyYAML 和本地已有的镜像。脚本依赖断言检查，请使用普通 Python 模式。配置、密钥、备份和状态目录仅放在主机上。禁止用整目录同步删除远端生成的文件。

1. 确认业务机的 seckill-app 仍直接依赖同机 Redis、MySQL、RabbitMQ，容器名及网络与 collect.py 一致。RabbitMQ 启用 Prometheus 插件。将 collect.py 放入业务机 /opt/argus-monitor，运行 `CHECK_ONLY=1 python3 collect.py`。Redis 使用 INFO，MySQL 复用容器内 root 凭据通过本地 socket 执行 SHOW GLOBAL STATUS，RabbitMQ 使用内部指标接口。此测试部署依赖宿主 Docker 权限，长期运行宜改用专用低权限数据库账号。
2. 压测机 /opt/argus/monitor 设为 0700，复制本目录脚本、规则和 monitor.yaml，另将上级目录 argus-worker.rules.yml 复制到同一位置。确认项目原配置只有 seckill 抓取任务、Alertmanager 根路由发往 Argus、飞书关闭。执行 `python3 setup.py install`，保存 backup 指针指向的备份。此步备份配置和数据库，安装内部接收器，校验并重载 Nginx。Prometheus 密钥文件来自现有应用，权限 0400，轮换时同步更新该文件并重新检查抓取。
3. 业务机将两个 argus-sample 单元安装到 /etc/systemd/system，执行 `systemctl daemon-reload` 和 `systemctl enable --now argus-sample.timer`。检查 service 的 Result 和 ExecMainStatus，确认 30 秒周期推送成功。
4. 压测机执行 `python3 assets.py`，只补匹配 verified-51 的缺失资产。确认无活动告警后执行 `python3 setup.py configure`。配置先离线校验，再先加载独立路由，最后更新 Prometheus。重复执行保留首次备份，相同配置跳过写入，检测到漂移则停止。后续在 /opt/argus 操作 Prometheus 必须带上覆盖文件，例如 `docker compose -p argus -f compose.yaml -f monitor/monitor.yaml up -d --no-deps prometheus`，否则会丢失 app-key 挂载。其他服务按各自原有覆盖文件管理。
5. 等待至少 3 分钟后执行 `python3 -B verify.py`，检查目标、更新次数、路由、规则和应用健康。独立告警只保存在 monitor/state/worker.log，单文件 1 MiB，保留四份轮转。接收器和业务采集桥共用进程，同机故障时不具备异地送达能力。

## 复验

在压测机 monitor 目录执行 `python3 -B test_bridge.py`、`python3 -B delivery.py`。后者新建内部网络，复用当前镜像和 Worker 路由，默认丢弃其他消息，使用独立临时日志。规则测试使用以下命令。

```sh
docker run --rm --network none --entrypoint /bin/promtool -v "$PWD/rules.test.yml:/rules.test.yml:ro" -v "$PWD/dependencies.yml:/dependencies.yml:ro" -v "$PWD/argus-worker.rules.yml:/argus-worker.rules.yml:ro" prom/prometheus:v3.5.0 test rules /rules.test.yml
```

跨服务回放需要在压测机临时目录放入 deploy 下的 pg16_boot_fixture.py、verify_incident_dependencies.py 以及本目录 replay.py、assets.py。将当前 app.jar 链接为 candidate.jar，执行 `python3 -B verify_incident_dependencies.py --live-assets`。只读常驻资产和 Prometheus，将必要字段导入隔离 PostgreSQL 16，所有模拟告警仅投递给内部网络中的临时应用。脚本退出自动移除临时容器和网络，清理本次临时目录即可。

## 回退

先确认没有需要保留的活动告警和配置漂移，停止并禁用业务机 argus-sample.timer。按 backup 指针核实原始版本，从备份恢复 rules.yml 和 prometheus.yml，用原 compose.yaml 单独强制重建 Prometheus 并确认 seckill 抓取正常。随后恢复 alertmanager.yml 和 push.conf，分别执行 amtool check-config 和 nginx -t，校验通过后重载 Alertmanager 和 Nginx。确认 Loki 原入口可用后仅停用 dependency-bridge。若只回退采集，资产可保留。确需撤销时按当前版本依次停用本次创建的依赖边、部署、服务，保留历史修订。不要用整库备份覆盖此后的告警与资产变更。
