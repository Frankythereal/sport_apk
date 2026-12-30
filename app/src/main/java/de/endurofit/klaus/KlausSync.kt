package de.endurofit.klaus

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URL
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.util.Base64
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Verbindung zu Klaus auf dem Mac im Heimnetz: einmal mit einem Code koppeln, danach geht der Stand der App von selbst hinüber.
 *
 * Alles ist mit einem Schlüssel verschlüsselt, den nur diese App und Klaus kennen. In einem fremden WLAN kann unter
 * derselben Adresse ein fremdes Gerät stehen – es könnte nichts lesen. Es werden nur Adressen im eigenen Netz angesprochen.
 */
object KlausSync {
    private const val WEG = "/api/erw/fitness/app/"
    private const val PORT = 8765
    /** Auch ohne Änderung ab und zu melden, damit Klaus weiß, dass die Verbindung steht. */
    private const val SPAETESTENS = 6 * 3_600_000L

    private lateinit var datei: File
    private var d = JSONObject()
    private val rnd = SecureRandom()

    val gekoppelt = MutableStateFlow(false)
    val zuletzt = MutableStateFlow(0L)
    val laeuft = MutableStateFlow(false)
    val meldung = MutableStateFlow("")
    val adresse: String get() = d.optJSONArray("adressen")?.optString(0) ?: ""

    class Fehler(text: String) : Exception(text)

    @Synchronized
    fun init(ctx: Context) {
        if (::datei.isInitialized) return
        // noBackupFilesDir: Der Schlüssel wandert nicht in die Google-Sicherung
        datei = File(ctx.applicationContext.noBackupFilesDir, "klaus.json")
        d = try { JSONObject(datei.readText()) } catch (_: Exception) { JSONObject() }
        zeigen()
    }

    private fun zeigen() { gekoppelt.value = d.has("key"); zuletzt.value = d.optLong("zuletzt") }

    private fun speichern() {
        val neu = File(datei.path + ".tmp")
        neu.writeText(d.toString())
        if (!neu.renameTo(datei)) throw Fehler("Die Kopplung ließ sich nicht speichern.")
        zeigen()
    }

    @Synchronized
    fun trennen() {
        d = JSONObject(); datei.delete(); meldung.value = ""; zeigen()
    }

    // ---------- Koppeln ----------

    @Synchronized
    fun koppeln(adresse: String, code: String, geraet: String = Build.MODEL ?: "Handy") {
        val c = code.uppercase().filter { it.isLetterOrDigit() }
        if (c.length != 8) throw Fehler("Der Code hat acht Zeichen.")
        val ck = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(c.toCharArray(), "EnduroFit-Klaus-1".toByteArray(), 200_000, 256)).encoded
        val paar = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1"), rnd) }.generateKeyPair()
        val eigen = paar.public as ECPublicKey
        val pub = byteArrayOf(4) + fest(eigen.w.affineX.toByteArray()) + fest(eigen.w.affineY.toByteArray())
        val frage = JSONObject().put("pub", b64(pub)).put("siegel", b64(hmac(ck, "app".toByteArray() + pub))).put("geraet", geraet)

