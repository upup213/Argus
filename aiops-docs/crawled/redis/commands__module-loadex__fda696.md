> 来源：Redis 官方文档（英文）
> 原文路径：commands/module-loadex.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Loads a module from a dynamic library at runtime with configuration directives.

This is an extended version of the [`MODULE LOAD`](/content/commands/module-load.md) command.

It loads and initializes the Redis module from the dynamic library specified by the `path` argument. The `path` should be the absolute path of the library, including the full filename.

You can use the optional `CONFIG` argument to provide the module with configuration directives.
Any additional arguments that follow the `ARGS` keyword are passed unmodified to the module.

**Note**: modules can also be loaded at server startup with `loadmodule`
configuration directive in `redis.conf`.

## Required arguments

path

The absolute path to the module library file.

## Optional arguments

CONFIG name value [CONFIG name value ...]

One or more module configuration name-value pairs to set at load time.

ARGS args [args ...]

Additional arguments passed to the module's initialization function.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` if the module was loaded.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` if the module was loaded.
