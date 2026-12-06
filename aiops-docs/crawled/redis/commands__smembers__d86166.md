> 来源：Redis 官方文档（英文）
> 原文路径：commands/smembers.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns all the members of the set value stored at `key`.

This has the same effect as running [`SINTER`](/content/commands/sinter.md) with one argument `key`.

## Required arguments

key

The name of the key that holds the set.

## Examples

redis> SADD myset "Hello"
(integer) 1
redis> SADD myset "World"
(integer) 1
redis> SMEMBERS myset
1) "Hello"
2) "World"

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): an array with all the members of the set.

-tab-sep-

[Set reply](../../develop/reference/protocol-spec#sets): a set with all the members of the set.
