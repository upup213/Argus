> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/2.0.0/reference/cli/redis-di-list-dlq-records.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Lists the rejected records of a single dead-letter queue (DLQ), taking the queue name as an argument
and paging with `--limit`, `--offset`, and `--sort-order`. The operation code is shown by name
(create, update, delete, read). `get-rejected` is an alias for this command.

Use [`list-dlqs`](/content/integrate/redis-data-integration/2.0.0/reference/cli/redis-di-list-dlqs.md)
to see all the pipeline's dead-letter queues and their record counts.

The DLQ name is its source-qualified table name, `.`, as
reported by [`list-dlqs`](/content/integrate/redis-data-integration/2.0.0/reference/cli/redis-di-list-dlqs.md).

## Usage

```
redis-di list-dlq-records  [flags]
```

## Options

| Option             | Description                                                         |
| :----------------- | :------------------------------------------------------------------ |
| `-p`, `--pipeline` | Pipeline to target (default `default`).                             |
| `--limit`          | Maximum number of records to return (default `20`).                 |
| `--offset`         | Number of records to skip (default `0`).                            |
| `--sort-order`     | Sort order: `asc` (oldest first) or `desc` (newest first, default). |
| `-o`, `--output`   | Output format: `table` (default), `json`, or `yaml`.                |

The following options are kept for backward compatibility with the `get-rejected` command and are
deprecated:

| Deprecated option | Use instead                       |
| :---------------- | :-------------------------------- |
| `--dlq-name`      | Pass the DLQ name as an argument. |
| `--max-records`   | `--limit`                         |
| `--oldest`        | `--sort-order asc`                |

This command also accepts the
[global options](/content/integrate/redis-data-integration/2.0.0/reference/cli/redis-di.md#global-options).

## Example

```bash
# Newest 20 rejected records of a queue
redis-di list-dlq-records mysql.inventory.customers

# Oldest 100 records, as JSON
redis-di list-dlq-records mysql.inventory.customers --limit 100 --sort-order asc -o json
```
