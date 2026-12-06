> 来源：Redis 官方文档（英文）
> 原文路径：commands/topk.list.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Return the full list of items in Top-K sketch.

## Required arguments

key

the name of the sketch.

## Optional arguments

WITHCOUNT

the count of each element is also returned.

## Examples

```
TOPK.LIST topk
1) foo
2) 42
3) bar
```

```
TOPK.LIST topk WITHCOUNT
1) foo
2) (integer) 12
3) 42
4) (integer) 7
5) bar
6) (integer) 2
```

## Redis Software and Redis Cloud compatibility

## Return information

k (or less) items in the given Top-k sketch. The list is sorted by decreased count estimation.

One of the following:

* [Array](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings) representing the names of items in the given sketch. If `WITHCOUNT` is requested, an [array](/content/develop/reference/protocol-spec.md#arrays) of [bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) and
[integer reply](/content/develop/reference/protocol-spec.md#integers) pairs, representing the names of the items in the sketch together with their counts.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, non-existant key, or key of the incorrect type.

-tab-sep-

One of the following:

* [Array](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings) representing the names of items in the given sketch. If `WITHCOUNT` is requested, an [array](/content/develop/reference/protocol-spec.md#arrays) of [bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) and
[integer reply](/content/develop/reference/protocol-spec.md#integers) pairs, representing the names of the items in the sketch together with their counts.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, non-existant key, or key of the incorrect type.
