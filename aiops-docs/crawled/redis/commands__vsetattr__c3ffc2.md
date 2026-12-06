> 来源：Redis 官方文档（英文）
> 原文路径：commands/vsetattr.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Associate a JSON object with an element in a vector set. Use this command to store attributes that can be used in filtered similarity searches with `VSIM`.

You can also update existing attributes or delete them by setting an empty string.

```shell
VSETATTR key element "{\"type\": \"fruit\", \"color\": \"red\"}"
```

To remove attributes, pass an empty JSON string:

```shell
VSETATTR key element ""
```

## Required arguments

key

is the name of the key that holds the vector set.

element

is the name of the element whose attributes you want to set or remove.

json

is the JSON string with the attributes of the element. Use an empty string (`""`) to delete the attributes.
The string is stored as given, without validation. Elements whose attributes are not valid JSON are treated as not matching by the `FILTER` option of `VSIM`.

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): 0 if either the key or element does not exist; 1 if the attributes were set or deleted.

-tab-sep-

[Boolean reply](../../develop/reference/protocol-spec#booleans): false if either the key or element does not exist; true if the attributes were set or deleted.

## Related topics

- [Vector sets](/content/develop/data-types/vector-sets/_index.md)
- [Filtered search](/content/develop/data-types/vector-sets/filtered-search.md)
