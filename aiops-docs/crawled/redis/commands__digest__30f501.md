> 来源：Redis 官方文档（英文）
> 原文路径：commands/digest.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Get the [hash digest](#hash-digest) for the value stored in the specified key as a hexadecimal string. Keys must be of type string.

## Required arguments

key

The name of the key.

## Examples

> SET key1 "Hello world"
OK
> DIGEST key1
"b6acb9d84a38ff74"

## Details

### Hash Digest {#hash-digest}

A hash digest is a fixed-size numerical representation of a string value, computed using the XXH3 hash algorithm. Redis uses this hash digest for efficient comparison operations without needing to compare the full string content. You can use these hash digests with the [SET](/content/commands/set.md) command's `IFDEQ` and `IFDNE` options, and also the [DELEX](/content/commands/delex.md) command's `IFDEQ` and `IFDNE` options.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

- [Null bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) if the key does not exist.
- [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if the key exists but holds a value which is not a string.
- [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) the hash digest of the value stored in the key as a hexadecimal string.

-tab-sep-

One of the following:

- [Null bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) if the key does not exist.
- [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) if the key exists but holds a value which is not a string.
- [Bulk string reply](/content/develop/reference/protocol-spec.md#bulk-strings) the hash digest of the value stored in the key as a hexadecimal string.
