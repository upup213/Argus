> 来源：Redis 官方文档（英文）
> 原文路径：commands/object-idletime.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

This command returns the time in seconds since the last access to the value stored at `key`.

The command is only available when the `maxmemory-policy` configuration directive is not set to one of the LFU policies.

## Required arguments

key

The name of the key.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
[Integer reply](../../develop/reference/protocol-spec#integers): the idle time in seconds.
[Nil reply](../../develop/reference/protocol-spec#bulk-strings): if _key_ doesn't exist.

-tab-sep-

One of the following:
[Integer reply](../../develop/reference/protocol-spec#integers): the idle time in seconds.
[Null reply](../../develop/reference/protocol-spec#nulls): if _key_ doesn't exist.
