package com.codescene.jetbrains.platform.settings

import com.codescene.jetbrains.core.util.isAuthTokenConfigured
import com.intellij.credentialStore.CredentialAttributes
import com.intellij.credentialStore.Credentials
import com.intellij.credentialStore.generateServiceName
import com.intellij.ide.passwordSafe.PasswordSafe

object AuthTokenStore {
    // "ace-auth-token" and the "ace" user name are stored PasswordSafe keys from the former ACE feature,
    // kept as-is for compatibility with existing installs (renaming them would sign users out).
    private val credentialAttributes =
        CredentialAttributes(generateServiceName("com.codescene.vanilla", "ace-auth-token"))

    fun getToken(): String = PasswordSafe.instance.getPassword(credentialAttributes).orEmpty()

    fun setToken(token: String) {
        if (token.isBlank()) {
            PasswordSafe.instance.set(credentialAttributes, null)
        } else {
            PasswordSafe.instance.set(credentialAttributes, Credentials("ace", token))
        }
    }

    fun hasToken(): Boolean = isAuthTokenConfigured(getToken())
}
