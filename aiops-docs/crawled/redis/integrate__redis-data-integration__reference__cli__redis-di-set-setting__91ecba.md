> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/reference/cli/redis-di-set-setting.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Sets a runtime setting of the RDI instance.

## Usage

```
redis-di set-setting
```

A setting that you set overrides the corresponding installation value until you delete it with
[`redis-di delete-setting`](/content/integrate/redis-data-integration/reference/cli/redis-di-delete-setting.md).
Changing a setting does not restart the RDI operator or the RDI API. See
[RDI instance settings](/content/integrate/redis-data-integration/reference/instance-settings.md)
for the available settings, their values, and what each one does.

This command also accepts the
[global options](/content/integrate/redis-data-integration/reference/cli/redis-di.md#global-options).

## Example

```bash
redis-di set-setting standby_mode true
```
