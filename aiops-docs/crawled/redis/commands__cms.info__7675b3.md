> 来源：Redis 官方文档（英文）
> 原文路径：commands/cms.info.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns width, depth, count, and cell size of the sketch.

## Required arguments

key

The name of the sketch.

## Examples

```
redis> CMS.INFO test
 1) width
 2) (integer) 2000
 3) depth
 4) (integer) 7
 5) count
 6) (integer) 0
 7) cell size
 8) (integer) 4
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) and [integer reply](/content/develop/reference/protocol-spec.md#integers) pairs containing sketch information.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, missing key, or wrong key type.

-tab-sep-

One of the following:

* [Map reply](/content/develop/reference/protocol-spec.md#maps) of [simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) and [integer reply](/content/develop/reference/protocol-spec.md#integers) pairs containing sketch information.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, missing key, or wrong key type.
