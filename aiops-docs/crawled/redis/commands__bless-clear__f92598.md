> 来源：Redis 官方文档（英文）
> 原文路径：commands/bless-clear.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

`BLESS CLEAR` removes a protection flag from a key, making it eligible again for eviction. The key must already exist.

## Required arguments

key

The name of the key to unprotect. The key must already exist, or the command returns an error.

NO-EVICT

The protection flag to remove. `NO-EVICT` is currently the only supported flag.

## Details

### Behavior

- `BLESS CLEAR` is idempotent: it returns `1` the first time the flag is removed from a key, and `0` on later calls if the key didn't carry that flag.
- Unlike [`BLESS SET`](), `BLESS CLEAR` isn't blocked when the server is out of memory, so protection can always be removed to free up eviction candidates.
- `BLESS CLEAR` generates an `unbless` [keyspace notification]() event.
- Clearing the flag persists across restarts and replicates like any other write.

## Examples

redis> BLESS SET session:42 NO-EVICT
(integer) 1
redis> BLESS CLEAR session:42 NO-EVICT
(integer) 1
redis> BLESS CLEAR session:42 NO-EVICT
(integer) 0
redis> BLESS CLEAR missing-key NO-EVICT
(error) ERR no such key

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Integer reply](): `1` if the flag was removed, `0` if the key didn't have it.
* [Simple error reply]() if the key doesn't exist.

-tab-sep-

One of the following:
* [Integer reply](): `1` if the flag was removed, `0` if the key didn't have it.
* [Simple error reply]() if the key doesn't exist.

## See also

[`BLESS SET`]() | [`BLESS GET`]() | [`BLESS SCAN`]()

## Related topics

- [Key eviction]()
