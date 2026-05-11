@file:Suppress("unused")

package com.example.chat.features.auth.di

import com.example.chat.features.auth.repository.AuthRepository
import com.example.chat.features.auth.security.AuthSettings
import com.example.chat.features.auth.security.JwtService
import com.example.chat.features.auth.security.PasswordHasher
import com.example.chat.features.auth.security.RedisTokenService
import com.example.chat.features.auth.service.AuthEmailSender
import com.example.chat.features.auth.service.AuthService
import com.example.chat.features.auth.service.ConsoleAuthEmailSender
import io.ktor.server.application.Application
import org.koin.dsl.module

@Suppress("unused")
fun authModule(application: Application) = module {
    single { AuthSettings.from(application.environment.config) }
    single { PasswordHasher(get<AuthSettings>().passwordHashCost) }
    single { JwtService(get()) }
    single { RedisTokenService(get()) }
    single { AuthRepository() }
    single<AuthEmailSender> { ConsoleAuthEmailSender() }
    single { AuthService(get(), get(), get(), get(), get(), get()) }
}
