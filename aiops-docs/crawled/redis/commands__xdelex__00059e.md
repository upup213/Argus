> 来源：Redis 官方文档（英文）
> 原文路径：commands/xdelex.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Deletes one or multiple entries from the stream at the specified `key`.

`XDELEX` is an extension of the Redis Streams [`XDEL`](/content/commands/xdel.md) command that provides more control over how message entries are deleted concerning consumer groups.

## Required arguments

key

The name of the stream key.

IDS numids id [id ...]

The IDS block specifying which entries to delete:
- `numids`: The number of IDs that follow
- `id [id ...]`: One or more stream entry IDs to delete

Note: The IDS block can be at any position in the command, same as other commands.

## Optional arguments

KEEPREF | DELREF | ACKED

Specifies how to handle consumer group references when deleting entries. Available since Redis 8.2. If no option is specified, `KEEPREF` is used by default:

- `KEEPREF` (default): Deletes the specified entries from the stream, but preserves existing references to these entries in all consumer groups' PEL (Pending Entries List). This behavior is similar to [`XDEL`](/content/commands/xdel.md).
- `DELREF`: Deletes the specified entries from the stream and also removes all references to these entries from all consumer groups' pending entry lists, effectively cleaning up all traces of the messages. If an entry ID is not in the stream, but there are dangling references, `XDELEX` with `DELREF` would still remove all those references.
- `ACKED`: Only deletes entries that were read and acknowledged by all consumer groups.

The command provides fine-grained control over stream entry deletion, particularly useful when working with consumer groups where you need to manage pending entry references carefully.

## Examples

redis> XADD mystream * field1 value1
"1784722083515-0"
redis> XADD mystream * field2 value2
"1784722083516-0"
redis> XADD mystream * field3 value3
"1784722083517-0"
redis> XRANGE mystream - +
1) 1) "1784722083515-0"
   2) 1) "field1"
      2) "value1"
2) 1) "1784722083516-0"
   2) 1) "field2"
      2) "value2"
3) 1) "1784722083517-0"
   2) 1) "field3"
      2) "value3"
redis> XDELEX mystream KEEPREF IDS 2 1526919030474-55 1526919030474-56
1) (integer) -1
2) (integer) -1
redis> XRANGE mystream - +
1) 1) "1784722083515-0"
   2) 1) "field1"
      2) "value1"
2) 1) "1784722083516-0"
   2) 1) "field2"
      2) "value2"
3) 1) "1784722083517-0"
   2) 1) "field3"
      2) "value3"

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

* [Array reply](/content/develop/reference/protocol-spec.md#arrays): -1 for each requested ID when the given key does not exist.
* [Array reply](../../develop/reference/protocol-spec#arrays): For each ID:
    * [Integer reply](../../develop/reference/protocol-spec#integers): -1 if no such ID exists in the provided stream key.
    * [Integer reply](../../develop/reference/protocol-spec#integers): 1 if the entry was deleted from the stream.
    * [Integer reply](../../develop/reference/protocol-spec#integers): 2 if the entry was not deleted and there are still existing references (`ACKED` option); also, if there are no consumer groups.

-tab-sep-

One of the following:

* [Array reply](/content/develop/reference/protocol-spec.md#arrays): -1 for each requested ID when the given key does not exist.
* [Array reply](../../develop/reference/protocol-spec#arrays): For each ID:
    * [Integer reply](../../develop/reference/protocol-spec#integers): -1 if no such ID exists in the provided stream key.
    * [Integer reply](../../develop/reference/protocol-spec#integers): 1 if the entry was deleted from the stream.
    * [Integer reply](../../develop/reference/protocol-spec#integers):  2 if the entry was not deleted and there are still existing references (`ACKED` option); also, if there are no consumer groups.
