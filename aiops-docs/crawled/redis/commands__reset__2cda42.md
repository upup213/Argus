> 来源：Redis 官方文档（英文）
> 原文路径：commands/reset.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

This command performs a full reset of the connection's server-side context,
mimicking the effect of disconnecting and reconnecting again.

When the command is called from a regular client connection, it does the
following:

* Discards the current [`MULTI`](/content/commands/multi.md) transaction block, if one exists.
* Unwatches all keys [`WATCH`](/content/commands/watch.md)ed by the connection.
* Disables [`CLIENT TRACKING`](/content/commands/client-tracking.md), if in use.
* Sets the connection to [`READWRITE`](/content/commands/readwrite.md) mode.
* Cancels the connection's [`ASKING`](/content/commands/asking.md) mode, if previously set.
* Sets [`CLIENT REPLY`](/content/commands/client-reply.md) to `ON`.
* Sets the protocol version to RESP2.
* [`SELECT`](/content/commands/select.md)s database 0.
* Exits [`MONITOR`](/content/commands/monitor.md) mode, when applicable.
* Aborts Pub/Sub's subscription state ([`SUBSCRIBE`](/content/commands/subscribe.md) and [`PSUBSCRIBE`](/content/commands/psubscribe.md)), when
  appropriate.
* Deauthenticates the connection, requiring a call [`AUTH`](/content/commands/auth.md) to reauthenticate when
  authentication is enabled.
* Turns off `NO-EVICT` mode.
* Turns off `NO-TOUCH` mode.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `RESET`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `RESET`.
