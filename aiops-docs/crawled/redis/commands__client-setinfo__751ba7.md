> 来源：Redis 官方文档（英文）
> 原文路径：commands/client-setinfo.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `CLIENT SETINFO` command assigns various info attributes to the current connection which are displayed in the output of [`CLIENT LIST`](/content/commands/client-list.md) and [`CLIENT INFO`](/content/commands/client-info.md).

Client libraries are expected to pipeline this command after authentication on all connections
and ignore failures since they could be connected to an older version that doesn't support them.

## Required arguments

Provide one of the following.

LIB-NAME libname

Set the library name for the current connection.

LIB-VER libver

Set the library version for the current connection.

## Details

There is no limit to the length of these attributes. However it is not possible to use spaces, newlines, or other non-printable characters that would violate the format of the [`CLIENT LIST`](/content/commands/client-list.md) reply.

[Official client libraries](https://redis.io/docs/latest/develop/connect/clients/) allow extending `lib-name` with a custom suffix to expose additional information about the client.
For example, high-level libraries like [redis-om-spring](https://github.com/redis/redis-om-spring) can report their version.
The resulting `lib-name` would be `jedis(redis-om-spring_v1.0.0)`.
Brace characters are used to delimit the custom suffix and should be avoided in the suffix itself.
We recommend using the following format for the custom suffixes for third-party libraries `(?[ -~]+)[ -~]v(?[\d\.]+)` and use `;` to delimit multiple suffixes.

Note that these attributes are not cleared by the [`RESET`](/content/commands/reset.md) command.
## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` if the attribute name was successfully set.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` if the attribute name was successfully set.
