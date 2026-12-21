package ai

import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject

import com.kms.katalon.core.annotation.Keyword
import com.kms.katalon.core.util.KeywordUtil
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import groovy.json.JsonOutput
import groovy.json.JsonSlurper

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

import utils.AccountApi

/**
 * Katalon as an AI client of the AI connector (PFS-5678, OAuth 2.1 with PKCE): registers a client, lets the account
 * signed in in the browser allow it on the consent page and redeems the code. Afterwards the account has a connected
 * AI, like after adding the connector in Claude or ChatGPT.
 */
public class McpClient {

    /** A loopback redirect (RFC 8252): the server accepts it on any port, the callback runs on a free one. */
    static final String REDIRECT_URI = 'http://127.0.0.1/callback'

    private static final int TIMEOUT_SECONDS = 30

    private static final SecureRandom RANDOM = new SecureRandom()

    /** One registration per client name and run: /oauth2/register allows 10 per hour and IP (mcp.oauth.dcr.rate.per.hour). */
    private static final Map<String, String> CLIENT_IDS = [:]

    @Keyword
    static String registerClient(String clientName) {
        String clientId = CLIENT_IDS[clientName]
        if (clientId) {
            return clientId
        }
        String body = JsonOutput.toJson([client_name: clientName, redirect_uris: [REDIRECT_URI],
            token_endpoint_auth_method: 'none'])
        clientId = post('/oauth2/register', 'application/json', body, 201).client_id
        CLIENT_IDS[clientName] = clientId
        KeywordUtil.logInfo(clientName + ': OAuth client registered as ' + clientId)
        return clientId
    }

    /**
     * Connects the AI client to the account signed in in the browser: consent page, "Allow", code for tokens.
     *
     * @return the access token for /mcp.
     */
    @Keyword
    static String connectSignedInAccount(String clientName) {
        String clientId = registerClient(clientName)
        String verifier = randomUrlSafe(48)
        String challenge = base64Url(MessageDigest.getInstance('SHA-256').digest(verifier.getBytes(StandardCharsets.US_ASCII)))
        String state = randomUrlSafe(16)

        ServerSocket callback = new ServerSocket(0, 5, InetAddress.getByName('127.0.0.1'))
        try {
            String redirectUri = 'http://127.0.0.1:' + callback.getLocalPort() + '/callback'
            CompletableFuture<String> received = receiveCallback(callback)

            WebUI.navigateToUrl(AccountApi.getServerUrl() + '/oauth2/authorize?response_type=code' +
                '&client_id=' + enc(clientId) + '&redirect_uri=' + enc(redirectUri) + '&scope=mcp' +
                '&code_challenge=' + challenge + '&code_challenge_method=S256' + '&state=' + state)
            WebUI.waitForElementClickable(findTestObject('AI/Page_Consent/button_allow'), 15)
            WebUI.click(findTestObject('AI/Page_Consent/button_allow'))

            Map<String, String> params = parseQuery(awaitCallback(received, redirectUri))
            if (params.error) {
                KeywordUtil.markFailedAndStop(clientName + ': consent answered ' + params.error)
            }
            if (params.state != state || !params.code) {
                KeywordUtil.markFailedAndStop(clientName + ': callback without the expected state and code: ' + params)
            }

            String form = [grant_type: 'authorization_code', code: params.code, redirect_uri: redirectUri,
                client_id: clientId, code_verifier: verifier].collect { k, v -> k + '=' + enc(v) }.join('&')
            String accessToken = post('/oauth2/token', 'application/x-www-form-urlencoded; charset=UTF-8', form, 200)
                .access_token
            if (!accessToken) {
                KeywordUtil.markFailedAndStop(clientName + ': token answer without access_token')
            }
            KeywordUtil.logInfo(clientName + ': connected to the account signed in in the browser')
            return accessToken
        } finally {
            callback.close()
        }
    }

    /** The query of the first GET /callback; other connections of the browser (preconnects, favicon) are closed. */
    private static CompletableFuture<String> receiveCallback(ServerSocket server) {
        server.setSoTimeout(TIMEOUT_SECONDS * 1000)
        return CompletableFuture.supplyAsync({
            String query = null
            while (query == null) {
                Socket socket = server.accept()
                try {
                    query = answerCallback(socket)
                } finally {
                    socket.close()
                }
            }
            return query
        } as java.util.function.Supplier<String>)
    }

    /** @return the query of a GET /callback, else null. */
    private static String answerCallback(Socket socket) {
        socket.setSoTimeout(5000)
        String requestLine
        try {
            requestLine = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII))
                .readLine()
        } catch (SocketTimeoutException ignored) {
            return null
        }
        if (!requestLine?.startsWith('GET /callback?')) {
            return null
        }
        byte[] page = '<html><body>Katalon AI client: connected.</body></html>'.getBytes(StandardCharsets.UTF_8)
        OutputStream out = socket.getOutputStream()
        out.write(('HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ' + page.length +
            '\r\nConnection: close\r\n\r\n').getBytes(StandardCharsets.US_ASCII))
        out.write(page)
        out.flush()
        return requestLine.substring('GET /callback?'.length(), requestLine.lastIndexOf(' '))
    }

    /** Falls back to the address of the browser if the callback did not arrive (e.g. a proxy in between). */
    private static String awaitCallback(CompletableFuture<String> received, String redirectUri) {
        try {
            return received.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        } catch (TimeoutException | ExecutionException e) {
            String url = WebUI.getUrl()
            if (url.startsWith(redirectUri + '?')) {
                return url.substring(redirectUri.length() + 1)
            }
            KeywordUtil.markFailedAndStop('No OAuth callback within ' + TIMEOUT_SECONDS + ' s, browser is at ' + url)
            return null
        }
    }

    private static Map post(String path, String contentType, String body, int expectedCode) {
        byte[] data = body.getBytes(StandardCharsets.UTF_8)
        HttpURLConnection conn = (HttpURLConnection) new URL(AccountApi.getServerUrl() + path).openConnection()
        conn.setRequestMethod('POST')
        conn.setDoOutput(true)
        conn.setRequestProperty('Content-Type', contentType)
        conn.setRequestProperty('Accept', 'application/json')
        conn.setFixedLengthStreamingMode(data.length)
        conn.getOutputStream().withCloseable { it.write(data) }

        int code = conn.getResponseCode()
        String response = (code < 400 ? conn.getInputStream() : conn.getErrorStream())?.getText('UTF-8')
        conn.disconnect()
        if (code != expectedCode) {
            KeywordUtil.markFailedAndStop('POST ' + path + ' -> HTTP ' + code + ': ' + response)
        }
        return (Map) new JsonSlurper().parseText(response)
    }

    private static Map<String, String> parseQuery(String query) {
        return query.split('&').findAll { it.contains('=') }.collectEntries {
            int eq = it.indexOf('=')
            [(URLDecoder.decode(it.substring(0, eq), 'UTF-8')): URLDecoder.decode(it.substring(eq + 1), 'UTF-8')]
        }
    }

    private static String randomUrlSafe(int bytes) {
        byte[] random = new byte[bytes]
        RANDOM.nextBytes(random)
        return base64Url(random)
    }

    private static String base64Url(byte[] data) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data)
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, 'UTF-8')
    }
}
