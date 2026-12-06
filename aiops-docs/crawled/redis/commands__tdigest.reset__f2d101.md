> 来源：Redis 官方文档（英文）
> 原文路径：commands/tdigest.reset.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Resets a t-digest sketch: empties the sketch and re-initializes it.

## Required arguments

key

is the key name for an existing t-digest sketch.

## Examples

redis> TDIGEST.RESET t
OK

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: key does not exist or is of the wrong type, or incorrect number of arguments.

-tab-sep-

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: key does not exist or is of the wrong type, or incorrect number of arguments.
