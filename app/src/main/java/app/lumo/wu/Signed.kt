package app.lumo.wu

import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/**
 * Is [pkg] signed by the key whose certificate has this SHA-256 (as keytool
 * shows it, « AB:CD:… »)? Each of our apps has its own key: they know each
 * other by these public fingerprints, not by sharing one key.
 */
object Signed {
    /** WuOS's certificate (public). */
    const val WUOS = "4B:3A:C6:FB:13:32:26:83:B6:B4:22:8A:C6:60:55:5B:3A:49:85:6F:0F:F7:A8:91:93:25:E0:79:8C:CC:A2:0F"
    /** Wu Store's certificate (public). */
    const val WUSTORE = "C0:FB:74:F0:94:B5:BF:35:6C:F6:6A:15:6E:05:44:3A:F0:27:BD:9E:CC:B6:27:E3:8B:D6:C3:9F:81:EE:A0:E4"

    fun bytes(fingerprint: String): ByteArray = fingerprint.split(':').map { it.toInt(16).toByte() }.toByteArray()

    fun by(pm: PackageManager, pkg: String, fingerprint: String): Boolean = runCatching {
        val want = bytes(fingerprint)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.hasSigningCertificate(pkg, want, PackageManager.CERT_INPUT_SHA256)
        } else {
            @Suppress("DEPRECATION")
            val signatures = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures.orEmpty()
            signatures.isNotEmpty() && signatures.all { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).contentEquals(want) }
        }
    }.getOrDefault(false)
}
