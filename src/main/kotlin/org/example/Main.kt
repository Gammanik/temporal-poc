package org.example

import org.example.worker.WorkerStarter
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

private val logger = LoggerFactory.getLogger("Main")

@SpringBootApplication
class LoanApplication

fun main(args: Array<String>) {
    val command = args.firstOrNull()

    when (command) {
        "worker" -> startWorker()
        else -> {
            logger.info("Starting Spring Boot application with REST API...")
            logger.info("API will be available at http://localhost:8081/api/checkCredit")
            logger.info("To start worker, run: ./gradlew run --args=\"worker\"")
            runApplication<LoanApplication>(*args)
        }
    }
}

private fun startWorker() {
    logger.info("Starting Temporal worker...")
    WorkerStarter.startWorker()
}
