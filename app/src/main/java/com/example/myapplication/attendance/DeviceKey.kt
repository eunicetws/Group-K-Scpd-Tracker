/*
 * The key this phone signs attendance with. It is made inside the Android Keystore, can not be copied off the phone,
 * and can only be used after a fingerprint.
 */
package com.example.myapplication.attendance

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * One signing key for each user of this phone.
 */
object DeviceKey {

    private const val STORE = "AndroidKeyStore"

    private fun alias(uid: String) = "scpd_attendance_$uid"

    private fun store(): KeyStore = KeyStore.getInstance(STORE).apply { load(null) }

    /**
     * Makes the user's key if there is none. A fingerprint has to be set up on the phone first.
     *
     * @param uid Id of the user.
     * @throws Exception If no fingerprint is set up or the Keystore can not make the key.
     */
    fun createIfMissing(uid: String) {
        if (store().containsAlias(alias(uid))) {
            return
        }
        try {
            create(uid, attest = true)
        } catch (_: Exception) {
            // Some phones can not give a certificate for the key, the server flags their scans
            create(uid, attest = false)
        }
    }

    private fun create(uid: String, attest: Boolean) {
        val builder = KeyGenParameterSpec.Builder(alias(uid), KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setUserAuthenticationRequired(true)
            // A new fingerprint on the phone destroys the key, so the phone has to be registered again
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        if (attest) {
            builder.setAttestationChallenge(uid.toByteArray())
        }
        val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, STORE)
        generator.initialize(builder.build())
        generator.generateKeyPair()
    }

    /**
     * Gets the public half of the key, which the server keeps.
     *
     * @param uid Id of the user.
     * @return Base64 text, or null if there is no key.
     */
    fun publicKey(uid: String): String? {
        val certificate = store().getCertificate(alias(uid)) ?: return null
        return Base64.encodeToString(certificate.publicKey.encoded, Base64.NO_WRAP)
    }

    /**
     * Gets the certificates that describe where the key lives.
     *
     * @param uid Id of the user.
     * @return Each certificate as Base64 text.
     */
    fun certificates(uid: String): List<String> {
        val chain = store().getCertificateChain(alias(uid)) ?: return emptyList()
        return chain.map { Base64.encodeToString(it.encoded, Base64.NO_WRAP) }
    }

    /**
     * Gets a signature ready for the fingerprint prompt to unlock.
     *
     * @param uid Id of the user.
     * @return The signature, or null if there is no key or a new fingerprint destroyed it (it is then removed).
     */
    fun signature(uid: String): Signature? {
        val key = store().getKey(alias(uid), null) as? PrivateKey ?: return null
        return try {
            Signature.getInstance("SHA256withECDSA").apply { initSign(key) }
        } catch (_: KeyPermanentlyInvalidatedException) {
            store().deleteEntry(alias(uid))
            null
        }
    }
}
