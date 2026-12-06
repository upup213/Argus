> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.aliaslist.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Lists all aliases for the given `index`.

## Required arguments

index

is the name of the index for which to list aliases.

## Examples

Add an alias to an index

Add an alias to an index.

```
> FT.ALIASADD alias idx:bicycle
OK
```

List the aliases for `idx:bicycle`

```
> FT.ALIASLIST idx:bicycle
1) "alias"
```

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* An [array](/content/develop/reference/protocol-spec.md#array) of [bulk strings](/content/develop/reference/protocol-spec.md#bulk-strings), the names of existing index aliases, or an empty array if no aliases exist.
* A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) when the provided index doesn't exist.

-tab-sep-

One of the following:

* A [set](/content/develop/reference/protocol-spec.md#sets) of [bulk strings](/content/develop/reference/protocol-spec.md#bulk-strings), the names of index aliases, or an empty set if no aliases exist.
* A [simple error](/content/develop/reference/protocol-spec.md#simple-errors) when the provided index doesn't exist.
