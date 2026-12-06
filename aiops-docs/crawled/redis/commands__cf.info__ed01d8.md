> 来源：Redis 官方文档（英文）
> 原文路径：commands/cf.info.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns information about a cuckoo filter.

## Required arguments

key

is key name for a cuckoo filter.

## Examples

redis> CF.ADD cf item1
(integer) 1
redis> CF.INFO cf
 1) Size
 2) (integer) 1080
 3) Number of buckets
 4) (integer) 512
 5) Number of filters
 6) (integer) 1
 7) Number of items inserted
 8) (integer) 1
 9) Number of items deleted
10) (integer) 0
11) Bucket size
12) (integer) 2
13) Expansion rate
14) (integer) 1
15) Max iterations
16) (integer) 20

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Array reply](/content/develop/reference/protocol-spec.md#arrays) with argument name ([Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings)) and value ([Integer reply](/content/develop/reference/protocol-spec.md#integers)) pairs.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if invalid arguments are passed, `key` does not exist, or `key` is not of the correct type.

-tab-sep-

* [Map reply](/content/develop/reference/protocol-spec.md#maps) with argument name ([Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings)) and value ([Integer reply](/content/develop/reference/protocol-spec.md#integers)) pairs.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if invalid arguments are passed, `key` does not exist, or `key` is not of the correct type.
