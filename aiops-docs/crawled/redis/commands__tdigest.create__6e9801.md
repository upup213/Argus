> 来源：Redis 官方文档（英文）
> 原文路径：commands/tdigest.create.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Allocates memory and initializes a new t-digest sketch.

## Required arguments

key

is the key name for this new t-digest sketch.

## Optional arguments

COMPRESSION compression

is a controllable tradeoff between accuracy and memory consumption. 100 is a common value for normal uses and also the default if not specified. 1000 is more accurate. For more information on scaling of accuracy versus the compression value see [_The t-digest: Efficient estimates of distributions_](https://www.sciencedirect.com/science/article/pii/S2665963820300403).

## Examples

redis> TDIGEST.CREATE t COMPRESSION 100
OK

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: incorrect key type or incorrect keyword.

-tab-sep-

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: incorrect key type or incorrect keyword.
