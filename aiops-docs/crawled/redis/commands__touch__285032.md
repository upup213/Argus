> 来源：Redis 官方文档（英文）
> 原文路径：commands/touch.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Alters the last access time of one or more keys.
A key is ignored if it does not exist.

## Required arguments

key [key ...]

One or more keys whose last-access time to update.

## Examples

redis> SET key1 "Hello"
OK
redis> SET key2 "World"
OK
redis> TOUCH key1 key2
(integer) 2

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of touched keys.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of touched keys.
