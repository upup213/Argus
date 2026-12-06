> 来源：Redis 官方文档（英文）
> 原文路径：commands/himport-discardall.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Removes every fieldset held by the current connection, discarding all definitions previously created with [`HIMPORT PREPARE`](/content/commands/himport-prepare.md).

## Examples

redis> HIMPORT PREPARE u name email age
OK
redis> HIMPORT PREPARE o id total
OK
redis> HIMPORT DISCARDALL
(integer) 2

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of fieldsets removed.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of fieldsets removed.

## See also

[`HIMPORT PREPARE`](/content/commands/himport-prepare.md) | [`HIMPORT DISCARD`](/content/commands/himport-discard.md)
