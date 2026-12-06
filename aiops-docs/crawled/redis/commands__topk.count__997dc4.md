> 来源：Redis 官方文档（英文）
> 原文路径：commands/topk.count.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns counts for each item present in the sketch.
Multiple items can be requested at once.
Please note this number will never be higher than the real count and will likely be lower.

This command has been deprecated. The count value is not a representative of
the number of appearances of an item.

## Required arguments

key

the name of the sketch where items are to be counted.

item [item ...]

the items to be counted.

## Examples

```
redis> TOPK.COUNT topk foo 42 nonexist
1) (integer) 3
2) (integer) 1
3) (integer) 0
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Array](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) representing the count of each specified item. For non-existant items, `0` is returned.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: incorrect number of arguments, non-existant key, or key of the incorrect type.

-tab-sep-

One of the following:

* [Array](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) representing the count of each specified item. For non-existant items, `0` is returned.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: incorrect number of arguments, non-existant key, or key of the incorrect type.
