> 来源：Redis 官方文档（英文）
> 原文路径：commands/geohash.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Return valid [Geohash](https://en.wikipedia.org/wiki/Geohash) strings representing the position of one or more elements in a sorted set value representing a geospatial index (where elements were added using [`GEOADD`](/content/commands/geoadd.md)).

Normally Redis represents positions of elements using a variation of the Geohash
technique where positions are encoded using 52-bit integers. The encoding is
also different compared to the standard because the initial minimum and maximum
coordinates used during the encoding and decoding process are different. This
command returns a standard Geohash in the form of a string as
described in the [Wikipedia article](https://en.wikipedia.org/wiki/Geohash).

## Required arguments

key

The name of the key that holds the geospatial index (a sorted set).

member [member ...]

One or more members whose Geohash strings to return.

## Details

### Geohash string properties

The command returns 11 character Geohash strings, so no precision is lost
compared to the Redis internal 52-bit representation. The returned Geohashes
have the following properties:

1. They can be shortened by removing characters from the right. They will lose precision but will still point to the same area.
2. Strings with a similar prefix are nearby, but the contrary is not true, it is possible that strings with different prefixes are nearby too.

## Examples

redis> GEOADD Sicily 13.361389 38.115556 "Palermo" 15.087269 37.502669 "Catania"
(integer) 2
redis> GEOHASH Sicily Palermo Catania
1) "sqc8b49rny0"
2) "sqdtr74hyu0"

## Redis Software and Redis Cloud compatibility

## Return information

[Array reply](../../develop/reference/protocol-spec#arrays): an array where each element is the Geohash corresponding to each member name passed as an argument to the command.

-tab-sep-

[Array reply](../../develop/reference/protocol-spec#arrays): An array where each element is the Geohash corresponding to each member name passed as an argument to the command.
