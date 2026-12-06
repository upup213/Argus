> 来源：Redis 官方文档（英文）
> 原文路径：commands/multi.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Marks the start of a [transaction](/content/develop/using-commands/transactions.md) block.
Subsequent commands will be queued for atomic execution using [`EXEC`](/content/commands/exec.md).

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
