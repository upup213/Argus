> 来源：Redis 官方文档（英文）
> 原文路径：commands/client-no-evict.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `CLIENT NO-EVICT` command sets the [client eviction](/content/develop/reference/clients.md#client-eviction) mode for the current connection.

When turned on and client eviction is configured, the current connection will be excluded from the client eviction process even if we're above the configured client eviction threshold.

When turned off, the current client will be re-included in the pool of potential clients to be evicted (and evicted if needed).

See [client eviction](/content/develop/reference/clients.md#client-eviction) for more details.

## Required arguments

ON | OFF

Turn eviction protection on (`ON`) or off (`OFF`) for the current connection.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if the command was successful.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: wrong number of or invalid arguments.

-tab-sep-

One of the following:

* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if the command was successful.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: wrong number of or invalid arguments.
