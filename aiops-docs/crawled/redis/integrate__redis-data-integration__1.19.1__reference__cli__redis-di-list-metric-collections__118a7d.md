> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/1.19.1/reference/cli/redis-di-list-metric-collections.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Lists the metric collections of a pipeline. Metric collections hold the raw component metrics that
the [`describe`](/content/integrate/redis-data-integration/1.19.1/reference/cli/redis-di-describe.md)
command summarizes in its Statistics and Performance sections. This command is most useful with
`-o json` or `-o yaml` for scripting and for tools such as `jq`.

## Usage

```
redis-di list-metric-collections [flags]
```

## Options

| Option             | Description                                          |
| :----------------- | :--------------------------------------------------- |
| `-p`, `--pipeline` | Pipeline to target (default `default`).              |
| `-o`, `--output`   | Output format: `table` (default), `json`, or `yaml`. |

This command also accepts the
[global options](/content/integrate/redis-data-integration/1.19.1/reference/cli/redis-di.md#global-options).

## Example

```bash
redis-di list-metric-collections
```
