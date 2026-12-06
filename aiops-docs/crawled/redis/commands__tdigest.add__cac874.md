> 来源：Redis 官方文档（英文）
> 原文路径：commands/tdigest.add.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Adds one or more observations to a t-digest sketch.

## Required arguments

key

is the key name for an existing t-digest sketch.

value

is the floating-point value of an observation.

## Examples

redis> TDIGEST.ADD t 1 2 3
OK

redis> TDIGEST.ADD t string
(error) ERR T-Digest: error parsing val parameter

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: the given key does not exist or the value parameter is of the incorrect type.

-tab-sep-

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: the given key does not exist or the value parameter is of the incorrect type.
