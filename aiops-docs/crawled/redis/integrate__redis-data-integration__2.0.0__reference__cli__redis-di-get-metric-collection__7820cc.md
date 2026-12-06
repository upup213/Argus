> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/2.0.0/reference/cli/redis-di-get-metric-collection.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Gets a single metric collection of a pipeline, returning its raw metric data. This command is most
useful with `-o json` or `-o yaml` for scripting and for tools such as `jq`. Use
[`list-metric-collections`](/content/integrate/redis-data-integration/2.0.0/reference/cli/redis-di-list-metric-collections.md)
to see the available collections.

## Usage

```
redis-di get-metric-collection  [flags]
```

## Options

| Option             | Description                                          |
| :----------------- | :--------------------------------------------------- |
| `-p`, `--pipeline` | Pipeline to target (default `default`).              |
| `-o`, `--output`   | Output format: `table` (default), `json`, or `yaml`. |

This command also accepts the
[global options](/content/integrate/redis-data-integration/2.0.0/reference/cli/redis-di.md#global-options).

## Example

```bash
redis-di get-metric-collection processor_metrics -o json
redis-di get-metric-collection collector-mysql_metrics -o json
```
