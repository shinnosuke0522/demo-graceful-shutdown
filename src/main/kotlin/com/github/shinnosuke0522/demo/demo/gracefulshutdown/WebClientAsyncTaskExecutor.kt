package com.github.shinnosuke0522.demo.demo.gracefulshutdown

import org.springframework.web.reactive.function.client.WebClient
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class WebClientAsyncTaskExecutor(
    private val webClient: WebClient
) : Runnable, AutoCloseable {
    private var exit = false
    private val executor = Executors.newSingleThreadExecutor()

    override fun run() {
        println("Trigger GET request before shutdown (comparison) ...")
        webClient.get()
            .uri("/get")
            .retrieve()
            .bodyToMono(String::class.java)
            .doOnSuccess { response ->
                println("Response received: $response")
            }
            .doOnError { error ->
                println("Error: $error")
            }
            .block()

        println("Waiting to start graceful shutdown ...")
        executor.submit {
            while (!exit) {
                TimeUnit.SECONDS.sleep(1)
            }

            println("Graceful shutdown started ...")
            webClient.get()
                .uri("/get")
                .retrieve()
                .bodyToMono(String::class.java)
                .doOnSuccess { response ->
                    println("Response received during shutdown: $response")
                }
                .doOnError { error ->
                    println("Error during shutdown: $error")
                }
                .block()
        }
    }

    override fun close() {
        exit = true
    }

}