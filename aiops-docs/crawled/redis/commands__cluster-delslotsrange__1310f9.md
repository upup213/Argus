> 来源：Redis 官方文档（英文）
> 原文路径：commands/cluster-delslotsrange.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

The `CLUSTER DELSLOTSRANGE` command is similar to the [`CLUSTER DELSLOTS`](/content/commands/cluster-delslots.md) command in that they both remove hash slots from the node.
The difference is that [`CLUSTER DELSLOTS`](/content/commands/cluster-delslots.md) takes a list of hash slots to remove from the node, while `CLUSTER DELSLOTSRANGE` takes a list of slot ranges (specified by start and end slots) to remove from the node.

## Required arguments

start-slot end-slot [start-slot end-slot ...]

One or more inclusive ranges of hash slots to unassign from the current node.

## Examples

To remove slots 1 2 3 4 5 from the node, the [`CLUSTER DELSLOTS`](/content/commands/cluster-delslots.md) command is:

    > CLUSTER DELSLOTS 1 2 3 4 5
    OK

The same operation can be completed with the following `CLUSTER DELSLOTSRANGE` command:

    > CLUSTER DELSLOTSRANGE 1 5
    OK

However, note that:

1. The command only works if all the specified slots are already associated with the node.
2. The command fails if the same slot is specified multiple times.
3. As a side effect of the command execution, the node may go into *down* state because not all hash slots are covered.

## Details

### Usage in Redis Cluster

This command only works in cluster mode and may be useful for
debugging and in order to manually orchestrate a cluster configuration
when a new cluster is created. It is currently not used by `redis-cli`,
and mainly exists for API completeness.

## Redis Software and Redis Cloud compatibility

## Return information

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` if the command was successful. Otherwise an error is returned.

-tab-sep-

[Simple string reply](../../develop/reference/protocol-spec#simple-strings): `OK` if the command was successful. Otherwise an error is returned.
