package com.example.chat.features.auth.service

interface AuthEmailSender {
    suspend fun sendVerificationEmail(email: String, fullName: String, verificationToken: String)
    suspend fun sendPasswordResetEmail(email: String, fullName: String, resetToken: String)
}

class ConsoleAuthEmailSender : AuthEmailSender {
    override suspend fun sendVerificationEmail(email: String, fullName: String, verificationToken: String) {
        println("Sending verification email to $email: $verificationToken")
    }

    override suspend fun sendPasswordResetEmail(email: String, fullName: String, resetToken: String) {
        println("Sending password reset email to $email: $resetToken")
    }
}
