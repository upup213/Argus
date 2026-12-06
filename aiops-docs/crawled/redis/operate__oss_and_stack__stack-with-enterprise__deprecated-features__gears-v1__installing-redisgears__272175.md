> 来源：Redis 官方文档（英文）
> 原文路径：operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/installing-redisgears.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Before you can use RedisGears, you have to install the RedisGears module on your Redis Software cluster.

## Minimum requirements

- Redis Software 6.0.12 or later
- The [cluster is setup](/content/operate/rs/clusters/new-cluster-setup.md) and all of the nodes are joined to the cluster

## Install RedisGears

If your cluster uses Redis Software v6.0.12 or later and has internet access, you only need to download the RedisGears package. It automatically fetches dependencies like the Python and JVM plugins during online installation.

Offline installation requires you to manually upload dependencies to the primary node.

### Install RedisGears and dependencies

1. Download the **RedisGears** package from the Redis Software [download center](https://cloud.redis.io/#/rlec-downloads).

    > [!NOTE]
    > For offline installation of RedisGears v1.2 and later, you also need to download the **RedisGears Dependencies** packages for both Python and Java.
    >
    > For RedisGears v1.0, you only need the Python dependency package.
    >

1. Upload the RedisGears package to a node in the cluster.

1. For offline installation only, copy the dependencies to the primary node.

    > [!NOTE]
    > Skip this step unless your cluster does not have internet access.
    >

    1. For versions 7.2.4 and later, copy the dependencies to `$modulesdatadir/rg////deps/`:

        ```sh
        cp redisgears-jvm...tgz $modulesdatadir/rg////deps/
        ```

    1. For versions 6.4.2 and earlier, copy the dependencies to `$modulesdatadir/rg//deps/`:

        ```sh
        cp redisgears-jvm...tgz $modulesdatadir/rg//deps/
        ```

    Replace these fields with your own values:

    - ``: the operating system running Redis Software
    - ``: the RedisGears version `(x.y.z)`
    - ``: the RedisGears version as an integer, calculated as `(x*10000 + y*100 + z)`

        For example, the `` for RedisGears version 1.2.5 is 10205.

    - ``: the operating system's name
    - ``: the node's architecture

1. Add RedisGears to the cluster with a `POST` request to the primary node's [`/v2/modules`](/content/operate/rs/references/rest-api/requests/modules/_index.md#post-module-v2) REST API endpoint:

    ```sh
    POST https://[host][:port]/v2/modules
    {"module=@/tmp/redisgears...zip"}
    ```

Here, the *module* parameter specifies the full path of the module package and must be submitted as form-data. In addition, the package must be available and accessible to the server processing the request.

After the install is complete, RedisGears will appear in the list of available modules on the **settings** and **create database** pages of the Redis Software admin console.

### Enable RedisGears for a database

After installation, create a new database and enable RedisGears:

- [With Python](/content/operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/python/install.md)

- [With the JVM](/content/operate/oss_and_stack/stack-with-enterprise/deprecated-features/gears-v1/jvm/install.md)

## Upgrade RedisGears for existing databases

To upgrade RedisGears for an existing database after installing a new version, use [`rladmin upgrade db`](/content/operate/rs/references/cli-utilities/rladmin/upgrade.md#upgrade-db):

```sh
rladmin upgrade db  and module module_name rg version  module_args ""
```

The following example shows how to upgrade a database named `shopping-cart` to RedisGears version 1.2.9 without changing its configuration:

```sh
rladmin upgrade db shopping-cart and module module_name rg version 10209 module_args keep_args
```

> [!NOTE]
> These command examples also upgrade the database to the latest Redis version on the cluster. For more module upgrade information and examples, see [Upgrade modules](/content/operate/rs/installing-upgrading/modules/upgrade-module.md).

## Uninstall RedisGears

To uninstall RedisGears, make a [`DELETE` request to the `/v2/modules` REST API endpoint](/content/operate/rs/references/rest-api/requests/modules/_index.md#delete-module-v2).
