> 来源：Redis 官方文档（英文）
> 原文路径：commands/scard.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns the set cardinality (number of elements) of the set stored at `key`.

## Required arguments

key

The name of the key that holds the set.

## Examples

redis> SADD myset "Hello"
(integer) 1
redis> SADD myset "World"
(integer) 1
redis> SCARD myset
(integer) 2

## Details

If the set has member expirations, the count can include members whose TTL has expired but that Redis hasn't removed yet. See [set member expiration](/content/develop/data-types/sets.md#member-expiration).

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the cardinality (number of elements) of the set, or `0` if the key does not exist.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): The cardinality (number of elements) of the set, or 0 if the key does not exist.
