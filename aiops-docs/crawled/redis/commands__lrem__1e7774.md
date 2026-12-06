> 来源：Redis 官方文档（英文）
> 原文路径：commands/lrem.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Removes the first `count` occurrences of elements equal to `element` from the list
stored at `key`.
The `count` argument influences the operation in the following ways:

* `count > 0`: Remove elements equal to `element` moving from head to tail.
* `count < 0`: Remove elements equal to `element` moving from tail to head.
* `count = 0`: Remove all elements equal to `element`.

For example, `LREM list -2 "hello"` will remove the last two occurrences of
`"hello"` in the list stored at `key`.

Note that non-existing keys are treated like empty lists, so when `key` does not
exist, the command will always return `0`.

## Required arguments

key

The name of the key that holds the list.

count

The number of matching elements to remove and the direction: a positive value removes from the head, a negative value from the tail, and `0` removes all matches.

element

The value to remove.

## Examples

redis> RPUSH mylist "hello"
(integer) 1
redis> RPUSH mylist "hello"
(integer) 2
redis> RPUSH mylist "foo"
(integer) 3
redis> RPUSH mylist "hello"
(integer) 4
redis> LREM mylist -2 "hello"
(integer) 2
redis> LRANGE mylist 0 -1
1) "hello"
2) "foo"

## Redis Software and Redis Cloud compatibility

## Return information

[Integer reply](../../develop/reference/protocol-spec#integers): the number of removed elements.

-tab-sep-

[Integer reply](../../develop/reference/protocol-spec#integers): the number of removed elements.
