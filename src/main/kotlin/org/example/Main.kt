package org.example

import io.temporal.client.WorkflowClient
import io.temporal.client.WorkflowOptions
import io.temporal.serviceclient.WorkflowServiceStubs
import org.example.model.LoanApplication
import org.example.worker.WorkerStarter
import org.example.workflow.LoanApplicationWorkflow
import org.slf4j.LoggerFactory
import java.math.BigDecimal
import java.util.UUID

private val logger = LoggerFactory.getLogger("Main")

fun main(args: Array<String>) {
    val command = args.firstOrNull() ?: "help"

    when (command) {
        "worker" -> startWorker()
        "start" -> startWorkflow(args.getOrNull(1))
        "demo" -> runDemo()
        else -> printHelp()
    }
}

private fun startWorker() {
    WorkerStarter.startWorker()
}

private fun startWorkflow(applicantName: String?) {
    val service = WorkflowServiceStubs.newLocalServiceStubs()
    val client = WorkflowClient.newInstance(service)

    val applicationId = UUID.randomUUID().toString().take(8)
    val name = applicantName ?: "John Doe"

    val application = LoanApplication(
        applicationId = applicationId,
        applicantName = name,
        amount = BigDecimal("50000"),
        income = BigDecimal("120000")
    )

    logger.info("Starting loan application workflow...")
    logger.info("Application ID: {}", application.applicationId)
    logger.info("Applicant: {}", application.applicantName)
    logger.info("Amount: ${application.amount}")
    logger.info("Income: ${application.income}")

    val workflowOptions = WorkflowOptions.newBuilder()
        .setTaskQueue(LoanApplicationWorkflow.TASK_QUEUE)
        .setWorkflowId("loan-${application.applicationId}")
        .build()

    val workflow = client.newWorkflowStub(LoanApplicationWorkflow::class.java, workflowOptions)

    val result = workflow.processApplication(application)

    logger.info("=== Workflow Result ===")
    logger.info("Application ID: {}", result.applicationId)
    logger.info("Decision: {}", result.decision)
    logger.info("Credit Score: {}", result.creditScore)
    logger.info("Message: {}", result.message)
}

private fun runDemo() {
    val service = WorkflowServiceStubs.newLocalServiceStubs()
    val client = WorkflowClient.newInstance(service)

    // Create multiple applications to demonstrate different outcomes
    val applications = listOf(
        // High income, should get APPROVED (score >= 700)
        LoanApplication(
            applicationId = "demo-${UUID.randomUUID().toString().take(4)}",
            applicantName = "Alice High-Income",
            amount = BigDecimal("50000"),
            income = BigDecimal("300000")  // 6x ratio -> high score
        ),
        // Low income relative to loan, should get REJECTED (score < 500)
        LoanApplication(
            applicationId = "demo-${UUID.randomUUID().toString().take(4)}",
            applicantName = "Bob Low-Income",
            amount = BigDecimal("100000"),
            income = BigDecimal("50000")  // 0.5x ratio -> low score
        ),
        // Medium income, likely MANUAL_REVIEW (500-699)
        LoanApplication(
            applicationId = "demo-${UUID.randomUUID().toString().take(4)}",
            applicantName = "Carol Medium-Income",
            amount = BigDecimal("50000"),
            income = BigDecimal("100000")  // 2x ratio -> medium score
        )
    )

    logger.info("=== Starting Demo: Processing {} applications ===", applications.size)
    println()

    applications.forEach { application ->
        logger.info("Processing application: {} ({})", application.applicationId, application.applicantName)

        val workflowOptions = WorkflowOptions.newBuilder()
            .setTaskQueue(LoanApplicationWorkflow.TASK_QUEUE)
            .setWorkflowId("loan-${application.applicationId}")
            .build()

        val workflow = client.newWorkflowStub(LoanApplicationWorkflow::class.java, workflowOptions)

        try {
            val result = workflow.processApplication(application)
            logger.info("  Decision: {} (Credit Score: {})", result.decision, result.creditScore)
            logger.info("  Message: {}", result.message)
        } catch (e: Exception) {
            logger.error("  Error: {}", e.message)
        }
        println()
    }

    logger.info("=== Demo Complete ===")
}

private fun printHelp() {
    println("""
        Temporal Loan Application POC

        Usage:
          ./gradlew run --args="<command>"

        Commands:
          worker          Start the Temporal worker
          start [name]    Start a single loan application workflow
          demo            Run demo with multiple applications
          help            Show this help message

        Examples:
          ./gradlew run --args="worker"
          ./gradlew run --args="start"
          ./gradlew run --args="start 'Jane Smith'"
          ./gradlew run --args="demo"

        Prerequisites:
          1. Start Temporal server:
             docker-compose up -d

          2. Start worker (in one terminal):
             ./gradlew run --args="worker"

          3. Start workflow (in another terminal):
             ./gradlew run --args="start"

        Temporal UI:
          http://localhost:8080
    """.trimIndent())
}
