> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.cursor-read.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Read next results from an existing cursor

[Examples](#examples)

See [Cursor API](/content/develop/ai/search-and-query/advanced-concepts/aggregations.md#cursor-api) for more details.

## Required arguments

index

is index name.

cursor_id

is id of the cursor.

[COUNT read_size]

is number of results to read. This parameter overrides `COUNT` specified in [`FT.AGGREGATE`](/content/commands/ft.aggregate.md).

## Examples

Read next results from a cursor

127.0.0.1:6379> FT.CURSOR READ idx 342459320 COUNT 50

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Array](/content/develop/reference/protocol-spec.md#arrays) with search results and metadata.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: cursor not found.

-tab-sep-

One of the following:
* [Map](/content/develop/reference/protocol-spec.md#maps) with structured search results and metadata.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: cursor not found.

## See also

[`FT.CURSOR DEL`](/content/commands/ft.cursor-del.md) | [`FT.AGGREGATE`](/content/commands/ft.aggregate.md)

## Related topics

- [RediSearch](/content/develop/ai/search-and-query/_index.md)
- [Search commands in MULTI/EXEC transactions and Lua scripts](/content/develop/ai/search-and-query/advanced-concepts/transactions.md)
