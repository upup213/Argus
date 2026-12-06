> 来源：Kubernetes 官方文档（中文）
> 原文路径：content/zh-cn/docs/reference/external-api/custom-metrics.v1beta2.md
> 抓取时间：2026-11-30
> 说明：来自官方仓库 markdown 源，已去除 front matter 与 shortcode

<p>v1beta2 包是 v1beta2 版本的 custom_metrics API。</p>

## 资源类型   {#resource-types}

- [MetricListOptions](#custom-metrics-k8s-io-v1beta2-MetricListOptions)
- [MetricValue](#custom-metrics-k8s-io-v1beta2-MetricValue)
- [MetricValueList](#custom-metrics-k8s-io-v1beta2-MetricValueList)

## `MetricListOptions`     {#custom-metrics-k8s-io-v1beta2-MetricListOptions}

<p>

<p>MetricListOptions 用于按其标签选择算符来选择指标。</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>apiVersion</code><br/>string</td><td><code>custom.metrics.k8s.io/v1beta2</code></td></tr>
<tr><td><code>kind</code><br/>string</td><td><code>MetricListOptions</code></td></tr>

<tr><td><code>labelSelector</code><br/>
<code>string</code>
</td>
<td>

   <p>这个选择算符通过标签来限制所返回对象的列表。
默认为任意值。</p>
</td>
</tr>
<tr><td><code>metricLabelSelector</code><br/>
<code>string</code>
</td>
<td>

   <p>这个选择算符通过标签来限制所返回指标的列表。</p>
</td>
</tr>
</tbody>
</table>

## `MetricValue`     {#custom-metrics-k8s-io-v1beta2-MetricValue}

**出现在：**

- [MetricValueList](#custom-metrics-k8s-io-v1beta2-MetricValueList)

<p>MetricValue 是某些对象的指标值。</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>apiVersion</code><br/>string</td><td><code>custom.metrics.k8s.io/v1beta2</code></td></tr>
<tr><td><code>kind</code><br/>string</td><td><code>MetricValue</code></td></tr>

<tr><td><code>describedObject</code> <B>[必需]</B><br/>
<a href="https://kubernetes.io/docs/reference/generated/kubernetes-api/v1.37/#objectreference-v1-core"><code>core/v1.ObjectReference</code></a>
</td>
<td>
<p>

指向描述对象的引用。
</p>
</td>
</tr>
<tr><td><code>metric</code> <B>[必需]</B><br/>
<a href="#custom-metrics-k8s-io-v1beta2-MetricIdentifier"><code>MetricIdentifier</code></a>
</td>
<td>
   <span class="text-muted">无描述。</span></td>
</tr>
<tr><td><code>timestamp</code> <B>[必需]</B><br/>
<a href="https://kubernetes.io/docs/reference/generated/kubernetes-api/v1.37/#time-v1-meta"><code>meta/v1.Time</code></a>
</td>
<td>
<p>

标明度量值生成的时间。
</p>
</td>
</tr>
<tr><td><code>windowSeconds</code> <B>[必需]</B><br/>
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

## `MetricValueList`     {#custom-metrics-k8s-io-v1beta2-MetricValueList}

<p>

MetricValueList 是某个给定指标的某些对象集的数值列表。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>apiVersion</code><br/>string</td><td><code>custom.metrics.k8s.io/v1beta2</code></td></tr>
<tr><td><code>kind</code><br/>string</td><td><code>MetricValueList</code></td></tr>

<tr><td><code>metadata</code> <B>[必需]</B><br/>
<a href="https://kubernetes.io/docs/reference/generated/kubernetes-api/v1.37/#listmeta-v1-meta"><code>meta/v1.ListMeta</code></a>
</td>
<td>
   <span class="text-muted">无描述。</span></td>
</tr>
<tr><td><code>items</code> <B>[必需]</B><br/>
<a href="#custom-metrics-k8s-io-v1beta2-MetricValue"><code>[]MetricValue</code></a>
</td>
<td>
<p>

所描述对象的度量值。
</p>
</td>
</tr>
</tbody>
</table>

## `MetricIdentifier`     {#custom-metrics-k8s-io-v1beta2-MetricIdentifier}

**出现在：**

- [MetricValue](#custom-metrics-k8s-io-v1beta2-MetricValue)

<p>

MetricIdentifier 按名称和可选的选择算符来标识指标。
</p>

<table class="table">
<thead><tr><th width="30%">字段</th><th>描述</th></tr></thead>
<tbody>

<tr><td><code>name</code> <B>[必需]</B><br/>
<code>string</code>
</td>
<td>
<p>

name 是给定指标的名称。
</p>
</td>
</tr>
<tr><td><code>selector</code><br/>
<a href="https://kubernetes.io/docs/reference/generated/kubernetes-api/v1.37/#labelselector-v1-meta"><code>meta/v1.LabelSelector</code></a>
</td>
<td>
<p>

selector 表示可用于选择此指标的标签选择算符，通常就是传递给查询用于获取此指标的选择算符。
当留空时，仅使用指标的 Name 来采集指标。
</p>
</td>
</tr>
</tbody>
</table>
