package com.github.shinnosuke0522.demo.demo.gracefulshutdown

import jakarta.annotation.PreDestroy
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.ApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.ReactorResourceFactory
import org.springframework.http.client.reactive.ReactorClientHttpConnector
import org.springframework.web.reactive.function.client.WebClient
import reactor.netty.http.client.HttpClient

@SpringBootApplication
class DemoGracefulShutdownApplication

@Configuration
class WebClientConfig {
    private val rootUrl = "https://httpbin.org/"

    /**
     * Springで管理されるグローバルリソースを使用せず、
     * 独立したConnectionProviderとLoopResourcesを提供するReactorResourceFactoryを作成
     */
    @Bean
    fun reactorResourceFactory() = ReactorResourceFactory().apply {
        this.isUseGlobalResources = false
    }


    /**
     * 独立したResourceProvider（ConnectionProvider）を使用してWebClientを構成。
     * ReactorResourceFactoryのリソース解放を適切に管理することで、
     * Spring Graceful Shutdownの影響を最小限に抑える。
     */
    @Bean
    fun webClient(webClientBuilder: WebClient.Builder, reactorResourceFactory: ReactorResourceFactory): WebClient {
        return webClientBuilder
            .baseUrl(rootUrl)
            .clientConnector(
                ReactorClientHttpConnector(
                    HttpClient.create(
                        reactorResourceFactory.connectionProvider
                    )
                )
            )
            .build()
    }

    /**
     * Springのライフサイクル外で管理されるResource（ConnectionProvider）を解放。
     * 解放する前に未完了のリクエストがある場合、それらを処理する必要がある。
     */
    @PreDestroy
    fun shutdown() {
        reactorResourceFactory().connectionProvider.disposeLater().block()
    }

    @Bean
    fun webClientExecutor(webClient: WebClient): WebClientAsyncTaskExecutor {
        return WebClientAsyncTaskExecutor(webClient)
    }
}

fun main(args: Array<String>) {
    val context: ApplicationContext = runApplication<DemoGracefulShutdownApplication>(*args)

    val runner = context.getBean("webClientExecutor") as WebClientAsyncTaskExecutor
    runner.run()
    runner.close()

    // SIGTERMを自身に送信し、graceful shutdownを実行
    val cmd = listOf("kill", "-15", ProcessHandle.current().pid().toString())
    ProcessBuilder(cmd).start()
}
