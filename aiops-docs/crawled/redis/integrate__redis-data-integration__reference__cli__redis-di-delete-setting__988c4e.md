> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/reference/cli/redis-di-delete-setting.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Deletes a runtime setting of the RDI instance, so that the corresponding installation value
applies again. Because this can change the behavior of the instance, the command asks for
confirmation unless you pass `--force`.

## Usage

```
redis-di delete-setting  [flags]
```

## Options

| Option      | Description                           |
| :---------- | :------------------------------------ |
| `--force`   | Skip the confirmation prompt.          |

This command also accepts the
[global options](/content/integrate/redis-data-integration/reference/cli/redis-di.md#global-options).

See [RDI instance settings](/content/integrate/redis-data-integration/reference/instance-settings.md)
for the available settings and what deleting each one does.

## Example

```bash
redis-di delete-setting standby_mode --force
```
