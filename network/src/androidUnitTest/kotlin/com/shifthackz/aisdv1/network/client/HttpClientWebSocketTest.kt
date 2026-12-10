package com.shifthackz.aisdv1.network.client

import io.ktor.client.plugins.websocket.webSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.Base64
import kotlin.time.Duration.Companion.milliseconds

/**
 * Guards the production Android client against WebSocket settings unsupported by OkHttp.
 *
 * @author Dmitriy Moroz
 */
class HttpClientWebSocketTest {
    @Test
    fun `given production Android client, WebSocket upgrade succeeds, expected session opens without frame size exception`() =
        runBlocking {
            // Given
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
                server.soTimeout = 5_000
                val handshake = async(Dispatchers.IO) {
                    server.accept().use { socket ->
                        socket.soTimeout = 5_000
                        val reader = socket.getInputStream().bufferedReader()
                        val headers = generateSequence { reader.readLine() }
                            .takeWhile { it.isNotEmpty() }.toList()
                        val key = headers.first {
                            it.startsWith("Sec-WebSocket-Key:", ignoreCase = true)
                        }.substringAfter(':').trim()
                        val accept = Base64.getEncoder().encodeToString(
                            MessageDigest.getInstance("SHA-1").digest(
                                (key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()
                            )
                        )
                        socket.getOutputStream().apply {
                            write(
                                ("HTTP/1.1 101 Switching Protocols\r\n" +
                                        "Upgrade: websocket\r\n" +
                                        "Connection: Upgrade\r\n" +
                                        "Sec-WebSocket-Accept: $accept\r\n\r\n").toByteArray()
                            )
                            write(byteArrayOf(0x88.toByte(), 0))
                            flush()
                        }
                        socket.getInputStream().read()
                    }
                }
                createConfiguredHttpClient().use { client ->
                    var hasOpenedSession = false

                    // When
                    withTimeout(5_000.milliseconds) {
                        client.webSocket("ws://127.0.0.1:${server.localPort}/") {
                            hasOpenedSession = true
                        }
                        handshake.await()
                    }

                    // Then
                    assertTrue(hasOpenedSession)
                }
            }
        }
}
