> 来源：Redis 官方文档（英文）
> 原文路径：integrate/redis-data-integration/1.19.1/data-pipelines/prepare-dbs/aws-aurora-rds/aws-rds-sqlserver.md
> 抓取时间：2026-11-30
> 说明：来自仓库 markdown 源，已去除 front matter、shortcode 与图片链接

Follow the steps in the sections below to prepare a [Microsoft SQL Server on AWS RDS](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/CHAP_GettingStarted.CreatingConnecting.SQLServer.html) database to work with RDI.

> [!NOTE]
> Change Data Capture (CDC) is not supported on SQL Server Express Edition. Only the Standard, Enterprise, and Developer editions support CDC and are supported by RDI.

```checklist {id="rds-sqlserver-list" nointeractive="true" }
- [ ] [Create the Debezium user](#create-the-debezium-user)
- [ ] [Enable CDC on the database](#enable-cdc-on-the-database)
```

## Create the Debezium user

The Debezium connector needs a user account to connect to SQL Server. This
user must have appropriate permissions on all databases where you want Debezium
to capture changes.

```checklist {id="rds-sqlserver-create-debezium-user" nointeractive="true" }
- [ ] [Connect to SQL Server as an admin user](#connect-to-sql-server-as-an-admin-user)
- [ ] [Grant the user the necessary permissions](#grant-the-user-the-necessary-permissions)
```

1.
    Connect to your database as an admin user and create a new user for the connector:

    ```sql
    USE master
    GO
    CREATE LOGIN  WITH PASSWORD = ''
    GO
    USE
    GO
    CREATE USER  FOR LOGIN
    GO
    ```

    Replace `` and `` with a username and password for the new user and replace `` with the name of your database.

1.
    Grant the user the necessary permissions:

    ```sql
    USE master
    GO
    GRANT VIEW SERVER STATE TO
    GO
    USE
    GO
    EXEC sp_addrolemember N'db_datareader', N''
    GO
    ```

    Replace `` with the username of the Debezium user and replace `` with the name of your database.

## Enable CDC on the database

Change Data Capture (CDC) must be enabled for the database and for each table you want to capture.

```checklist {id="rds-sqlserver-enable-cdc" nointeractive="true" }
- [ ] [Enable CDC for the database](#enable-cdc-for-the-database)
- [ ] [Enable CDC for each table you want to capture](#enable-cdc-for-each-table-you-want-to-capture)
- [ ] [Add the Debezium user to the CDC role](#add-the-debezium-user-to-the-cdc-role)
```

1.
    Enable CDC for the database by running the following command:

    ```sql
    EXEC msdb.dbo.rds_cdc_enable_db ''
    GO
    ```

    Replace `` with the name of your database.

1.
    Enable CDC for each table you want to capture by running the following commands:

    ```sql
    USE
    GO
    EXEC sys.sp_cdc_enable_table
    @source_schema = N'',
    @source_name   = N'',
    @role_name     = N'',
    @supports_net_changes = 0
    GO
    ```

    Replace `` with the name of your database, `` with the name of the schema containing the table, `` with the name of the table, and `` with the name of a new role that will be created to manage access to the CDC data.

    > [!NOTE]
    > The value for `@role_name` can’t be a fixed database role, such as `db_datareader`.
    > Specifying a new name will create a corresponding database role that has full access to the
    > captured change data.

1.
    Add the Debezium user to the CDC role:

    ```sql
    USE
    GO
    EXEC sp_addrolemember N'', N''
    GO
    ```

    Replace `` with the name of the role you created in the previous step and replace `` with the username of the Debezium user.
