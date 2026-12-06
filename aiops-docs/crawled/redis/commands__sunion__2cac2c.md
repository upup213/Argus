> 来源：Redis 官方文档（英文）
> 原文路径：commands/sunion.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Returns the members of the set resulting from the union of all the given sets.

For example:

```
key1 = {a,b,c,d}
key2 = {c}
key3 = {a,c,e}
SUNION key1 key2 key3 = {a,b,c,d,e}
```

Keys that do not exist are considered to be empty sets.

## Required arguments

key [key ...]

One or more set keys to union.

## Examples

redis> SADD key1 "a"
(integer) 1
redis> SADD key1 "b"
(integer) 1
redis> SADD key1 "c"
(integer) 1
redis> SADD key2 "c"
(integer) 1
redis> SADD key2 "d"
(integer) 1
redis> SADD key2 "e"
(integer) 1
redis> SUNION key1 key2
1) "a"
2) "c"
3) "d"
4) "e"
5) "b"

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): a list with members of the resulting set.

-tab-sep-

[Set reply](../../develop/reference/protocol-spec#sets): a set with the members of the resulting set.

## See also

[`SUNIONCARD`](/content/commands/sunioncard.md) | [`SUNIONSTORE`](/content/commands/sunionstore.md)
