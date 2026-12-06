> 来源：Redis 官方文档（英文）
> 原文路径：commands/function-restore.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Restore libraries from serialized payload.

You can use the optional [policy argument](#optional-arguments) to provide a policy for handling existing libraries.

For more information see [Introduction to Redis Functions](/content/develop/programmability/functions-intro.md).

## Required arguments

serialized-value

The payload produced by [`FUNCTION DUMP`](/content/commands/function-dump.md).

## Optional arguments

FLUSH | APPEND | REPLACE

Policies for handling existing libraries:

* `APPEND:` appends the restored libraries to the existing libraries and aborts on collision.
  This is the default policy.
* `FLUSH:` deletes all existing libraries before restoring the payload.
* `REPLACE:` appends the restored libraries to the existing libraries, replacing any existing ones in case of name collisions. Note that this policy doesn't prevent function name collisions, only libraries.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
