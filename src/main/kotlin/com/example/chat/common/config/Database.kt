package com.example.chat.common.config

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.sql.Database

object DatabaseFactory {

    private var dataSource: HikariDataSource? = null

    fun init() {

        val config = HikariConfig().apply {

            driverClassName = "org.postgresql.Driver"

            jdbcUrl = System.getenv("JDBC_URL")
                ?: "jdbc:postgresql://localhost:5432/chatdb"

            username = System.getenv("DB_USER") ?: "postgres"

            password = System.getenv("DB_PASSWORD") ?: "groot"

            maximumPoolSize = 20
            minimumIdle = 5

            isAutoCommit = false

            transactionIsolation = "TRANSACTION_READ_COMMITTED"

            connectionTimeout = 5000
            idleTimeout = 600000
            maxLifetime = 1800000

            leakDetectionThreshold = 5000

            poolName = "chat-db-pool"

            addDataSourceProperty("cachePrepStmts", "true")
            addDataSourceProperty("prepStmtCacheSize", "250")
            addDataSourceProperty("prepStmtCacheSqlLimit", "2048")

            validate()
        }

        val ds = HikariDataSource(config)

        dataSource = ds

        Database.connect(ds)
    }

    fun close() {
        dataSource?.close()
        dataSource = null
    }
}
