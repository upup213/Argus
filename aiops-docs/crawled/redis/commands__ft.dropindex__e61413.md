> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.dropindex.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Delete an index

[Examples](#examples)

## Required arguments

index

is full-text index name. You must first create the index using [`FT.CREATE`](/content/commands/ft.create.md).

## Optional arguments

DD

drop index operation that, if set, deletes the actual document keys. `FT.DROPINDEX index DD` is an asynchronous operation.

By default, FT.DROPINDEX does not delete the documents associated with the index. Adding the `DD` option deletes the documents as well.
If an index creation is still running ([`FT.CREATE`](/content/commands/ft.create.md) is running asynchronously), only the document hashes that have already been indexed are deleted.
The document hashes left to be indexed remain in the database.
To check the completion of the indexing, use [`FT.INFO`](/content/commands/ft.info.md).

## Examples

Delete an index

127.0.0.1:6379> FT.DROPINDEX idx DD
OK

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index.

-tab-sep-

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index.

## See also

[`FT.CREATE`](/content/commands/ft.create.md) | [`FT.INFO`](/content/commands/ft.info.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
