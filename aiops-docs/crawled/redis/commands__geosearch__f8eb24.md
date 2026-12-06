> 来源：Redis 官方文档（英文）
> 原文路径：commands/geosearch.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Return the members of a sorted set populated with geospatial information using [`GEOADD`](/content/commands/geoadd.md), which are within the borders of the area specified by a given shape. This command extends the [`GEORADIUS`](/content/commands/georadius.md) command, so in addition to searching within circular areas, it supports searching within rectangular areas.

This command should be used in place of the deprecated [`GEORADIUS`](/content/commands/georadius.md) and [`GEORADIUSBYMEMBER`](/content/commands/georadiusbymember.md) commands.

## Required arguments

key

The name of the key that holds the geospatial index (a sorted set).

Query center point options:

FROMMEMBER member

Use the position of the existing `member` as the center of the search. Mutually exclusive with `FROMLONLAT`.

FROMLONLAT longitude latitude

Use the given coordinates as the center of the search. Mutually exclusive with `FROMMEMBER`.

Query shape options:

BYRADIUS radius M | KM | FT | MI

Search within a circle of the given `radius` in the specified unit. Mutually exclusive with `BYBOX`.

BYBOX width height M | KM | FT | MI

Search within an axis-aligned box of the given `width` and `height` in the specified unit. Mutually exclusive with `BYRADIUS`.

## Optional arguments

ASC | DESC

Sort the results by distance from the center: nearest first (`ASC`) or farthest first (`DESC`).

COUNT count [ANY]

Return at most `count` matches. With `ANY`, the command returns as soon as enough matches are found — faster, but the results may be unsorted. Without `COUNT`, all matching items are returned.
This means that the results returned may not be the ones closest to the specified point, but the effort invested by the server to generate them is significantly less. When ANY is not provided, the command will perform an effort that is proportional to the number of items matching the specified area and sort them, so to query very large areas with a very small COUNT option may be slow even if just a few results are returned.

WITHCOORD

Also return the longitude and latitude of each matching item.

WITHDIST

Also return the distance of each matching item from the center, in the same unit as the radius.

WITHHASH

Also return the raw 52-bit geohash-encoded score of each matching item.

## Examples

redis> GEOADD Sicily 13.361389 38.115556 "Palermo" 15.087269 37.502669 "Catania"
(integer) 2
redis> GEOADD Sicily 12.758489 38.788135 "edge1"   17.241510 38.788135 "edge2"
(integer) 2
redis> GEOSEARCH Sicily FROMLONLAT 15 37 BYRADIUS 200 km ASC
1) "Catania"
2) "Palermo"
redis> GEOSEARCH Sicily FROMLONLAT 15 37 BYBOX 400 400 km ASC WITHCOORD WITHDIST
1) 1) "Catania"
   2) "56.4413"
   3) 1) "15.087267458438873"
      2) "37.50266842333162"
2) 1) "Palermo"
   2) "190.4424"
   3) 1) "13.361389338970184"
      2) "38.1155563954963"
3) 1) "edge2"
   2) "279.7403"
   3) 1) "17.241510450839996"
      2) "38.78813451624225"
4) 1) "edge1"
   2) "279.7405"
   3) 1) "12.75848776102066"
      2) "38.78813451624225"

## Redis Software and Redis Cloud compatibility

## Return information

One of the following:
* If no `WITH*` option is specified, an [Array reply](../../develop/reference/protocol-spec#arrays) of matched member names
* If `WITHCOORD`, `WITHDIST`, or `WITHHASH` options are specified, the command returns an [Array reply](../../develop/reference/protocol-spec#arrays) of arrays, where each sub-array represents a single item:
    * The distance from the center as a floating point number, in the same unit specified in the radius.
    * The Geohash integer.
    * The coordinates as a two items x,y array (longitude,latitude).

-tab-sep-

One of the following:
* If no `WITH*` option is specified, an [Array reply](../../develop/reference/protocol-spec#arrays) of matched member names
* If `WITHCOORD`, `WITHDIST`, or `WITHHASH` options are specified, the command returns an [Array reply](../../develop/reference/protocol-spec#arrays) of arrays, where each sub-array represents a single item:
    * The distance from the center as a floating point number, in the same unit specified in the radius.
    * The Geohash integer.
    * The coordinates as a two items x,y array (longitude,latitude).
