> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/2.0.0/reference/cli/redis-di-get-secret.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Gets a single secret of a pipeline and prints it in the compact `list-secrets` table format. The API
never returns secret values, so the output shows only the key and whether it is set, not the stored
value.

## Usage

```
redis-di get-secret  [flags]
```

## Options

| Option             | Description                                                 |
| :----------------- | :---------------------------------------------------------- |
| `-p`, `--pipeline` | Pipeline to target (default `default`).                     |
| `--db`             | Database the secret belongs to: a source name, or `target`. |
| `-o`, `--output`   | Output format: `table` (default), `json`, or `yaml`.        |

This command also accepts the
[global options](/content/integrate/redis-data-integration/2.0.0/reference/cli/redis-di.md#global-options).

## Example

```bash
redis-di get-secret USERNAME --db mysql
```
