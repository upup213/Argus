> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/deprecated-features/graph/commands.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The following table lists graph commands. See the command links for more information about each command's syntax, arguments, and examples.

| Command | Redis Software | Redis CloudFlexible & Annual | Redis CloudFree & Fixed | Description |
|:--------|:----------------------|:-----------------|:-----------------|:------|
| [GRAPH.CONFIG GET](https://github.com/RedisGraph/RedisGraph/blob/master/docs/commands/graph.config-get.md) | &#x274c; Not supported | &#x26A0;&#xFE0F; Not supported[2](#table-note-2) | &#x274c; Not supported | Returns the current value of a [RedisGraph configuration parameter](https://github.com/RedisGraph/RedisGraph/blob/master/docs/docs/configuration.md#redisgraph-configuration-parameters). |
| [GRAPH.CONFIG SET](https://github.com/RedisGraph/RedisGraph/blob/master/docs/commands/graph.config-set.md) | &#x26A0;&#xFE0F; Not supported[1](#table-note-1) | &#x26A0;&#xFE0F; Not supported[2](#table-note-2) | &#x274c; Not supported | Changes the value of a [RedisGraph configuration parameter](https://github.com/RedisGraph/RedisGraph/blob/master/docs/docs/configuration.md#redisgraph-configuration-parameters). |
| [GRAPH.DELETE](https://github.com/RedisGraph/RedisGraph/blob/master/docs/commands/graph.delete.md) | &#x2705; Supported | &#x2705; Supported | &#x2705; Supported | Removes the graph and its entities. |
| [GRAPH.EXPLAIN](https://github.com/RedisGraph/RedisGraph/blob/master/docs/commands/graph.explain.md) | &#x2705; Supported | &#x2705; Supported | &#x2705; Supported | Displays the query execution plan but does not run the query. |
| [GRAPH.LIST](https://github.com/RedisGraph/RedisGraph/blob/master/docs/commands/graph.list.md) | &#x2705; Supported | &#x2705; Supported | &#x2705; Supported | Lists all graph keys. |
| [GRAPH.PROFILE](https://github.com/RedisGraph/RedisGraph/blob/master/docs/commands/graph.profile.md) | &#x2705; Supported | &#x2705; Supported | &#x2705; Supported | Runs a query and displays the execution plan with metrics for each operation. |
| [GRAPH.QUERY](https://github.com/RedisGraph/RedisGraph/blob/master/docs/commands/graph.query.md) | &#x2705; Supported | &#x2705; Supported | &#x2705; Supported | Runs a query against a graph. Supports a variety of [clauses](https://github.com/RedisGraph/RedisGraph/blob/master/docs/commands/graph.query.md#query-structure) and [functions](https://github.com/RedisGraph/RedisGraph/blob/master/docs/commands/graph.query.md#functions). |
| [GRAPH.RO_QUERY](https://github.com/RedisGraph/RedisGraph/blob/master/docs/commands/graph.ro_query.md) | &#x2705; Supported | &#x2705; Supported | &#x2705; Supported | Runs a read-only query against a graph. |
| [GRAPH.SLOWLOG](https://github.com/RedisGraph/RedisGraph/blob/master/docs/commands/graph.slowlog.md) | &#x2705; Supported | &#x2705; Supported | &#x2705; Supported | Returns the slowest 10 queries run against a specific graph. |

1. Use [`rladmin`](/content/operate/rs/references/cli-utilities/rladmin/_index.md) or the [REST API](/content/operate/rs/references/rest-api/_index.md) to change RedisGraph configuration for Redis Software. See [RedisGraph configuration compatibility with Redis Software](/content/operate/oss_and_stack/stack-with-enterprise/deprecated-features/graph/config.md) for more information and examples.

2. [Contact support](https://redis.com/company/support/) to view the current RedisGraph configuration values or request configuration changes for Flexible or Annual Redis Cloud subscriptions.
