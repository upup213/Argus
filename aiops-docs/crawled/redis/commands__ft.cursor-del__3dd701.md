> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.cursor-del.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Delete a cursor

[Examples](#examples)

## Required arguments

index

is index name.

cursor_id

is id of the cursor.

## Examples

Delete a cursor

redis> FT.CURSOR DEL idx 342459320
OK

Check that the cursor is deleted.

127.0.0.1:6379> FT.CURSOR DEL idx 342459320
(error) Cursor does not exist

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: cursor does not exist.

-tab-sep-

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: cursor does not exist.

## See also

[`FT.CURSOR READ`](/content/commands/ft.cursor-read.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
