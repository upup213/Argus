> 来源：Redis 官方文档（英文）
> 原文路径：commands/incrby.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Increments the number stored at `key` by `increment`.
If the key does not exist, it is set to `0` before performing the operation.
An error is returned if the key contains a value of the wrong type or contains a
string that can not be represented as integer.
This operation is limited to 64-bit signed integers.

See [`INCR`](/content/commands/incr.md) for extra information on increment/decrement operations.

## Required arguments

key

The name of the key.

increment

The integer amount to add to the value.

## Examples

redis> SET mykey "10"
OK
redis> INCRBY mykey 5
(integer) 15

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the value of the key after the increment.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the value of the key after the increment.
