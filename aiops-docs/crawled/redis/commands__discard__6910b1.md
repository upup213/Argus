> 来源：Redis 官方文档（英文）
> 原文路径：commands/discard.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Flushes all previously queued commands in a [transaction](/content/develop/using-commands/transactions.md) and restores the
connection state to normal.

If [`WATCH`](/content/commands/watch.md) was used, `DISCARD` unwatches all keys watched by the connection.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
