> 来源：Redis 官方文档（英文）
> 原文路径：commands/himport-discard.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Removes a single session-local fieldset, previously defined with [`HIMPORT PREPARE`](/content/commands/himport-prepare.md), from the current connection.

## Required arguments

fieldset-name

The name of the fieldset to remove from the current connection.

## Examples

redis> HIMPORT PREPARE u name email age
OK
redis> HIMPORT DISCARD u
(integer) 1
redis> HIMPORT DISCARD u
(integer) 0

## Details

Discarding a fieldset only removes the fieldset itself; it does not affect any hashes already created from it with [`HIMPORT SET`](/content/commands/himport-set.md).

Use `HIMPORT DISCARD` to free up resources on the connection once a bulk-ingestion job that used a given fieldset has finished. If you don't discard it, the fieldset stays allocated on the connection until the connection closes or the client issues the [`RESET`](/content/commands/reset.md) command.

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): `1` if the fieldset was removed, or `0` if no fieldset with that name existed on the connection.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): `1` if the fieldset was removed, or `0` if no fieldset with that name existed on the connection.

## See also

[`HIMPORT PREPARE`](/content/commands/himport-prepare.md) | [`HIMPORT DISCARDALL`](/content/commands/himport-discardall.md)
