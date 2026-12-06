> 来源：Redis 官方文档（英文）
> 原文路径：commands/bless-get.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

`BLESS GET` returns the eviction-protection flags currently set on a key. The key must already exist.

## Required arguments

key

The name of the key to inspect. The key must already exist, or the command returns an error.

## Details

`BLESS GET` returns an empty array if the key exists but has no protection flags. `NO-EVICT` is currently the only flag `BLESS` defines.

## Examples

redis> SET session:42 "some value"
OK
redis> BLESS GET session:42
(empty array)
redis> BLESS SET session:42 NO-EVICT
(integer) 1
redis> BLESS GET session:42
1) "NO-EVICT"
redis> BLESS GET missing-key
(error) ERR no such key

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Array reply]() of the key's active protection flags, empty if none are set.
* [Simple error reply]() if the key doesn't exist.

-tab-sep-

One of the following:
* [Array reply]() of the key's active protection flags, empty if none are set.
* [Simple error reply]() if the key doesn't exist.

## See also

[`BLESS SET`]() | [`BLESS CLEAR`]() | [`BLESS SCAN`]()

## Related topics

- [Key eviction]()
