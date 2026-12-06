> 来源：Redis 官方文档（英文）
> 原文路径：commands/cluster-flushslots.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Deletes all slots from a node.

The `CLUSTER FLUSHSLOTS` deletes all information about slots from the connected node. It can only be called when the database is empty.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
