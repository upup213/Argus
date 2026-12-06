> 来源：Redis 官方文档（英文）
> 原文路径：commands/tdigest.trimmed_mean.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns an estimation of the mean value from the sketch, excluding observation values outside the low and high cutoff quantiles.

## Required arguments

key

is the key name for an existing t-digest sketch.

low_cut_quantile

a floating-point value in the range [0..1]. It must be lower than `high_cut_quantile`.

When equal to 0, no low cut.

When greater than 0, exclude observation values lower than this quantile.

high_cut_quantile

a floating-point value in the range [0..1]. It must be higher than `low_cut_quantile`.

When less than 1, exclude observation values greater than or equal to this quantile.

When equal to 1, no high cut.

## Examples

redis> TDIGEST.CREATE t COMPRESSION 1000
OK
redis> TDIGEST.ADD t 1 2 3 4 5 6 7 8 9 10
OK
redis> TDIGEST.TRIMMED_MEAN t 0.1 0.6
"4"
redis> TDIGEST.TRIMMED_MEAN t 0.3 0.9
"6.5"
redis> TDIGEST.TRIMMED_MEAN t 0 1
"5.5"

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) as a floating-point estimation of the mean value.
* `nan` if the sketch is empty.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: the given key does not exist or is of an incorrect type, quantiles out of range [0..1], or incorrect number of arguments.

-tab-sep-

One of the following:

* [Double reply](/content/develop/reference/protocol-spec.md#doubles) as an estimation of the mean value.
* `nan` if the sketch is empty.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: the given key does not exist or is of an incorrect type, quantiles out of range [0..1], or incorrect number of arguments.
