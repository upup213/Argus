> 来源：Redis 官方文档（英文）
> 原文路径：commands/cf.loadchunk.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Restores a cuckoo filter previously saved using [`CF.SCANDUMP`](/content/commands/cf.scandump.md).

See the [`CF.SCANDUMP`](/content/commands/cf.scandump.md) command for example usage.

Notes

- This command overwrites the cuckoo filter stored under `key`.
- Make sure that the cuckoo filter is not changed between invocations.

## Required arguments

key

is key name for a cuckoo filter to restore.

iterator

Iterator value associated with `data` (returned by [`CF.SCANDUMP`](/content/commands/cf.scandump.md))

data

Current data chunk (returned by [`CF.SCANDUMP`](/content/commands/cf.scandump.md))

## Examples

See [`CF.SCANDUMP`](/content/commands/cf.scandump.md) for an example.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, wrong key type, or when invalid data was passed.

-tab-sep-

One of the following:
* [Simple string reply](/content/develop/reference/protocol-spec.md#simple-strings): `OK` if executed correctly.
* [Simple error reply](/content/develop/reference/protocol-spec.md#simple-errors) in these cases: invalid arguments, wrong key type, or when invalid data was passed.
