> 来源：Redis 官方文档（英文）
> 原文路径：commands/xsetid.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

`XSETID` is an internal command. Users should not call it directly.

Redis primary shards use it to replicate the last delivered entry ID of the stream.

## Required arguments

key

The stream key.

last-id

The ID to set as the stream's last-generated ID.

## Optional arguments

ENTRIESADDED entries-added

Set the stream's entries-added counter.

MAXDELETEDID max-deleted-id

Set the stream's maximum deleted entry ID.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
