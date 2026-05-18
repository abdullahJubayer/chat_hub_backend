package com.example.chat.features.chat.service

import com.example.chat.common.config.RedisFactory
import kotlinx.coroutines.*
import redis.clients.jedis.JedisPubSub
import java.time.Instant
import java.util.UUID

class RedisPresenceService(
    private val onMessageReceived: suspend (String) -> Unit
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val pubSubChannel = "chat_pubsub"

    private fun onlineKey(userId: UUID): String = "user:online:$userId"
    private fun lastSeenKey(userId: UUID): String = "user:last_seen:$userId"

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
            jedis.set(onlineKey(userId), "true")
        }
    }

    fun setUserOffline(userId: UUID) {
        RedisFactory.pool.resource.use { jedis ->
            jedis.del(onlineKey(userId))
            jedis.set(lastSeenKey(userId), Instant.now().toString())
        }
    }

    fun isUserOnline(userId: UUID): Boolean {
        return RedisFactory.pool.resource.use { jedis ->
            jedis.exists(onlineKey(userId))
        }
    }

    fun getUserLastSeenAt(userId: UUID): String? {
        return RedisFactory.pool.resource.use { jedis ->
            jedis.get(lastSeenKey(userId))
        }
    }

    fun publishEvent(eventJson: String) {
        RedisFactory.pool.resource.use { jedis ->
            jedis.publish(pubSubChannel, eventJson)
        }
    }
}
