> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.spellcheck.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Perform spelling correction on a query, returning suggestions for misspelled terms

[Examples](#examples)

## Required arguments

index

is index with the indexed terms.

query

is search query.

See [Spellchecking](/content/develop/ai/search-and-query/advanced-concepts/spellcheck.md) for more details.

## Optional arguments

TERMS

specifies an inclusion (`INCLUDE`) or exclusion (`EXCLUDE`) of a custom dictionary. To learn more about managing custom dictionaries, see [`FT.DICTADD`](/content/commands/ft.dictadd.md), [`FT.DICTDEL`](/content/commands/ft.dictdel.md), and [`FT.DICTDUMP`](/content/commands/ft.dictdump.md).

You can specify multiple inclusion and exclusion `TERMS`.

DISTANCE

is maximum Levenshtein distance for spelling suggestions (default: 1, max: 4).

DIALECT {dialect_version}

selects the dialect version under which to execute the query. If not specified, the query will execute under the default dialect version set during module initial loading or via [`FT.CONFIG SET`](/content/commands/ft.config-set.md) command.

## Return

FT.SPELLCHECK returns an array reply, in which each element represents a misspelled term from the query. The misspelled terms are ordered by their order of appearance in the query.
Each misspelled term, in turn, is a 3-element array consisting of the constant string `TERM`, the term itself and an array of suggestions for spelling corrections.
Each element in the spelling corrections array consists of the score of the suggestion and the suggestion itself. The suggestions array, per misspelled term, is ordered in descending order by score.
The score is calculated by dividing the number of documents in which the suggested term exists by the total number of documents in the index. Results can be normalized by dividing scores by the highest score.

## Examples

Perform spelling correction on a query

127.0.0.1:6379> FT.SPELLCHECK idx held DISTANCE 2
1) 1) "TERM"
   2) "held"
   3) 1) 1) "0.66666666666666663"
         2) "hello"
      2) 1) "0.33333333333333331"
         2) "help"

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Array](/content/develop/reference/protocol-spec.md#arrays) of spell check results for each term.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index.

-tab-sep-

One of the following:
* [Map](/content/develop/reference/protocol-spec.md#maps) with a `results` key containing spell check results for each term.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index.

## See also

[`FT.CONFIG SET`](/content/commands/ft.config-set.md) | [`FT.DICTADD`](/content/commands/ft.dictadd.md) | [`FT.DICTDEL`](/content/commands/ft.dictdel.md) | [`FT.DICTDUMP`](/content/commands/ft.dictdump.md)

## Related topics

- [Spellchecking](/content/develop/ai/search-and-query/advanced-concepts/spellcheck.md)
- [RediSearch](/content/develop/ai/search-and-query/_index.md)
