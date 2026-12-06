> 来源：Redis 官方文档（英文）
> 原文路径：commands/tdigest.merge.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Merges multiple t-digest sketches into a single sketch.

## Required arguments
destination-key

is the key name for a t-digest sketch to merge observation values to.

If `destination-key` does not exist, a new sketch is created.

If `destination-key` is an existing sketch, its values are merged with the values of the source keys. To override the destination key contents use `OVERRIDE`.

numkeys

the number of sketches from which to merge observation values (one or more).

source-key

Each `source-key` is a key name for a t-digest sketch from which to merge observation values.

## Optional arguments

COMPRESSION compression

is a controllable tradeoff between accuracy and memory consumption. 100 is a common value for normal uses and also the default if not specified. 1000 is more accurate. For more information on scaling of accuracy versus the compression value see [_The t-digest: Efficient estimates of distributions_](https://www.sciencedirect.com/science/article/pii/S2665963820300403).

When `COMPRESSION` is not specified:
- If `destination-key` does not exist or if `OVERRIDE` is specified, the compression is set to the maximum value among all source sketches.
- If `destination-key` already exists and `OVERRIDE` is not specified, its compression is not changed.

OVERRIDE

If `destination-key` already exists and `OVERRIDE` is specified, the key is overwritten.

## Examples

redis> TDIGEST.CREATE {metrics}:m1
OK
redis> TDIGEST.CREATE {metrics}:m2
OK
redis> TDIGEST.ADD {metrics}:m1 10.0 20.0
OK
redis> TDIGEST.ADD {metrics}:m2 30.0 40.0
OK
redis> TDIGEST.MERGE {metrics}:m 2 {metrics}:m1 {metrics}:m2
OK
redis> TDIGEST.BYRANK {metrics}:m 0 1 2 3 4
1) "10"
2) "20"
3) "30"
4) "40"
5) "inf"

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if successful.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in the following cases: incorrect key type, incorrect keyword, or incorrect number of arguments.

-tab-sep-

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) `OK` if successful.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in the following cases: incorrect key type, incorrect keyword, or incorrect number of arguments.
