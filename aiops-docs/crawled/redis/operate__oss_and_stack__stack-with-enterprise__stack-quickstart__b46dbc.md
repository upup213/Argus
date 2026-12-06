> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/stack-quickstart.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

To quickly set up a database with Redis Stack (Redis Open Source) features,
you can sign up for a free [Redis Cloud](https://cloud.redis.io/#/sign-up) subscription and create a Redis Stack database.

Alternatively, you can use one of these methods:

- [Redis Software](/content/operate/rs/installing-upgrading/quickstarts/redis-enterprise-software-quickstart.md)
- Redis Software in a [Docker container](/content/operate/rs/installing-upgrading/quickstarts/docker-quickstart.md)
- [Other platforms](/content/operate/kubernetes/_index.md) for Redis Software

## Set up a Redis Cloud database

To set up a Redis Cloud database with Redis Stack features, follow these steps:

1. [Create a new Redis Cloud subscription](#create-a-subscription).

1. [Create a Redis Stack database](#create-a-redis-stack-database).

1. [Connect to the database](#connect-to-the-database).

For more details, see the Redis Cloud [quick start](/content/operate/rc/rc-quickstart.md).

### Create a subscription

To create a new subscription:

1. Sign in to the Redis Cloud [admin console](http://cloud.redis.io) or create a new account.

1. Select the **New subscription** button:

    {width="150px"}

1. Configure your subscription:

    1. Select **Fixed plans**.
    1. For the cloud vendor, select **Amazon Web Services** (AWS), **Google Cloud** (GCP), or **Microsoft Azure**.
    1. Select a region to deploy the subscription to.
    1. From the dataset size list, select the Free tier (30MB).
    1. Enter a name for the subscription.

1. Select the **Create subscription** button:

    {width="150px"}

### Create a Redis Stack database

After you create a subscription, follow these steps to create a Redis Stack database:

1. Select the **New database** button:

    {width="120px"}

1. In **General** settings, enter a **Database name**.

1. For database **Type**, select **Redis Stack**.

1. Select the **Activate database** button:

    {width="150px"}

### Connect to the database

After creating the database, you can view its **Configuration** settings. You will need the following information to connect to your new database:

- **Public endpoint**: The host address of the database
- **Redis password**/**Default user password**: The password used to authenticate with the database

With this information, you can connect to your database with the [`redis-cli`](/content/operate/rs/references/cli-utilities/redis-cli/_index.md) command-line tool, an application, or [Redis Insight](https://redislabs.com/redisinsight/).

## Try Redis Open Source features

To try out Redis Open Source features, follow the examples provided by the corresponding guides:

- [Redis Search quick start](/content/develop/get-started/search-tutorial/_index.md)
- [JSON quick start](/content/develop/data-types/json/_index.md#use-redisjson)
- [Time series quick start](/content/develop/data-types/timeseries/_index.md)
- [Probabilistic data structures quick start](/content/develop/data-types/probabilistic/_index.md)
