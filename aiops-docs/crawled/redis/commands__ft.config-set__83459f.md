> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.config-set.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Set the value of a RediSearch configuration parameter.

Values set using `FT.CONFIG SET` are not persisted after server restart.

RediSearch configuration parameters are detailed in [Configuration parameters](/content/develop/ai/search-and-query/administration/configuration.md).

> [!NOTE]
> As detailed in the link above, not all RediSearch configuration parameters can be set at runtime.

[Examples](#examples)

## Required arguments

option

is name of the configuration option, or '*' for all.

value

is value of the configuration option.

## Examples

Set runtime configuration options

127.0.0.1:6379> FT.CONFIG SET TIMEOUT 42
OK

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid option, invalid value.

-tab-sep-

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid option, invalid value.

## See also

[`FT.CONFIG GET`](/content/commands/ft.config-get.md) | [`FT.CONFIG HELP`](/content/commands/ft.config-help.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
