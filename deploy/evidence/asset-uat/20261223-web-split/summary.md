# 2026-12-23 工作台独立部署验收

压测机已运行独立的 Nginx 工作台和 Spring Boot API。代码提交 `f8dec404846fbbcf0484e40695635acbcb14a918`。仅回环开放 443 和 9900，保留原有日志接入。没有修改公网访问策略或发送额外飞书消息。

## 发布与回退

| 项目 | 实测结果 |
|---|---|
| Vue 前端 | Node 24 构建、替代 API 的浏览器测试均通过。独立发布脚本只选取新入口的 JS、CSS 和拓扑脚本 |
| 前端切换 | 原版 → 新版 → 回退原版 → 新版，逐次通过 HTTPS 比对首页。四次检查的 app、web 启动时间分别保持为 07:05:09.591509251Z、07:19:30.546684696Z |
| 后端切换 | API 包排除了静态文件，替换 JAR 并仅重建 app。web 启动时间不变，代理恢复后再次通过 Chrome 验收。重建期间 API 有短暂中断 |
| 后端回归 | 初版 `5dccaa9` 通过独立 PostgreSQL 16 回归，244 项中 238 通过、6 跳过。发现直连 API 根路径误报 500，最终包仅 GlobalExceptionHandler.class 变化。修复后定向回归 12 通过、1 跳过，实测根路径 404 |
| 常驻状态 | 最终检查 app UP、web healthy、5 个目标健康、13 条规则正常，飞书继续开启且无待投递消息 |

原前端摘要 `ab672820119187bd5d5ef87cc7e88b8a03dc2773ad109cde77f20f38ffa90ae2`，最终前端摘要 `942a35b90319a3df72d8f9697f376ddbed5df160c2efb0dd7ada7da891ed63c3`。两次构建使用相同的 Vue 业务代码，新入口增加站点图标和来源策略。摘要覆盖入口和被引用的资源。

当前 JAR SHA-256 为 `846058516b9fd8696b94aa84519660e7d15da9fbb1601cf9a618a040ed5d0b40`。合包备份为 `/opt/argus/releases/api-only-20261223-152559/app.jar`，前一版 API 包为 `/opt/argus/releases/api-only-20261223-153223/app.jar`。启用 web 之前的 Compose 环境文件备份在服务器 `/opt/argus/releases/web-https-1223/.env`。本轮无数据库迁移。

## 最终访问检查

- [Chrome 实测](browser.txt)使用 SSH 本地转发、仅限本次浏览器的测试证书公钥校验及只读账号。可查看服务、资产、依赖拓扑和告警。普通聊天与 SSE 均返回正确部署和独立请求 ID，刷新后可恢复本地加密会话。
- [HTTP 检查](checks.txt)核对 HTTPS 首页及三份静态资源的内容和缓存策略，资产接口未认证返回 401，监控抓取和告警写入入口不对工作台开放。聊天 SSE 收到 session、content、steps、done，响应标明不缓冲。未执行全局告警分析。
- 当前测试证书仅供 localhost 及 127.0.0.1 使用，2027-06-21 07:19:29 UTC 到期。未安装系统根证书。访问、证书替换和发布回退见[操作说明](../../../alerting/web/README.md)。
