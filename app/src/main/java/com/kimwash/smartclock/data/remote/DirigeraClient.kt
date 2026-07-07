package com.kimwash.smartclock.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import android.util.Base64

/**
 * IKEA DIRIGERA 허브 로컬 REST 클라이언트.
 *
 * 허브는 8443 포트에서 자체서명 인증서로 HTTPS 를 제공하므로 LAN 한정 trust-all 을 사용한다.
 * 페어링: PKCE authorize → (사용자가 허브 액션버튼 누름) → token 발급. 토큰은 만료되지 않는다.
 */
class DirigeraClient {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client: OkHttpClient = buildTrustAllClient()

    // 페어링 진행 상태 (authorize ~ token 사이)
    private var pendingCode: String? = null
    private var pendingVerifier: String? = null

    private fun base(ip: String) = "https://$ip:8443/v1"

    /** 1단계: authorize 요청 → code 수신. 이후 사용자가 허브 액션버튼을 눌러야 한다. */
    suspend fun startPairing(ip: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val verifier = randomCodeVerifier()
            val challenge = codeChallenge(verifier)
            val url = base(ip) +
                "/oauth/authorize?audience=homesmart.local&response_type=code" +
                "&code_challenge=$challenge&code_challenge_method=S256"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("authorize 실패 (${resp.code})")
                val code = json.decodeFromString<AuthorizeResponse>(body).code
                require(code.isNotBlank()) { "code 없음" }
                pendingCode = code
                pendingVerifier = verifier
            }
        }
    }

    /** 2단계: token 발급 (허브 액션버튼을 누른 뒤 호출). @return access token */
    suspend fun completePairing(ip: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val code = pendingCode ?: error("페어링을 먼저 시작하세요")
            val verifier = pendingVerifier ?: error("페어링을 먼저 시작하세요")
            val form = "code=$code&name=SmartClock&grant_type=authorization_code&code_verifier=$verifier"
            val req = Request.Builder()
                .url(base(ip) + "/oauth/token")
                .post(form.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("token 실패 (${resp.code}) — 액션버튼을 누른 뒤 다시 시도하세요")
                }
                val token = json.decodeFromString<TokenResponse>(body).accessToken
                require(token.isNotBlank()) { "token 없음" }
                pendingCode = null
                pendingVerifier = null
                token
            }
        }
    }

    suspend fun devices(ip: String, token: String): Result<List<DirigeraDevice>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(base(ip) + "/devices")
                    .header("Authorization", "Bearer $token")
                    .get().build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("기기 조회 실패 (${resp.code})")
                    json.decodeFromString<List<DirigeraDevice>>(body)
                }
            }
        }

    suspend fun setOn(ip: String, token: String, id: String, on: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = """[{"attributes":{"isOn":$on}}]"""
                val req = Request.Builder()
                    .url(base(ip) + "/devices/$id")
                    .header("Authorization", "Bearer $token")
                    .patch(payload.toRequestBody("application/json".toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("제어 실패 (${resp.code})")
                }
            }
        }

    // --- PKCE helpers ---

    private fun randomCodeVerifier(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun codeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun buildTrustAllClient(): OkHttpClient {
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        }
        val ssl = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(trustAll), SecureRandom())
        }
        return OkHttpClient.Builder()
            .sslSocketFactory(ssl.socketFactory, trustAll)
            .hostnameVerifier(HostnameVerifier { _, _ -> true })
            .build()
    }
}

@Serializable
private data class AuthorizeResponse(val code: String = "")

@Serializable
private data class TokenResponse(
    val access_token: String = "",
) {
    val accessToken: String get() = access_token
}

@Serializable
data class DirigeraDevice(
    val id: String = "",
    val type: String = "",
    val deviceType: String = "",
    val attributes: DirigeraAttributes = DirigeraAttributes(),
)

@Serializable
data class DirigeraAttributes(
    val customName: String = "",
    val isOn: Boolean? = null,
    val isReachable: Boolean = true,
    val lightLevel: Int? = null,
)
