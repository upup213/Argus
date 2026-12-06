> 来源：Redis 官方文档（英文）
> 原文路径：commands/decrby.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `DECRBY` command reduces the value stored at the specified `key` by the specified `decrement`.
If the key does not exist, it is initialized with a value of `0` before performing the operation.
If the key's value is not of the correct type or cannot be represented as an integer, an error is returned.
This operation is limited to 64-bit signed integers.

See [`INCR`](/content/commands/incr.md) for extra information on increment/decrement operations.

## Required arguments

key

The name of the key.

decrement

The integer amount to subtract from the value.

## Examples

redis> SET mykey "10"
OK
redis> DECRBY mykey 3
(integer) 7

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the value of the key after decrementing it.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the value of the key after decrementing it.
