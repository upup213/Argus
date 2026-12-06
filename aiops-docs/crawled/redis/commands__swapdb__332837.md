> 来源：Redis 官方文档（英文）
> 原文路径：commands/swapdb.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

This command swaps two Redis databases, so that immediately all the
clients connected to a given database will see the data of the other database, and
the other way around.

## Required arguments

index1

The index of the first database.

index2

The index of the second database.

## Examples

```
SWAPDB 0 1
```

This will swap database 0 with database 1. All the clients connected with database 0 will immediately see the new data, exactly like all the clients connected with database 1 will see the data that was formerly of database 0.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
