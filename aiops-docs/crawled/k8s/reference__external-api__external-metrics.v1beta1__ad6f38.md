> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/external-api/external-metrics.v1beta1.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

<p>

v1beta1 包是 v1beta1 版本的外部指标 API。
</p>

## 资源类型   {#resource-types}

- [ExternalMetricValue](#external-metrics-k8s-io-v1beta1-ExternalMetricValue)
- [ExternalMetricValueList](#external-metrics-k8s-io-v1beta1-ExternalMetricValueList)

## `ExternalMetricValue`     {#external-metrics-k8s-io-v1beta1-ExternalMetricValue}

**出现在：**

- [ExternalMetricValueList](#external-metrics-k8s-io-v1beta1-ExternalMetricValueList)

<p>

ExternalMetricValue 是外部指标的一个度量值。
单个度量值由指标名称和一组字符串标签标识。
对于一个指标，可以有多个具有不同标签集的值。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>apiVersion</code><br/>string</td><td><code>external.metrics.k8s.io/v1beta1</code></td></tr>
<tr><td><code>kind</code><br/>string</td><td><code>ExternalMetricValue</code></td></tr>

<tr><td><code>metricName</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
<p>

指标的名称。
</p>
</td>
</tr>
<tr><td><code>metricLabels</code> <B>[必需]</B><br/>
<code>map[string]string</code>
</td>
<td>
<p>

用于标识指标的单个时间序列的标签集。
</p>
</td>
</tr>
<tr><td><code>timestamp</code> <B>[必需]</B><br/>
<a href="https://kubernetes.io/docs/reference/generated/kubernetes-api/v1.37/#time-v1-meta"><code>meta/v1.Time</code></a>
</td>
<td>
<p>

标明这些度量值生成的时间。
</p>
</td>
</tr>
<tr><td><code>window</code> <B>[必需]</B><br/>
<code>int64</code>
</td>
<td>
<p>

当返回根据累积度量计算的速率度量值时，此字段标明计算这些度量值的时间窗口
（[Timestamp-Window, Timestamp]）（或对于非计算的瞬时度量值为零）。
</p>
</td>
</tr>
<tr><td><code>value</code> <B>[必需]</B><br/>
<a href="https://pkg.go.dev/k8s.io/apimachinery/pkg/api/resource#Quantity"><code>k8s.io/apimachinery/pkg/api/resource.Quantity</code></a>
</td>
<td>
<p>

度量值。
</p>
</td>
</tr>
</tbody>
</table>

## `ExternalMetricValueList`     {#external-metrics-k8s-io-v1beta1-ExternalMetricValueList}

<p>

ExternalMetricValueList 是某个给定指标的某些标签集的数值列表。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>apiVersion</code><br/>string</td><td><code>external.metrics.k8s.io/v1beta1</code></td></tr>
<tr><td><code>kind</code><br/>string</td><td><code>ExternalMetricValueList</code></td></tr>

<tr><td><code>metadata</code> <B>[必需]</B><br/>
<a href="https://kubernetes.io/docs/reference/generated/kubernetes-api/37/#listmeta-v1-meta"><code>meta/v1.ListMeta</code></a>
</td>
<td>
<span class="text-muted">

无描述。
</span></td>
</tr>
<tr><td><code>items</code> <B>[必需]</B><br/>
<a href="#external-metrics-k8s-io-v1beta1-ExternalMetricValue"><code>[]ExternalMetricValue</code></a>
</td>
<td>
<p>

与给定标签集匹配的度量值。
</p>
</td>
</tr>
</tbody>
</table>
