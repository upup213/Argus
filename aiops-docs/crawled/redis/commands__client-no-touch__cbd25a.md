> 来源：Redis 官方文档（英文）
> 原文路径：commands/client-no-touch.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `CLIENT NO-TOUCH` command controls whether commands sent by the client will alter the LRU/LFU of the keys they access.

When turned on, the current client will not change LFU/LRU stats, unless it sends the [`TOUCH`](/content/commands/touch.md) command.

When turned off, the client touches LFU/LRU stats just as a normal client.

## Required arguments

ON | OFF

Turn off (`ON`) or on (`OFF`) updates to keys' last-access time and LFU counter for commands issued by this connection.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if the command was successful.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: wrong number of or invalid arguments.

-tab-sep-

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if the command was successful.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: wrong number of or invalid arguments.
