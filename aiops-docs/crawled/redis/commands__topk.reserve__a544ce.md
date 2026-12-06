> 来源：Redis 官方文档（英文）
> 原文路径：commands/topk.reserve.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Initializes a Top-K sketch with specified parameters.

## Required arguments

key

the name of the Top-k sketch.

topk

the number of top (k) occurring items to keep.

## Optional arguments

width

Number of counters kept in each array. (Default 8)

depth

Number of arrays. (Default 7)

decay

The probability of reducing a counter in an occupied bucket (decay ^ bucket[i].counter). As the counter gets higher, the likelihood of a reduction is lower. (Default 0.9)

## Examples

```
redis> TOPK.RESERVE topk 50 2000 7 0.925
OK
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: incorrect number of arguments, invalid decay value, or key already exists.

-tab-sep-

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: incorrect number of arguments, invalid decay value, or key already exists.
