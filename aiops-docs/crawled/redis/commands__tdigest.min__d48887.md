> 来源：Redis 官方文档（英文）
> 原文路径：commands/tdigest.min.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns the minimum observation value from a t-digest sketch.

## Required arguments

key

is the key name for an existing t-digest sketch.

## Examples

redis> TDIGEST.CREATE t
OK
redis> TDIGEST.MIN t
"nan"
redis> TDIGEST.ADD t 3 4 1 2 5
OK
redis> TDIGEST.MIN t
"1"

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) as floating-point representing the minimum observation value from the given sketch. The result is always accurate. `nan` is returned if the sketch is empty.
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) in these cases: incorrect number of arguments or incorrect key type.

-tab-sep-

One of the following:

* [Double reply](/content/develop/reference/protocol-spec.md#doubles) representing the minimum observation value from the given sketch. The result is always accurate. `nan` is returned if the sketch is empty.
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) in these cases: incorrect number of arguments or incorrect key type.
