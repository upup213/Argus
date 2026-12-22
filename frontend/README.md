# Argus 工作台

使用 Node 24、npm 和 Chrome。在此目录执行以下命令，开发服务器将 API 代理到本机 9900 端口。

```sh
npm ci --ignore-scripts
npm run dev
```

发布前执行下列命令。测试使用替代 API，不连接业务环境。构建和测试成功后同步到 Spring Boot 静态目录，提交源码、锁文件、index.html 和 vendor/workspace 一起发布。Maven 直接打包已经同步的文件。

```sh
npm run build
npm test
npm run sync
```

部署时使用 HTTPS 或 SSH 本地转发。系统设置中仅提供 API Key 可进入聊天，管理功能还需资产账号和令牌。默认仅保留内存会话。系统设置可以启用加密存档，按站点、账号、环境分区，最多保存最近 50 条会话。刷新后重新连接并点击启用恢复。凭据变化后不能解密旧存档，清除浏览器站点数据会丢失存档。服务端会话仍按原过期策略处理。请求记录依赖 argus.observability.request-evidence 开关，仅覆盖五个已埋点入口，最多展示 100 次。依赖拓扑按需加载 ECharts，交互控件使用 Vue 和原生表单。

