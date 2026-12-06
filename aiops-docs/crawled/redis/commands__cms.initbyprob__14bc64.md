> 来源：Redis 官方文档（英文）
> 原文路径：commands/cms.initbyprob.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Initializes a Count-Min Sketch to accommodate requested tolerances.

## Required arguments

key

The name of the sketch.

error

Estimate size of error. The error is a percent of total counted items. This effects the width of the sketch.

probability

The desired probability for inflated count. This should be a decimal value between 0 and 1. This effects the depth of the sketch. For example, for a desired false positive rate of 0.1% (1 in 1000), error_rate should be set to 0.001. The closer this number is to zero, the greater the memory consumption per item and the more CPU usage per operation.

## Optional arguments

CELL_SIZE cell_size

The size, in bytes, of each counter in the sketch. Valid values are `1`, `2`, `4`, or `8`. A smaller cell size reduces memory usage but lowers the maximum count a cell can hold before overflowing. A larger cell size supports higher counts at the cost of more memory. Default is `4`.

## Examples

```
redis> CMS.INITBYPROB test 0.001 0.01
OK
redis> CMS.INITBYPROB test2 0.001 0.01 CELL_SIZE 1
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
