> 来源：Redis 官方文档（英文）
> 原文路径：commands/hincrby.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Increments the number stored at `field` in the hash stored at `key` by
`increment`.
If `key` does not exist, a new key holding a hash is created.
If `field` does not exist the value is set to `0` before the operation is
performed.

The range of values supported by `HINCRBY` is limited to 64 bit signed integers.

## Required arguments

key

The name of the key that holds the hash.

field

The field whose value to increment.

increment

The integer amount to add to the field's value.

## Examples

Since the `increment` argument is signed, both increment and decrement
operations can be performed:

redis> HSET myhash field 5
(integer) 1
redis> HINCRBY myhash field 1
(integer) 6
redis> HINCRBY myhash field -1
(integer) 5
redis> HINCRBY myhash field -10
(integer) -5

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the value of the field after the increment operation.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the value of the field after the increment operation.
