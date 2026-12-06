> 来源：Redis 官方文档（英文）
> 原文路径：commands/himport-prepare.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Defines a session-local fieldset that maps a name to an ordered list of field names, to be used by later [`HIMPORT SET`](/content/commands/himport-set.md) commands on the same connection.

## Required arguments

fieldset-name

The name to give the fieldset. The fieldset is scoped to the current connection. Preparing a fieldset with a name that already exists on the connection replaces the previous definition.

field [field ...]

One or more field names to store under the fieldset, in the order you intend to supply their values to [`HIMPORT SET`](/content/commands/himport-set.md). A field name must not appear more than once in the same fieldset.

## Examples

redis> HIMPORT PREPARE u name email age
OK

## Details

A fieldset is scoped to the client connection: it is not visible to other clients and is discarded when the connection closes or the client issues the [`RESET`](/content/commands/reset.md) command. A connection can prepare several fieldsets, each under its own name.

The command returns an error if the same field name is given more than once.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

## See also

[`HIMPORT SET`](/content/commands/himport-set.md) | [`HIMPORT DISCARD`](/content/commands/himport-discard.md) | [`HIMPORT DISCARDALL`](/content/commands/himport-discardall.md)
