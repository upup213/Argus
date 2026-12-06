> 来源：Redis 官方文档（英文）
> 原文路径：commands/exec.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Executes all previously queued commands in a [transaction](/content/develop/using-commands/transactions.md) and restores the
connection state to normal.

When using [`WATCH`](/content/commands/watch.md), `EXEC` will execute commands only if the watched keys were
not modified, allowing for a [check-and-set mechanism](/content/develop/using-commands/transactions.md#cas).

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Array reply](../../develop/reference/protocol-spec#arrays): each element being the reply to each of the commands in the atomic transaction.
* [Nil reply](../../develop/reference/protocol-spec#bulk-strings): the transaction was aborted because a `WATCH`ed key was touched.

-tab-sep-

One of the following:
* [Array reply](../../develop/reference/protocol-spec#arrays): each element being the reply to each of the commands in the atomic transaction.
* [Null reply](../../develop/reference/protocol-spec#nulls): the transaction was aborted because a `WATCH`ed key was touched.
