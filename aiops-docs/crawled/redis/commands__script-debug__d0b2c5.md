> 来源：Redis 官方文档（英文）
> 原文路径：commands/script-debug.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Set the debug mode for subsequent scripts executed with [`EVAL`](/content/commands/eval.md). Redis includes a
complete Lua debugger (LDB) that can be used to make the task of
writing complex scripts much simpler. In debug mode Redis acts as a remote
debugging server and a client, such as [`redis-cli`](/content/develop/tools/cli.md), can execute scripts step by
step, set breakpoints, inspect variables, and more. For additional information
about LDB see the [Redis Lua debugger](/content/develop/programmability/lua-debugging.md) page.

> [!WARNING]
> Avoid debugging Lua scripts using your production Redis
> server. Use a development server instead.

You can enable LDB in one of two modes: asynchronous or synchronous. In asynchronous mode, Redis creates a forked debugging session that does not block the server. Redis rolls back all data changes after the session ends, so you can restart debugging from the same initial state. In synchronous mode, Redis blocks the server while the debugging session is active and retains all data changes after the session ends.

For more information about [`EVAL`](/content/commands/eval.md) scripts please see [Introduction to Eval Scripts](/content/develop/programmability/eval-intro.md).

## Required arguments

YES | SYNC | NO

Set the debugging mode:

* `YES`: Enable non-blocking asynchronous debugging of Lua scripts (changes are discarded).
* `SYNC`: Enable blocking synchronous debugging of Lua scripts (saves changes to data).
* `NO`: Disable Lua script debug mode. Subsequent scripts run normally, without LDB.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK`.
