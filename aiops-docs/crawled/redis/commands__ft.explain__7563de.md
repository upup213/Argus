> 来源：Redis 官方文档（英文）
> 原文路径：commands/ft.explain.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Return the execution plan for a complex query

[Examples](#examples)

## Required arguments

index

is index name. You must first create the index using [`FT.CREATE`](/content/commands/ft.create.md).

query

is query string, as if sent to FT.SEARCH`.

## Optional arguments

DIALECT {dialect_version}

is dialect version under which to execute the query. If not specified, the query executes under the default dialect version set during module initial loading or via [`FT.CONFIG SET`](/content/commands/ft.config-set.md) command.

> [!NOTE] Notes
>
> - In the returned response, a `+` on a term is an indication of stemming.
> - Use `redis-cli --raw` to properly read line-breaks in the returned response.

## Examples

Return the execution plan for a complex query

$ redis-cli --raw

127.0.0.1:6379> FT.EXPLAIN rd "(foo bar)|(hello world) @date:[100 200]|@date:[500 +inf]"
INTERSECT {
  UNION {
    INTERSECT {
      foo
      bar
    }
    INTERSECT {
      hello
      world
    }
  }
  UNION {
    NUMERIC {100.000000 <= x <= 200.000000}
    NUMERIC {500.000000 <= x <= inf}
  }
}

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Bulk string](/content/develop/reference/protocol-spec.md#bulk-strings) containing the query execution plan.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index, syntax error in query.

-tab-sep-

One of the following:
* [Bulk string](/content/develop/reference/protocol-spec.md#bulk-strings) containing the query execution plan.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: no such index, syntax error in query.

## See also

[`FT.CREATE`](/content/commands/ft.create.md) | [`FT.SEARCH`](/content/commands/ft.search.md) | [`FT.CONFIG SET`](/content/commands/ft.config-set.md)

## Related topics

[RediSearch](/content/develop/ai/search-and-query/_index.md)
