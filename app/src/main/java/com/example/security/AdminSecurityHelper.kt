package com.example.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.util.Base64
import androidx.annotation.RequiresApi
import com.example.model.AdminSecurityConfig
import com.example.model.FOUNDER_EMAIL
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

object AdminSecurityHelper {
    const val HASH_ALG_PBKDF2 = "PBKDF2_SHA256"
    const val HASH_ALG_LEGACY_SHA256 = "SHA256"
    const val MAX_FAILED_ATTEMPTS = 5
    const val LOCKOUT_DURATION_MS = 15 * 60 * 1000L
    const val VAULT_FRESH_WINDOW_MS = 5 * 60 * 1000L

    private const val PBKDF2_ITERATIONS = 25_000
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val PREFS_NAME = "trivokart_founder_device_trust"
    private const val KEY_TRUSTED_PREFIX = "trusted_uid_"

    fun isTrustedFounderDevice(context: Context, userId: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("$KEY_TRUSTED_PREFIX$userId", true)
    }

    fun setTrustedFounderDevice(context: Context, userId: String, trusted: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean("$KEY_TRUSTED_PREFIX$userId", trusted).apply()
    }

    fun generateSaltHex(numBytes: Int = 16): String {
        val bytes = ByteArray(numBytes)
        SecureRandom().nextBytes(bytes)
        return bytes.toHexString()
    }

    fun validateStrongPassword(password: String): String? {
        if (password.length < 8) {
            return "Master Password must be at least 8 characters."
        }
        val hasLetter = password.any { it.isLetter() }
        val hasDigitOrSymbol = password.any { it.isDigit() || !it.isLetterOrDigit() }
        if (!hasLetter || !hasDigitOrSymbol) {
            return "Include both letters and numbers/symbols for strong CEO Vault protection."
        }
        return null
    }

    fun hashPasswordPbkdf2(saltHex: String, normalizedEmail: String, rawPassword: String): String {
        val passwordBytes = "$normalizedEmail:$rawPassword".toByteArray(Charsets.UTF_8)
        val saltBytes = ("trivokart-vault:$saltHex").toByteArray(Charsets.UTF_8)
        val derived = pbkdf2HmacSha256(
            password = passwordBytes,
            salt = saltBytes,
            iterations = PBKDF2_ITERATIONS,
            dkLen = 32
        )
        return derived.toHexString()
    }

    fun legacySha256Hex(saltHex: String, normalizedEmail: String, rawPassword: String): String {
        val input = "$saltHex:$normalizedEmail:$rawPassword"
        return MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .toHexString()
    }

    fun verifyPassword(
        enteredEmail: String,
        enteredPassword: String,
        config: AdminSecurityConfig
    ): Boolean {
        val normalizedEmail = enteredEmail.trim().lowercase()
        if (normalizedEmail != config.ceoEmail.trim().lowercase()) return false
        val candidateHash = if (config.hashAlgorithm == HASH_ALG_PBKDF2) {
            hashPasswordPbkdf2(config.saltHex, normalizedEmail, enteredPassword)
        } else {
            legacySha256Hex(config.saltHex, normalizedEmail, enteredPassword)
        }
        return MessageDigest.isEqual(
            candidateHash.lowercase().toByteArray(Charsets.UTF_8),
            config.passwordHashHex.lowercase().toByteArray(Charsets.UTF_8)
        )
    }

    fun generateTotpSecretBase32(numBytes: Int = 20): String {
        val randomBytes = ByteArray(numBytes)
        SecureRandom().nextBytes(randomBytes)
        return base32Encode(randomBytes)
    }

    fun buildTotpUri(
        secretBase32: String,
        accountEmail: String = FOUNDER_EMAIL,
        issuer: String = "Trivokart CEO"
    ): String {
        val cleanSecret = secretBase32.trim().uppercase().replace(" ", "")
        return Uri.Builder()
            .scheme("otpauth")
            .authority("totp")
            .appendPath("$issuer:$accountEmail")
            .appendQueryParameter("secret", cleanSecret)
            .appendQueryParameter("issuer", issuer)
            .appendQueryParameter("algorithm", "SHA1")
            .appendQueryParameter("digits", "6")
            .appendQueryParameter("period", "30")
            .build()
            .toString()
    }

    fun verifyTotpCode(
        secretBase32: String,
        enteredCode: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val cleanCode = enteredCode.filter { it.isDigit() }
        if (cleanCode.length != 6 || secretBase32.isBlank()) return false
        val step = (nowMillis / 1000L) / 30L
        for (offset in -1L..1L) {
            val expected = generateTotpForCounter(secretBase32, step + offset)
            if (expected.isNotEmpty() && MessageDigest.isEqual(
                    cleanCode.toByteArray(Charsets.UTF_8),
                    expected.toByteArray(Charsets.UTF_8)
                )
            ) {
                return true
            }
        }
        return false
    }

    fun generateTotpCode(
        secretBase32: String,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val step = (nowMillis / 1000L) / 30L
        return generateTotpForCounter(secretBase32, step)
    }

    private fun generateTotpForCounter(secretBase32: String, counter: Long): String {
        val keyBytes = base32Decode(secretBase32) ?: return ""
        if (keyBytes.isEmpty()) return ""
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA1"))
        val hash = mac.doFinal(counterBytes)
        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val otp = binary % 10.0.pow(6).toInt()
        return otp.toString().padStart(6, '0')
    }

