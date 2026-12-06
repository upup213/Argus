> 来源：Redis 官方文档（英文）
> 原文路径：commands/arinsert.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Inserts one or more values at consecutive indices.

## Required arguments

key

The name of the key that holds the array.

value

One or more string values to insert at consecutive indices, beginning at the current insert cursor position. The cursor advances by one for each value inserted. Use [`ARNEXT`](/content/commands/arnext.md) to inspect the current cursor position and [`ARSEEK`](/content/commands/arseek.md) to reposition it.

## Examples

redis> ARINSERT myarray "alpha"
(integer) 0
redis> ARINSERT myarray "beta"
(integer) 1
redis> ARINSERT myarray "gamma"
(integer) 2
redis> ARGET myarray 1
"beta"
redis> ARNEXT myarray
(integer) 3

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): The last index where a value was inserted.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): The last index where a value was inserted.
