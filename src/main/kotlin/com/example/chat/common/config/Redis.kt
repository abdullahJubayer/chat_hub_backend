package com.example.chat.common.config

import redis.clients.jedis.JedisPool
import redis.clients.jedis.JedisPoolConfig

object RedisFactory {
    lateinit var pool: JedisPool

    fun init() {
        val host = System.getenv("REDIS_HOST") ?: "localhost"
        val port = System.getenv("REDIS_PORT")?.toIntOrNull() ?: 6379
        val poolConfig = JedisPoolConfig().apply {
            maxTotal = 128
            maxIdle = 16
            minIdle = 16
            testOnBorrow = true
            testOnReturn = false
            testWhileIdle = true
        }
        pool = JedisPool(poolConfig, host, port,2000)
    }

    fun close() {
        try {
            if (::pool.isInitialized) {
                pool.close()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
