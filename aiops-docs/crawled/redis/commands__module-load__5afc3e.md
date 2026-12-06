> 来源：Redis 官方文档（英文）
> 原文路径：commands/module-load.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Loads a module from a dynamic library at runtime.

This command loads and initializes the Redis module from the dynamic library
specified by the `path` argument. The `path` should be the absolute path of the
library, including the full filename. Any additional arguments are passed
unmodified to the module.

**Note**: modules can also be loaded at server startup with `loadmodule`
configuration directive in `redis.conf`.

> [!NOTE]
> As of Redis 8 in Redis Open Source, loading a module using the Redis CLI with configuration parameters is deprecated.

## Required arguments

path

The absolute path to the module library file.

## Optional arguments

arg [arg ...]

Arguments passed to the module's initialization function.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` if the module was loaded.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` if the module was loaded.
