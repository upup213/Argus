> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/jvm/install.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Before you can use RedisGears with the JVM, you need to install the RedisGears module and JVM plugin on your Redis Software cluster and enable them for a database.

## Prerequisites

1. Redis Software v6.0.12 or later

1. [Created a Redis Software cluster](/content/operate/rs/clusters/new-cluster-setup.md)

1. [Added nodes to the cluster](/content/operate/rs/clusters/add-node.md)

1. [Installed RedisGears and the JVM plugin](/content/operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/installing-redisgears.md#install-redisgears)

## Enable RedisGears for a database

1. From the Redis Software admin console's **databases** page, select the **Add** button to create a new database:

    {width="30px"}

1. Confirm that you want to create a new Redis database with the **Next** button.

1. On the **create database** page, give your database a name.

1. For **Redis Modules**, select the **Add** button and choose RedisGears from the **Module** dropdown list.

1. Select **Add Configuration**, enter `Plugin gears_jvm` in the box, then select the **OK** button:

    {width="30px"}

    > [!NOTE]
    > You can configure additional JVM options in this box. For example:
    > `Plugin gears_jvm JvmOptions ``'-Dproperty1=value1` `-Dproperty2=value2'`
    >

1. Select the **Activate** button.

## Verify the install

Run the `RG.JSTATS` command from a database shard to view statistics and verify that you set up RedisGears and the JVM plugin correctly:

```sh
$ shard-cli 3
172.16.0.1:12345> RG.JSTATS
```
