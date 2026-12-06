> 来源：Redis 官方文档（英文）
> 原文路径：commands/vgetattr.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Return the JSON attributes associated with an element in a vector set.

```shell
VGETATTR key element
```

## Required arguments

key

is the name of the key that holds the vector set.

element

is the name of the element whose attributes you want to retrieve.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Simple string reply](../../develop/reference/protocol-spec#simple-strings) containing the JSON attribute(s).
* [Bulk string reply](../../develop/reference/protocol-spec#bulk-strings) (null bulk string) for unknown key or element, or when no attributes exist for the given key/element pair.

-tab-sep-

One of the following:
* [Simple string reply](../../develop/reference/protocol-spec#simple-strings) containing the JSON attribute(s).
* [Null reply](../../develop/reference/protocol-spec#nulls) for unknown key or element, or when no attributes exist for the given key/element pair.

## Related topics

- [Vector sets](/content/develop/data-types/vector-sets/_index.md)
- [Filtered search](/content/develop/data-types/vector-sets/filtered-search.md)
