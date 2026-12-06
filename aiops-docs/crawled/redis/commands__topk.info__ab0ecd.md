> 来源：Redis 官方文档（英文）
> 原文路径：commands/topk.info.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns number of required items (k), width, depth, and decay values of a given sketch.

## Required arguments

key

the name of the sketch.

## Examples

```
TOPK.INFO topk
1) k
2) (integer) 50
3) width
4) (integer) 2000
5) depth
6) (integer) 7
7) decay
8) "0.92500000000000004"
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Array reply](/content/develop/reference/protocol-spec.md#arrays) of [simple string](/content/develop/reference/protocol-spec.md#simple-strings) and [integer](/content/develop/reference/protocol-spec.md#integers) pairs. For decay, a [simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) is used to represent the floating point value.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: incorrect number of arguments, non-existant key, or key of the incorrect type.

-tab-sep-

One of the following:

* [A map](/content/develop/reference/protocol-spec.md#maps) of [simple string](/content/develop/reference/protocol-spec.md#simple-strings) and [integer](/content/develop/reference/protocol-spec.md#integers) pairs. For decay, a [double reply](/content/develop/reference/protocol-spec.md#doubles) is used to represent the floating point value.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: incorrect number of arguments, non-existant key, or key of the incorrect type.
