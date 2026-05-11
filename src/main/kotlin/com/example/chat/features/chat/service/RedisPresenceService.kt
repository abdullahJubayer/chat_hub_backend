package com.example.chat.features.chat.service

import com.example.chat.common.config.RedisFactory
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import redis.clients.jedis.JedisPubSub
import java.util.UUID

class RedisPresenceService(
    private val onMessageReceived: suspend (String) -> Unit
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val pubSubChannel = "chat_pubsub"

    init {
        scope.launch {
            try {
                RedisFactory.pool.resource.use { jedis ->
                    jedis.subscribe(object : JedisPubSub() {
                        override fun onMessage(channel: String, message: String) {
                            if (channel == pubSubChannel) {
                                scope.launch {
                                    onMessageReceived(message)
                                }
                            }
                        }
                    }, pubSubChannel)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setUserOnline(userId: UUID) {
        RedisFactory.pool.resource.use { jedis ->
            jedis.set("user:online:$userId", "true")
        }
    }

    fun setUserOffline(userId: UUID) {
        RedisFactory.pool.resource.use { jedis ->
            jedis.del("user:online:$userId")
        }
    }

    fun isUserOnline(userId: UUID): Boolean {
        return RedisFactory.pool.resource.use { jedis ->
            jedis.exists("user:online:$userId")
        }
    }

    fun publishEvent(eventJson: String) {
        RedisFactory.pool.resource.use { jedis ->
            jedis.publish(pubSubChannel, eventJson)
        }
    }
}
