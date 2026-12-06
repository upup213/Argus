> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/search/config.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

To configure Redis Search in [Redis Software](/content/operate/rs/_index.md) or [Redis Cloud](/content/operate/rc/_index.md), use one of the following methods instead of [`FT.CONFIG SET`](/content/commands/ft.config-set.md).

## Configure search in Redis Cloud

For Redis Cloud:

- _Flexible or Annual [subscriptions](/content/operate/rc/subscriptions/_index.md)_: contact [support](https://redis.com/company/support/) to request a configuration change.

- _Free or Fixed subscriptions_: you cannot change Redis Search configuration.

## Configure search in Redis Software

For Redis Software, use one of the following methods:

- Cluster Manager UI:

  1. From the **Databases** list, select the database, then click **Configuration**.

  1. Select the **Edit** button.

  1. In the **Capabilities** section, click **Parameters**.

  1. Enter the setting name and setting value in the **RediSearch** box.

      In the **Query Performance Factor** section, you can configure settings to improve query performance. See [Configure the query performance factor for Redis Search in Redis Software](/content/operate/oss_and_stack/stack-with-enterprise/search/query-performance-factor.md) for more information.

  1. After you finish editing the module's configuration parameters, click **Done** to close the parameter editor.

  1. Click **Save**.

- [`rladmin tune db`](/content/operate/rs/references/cli-utilities/rladmin/tune.md#tune-db):

    ```sh
    $ rladmin tune db db: module_name search \
        module_config_params "setting-name setting-value"
    ```

- [Configure module](/content/operate/rs/references/rest-api/requests/modules/config.md) REST API request:

    ```sh
    POST /v1/modules/config/bdb/
    {
      "modules": [
        {
          "module_name": "search",
          "module_args": "setting-name setting-value"
        }
      ]
    }
    ```

## Configuration settings

See [configuration parameters](/content/develop/ai/search-and-query/administration/configuration.md) in the Develop section for parameter details and compatibility with Redis Software and Redis Cloud.
