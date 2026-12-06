> 来源：Redis 官方文档（英文）
> 原文路径：commands/hotkeys-stop.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Stops hotkeys tracking but preserves the collected data.

After stopping, the tracking data remains available through [`HOTKEYS GET`](/content/commands/hotkeys-get.md) until [`HOTKEYS RESET`](/content/commands/hotkeys-reset.md) is called or a new tracking session is started.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

- [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` when tracking is successfully stopped.
- [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): when tracking is not currently active.

-tab-sep-

One of the following:

- [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` when tracking is successfully stopped.
- [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors): when tracking is not currently active.
