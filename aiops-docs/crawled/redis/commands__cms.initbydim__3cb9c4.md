> 来源：Redis 官方文档（英文）
> 原文路径：commands/cms.initbydim.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Initializes a Count-Min Sketch to dimensions specified by user.

## Required arguments

key

The name of the sketch.

width

Number of counters in each array. Reduces the error size.

depth

Number of counter-arrays. Reduces the probability for an error of a certain size (percentage of total count).

## Optional arguments

CELL_SIZE cell_size

The size, in bytes, of each counter in the sketch. Valid values are `1`, `2`, `4`, or `8`. A smaller cell size reduces memory usage but lowers the maximum count a cell can hold before overflowing. A larger cell size supports higher counts at the cost of more memory. Default is `4`.

## Examples

```
redis> CMS.INITBYDIM test 2000 5
OK
redis> CMS.INITBYDIM test2 2000 5 CELL_SIZE 1
OK
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if the given key already exists.

-tab-sep-

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if the given key already exists.
