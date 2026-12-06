> 来源：Redis 官方文档（英文）
> 原文路径：commands/mget.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Returns the values of all specified keys.
For every key that does not hold a string value or does not exist, `nil` is returned.
Because of this, the operation never fails.

## Required arguments

key [key ...]

One or more keys whose values to retrieve.

## Examples

> SET key1 "Hello"
OK
> SET key2 "World"
OK
> MGET key1 key2 nonexisting
1) "Hello"
2) "World"
3) (nil)

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): a list of values at the specified keys.

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays): a list of values at the specified keys.
