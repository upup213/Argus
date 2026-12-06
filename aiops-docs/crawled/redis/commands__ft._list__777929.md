> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft._list.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Returns a list of all existing indexes.

> [!NOTE] Temporary command
> The prefix `_` in the command indicates, this is a temporary command.
>
> In the future, a [`SCAN`](/content/commands/scan.md) type of command will be added, for use when a database
> contains a large number of indices.

## Examples

```sql
FT._LIST
1) "idx"
2) "movies"
3) "imdb"
```

## Redis Software and Redis Cloud compatibility

## Return information

[Array](/content/develop/reference/protocol-spec.md#arrays) of index names as [simple strings](/content/develop/reference/protocol-spec.md#simple-strings).

-tab-sep-

[Set](/content/develop/reference/protocol-spec.md#sets) of index names as [simple strings](/content/develop/reference/protocol-spec.md#simple-strings).
