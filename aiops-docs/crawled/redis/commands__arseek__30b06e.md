> 来源：Redis 官方文档（英文）
> 原文路径：commands/arseek.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Sets the ARINSERT / ARRING cursor to a specific index.

## Required arguments

key

The name of the key that holds the array.

index

The zero-based integer index to set as the new insert cursor position for subsequent [`ARINSERT`](/content/commands/arinsert.md) calls.

## Examples

redis> ARINSERT myarray "a"
(integer) 0
redis> ARINSERT myarray "b"
(integer) 1
redis> ARNEXT myarray
(integer) 2
redis> ARSEEK myarray 10
(integer) 1
redis> ARINSERT myarray "c"
(integer) 10
redis> ARNEXT myarray
(integer) 11

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): 1 if the cursor was set, 0 if the key does not exist.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): 1 if the cursor was set, 0 if the key does not exist.
