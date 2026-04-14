package org.example.worker

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import io.temporal.client.WorkflowClient
import io.temporal.client.WorkflowClientOptions
import io.temporal.common.converter.DefaultDataConverter
import io.temporal.common.converter.JacksonJsonPayloadConverter
import io.temporal.serviceclient.WorkflowServiceStubs
import io.temporal.worker.Worker
import io.temporal.worker.WorkerFactory
import org.example.activity.CreditCheckActivityImpl
import org.example.activity.DecisionActivityImpl
import org.example.activity.FraudCheckActivityImpl
import org.example.workflow.LoanApplicationWorkflow
import org.example.workflow.LoanApplicationWorkflowImpl
import org.slf4j.LoggerFactory

object WorkerStarter {

    private val logger = LoggerFactory.getLogger(WorkerStarter::class.java)

    fun startWorker() {
        logger.info("Starting Temporal worker...")

        // Create connection to Temporal server
        val service = WorkflowServiceStubs.newLocalServiceStubs()

        // Configure Jackson ObjectMapper for Kotlin
        val objectMapper = ObjectMapper()
            .registerKotlinModule()
            .registerModule(JavaTimeModule())
            .configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)

        // Create custom data converter
        val dataConverter = DefaultDataConverter.newDefaultInstance()
            .withPayloadConverterOverrides(JacksonJsonPayloadConverter(objectMapper))

        // Create client with custom data converter
        val client = WorkflowClient.newInstance(
            service,
            WorkflowClientOptions.newBuilder()
                .setDataConverter(dataConverter)
                .build()
        )

        // Create worker factory
        val factory = WorkerFactory.newInstance(client)

        // Create worker for the loan application task queue
        val worker: Worker = factory.newWorker(LoanApplicationWorkflow.TASK_QUEUE)

        // Register workflow implementation
        worker.registerWorkflowImplementationTypes(LoanApplicationWorkflowImpl::class.java)

        // Register activity implementations
        worker.registerActivitiesImplementations(
            CreditCheckActivityImpl(),
            DecisionActivityImpl(),
            FraudCheckActivityImpl()
        )

        // Start the worker
        factory.start()

        logger.info("Worker started successfully on task queue: {}", LoanApplicationWorkflow.TASK_QUEUE)
        logger.info("Press Ctrl+C to stop the worker")

        // Keep the worker running
        Thread.currentThread().join()
    }
}
