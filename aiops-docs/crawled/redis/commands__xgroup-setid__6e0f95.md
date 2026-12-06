> 来源：Redis 官方文档（英文）
> 原文路径：commands/xgroup-setid.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Set the last delivered ID for a consumer group.

Normally, a consumer group's last delivered ID is set when the group is created with [`XGROUP CREATE`](/content/commands/xgroup-create.md).
The `XGROUP SETID` command allows modifying the group's last delivered ID, without having to delete and recreate the group.
For instance if you want the consumers in a consumer group to re-process all the messages in a stream, you may want to set its next ID to 0:

    XGROUP SETID mystream mygroup 0

The optional `entries_read` argument can be specified to enable consumer group lag tracking for an arbitrary ID.
An arbitrary ID is any ID that isn't the ID of the stream's first entry, its last entry or the zero (`0-0`) ID.
This can be useful you know exactly how many entries are between the arbitrary ID (excluding it) and the stream's last entry.
In such cases, the `entries_read` can be set to the stream's `entries_added` subtracted with the number of entries.

## Required arguments

key

The stream key.

group

The consumer group name.

id | $

The ID to set as the group's last-delivered ID. Use `$` for the last message currently in the stream, or `0` to reset to the start.

## Optional arguments

ENTRIESREAD entries-read

Set the group's entries-read counter, used to compute its lag.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
