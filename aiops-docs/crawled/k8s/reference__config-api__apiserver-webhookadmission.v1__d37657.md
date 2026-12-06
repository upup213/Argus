> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/config-api/apiserver-webhookadmission.v1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

<p>

此 API 的版本是 v1。
</p>

## 资源类型   {#resource-types}

- [WebhookAdmission](#apiserver-config-k8s-io-v1-WebhookAdmission)

## `WebhookAdmission`     {#apiserver-config-k8s-io-v1-WebhookAdmission}

<p>

WebhookAdmission 为 Webhook 准入控制器提供配置信息。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>apiVersion</code><br/>string</td><td><code>apiserver.config.k8s.io/v1</code></td></tr>
<tr><td><code>kind</code><br/>string</td><td><code>WebhookAdmission</code></td></tr>

<tr><td><code>kubeConfigFile</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
<p>

字段 <code>kubeConfigFile</code> 包含指向 kubeconfig 文件的路径。
</p>
</td>
</tr>

<tr><td><code>staticManifestsDir</code><br/>
<code>string</code>
</td>
<td>
   <p>

<code>staticManifestsDir</code>< 是一个目录路径，用于存放在启动时加载的静态 Webhook 配置文件。
会读取扩展名为 .yaml、.yml 和 .json 的文件。仅支持 admissionregistration.k8s.io/v1
ValidatingWebhookConfiguration 和 MutatingWebhookConfiguration 资源。
使用此字段需要启用 ManifestBasedAdmissionControlConfig 特性门控。
</p>
</td>
</tr>

</tbody>
</table>
