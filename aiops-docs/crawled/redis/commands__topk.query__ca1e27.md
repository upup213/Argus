> 来源：Redis 官方文档（英文）
> 原文路径：commands/topk.query.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Checks whether one or more items are one of the Top-K items.

## Required arguments

key

the name of the sketch.

item [item ...]

the items to be queried.

## Examples

```
redis> TOPK.QUERY topk 42 nonexist
1) (integer) 1
2) (integer) 0
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Array](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers): `1` if an item is in the Top-K or `0` otherwise.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: non-existant key or key of the incorrect type.

-tab-sep-

* [Array](/content/develop/reference/protocol-spec.md#arrays) of [boolean replies](/content/develop/reference/protocol-spec.md#booleans): `true` if an item is in the Top-K or `false` otherwise.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: non-existant key or key of the incorrect type.
