> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.synupdate.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Update a synonym group

[Examples](#examples)

## Required arguments

index

is index name.

synonym_group_id

is synonym group to return.

Use FT.SYNUPDATE to create or update a synonym group with additional terms. The command triggers a scan of all documents.

## Optional arguments

SKIPINITIALSCAN

does not scan and index, and only documents that are indexed after the update are affected.

## Examples

Update a synonym group

127.0.0.1:6379> FT.SYNUPDATE idx synonym hello hi shalom
OK

127.0.0.1:6379> FT.SYNUPDATE idx synonym SKIPINITIALSCAN hello hi shalom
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

[`FT.SYNDUMP`](/content/commands/ft.syndump.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
