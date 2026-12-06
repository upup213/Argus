> 来源：Redis 官方文档（英文）
> 原文路径：commands/xgroup-createconsumer.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Create a consumer named `consumername` in the consumer group `groupname` of the stream that's stored at `key`.

Consumers are also created automatically whenever an operation, such as [`XREADGROUP`](/content/commands/xreadgroup.md), references a consumer that doesn't exist.
This is valid for [`XREADGROUP`](/content/commands/xreadgroup.md) only when there is data in the stream.

## Required arguments

key

The stream key.

group

The consumer group name.

consumer

The name of the consumer to create.

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of created consumers, either 0 or 1.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of created consumers, either 0 or 1.
