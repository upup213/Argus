> 来源：Redis 官方文档（英文）
> 原文路径：commands/cms.incrby.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Increases the count of item by increment. Multiple items can be increased with one call.

## Required arguments

key

The name of the sketch.

item increment [item increment ...]

One or more item-increment pairs. Each `item`'s counter is increased by its corresponding `increment`.

## Examples

```
redis> CMS.INCRBY test foo 10 bar 42
1) (integer) 10
2) (integer) 42
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Array](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) representing updated min-counts of each of the provided items in the sketch.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, missing key, overflow, or wrong key type.

-tab-sep-

One of the following:

* [Array](/content/develop/reference/protocol-spec.md#arrays) of [integer replies](/content/develop/reference/protocol-spec.md#integers) representing updated min-counts of each of the provided items in the sketch.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, missing key, overflow, or wrong key type.
