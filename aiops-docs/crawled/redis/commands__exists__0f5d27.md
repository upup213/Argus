> 来源：Redis 官方文档（英文）
> 原文路径：commands/exists.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Returns the number of keys that exist.

If you specify the same existing key multiple times, `EXISTS` counts it each time. For example, if `somekey` exists, `EXISTS somekey somekey` returns `2`.

## Required arguments

key [key ...]

One or more keys to check for existence. A repeated key is counted once per occurrence.

## Examples

> SET key1 "Hello"
> EXISTS key1
> EXISTS nosuchkey
> SET key2 "World"
> EXISTS key1 key2 nosuchkey

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of keys that exist from those specified as arguments.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of keys that exist from those specified as arguments.
