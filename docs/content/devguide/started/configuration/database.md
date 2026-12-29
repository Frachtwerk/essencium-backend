# Database

`essencium-backend` contains no JDBC driver. Add the driver of your database; the version is managed by Spring Boot.

=== "PostgreSQL"

    ```xml
    <dependency>
        <groupId>org.postgresql</groupId>
        <artifactId>postgresql</artifactId>
        <scope>runtime</scope>
    </dependency>
    ```

=== "H2"

    ```xml
    <dependency>
        <groupId>com.h2database</groupId>
        <artifactId>h2</artifactId>
        <scope>runtime</scope>
    </dependency>
    ```

=== "MariaDB"

    ```xml
    <dependency>
        <groupId>org.mariadb.jdbc</groupId>
        <artifactId>mariadb-java-client</artifactId>
        <scope>runtime</scope>
    </dependency>
    ```

=== "SQL Server"

    ```xml
    <dependency>
        <groupId>com.microsoft.sqlserver</groupId>
        <artifactId>mssql-jdbc</artifactId>
        <scope>runtime</scope>
    </dependency>
    ```

The development applications include H2 and PostgreSQL.

## Schema

The library ships no migrations. `essencium-backend-development` creates the schema with `spring.jpa.hibernate.ddl-auto: update` (profile `h2`) and uses Flyway with `ddl-auto: validate` for PostgreSQL (profile `postgres`, migrations in `essencium-backend-development/src/main/resources/migrations`). `essencium-backend-development-uuid` has no migrations; its `postgres` profile keeps `ddl-auto: update` and Flyway disabled. With Spring Boot 4, Flyway needs `org.springframework.boot:spring-boot-flyway`, `org.flywaydb:flyway-core` and, for PostgreSQL, `org.flywaydb:flyway-database-postgresql`.

Table names follow `essencium.jpa.*` (by default upper case with prefix `FW_`), see [Variables](variables.md).

To use a PostgreSQL schema other than `public`, add `currentSchema` to the JDBC URL, e.g. `jdbc:postgresql://localhost:5432/database?currentSchema=my_schema`.
