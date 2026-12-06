> 来源：Redis 官方文档（英文）
> 原文路径：commands/himport-set.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Creates a hash from a fieldset previously defined with [`HIMPORT PREPARE`](/content/commands/himport-prepare.md), pairing the fieldset's field names with the supplied values by position.

## Required arguments

key

The key to create. If the key already exists, it is overwritten.

fieldset-name

The name of a fieldset previously defined with [`HIMPORT PREPARE`](/content/commands/himport-prepare.md) on the same connection.

value [value ...]

The field values, given in the same order as the field names were declared in the fieldset. The number of values must equal the number of fields in the fieldset.

## Examples

```
> HIMPORT PREPARE u name email age
OK
> HIMPORT SET user:1 u alice a@example.com 30
OK
> HIMPORT SET user:2 u bob b@example.com 25
OK
> HGET user:1 name
"alice"
> HGET user:1 email
"a@example.com"
> HGET user:1 age
"30"
```

## Details

`HIMPORT SET` creates or overwrites `key` as a hash whose fields are the field names of the prepared fieldset, each paired with the value at the same position. The number of values must match the number of fields in the fieldset.

The command returns an error if the fieldset has not been prepared on the current connection, or if the number of values does not match the fieldset's field count.

Keys created this way behave exactly like any other hash and work with all existing hash commands. Because they share a fixed set of field names, Redis can store them as [compact hashes](/content/develop/data-types/hashes.md#compact-hashes), keeping a single copy of the field names to reduce memory when many keys share the same layout.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

## See also

[`HIMPORT PREPARE`](/content/commands/himport-prepare.md) | [`HSET`](/content/commands/hset.md) | [`HIMPORT DISCARD`](/content/commands/himport-discard.md)
