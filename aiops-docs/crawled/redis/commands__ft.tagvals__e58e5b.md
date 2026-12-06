> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.tagvals.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Return a distinct set of values indexed in a Tag field

[Examples](#examples)

## Required arguments

index

is full-text index name. You must first create the index using [`FT.CREATE`](/content/commands/ft.create.md).

field_name

is name of a Tag file defined in the schema.

Use FT.TAGVALS if your tag indexes things like cities, categories, and so on.

## Limitations

FT.TAGVALS provides no paging or sorting, and the tags are not alphabetically sorted. FT.TAGVALS only operates on [tag fields](/content/develop/ai/search-and-query/advanced-concepts/tags.md).
The returned strings are lowercase with whitespaces removed, but otherwise unchanged.

## Examples

Return a set of values indexed in a Tag field

127.0.0.1:6379> FT.TAGVALS idx myTag
1) "Hello"
2) "World"

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Array](/content/develop/reference/protocol-spec.md#arrays) of distinct tag values as [bulk strings](/content/develop/reference/protocol-spec.md#bulk-strings).
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index, not a tag field.

-tab-sep-

One of the following:
* [Set](/content/develop/reference/protocol-spec.md#sets) of distinct tag values as [bulk strings](/content/develop/reference/protocol-spec.md#bulk-strings).
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index, not a tag field.

## See also

[`FT.CREATE`](/content/commands/ft.create.md)

## Related topics

- [Tag fields](/content/develop/ai/search-and-query/advanced-concepts/tags.md)
- [RediSearch](/content/develop/ai/search-and-query/_index.md)
