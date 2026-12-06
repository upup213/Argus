> 来源：Redis 官方文档（英文）
> 原文路径：commands/zmovemember.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Atomically moves named members from the sorted set at `source` to the sorted
set at `destination`, preserving their scores.

By default, a moved member's source score replaces its score if it already
exists in `destination`. Use `NX` to move only members absent from the
destination, or `XX` to move only members already present there. A member that
does not satisfy the condition stays in the source.

Other destination members are retained. Redis creates `destination` only when
needed and deletes `source` when its last member is moved. Existing key
expiration times are preserved; a newly created destination has no expiration.

Missing source members are skipped. Duplicates are moved only once, and moved
members are returned in request order. If no requested member can move, the
command returns null. When both keys name the same sorted set, it returns null
without looking up the requested members.

If `source` exists and either key holds another type, the command returns a
`WRONGTYPE` error before moving any member.

In Redis Open Source Cluster, both keys must be in the same hash slot.
See [multi-key operations](/content/develop/using-commands/multi-key-operations.md).

Use [`ZMOVE`](/content/commands/zmove.md) to select by lowest score, highest
score, or score range. Use [`BZMOVE`](/content/commands/bzmove.md) to wait for
members to become available.

## Required arguments

source

The key of the sorted set to move members from.

destination

The key of the sorted set to move members to.

MEMBERS num-members member [member ...]

`MEMBERS` starts the list of names to look up in `source`. `num-members` must
be a positive integer, followed by exactly that many member names.

The explicit block separates member names from optional arguments. Names such
as `NX`, `XX`, `MEMBERS`, and numeric strings remain valid members. This also
leaves room for additional options outside the counted block.

## Optional arguments

NX | XX

- `NX` moves only members that do not exist in `destination`.
- `XX` moves only members that already exist in `destination`.

The options are mutually exclusive. Specify the condition before or after the
complete `MEMBERS` block. Without either option, every requested member found
in `source` can move, whether or not it exists in `destination`.

## Examples

Move a named member, skipping missing names and duplicates:

redis> ZADD source:{example} 1 one 2 two
(integer) 2
redis> ZADD destination:{example} 99 two 100 retained
(integer) 2
redis> ZMOVEMEMBER source:{example} destination:{example} MEMBERS 3 missing two two
1) 1) "two"
   2) "2"
redis> ZRANGE source:{example} 0 -1 WITHSCORES
1) "one"
2) "1"
redis> ZRANGE destination:{example} 0 -1 WITHSCORES
1) "two"
2) "2"
3) "retained"
4) "100"
redis> ZMOVEMEMBER source:{example} destination:{example} MEMBERS 1 missing
(nil)

Condition moves on destination membership:

redis> ZADD source:{conditional} 1 existing 2 new
(integer) 2
redis> ZADD destination:{conditional} 99 existing
(integer) 1
redis> ZMOVEMEMBER source:{conditional} destination:{conditional} NX MEMBERS 2 existing new
1) 1) "new"
   2) "2"
redis> ZSCORE source:{conditional} existing
"1"
redis> ZMOVEMEMBER source:{conditional} destination:{conditional} MEMBERS 1 existing XX
1) 1) "existing"
   2) "1"
redis> ZRANGE destination:{conditional} 0 -1 WITHSCORES
1) "existing"
2) "1"
3) "new"
4) "2"

Use option names as literal members by including them in the counted list:

redis> ZADD source:{tokens} 1 NX 2 XX 3 MEMBERS 4 1
(integer) 4
redis> ZMOVEMEMBER source:{tokens} destination:{tokens} NX MEMBERS 4 NX XX MEMBERS 1
1) 1) "NX"
   2) "1"
2) 1) "XX"
   2) "2"
3) 1) "MEMBERS"
   2) "3"
4) 1) "1"
   2) "4"

The `NX` before `MEMBERS` is the condition. The four names in the counted
block are literal members, including the second `MEMBERS`.

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:

- [Array reply](/content/develop/reference/protocol-spec.md#arrays): an array of
  two-element member/score arrays in request order, nested even when only one
  member is moved. Each score is a bulk string.
- [Nil reply](/content/develop/reference/protocol-spec.md#null-arrays): `source`
  does not exist, none of the requested members can move, or both keys name the
  same sorted set.

-tab-sep-

One of the following:

- [Array reply](/content/develop/reference/protocol-spec.md#arrays): an array of
  two-element member/score arrays in request order, nested even when only one
  member is moved. Each score is a double.
- [Null reply](/content/develop/reference/protocol-spec.md#nulls): `source`
  does not exist, none of the requested members can move, or both keys name the
  same sorted set.
