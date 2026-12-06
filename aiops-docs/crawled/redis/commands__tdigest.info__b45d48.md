> 来源：Redis 官方文档（英文）
> 原文路径：commands/tdigest.info.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns information and statistics about a t-digest sketch.

## Required arguments

key

is the key name for an existing t-digest sketch.

## Examples

redis> TDIGEST.CREATE t
OK
redis> TDIGEST.ADD t 1 2 3 4 5
OK
redis> TDIGEST.INFO t
 1) Compression
 2) (integer) 100
 3) Capacity
 4) (integer) 610
 5) Merged nodes
 6) (integer) 0
 7) Unmerged nodes
 8) (integer) 5
 9) Merged weight
10) (integer) 0
11) Unmerged weight
12) (integer) 5
13) Observations
14) (integer) 5
15) Total compressions
16) (integer) 0
17) Memory usage
18) (integer) 9768

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Array reply](/content/develop/reference/protocol-spec.md#arrays) with information about the given sketch as name-value pairs:

    | Name[Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) | Description
    | ---------------------------- | -
    | `Compression`        | [Integer reply](/content/develop/reference/protocol-spec.md#integers) The compression (controllable trade-off between accuracy and memory consumption) of the sketch
    | `Capacity`           | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Size of the buffer used for storing the centroids and for the incoming unmerged observations
    | `Merged nodes`       | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Number of merged observations
    | `Unmerged nodes`     | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Number of buffered nodes (uncompressed observations)
    | `Merged weight`      | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Weight of values of the merged nodes
    | `Unmerged weight`    | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Weight of values of the unmerged nodes (uncompressed observations)
    | `Observations`       | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Number of observations added to the sketch
    | `Total compressions` | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Number of times this sketch compressed data together
    | `Memory usage`       | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Number of bytes allocated for the sketch
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: the given key does not exist or is of an incorrect type or an incorrect number of arguments.

-tab-sep-

One of the following:

* [Map reply](/content/develop/reference/protocol-spec.md#maps) with information about the given sketch as name-value pairs:

    | Name[Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings) | Description
    | ---------------------------- | -
    | `Compression`        | [Integer reply](/content/develop/reference/protocol-spec.md#integers) The compression (controllable trade-off between accuracy and memory consumption) of the sketch
    | `Capacity`           | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Size of the buffer used for storing the centroids and for the incoming unmerged observations
    | `Merged nodes`       | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Number of merged observations
    | `Unmerged nodes`     | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Number of buffered nodes (uncompressed observations)
    | `Merged weight`      | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Weight of values of the merged nodes
    | `Unmerged weight`    | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Weight of values of the unmerged nodes (uncompressed observations)
    | `Observations`       | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Number of observations added to the sketch
    | `Total compressions` | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Number of times this sketch compressed data together
    | `Memory usage`       | [Integer reply](/content/develop/reference/protocol-spec.md#integers) Number of bytes allocated for the sketch
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: the given key does not exist or is of an incorrect type or an incorrect number of arguments.
