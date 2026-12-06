> 来源：Redis 官方文档（英文）
> 原文路径：commands/command-getkeys.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

`COMMAND GETKEYS` is a helper command to let you find the keys
from the provided Redis `command`.

[`COMMAND`](/content/commands/command.md) describes how Redis identifies key names for each command, including `firstkey`, [key specifications](/content/develop/reference/key-specs.md#logical-operation-flags), and `movablekeys`. For some commands, Redis can identify the keys only by parsing the full command. Use COMMAND GETKEYS or [`COMMAND GETKEYSANDFLAGS`](/content/commands/command-getkeysandflags.md) to get the key names directly from the Redis command parser.

## Required arguments

command

The name of the command to analyze.

## Optional arguments

arg [arg ...]

The arguments that would be passed to the command.

## Examples

redis> COMMAND GETKEYS MSET a b c d e f
1) "a"
2) "c"
3) "e"
redis> COMMAND GETKEYS EVAL "not consulted" 3 key1 key2 key3 arg1 arg2 arg3 argN
1) "key1"
2) "key2"
3) "key3"
redis> COMMAND GETKEYS SORT mylist ALPHA STORE outlist
1) "mylist"
2) "outlist"

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): list of keys from the given command.

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays): a list of keys from the given command.
