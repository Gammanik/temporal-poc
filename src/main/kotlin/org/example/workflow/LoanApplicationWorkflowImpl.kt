package org.example.workflow

import io.temporal.activity.ActivityOptions
import io.temporal.common.RetryOptions
import io.temporal.workflow.Workflow
import org.example.activity.ContractGenerationActivity
import org.example.activity.CreditCheckActivity
import org.example.activity.DecisionActivity
import org.example.model.Decision
import org.example.model.LoanApplication
import org.example.model.LoanResult
import org.example.model.ManualReviewDecision
import java.time.Duration

class LoanApplicationWorkflowImpl : LoanApplicationWorkflow {

    private val logger = Workflow.getLogger(LoanApplicationWorkflowImpl::class.java)

    // Activity stubs with retry policies
    private val creditCheckActivity: CreditCheckActivity = Workflow.newActivityStub(
        CreditCheckActivity::class.java,
        ActivityOptions.newBuilder()
            .setStartToCloseTimeout(Duration.ofSeconds(30))
            .setRetryOptions(
                RetryOptions.newBuilder()
                    .setMaximumAttempts(3)
                    .setInitialInterval(Duration.ofSeconds(1))
                    .setBackoffCoefficient(2.0)
                    .build()
            )
            .build()
    )

    private val decisionActivity: DecisionActivity = Workflow.newActivityStub(
        DecisionActivity::class.java,
        ActivityOptions.newBuilder()
            .setStartToCloseTimeout(Duration.ofSeconds(10))
            .build()
    )

    private val contractGenerationActivity: ContractGenerationActivity = Workflow.newActivityStub(
        ContractGenerationActivity::class.java,
        ActivityOptions.newBuilder()
            .setStartToCloseTimeout(Duration.ofSeconds(30))
            .build()
    )

    override fun processApplication(application: LoanApplication): LoanResult {
        logger.info("Starting loan application workflow for: {}", application.applicationId)

        // Main workflow loop to handle manual review retry
        var creditScore = 0
        var decision: Decision
        var manualReviewAttempts = 0
        val maxManualReviewAttempts = 5 // Prevent infinite loops

        while (manualReviewAttempts < maxManualReviewAttempts) {
            // Step 1: Credit check (with automatic retries on failure)
            logger.info("Running credit check for application: {} (attempt: {})",
                application.applicationId, manualReviewAttempts + 1)
            val creditResult = creditCheckActivity.checkCredit(application)
            creditScore = creditResult.score
            logger.info(
                "Credit check completed for application: {}, score: {}",
                application.applicationId,
                creditScore
            )

            // Step 2: Make decision based on credit score
            logger.info("Making decision for application: {}", application.applicationId)
            decision = decisionActivity.makeDecision(application, creditScore)
            logger.info("Decision for application {}: {}", application.applicationId, decision)

            when (decision) {
                Decision.APPROVED -> {
                    // Generate contract for approved applications
                    logger.info("Generating contract for approved application: {}", application.applicationId)
                    val contractResult = contractGenerationActivity.generateContract(application)

                    return LoanResult(
                        applicationId = application.applicationId,
                        decision = Decision.APPROVED,
                        creditScore = creditScore,
                        message = "Congratulations! Your loan application has been approved. Contract: ${contractResult.contractId}",
                        contractId = contractResult.contractId
                    )
                }

                Decision.REJECTED -> {
                    logger.info("Application rejected: {}", application.applicationId)
                    return LoanResult(
                        applicationId = application.applicationId,
                        decision = Decision.REJECTED,
                        creditScore = creditScore,
                        message = "We're sorry, your loan application has been rejected based on credit assessment."
                    )
                }

                Decision.MANUAL_REVIEW -> {
                    // Wait for manual review signal with 7-day timeout
                    logger.info("Application requires manual review: {}", application.applicationId)
                    manualReviewAttempts++

                    try {
                        // Wait for manual underwriting decision signal with 7-day timeout
                        val reviewDecision = Workflow.await(Duration.ofDays(7)) {
                            // This will be signaled from external system
                            false // Placeholder - will be replaced by actual signal handling
                        }

                        // If signal received, loop back to credit check
                        logger.info(
                            "Manual review completed for application: {}, looping back to credit check",
                            application.applicationId
                        )
                        continue

                    } catch (e: Exception) {
                        // Timeout occurred - auto-reject
                        logger.warn(
                            "Manual review timeout for application: {} after 7 days",
                            application.applicationId
                        )
                        return LoanResult(
                            applicationId = application.applicationId,
                            decision = Decision.REJECTED,
                            creditScore = creditScore,
                            message = "Application auto-rejected due to manual review timeout (7 days)"
                        )
                    }
                }
            }
        }

        // Fallback if max manual review attempts reached
        logger.error("Max manual review attempts reached for application: {}", application.applicationId)
        return LoanResult(
            applicationId = application.applicationId,
            decision = Decision.REJECTED,
            creditScore = creditScore,
            message = "Application rejected: Maximum manual review attempts exceeded"
        )
    }
}
