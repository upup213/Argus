> 来源：Redis 官方文档（英文）
> 原文路径：commands/evalsha.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

> [!NOTE]
> This command's behavior varies in clustered Redis environments. See the [multi-key operations](/content/develop/using-commands/multi-key-operations.md) page for more information.

Evaluate a script from the server's cache by its SHA1 digest.

The server caches scripts by using the [`SCRIPT LOAD`](/content/commands/script-load.md) command.
The command is otherwise identical to [`EVAL`](/content/commands/eval.md).

Please refer to the [Redis Programmability](/content/develop/programmability/_index.md) and [Introduction to Eval Scripts](/content/develop/programmability/eval-intro.md) for more information about Lua scripts.

## Required arguments

sha1

The SHA1 digest of a script previously cached with `SCRIPT LOAD` or `EVAL`.

numkeys

The number of key names that follow. Arguments after the keys are passed as regular arguments.

## Optional arguments

key [key ...]

The key names the script accesses, provided to it via the Lua `KEYS` global variable. There must be exactly `numkeys` of them.

arg [arg ...]

Additional arguments provided to the script via the Lua `ARGV` variable.

## Redis Software and Redis Cloud compatibility

## Return information

The return value depends on the script that was executed.

-tab-sep-

The return value depends on the script that was executed.
