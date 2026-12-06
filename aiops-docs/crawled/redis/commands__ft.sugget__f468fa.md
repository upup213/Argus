> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.sugget.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Get completion suggestions for a prefix

## Required arguments

key

is suggestion dictionary key.

prefix

is prefix to complete on.

## Optional arguments

FUZZY

performs a fuzzy prefix search, including prefixes at Levenshtein distance of 1 from the prefix sent.

MAX num

limits the results to a maximum of `num` (default: 5).

WITHSCORES

also returns the score of each suggestion. This can be used to merge results from multiple instances.

WITHPAYLOADS

returns optional payloads saved along with the suggestions. If no payload is present for an entry, it returns a null reply.

## Examples

Get completion suggestions for a prefix

127.0.0.1:6379> FT.SUGGET sug hell FUZZY MAX 3 WITHSCORES
1) "hell"
2) "2147483648"
3) "hello"
4) "0.70710676908493042"

## Redis Software and Redis Cloud compatibility

## Return information

[Array](/content/develop/reference/protocol-spec.md#arrays) of the top suggestions matching the prefix, optionally with a score after each entry.

-tab-sep-

[Array](/content/develop/reference/protocol-spec.md#arrays) of the top suggestions matching the prefix, optionally with a score after each entry.

## See also

[`FT.SUGADD`](/content/commands/ft.sugadd.md) | [`FT.SUGDEL`](/content/commands/ft.sugdel.md) | [`FT.SUGLEN`](/content/commands/ft.suglen.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
