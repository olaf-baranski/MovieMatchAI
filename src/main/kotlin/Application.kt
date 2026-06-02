package com.olaf

import io.ktor.server.application.Application

fun Application.rootModule() {
    configureHtmlDsl()
    configureStatusPages()
    configureSerialization()
    configureRouting()
}
