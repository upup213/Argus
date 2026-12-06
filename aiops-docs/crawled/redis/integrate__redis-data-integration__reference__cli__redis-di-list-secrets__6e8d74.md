> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/reference/cli/redis-di-list-secrets.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Lists the secrets of a pipeline. The output shows the key, database, type, and configuration
reference of each secret, but not its value, because the API never returns secret values. The
configuration reference is the placeholder to use in `config.yaml`, such as `${MYSQL_DB_USERNAME}`.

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
[global options](/content/integrate/redis-data-integration/reference/cli/redis-di.md#global-options).

## Example

```bash
redis-di list-secrets
redis-di list-secrets --db mysql
redis-di list-secrets -p my-pipeline
```
