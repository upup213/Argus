> 来源：Redis 官方文档（英文）
> 原文路径：commands/unwatch.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Flushes all the previously watched keys for a [transaction](/content/develop/using-commands/transactions.md).

If you call [`EXEC`](/content/commands/exec.md) or [`DISCARD`](/content/commands/discard.md), there's no need to manually call `UNWATCH`.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
