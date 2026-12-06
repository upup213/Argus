> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.sugadd.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Add a suggestion string to an auto-complete suggestion dictionary

[Examples](#examples)

## Required arguments

key

is suggestion dictionary key.

string

is suggestion string to index.

score

is floating point number of the suggestion string's weight.

The auto-complete suggestion dictionary is disconnected from the index definitions and leaves creating and updating suggestions dictionaries to the user.

## Optional arguments

INCR

increments the existing entry of the suggestion by the given score, instead of replacing the score. This is useful for updating the dictionary based on user queries in real time.

PAYLOAD {payload}

saves an extra payload with the suggestion, that can be fetched by adding the `WITHPAYLOADS` argument to [`FT.SUGGET`](/content/commands/ft.sugget.md).

## Examples

Add a suggestion string to an auto-complete suggestion dictionary

127.0.0.1:6379> FT.SUGADD sug "hello world" 1
(integer) 3

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](/content/develop/reference/protocol-spec.md#integers): number of elements added to the suggestion dictionary.

-tab-sep-

[Integer reply](/content/develop/reference/protocol-spec.md#integers): number of elements added to the suggestion dictionary.

## See also

[`FT.SUGGET`](/content/commands/ft.sugget.md) | [`FT.SUGDEL`](/content/commands/ft.sugdel.md) | [`FT.SUGLEN`](/content/commands/ft.suglen.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
