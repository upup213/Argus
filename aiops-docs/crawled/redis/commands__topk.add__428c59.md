> 来源：Redis 官方文档（英文）
> 原文路径：commands/topk.add.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Adds an item to a Top-k sketch.
Multiple items can be added at the same time.
If an item enters the Top-K sketch, the item that is expelled (if any) is returned.
This allows dynamic heavy-hitter detection of items being entered or expelled from Top-K sketch.

## Required arguments

key

the name of the sketch where items are added.

item [item ...]

the items to be added.

## Examples

```
redis> TOPK.ADD topk foo bar 42
1) (nil)
2) baz
3) (nil)
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Array](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings) containing either dropped elements or [nil (null bulk string)](/content/develop/reference/protocol-spec.md#bulk-strings).
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: incorrect number of arguments or non-existant key.

-tab-sep-

One of the following:

* [Array](/content/develop/reference/protocol-spec.md#arrays) of [bulk string replies](/content/develop/reference/protocol-spec.md#bulk-strings) containing either dropped elements or [null](/content/develop/reference/protocol-spec.md#nulls).
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: incorrect number of arguments, non-existant key, or key of the incorrect type.
