> 来源：Redis 官方文档（英文）
> 原文路径：commands/xlen.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns the number of entries inside a stream. If the specified key does not
exist the command returns zero, as if the stream was empty.
However note that unlike other Redis types, zero-length streams are
possible, so you should call [`TYPE`](/content/commands/type.md) or [`EXISTS`](/content/commands/exists.md) in order to check if
a key exists or not.

Streams are not auto-deleted once they have no entries inside (for instance
after an [`XDEL`](/content/commands/xdel.md) call), because the stream may have consumer groups
associated with it.

## Required arguments

key

The stream key.

## Examples

redis> XADD mystream * item 1
"1784722083902-0"
redis> XADD mystream * item 2
"1784722083903-0"
redis> XADD mystream * item 3
"1784722083904-0"
redis> XLEN mystream
(integer) 3

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of entries of the stream at _key_.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of entries of the stream at _key_.
