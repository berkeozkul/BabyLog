package com.berkeozkul.babylog.security

/** Cihaz kimlik doğrulaması: yüz / parmak izi, yoksa cihaz şifresi. */
expect object Biometric {
    /** Cihazda bir kilit (biyometri veya şifre) tanımlı mı? */
    fun available(): Boolean
    /** Doğrulama ister; başarılıysa true. */
    suspend fun authenticate(reason: String): Boolean
}