    fun canUseBiometricOrDeviceLock(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val deviceSecure = keyguard?.isDeviceSecure == true
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                val bm = context.getSystemService(BiometricManager::class.java)
                val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                bm?.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS || deviceSecure
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                val bm = context.getSystemService(BiometricManager::class.java)
                @Suppress("DEPRECATION")
                bm?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS || deviceSecure
            }
            else -> {
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) && deviceSecure
            }
        }
    }

    fun launchFounderBiometricPrompt(
        activity: Activity,
        title: String = "Trivokart CEO Fast Unlock",
        subtitle: String = "Confirm fingerprint or device PIN for $FOUNDER_EMAIL",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("Biometric prompt requires Android 9+. Use 1-Tap Google Re-Auth or Master Password.")
            return
        }
        launchBiometricApi28Plus(activity, title, subtitle, onSuccess, onError)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun launchBiometricApi28Plus(
        activity: Activity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            val builder = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setSubtitle(subtitle)

            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    builder.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true)
                }
                else -> {
                    builder.setNegativeButton("Cancel", activity.mainExecutor) { _, _ ->
                        onError("Fingerprint verification cancelled.")
                    }
                }
            }

            val prompt = builder.build()
            prompt.authenticate(
                CancellationSignal(),
                activity.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onError(errString?.toString() ?: "Biometric verification cancelled.")
                    }

                    override fun onAuthenticationFailed() {
                        // BiometricPrompt handles retry UI natively until max attempts
                    }
                }
            )
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Biometric prompt unavailable on this device.")
        }
    }

    private fun pbkdf2HmacSha256(
        password: ByteArray,
        salt: ByteArray,
        iterations: Int,
        dkLen: Int
    ): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(password, "HmacSHA256"))
        val hLen = mac.macLength
        val blocks = (dkLen + hLen - 1) / hLen
        val out = ByteArray(blocks * hLen)
        var outOffset = 0
        for (blockIdx in 1..blocks) {
            val blockSalt = ByteArray(salt.size + 4)
            System.arraycopy(salt, 0, blockSalt, 0, salt.size)
            blockSalt[salt.size] = (blockIdx ushr 24).toByte()
            blockSalt[salt.size + 1] = (blockIdx ushr 16).toByte()
            blockSalt[salt.size + 2] = (blockIdx ushr 8).toByte()
            blockSalt[salt.size + 3] = blockIdx.toByte()

            var u = mac.doFinal(blockSalt)
            val t = u.copyOf()
            for (i in 2..iterations) {
                u = mac.doFinal(u)
                for (j in t.indices) {
                    t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            System.arraycopy(t, 0, out, outOffset, hLen)
            outOffset += hLen
        }
        return out.copyOf(dkLen)
    }

    private fun base32Encode(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val sb = StringBuilder((data.size * 8 + 4) / 5)
        var buffer = data[0].toInt() and 0xFF
        var next = 1
        var bitsLeft = 8
        while (bitsLeft > 0 || next < data.size) {
            if (bitsLeft < 5) {
                if (next < data.size) {
                    buffer = (buffer shl 8) or (data[next++].toInt() and 0xFF)
                    bitsLeft += 8
                } else {
                    val pad = 5 - bitsLeft
                    buffer = buffer shl pad
                    bitsLeft += pad
                }
            }
            val index = (buffer shr (bitsLeft - 5)) and 0x1F
            bitsLeft -= 5
            sb.append(BASE32_ALPHABET[index])
        }
        return sb.toString()
    }

    private fun base32Decode(input: String): ByteArray? {
        val clean = input.trim().uppercase().replace("=", "").replace(" ", "")
        if (clean.isEmpty()) return null
        val out = ArrayList<Byte>(clean.length * 5 / 8)
        var buffer = 0
        var bitsLeft = 0
        for (ch in clean) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) return null
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
    }

    fun generateFourDigitOtp(): String {
        val code = SecureRandom().nextInt(9000) + 1000
        return code.toString()
    }

    fun hashDeliveryOtp(orderId: String, otp: String): String {
        val cleanOtp = otp.trim()
        val input = "${orderId.trim()}:$cleanOtp"
        return MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .toHexString()
    }

    fun generateSixDigitOtp(): String {
        val code = SecureRandom().nextInt(900_000) + 100_000
        return code.toString()
    }

    fun hashOnboardingOtp(riderEmail: String, otp: String): String {
        val cleanEmail = riderEmail.trim().lowercase()
        val cleanOtp = otp.trim()
        val input = "JOIN:$cleanEmail:$cleanOtp"
        return MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .toHexString()
    }

    fun generateAesKeyHex(): String = generateSaltHex(32)

    fun encryptVaultSecret(keyHex: String, plainSecret: String): Pair<String, String> {
        val keyBytes = hexToBytes(keyHex)
        require(keyBytes.size == 32) { "Invalid vault locker key." }
        val ivBytes = ByteArray(12)
        SecureRandom().nextBytes(ivBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, ivBytes))
        val encrypted = cipher.doFinal(plainSecret.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(encrypted, Base64.NO_WRAP) to ivBytes.toHexString()
    }

    fun decryptVaultSecret(keyHex: String, cipherBase64: String, ivHex: String): String? {
        if (keyHex.length != 64 || ivHex.length != 24 || cipherBase64.isBlank()) return null
        return try {
            val keyBytes = hexToBytes(keyHex)
            val ivBytes = hexToBytes(ivHex)
            val cipherBytes = Base64.decode(cipherBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, ivBytes))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        if (clean.length % 2 != 0) return ByteArray(0)
        return ByteArray(clean.length / 2) { idx ->
            clean.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
    }

    private fun ByteArray.toHexString(): String =
        joinToString("") { "%02x".format(it) }
}
