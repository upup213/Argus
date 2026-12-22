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

部署时使用 HTTPS 或 SSH 本地转发。系统设置中仅提供 API Key 可进入聊天，管理功能还需资产账号和令牌。会话不写入浏览器持久化存储。依赖拓扑按需加载 ECharts，交互控件使用 Vue 和原生表单。

