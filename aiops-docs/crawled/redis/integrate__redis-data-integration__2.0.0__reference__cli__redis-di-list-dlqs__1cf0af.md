> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/2.0.0/reference/cli/redis-di-list-dlqs.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Lists the dead-letter queues (DLQs) of a pipeline with their record counts. A DLQ holds the records
that RDI rejected. Use
[`list-dlq-records`](/content/integrate/redis-data-integration/2.0.0/reference/cli/redis-di-list-dlq-records.md)
to read the records of a single queue.

There is one queue per source table, named `.`, where ``
is the source name from `config.yaml` and `` is the qualified table name,
such as `public.users` for PostgreSQL or `inventory.dbo.users` for SQL Server. See
[Rejected records](/content/integrate/redis-data-integration/2.0.0/data-pipelines/rejected-records.md#how-rdi-stores-rejected-records)
for the form each database uses.

## Usage

```
redis-di list-dlqs [flags]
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
redis-di list-dlqs
```
