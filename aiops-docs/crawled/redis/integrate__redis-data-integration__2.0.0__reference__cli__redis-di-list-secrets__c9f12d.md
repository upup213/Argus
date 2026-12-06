> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/2.0.0/reference/cli/redis-di-list-secrets.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Lists the secrets of a pipeline. The API never returns secret values, so the output shows only the
secret keys and whether each one is set, not the stored values.

## Usage

```
redis-di list-secrets [flags]
```

## Options

| Option             | Description                                                         |
| :----------------- | :------------------------------------------------------------------ |
| `-p`, `--pipeline` | Pipeline to target (default `default`).                             |
| `--db`             | List only the secrets of this database: a source name, or `target`. |
| `-o`, `--output`   | Output format: `table` (default), `json`, or `yaml`.                |

This command also accepts the
[global options](/content/integrate/redis-data-integration/2.0.0/reference/cli/redis-di.md#global-options).

## Example

```bash
redis-di list-secrets
redis-di list-secrets --db mysql
redis-di list-secrets -p my-pipeline
```
