# Argus 工作台独立部署

压测机上使用 `web` 容器提供 Vue 静态资源与 HTTPS。工作台通过同源路径调用 `app:9900`。独立的 `ingest` 容器继续处理日志。两个 Nginx 使用不同的配置和证书。

## 从本机访问

当前压测机已叠加 [web-direct.yaml](../web-direct.yaml)，可从已放行的出口 IP 访问 `https://<压测机公网IPv4>/`。使用自签测试证书，默认浏览器会提示证书颁发机构不受信任。先通过 SSH 核对服务器证书。客户端切换网络或 VPN 后，如果直连返回 403，核对实际出口 IP 和服务器的 `web/access.conf`。

默认配置仍只在回环地址监听 443。也可以使用 SSH 转发，将下面的 SSH 目标换成已配置的压测机别名或用户名和主机，保持转发窗口打开。

```sh
ssh -N -o ExitOnForwardFailure=yes -L 127.0.0.1:8443:127.0.0.1:443 user@agent-host
```

浏览器打开 `https://127.0.0.1:8443/`。压测机使用测试自签证书，浏览器默认不信任。在输入凭据前通过 SSH 核对证书指纹，或替换为受信任证书。请勿全局关闭浏览器证书校验。协议或端口变更后，浏览器本地历史与旧站点隔离。后端 9900 保留 API 和监控用途，独立包不提供 HTML 页面。

## 启用或撤回定向直连

- 先同步新版 `web/nginx.conf`，确认包含来源限制的 include。将 `web-direct.yaml` 放到部署根目录。独立创建服务器端的 `web/access.conf`，逐行写入 `allow 127.0.0.1;`、`allow <web容器所在Docker网络的网关地址>;` 和 `allow <客户端出口IPv4>;`，末尾写入 `deny all;`。只信任已核对的来源。该文件不提交 Git。
- 在原 `COMPOSE_FILE` 的 `web.yaml` 后追加 `:web-direct.yaml`。将 `ARGUS_WEB_DIRECT_IP` 设为服务器主网卡实际绑定的 IPv4。云端做地址转换时，证书 SAN 应另行包含浏览器使用的公网 IP。下文的本地证书示例只适用于回环访问。云安全组建议仅对指定来源开放 TCP 443。
- 运行 `docker compose config --quiet`，再执行 `docker compose up -d --no-deps --force-recreate web`。检查 `docker compose exec -T web nginx -T` 中的来源限制已加载，并从客户端验证页面、健康检查和鉴权。仅修改来源文件时也应重建 web，以重新绑定文件。
- 如需撤回直连，移除 `:web-direct.yaml` 与 `ARGUS_WEB_DIRECT_IP`，仅重建 web，并核对 `docker compose port web 8443` 仅显示回环地址。此次配置及证书备份在服务器 `/opt/argus/releases/web-direct-20261223-154854`。

## 第一次部署

1. 以 [compose.yaml](../compose.yaml) 所在目录为部署根目录，复制 [web.yaml](../web.yaml)、`web/nginx.conf`、`web/publish.py`。在该目录的 `.env` 原有 `COMPOSE_FILE` 末尾追加 `:web.yaml`，保留原有服务。可用 `ARGUS_WEB_IMAGE` 指定经过验证的 Nginx 镜像摘要，`ARGUS_WEB_PORT` 修改回环端口。
2. 在服务器上配置 `web/tls/fullchain.pem` 和 `web/tls/privkey.pem`。私钥权限 0600，目录权限 0700。不要把私钥放进静态目录。测试用的本地证书可用以下命令首次生成。

```sh
install -d -m 700 web/tls
test ! -e web/tls/privkey.pem && test ! -e web/tls/fullchain.pem && (
  umask 077
  openssl req -x509 -newkey rsa:3072 -sha256 -days 180 -nodes -subj /CN=localhost \
    -addext 'subjectAltName=DNS:localhost,IP:127.0.0.1' -addext 'basicConstraints=critical,CA:FALSE' \
    -addext 'extendedKeyUsage=serverAuth' -keyout web/tls/privkey.pem -out web/tls/fullchain.pem
)
openssl x509 -in web/tls/fullchain.pem -noout -dates -fingerprint -sha256
```

3. 按下节发布静态文件，然后执行以下命令。配置文件或证书更新后重新校验并重建 web。更换证书时同步核对客户端信任。

```sh
docker compose config --quiet
docker compose up -d --no-deps web
docker compose exec -T web nginx -t
curl -fsS --cacert web/tls/fullchain.pem https://127.0.0.1/actuator/health
```

## 独立发布和回退

在开发机 `frontend/` 中执行 `npm ci --ignore-scripts`、`npm run build` 和 `npm test`。将 dist 上传到服务器独立暂存目录。以下命令在服务器部署根目录运行，发布程序会输出 64 位版本摘要。先保存上一版摘要再切换。

```sh
python3 web/publish.py --dist /path/to/dist
# 需要回退时执行
python3 web/publish.py --rollback "$PREVIOUS_WEB_SHA256"
```

发布程序先检查入口与引用的资源，保留旧文件并原子替换首页。首页不缓存，文件名含摘要的静态资源长期缓存。回退只更换入口，不重启容器。保留 `web/releases` 和已发布的 `web/site/vendor/workspace` 以支持旧页面按需加载及回退。

后端在独立的干净工作目录构建 `mvn clean package -Papi-only`。备份当前 `app.jar` 后安装校验过的新 JAR，执行 `docker compose up -d --no-deps --force-recreate app`。回退时换回备份并执行相同命令。配置使用 Docker DNS 动态解析 app，后端重建期间 API 会短暂中断。普通前端换版不需要这个步骤。

## 验证

- 通过 HTTPS 访问首页、拓扑图和告警，确认未登录读取 `/api/assets/profile` 返回 401。只代理 `/actuator/health`，监控抓取和告警写入仍走内部路径。检查聊天与调查两条 SSE 路径的配置，避免代理缓存响应。
- [浏览器验收脚本](../../verify_workspace_live.cjs) 通过标准输入接收测试凭据。HTTPS 转发测试将 SSH 核验过的证书公钥 SHA-256（Base64）传给 `ARGUS_WEB_TEST_SPKI`，仅对本次测试浏览器放行该证书公钥。未设置时保留原 HTTP 测试模式。
- [本轮验收结果](../../evidence/asset-uat/20261223-web-split/summary.md)
