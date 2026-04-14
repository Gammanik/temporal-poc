package org.example.controller

import io.temporal.client.WorkflowClient
import io.temporal.client.WorkflowOptions
import org.example.model.LoanApplication
import org.example.model.LoanResult
import org.example.workflow.LoanApplicationWorkflow
import org.slf4j.LoggerFactory
import org.springframework.web.bind.annotation.*
import java.math.BigDecimal
import java.util.UUID

data class CheckCreditRequest(
    val applicantName: String,
    val amount: BigDecimal,
    val income: BigDecimal
)

@RestController
@RequestMapping("/api")
class LoanController(
    private val workflowClient: WorkflowClient
) {
    private val logger = LoggerFactory.getLogger(LoanController::class.java)

    @PostMapping("/checkCredit")
    fun checkCredit(@RequestBody request: CheckCreditRequest): LoanResult {
        val applicationId = UUID.randomUUID().toString().take(8)

        val application = LoanApplication(
            applicationId = applicationId,
            applicantName = request.applicantName,
            amount = request.amount,
            income = request.income
        )

        logger.info("Processing loan application via REST API: {}", application.applicationId)

        val workflowOptions = WorkflowOptions.newBuilder()
            .setTaskQueue(LoanApplicationWorkflow.TASK_QUEUE)
            .setWorkflowId("loan-${application.applicationId}")
            .build()

        val workflow = workflowClient.newWorkflowStub(
            LoanApplicationWorkflow::class.java,
            workflowOptions
        )

        val result = workflow.processApplication(application)

        logger.info("Loan application {} completed with decision: {}", applicationId, result.decision)

        return result
    }
}
