> 来源：Redis 官方文档（英文）
> 原文路径：commands/client-getname.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `CLIENT GETNAME` returns the name of the current connection as set by [`CLIENT SETNAME`](/content/commands/client-setname.md). Since every new connection starts without an associated name, if no name was assigned nil is returned.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the connection name of the current connection.
* [Nil reply](../../develop/reference/protocol-spec#bulk-strings): the connection name was not set.

-tab-sep-

One of the following:
* [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings): the connection name of the current connection.
* [Null reply](../../develop/reference/protocol-spec#nulls): the connection name was not set.
