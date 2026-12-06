> 来源：Redis 官方文档（英文）
> 原文路径：commands/object-freq.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

This command returns the logarithmic access frequency counter of a Redis object stored at `key`.

The command is only available when the `maxmemory-policy` configuration directive is set to one of the LFU policies.

## Required arguments

key

The name of the key.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
[Integer reply](../../develop/reference/protocol-spec#integers): the counter's value.
[Nil reply](../../develop/reference/protocol-spec#bulk-strings): if _key_ doesn't exist.

-tab-sep-

One of the following:
[Integer reply](../../develop/reference/protocol-spec#integers): the counter's value.
[Null reply](../../develop/reference/protocol-spec#nulls): if _key_ doesn't exist.
