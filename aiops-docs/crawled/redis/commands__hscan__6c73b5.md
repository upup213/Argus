> 来源：Redis 官方文档（英文）
> 原文路径：commands/hscan.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

See [`SCAN`](/content/commands/scan.md) for `HSCAN` documentation.

## Required arguments

key

The name of the key that holds the hash.

cursor

The cursor value. Start an iteration with `0`, then use the cursor returned by each call as the argument to the next call.

## Optional arguments

MATCH pattern

Only return fields whose names match the given glob-style pattern.

COUNT count

A hint for the number of fields to return per iteration. The default is 10.

NOVALUES

Return only the field names, without their values.

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): a two-element array.
* The first element is a [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings) that represents an unsigned 64-bit number, the cursor.
* The second element is an [Array reply](../../develop/reference/protocol-spec#arrays) of field/value pairs that were scanned. When the `NOVALUES` flag (since Redis 7.4) is used, only the field names are returned.

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays): a two-element array.
* The first element is a [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings) that represents an unsigned 64-bit number, the cursor.
* The second element is an [Array reply](../../develop/reference/protocol-spec#arrays) of field/value pairs that were scanned. When the `NOVALUES` flag (since Redis 7.4) is used, only the field names are returned.
