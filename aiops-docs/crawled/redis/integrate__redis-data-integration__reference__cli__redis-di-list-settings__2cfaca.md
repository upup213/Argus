> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/reference/cli/redis-di-list-settings.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Lists the runtime settings of the RDI instance.

## Usage

```
redis-di list-settings [flags]
```

## Options

| Option           | Description                                          |
| :--------------- | :--------------------------------------------------- |
| `-o`, `--output` | Output format: `table` (default), `json`, or `yaml`. |

This command also accepts the
[global options](/content/integrate/redis-data-integration/reference/cli/redis-di.md#global-options).

See [RDI instance settings](/content/integrate/redis-data-integration/reference/instance-settings.md)
for the available settings and what each one does.

## Example

```bash
redis-di list-settings
redis-di list-settings -o json
```

The table output shows `` for a setting that is not set:

```
NAME          VALUE
standby_mode
```
