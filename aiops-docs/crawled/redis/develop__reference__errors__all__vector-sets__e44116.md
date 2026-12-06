> 来源：Redis 官方文档（英文）
> 原文路径：develop/reference/errors/all/vector-sets.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

These are the error messages of the [vector set](/content/develop/data-types/vector-sets/_index.md) commands, such as `VADD` and `VSIM`. Vector set commands can also return the general errors of the [Redis server](/content/develop/reference/errors/all/redis.md), such as `WRONGTYPE`.

## ERR

All vector set errors use the general prefix `ERR`, and the description says what went wrong. Most of them are about the arguments of `VADD` and `VSIM`. For example, the vector has a different number of dimensions than the set, or a `FILTER` expression has a syntax error. To fix it, compare your command with the syntax on its command page, such as [`VADD`](/content/commands/vadd.md) or [`VSIM`](/content/commands/vsim.md).
