> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/reference/cli/redis-di-describe-secret.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Describes a single secret of a pipeline. The output shows the key, database, type, and
configuration reference of the secret, but not its value, because the API never returns secret
values. The `Config Reference` field contains the placeholder to use in `config.yaml`, such as
`${TARGET_DB_PASSWORD}`.

## Usage

```
redis-di describe-secret  [flags]
```

## Options

| Option             | Description                                                 |
| :----------------- | :---------------------------------------------------------- |
| `-p`, `--pipeline` | Pipeline to target (default `default`).                     |
| `--db`             | Database the secret belongs to: a source name, or `target`. |

This command also accepts the
[global options](/content/integrate/redis-data-integration/reference/cli/redis-di.md#global-options).

## Example

```bash
redis-di describe-secret PASSWORD --db target
```

The output looks like the following:

```
Key:               PASSWORD
Db:                target
Type:              simple
Config Reference:  ${TARGET_DB_PASSWORD}
```