        val (status, roh) = senden(ziel(adresse) ?: throw Fehler("Die Adresse finde ich in deinem WLAN nicht."), "koppeln", frage.toString().toByteArray(), "application/json")
        val a = try { JSONObject(String(roh)) } catch (_: Exception) { JSONObject() }
        if (status != 200) throw Fehler(a.optString("detail").ifBlank { "Klaus antwortet nicht richtig ($status)." })
        try {
            val kpub = unb64(a.getString("pub"))
            // Das Siegel kann nur bilden, wer den Code kennt
            if (!MessageDigest.isEqual(unb64(a.getString("siegel")), hmac(ck, "klaus".toByteArray() + pub + kpub))) throw Fehler("Das ist nicht Klaus.")
            if (kpub.size != 65) throw Fehler("Das ist nicht Klaus.")
            val punkt = ECPoint(java.math.BigInteger(1, kpub.copyOfRange(1, 33)), java.math.BigInteger(1, kpub.copyOfRange(33, 65)))
            val fremd = KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(punkt, eigen.params))
            val z = KeyAgreement.getInstance("ECDH").run { init(paar.private); doPhase(fremd, true); generateSecret() }
            val key = hmac(hmac(pub + kpub, z), "endurofit".toByteArray() + 1)
            val kiste = JSONObject(String(auf(key, unb64(a.getString("kiste")))))
            d = JSONObject().put("key", b64(key)).put("adressen", mitErster(kiste.optJSONArray("adressen"), adresse))
        } catch (e: Fehler) {
            throw e
        } catch (e: Exception) {
            throw Fehler("Die Antwort war unvollständig. Hol dir bei Klaus einen neuen Code.")
        }
        speichern()
        meldung.value = ""
    }

    /** Die Adresse, die gerade ging, zuerst; die Namen helfen, wenn der Router dem Mac eine neue gibt. */
    private fun mitErster(neu: JSONArray?, erste: String): JSONArray {
        val alle = listOf(erste) + (0 until (neu?.length() ?: 0)).map { neu!!.getString(it) }
        return JSONArray(alle.distinct())
    }

    // ---------- Senden ----------

    private fun imHeimnetz(ctx: Context): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val c = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) || c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    /** Schickt den Stand, wenn sich etwas geändert hat. Wirft nie; was los ist, steht in [meldung]. */
    fun sync(ctx: Context, sofort: Boolean = false) {
        init(ctx)
        if (!gekoppelt.value) return
        if (!imHeimnetz(ctx)) { if (sofort) meldung.value = "Kein WLAN. Ich schicke es, sobald du zu Hause bist."; return }
        try {
            schicken(KlausData.build(), sofort)
        } catch (e: Fehler) {
            meldung.value = e.message ?: ""
        } catch (e: Exception) {
            Log.w("KlausSync", "Senden", e)
            meldung.value = "Das Senden hat nicht geklappt."
        }
    }

    /** true = angekommen, false = nichts Neues */
    @Synchronized
    fun schicken(inhalt: JSONObject, sofort: Boolean = false): Boolean {
        if (!d.has("key")) return false
        val jetzt = System.currentTimeMillis()
        val spur = b64(MessageDigest.getInstance("SHA-256").digest(inhalt.toString().toByteArray()))
        if (!sofort && spur == d.optString("spur") && jetzt - d.optLong("zuletzt") in 0 until SPAETESTENS) return false
        laeuft.value = true
        try {
            val key = unb64(d.getString("key"))
            val nr = maxOf(jetzt, d.optLong("nr") + 1)
            d.put("nr", nr); speichern()
            val pack = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(inhalt.put("v", 1).put("nr", nr).toString().toByteArray()) } }.toByteArray()
            val paket = zu(key, pack)
            var getrennt = false
            val adressen = d.getJSONArray("adressen")
            for (i in 0 until adressen.length()) {
                val name = adressen.getString(i)
                try {
                    val (status, roh) = senden(ziel(name) ?: continue, "senden", paket, "application/octet-stream")
                    if (status == 403) getrennt = true
                    if (status != 200) continue
                    val a = JSONObject(String(auf(key, roh)))      // nur Klaus kann so antworten
                    if (!a.optBoolean("ok")) continue
                    d.put("spur", spur).put("zuletzt", jetzt).put("adressen", mitErster(a.optJSONArray("adressen"), name))
                    speichern()
                    meldung.value = ""
                    return true
                } catch (e: Fehler) {
                    throw e
                } catch (_: Exception) {
                    continue
                }
            }
            throw Fehler(if (getrennt) "Klaus kennt diese App nicht mehr. Koppel sie bitte neu." else "Klaus ist gerade nicht erreichbar. Ich versuche es später wieder.")
        } finally {
            laeuft.value = false
        }
    }

    // ---------- Netz ----------

    /** Nur Adressen im eigenen Netz: Ein Name, der ins Internet zeigt, wird nicht angesprochen. */
    private fun ziel(adresse: String): String? {
        val s = adresse.trim().removePrefix("http://").trimEnd('/')
        val host = s.substringBefore(':')
        val port = if (':' in s) s.substringAfter(':').toIntOrNull() ?: return null else PORT
        if (host.isBlank()) return null
        val ip = try {
            InetAddress.getAllByName(host).firstOrNull { it is Inet4Address && (it.isSiteLocalAddress || it.isLoopbackAddress) }
        } catch (_: Exception) { null } ?: return null
        return "http://${ip.hostAddress}:$port"
    }

    private fun senden(basis: String, weg: String, b: ByteArray, art: String): Pair<Int, ByteArray> {
        val c = URL(basis + WEG + weg).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = false
            c.connectTimeout = 4000; c.readTimeout = 30_000
            c.setRequestProperty("Content-Type", art)
            c.setFixedLengthStreamingMode(b.size)
            c.outputStream.use { it.write(b) }
            val status = c.responseCode
            return status to ((if (status < 400) c.inputStream else c.errorStream)?.use { it.readBytes() } ?: ByteArray(0))
        } catch (e: java.io.IOException) {
            throw if (weg == "koppeln") Fehler("Unter der Adresse antwortet niemand. Sind Handy und Mac im selben WLAN?") else e
        } finally {
            c.disconnect()
        }
    }

    // ---------- Schlüssel ----------

    private fun b64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)
    private fun unb64(s: String): ByteArray = Base64.getDecoder().decode(s)
    private fun fest(b: ByteArray) = ByteArray(32).also { val n = b.takeLast(32).toByteArray(); n.copyInto(it, 32 - n.size) }
    private fun hmac(k: ByteArray, b: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(k, "HmacSHA256")); doFinal(b) }

    private fun zu(k: ByteArray, b: ByteArray): ByteArray {
        val n = ByteArray(12).also { rnd.nextBytes(it) }
        return n + aes(Cipher.ENCRYPT_MODE, k, n, "app").doFinal(b)
    }

    private fun auf(k: ByteArray, b: ByteArray): ByteArray = aes(Cipher.DECRYPT_MODE, k, b.copyOf(12), "klaus").doFinal(b, 12, b.size - 12)

    private fun aes(modus: Int, k: ByteArray, n: ByteArray, wer: String) = Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(modus, SecretKeySpec(k, "AES"), GCMParameterSpec(128, n)); updateAAD(wer.toByteArray())
    }
}
