> 来源：Redis 官方文档（英文）
> 原文路径：commands/hotkeys-reset.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Release the resources used for hotkey tracking.

This command can only be executed when hotkey tracking is stopped. It will return an error if tracking is currently active. Use [`HOTKEYS STOP`](/content/commands/hotkeys-stop.md) first to stop tracking, then use `HOTKEYS RESET` to free the allocated resources.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

- [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` when resources are successfully released.
- [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): when tracking is currently active.

-tab-sep-

One of the following:

- [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` when resources are successfully released.
- [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): when tracking is currently active.
