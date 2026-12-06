> 来源：Redis 官方文档（英文）
> 原文路径：operate/rdi.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Redis Data Integration (RDI) is a [change data capture](https://en.wikipedia.org/wiki/Change_data_capture) (CDC) system that tracks changes to the data in a non-Redis source database and makes corresponding changes to a Redis target database. You can use the target as a cache to improve performance because it will typically handle read queries much faster than the source.

{width="75%" class="border border-redis-pen-300 rounded-lg"}

See the main [RDI docs section]()
under [Libraries and tools]() to learn how to install and use RDI on your own servers.  See the
[Redis Cloud RDI guide]() to learn how to set up RDI for a cloud database.
