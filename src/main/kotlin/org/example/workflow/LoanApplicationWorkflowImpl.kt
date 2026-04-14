package org.example.workflow

import io.temporal.activity.ActivityOptions
import io.temporal.common.RetryOptions
import io.temporal.workflow.Workflow
import org.example.activity.CreditCheckActivity
import org.example.activity.DecisionActivity
import org.example.activity.FraudCheckActivity
import org.example.model.Decision
import org.example.model.LoanApplication
import org.example.model.LoanResult
import org.slf4j.LoggerFactory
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

    private val fraudCheckActivity: FraudCheckActivity = Workflow.newActivityStub(
        FraudCheckActivity::class.java,
        ActivityOptions.newBuilder()
            .setStartToCloseTimeout(Duration.ofSeconds(15))
            .build()
    )

    override fun processApplication(application: LoanApplication): LoanResult {
        logger.info("Starting loan application workflow for: {}", application.applicationId)

        // V2: Fraud check (versioned - only runs for new workflows after v2 deployment)
        val version = Workflow.getVersion("fraud-check", Workflow.DEFAULT_VERSION, 1)
        if (version >= 1) {
            logger.info("V2: Running fraud check for application: {}", application.applicationId)
            val fraudResult = fraudCheckActivity.checkFraud(application)

            if (!fraudResult.passed) {
                logger.warn(
                    "Fraud check failed for application: {}, riskScore: {}",
                    application.applicationId,
                    fraudResult.riskScore
                )
                return LoanResult(
                    applicationId = application.applicationId,
                    decision = Decision.REJECTED,
                    creditScore = 0,
                    message = "Application rejected due to fraud risk (score: ${fraudResult.riskScore})"
                )
            }
            logger.info("Fraud check passed for application: {}", application.applicationId)
        }

        // Step 1: Credit check (with automatic retries on failure)
        logger.info("Running credit check for application: {}", application.applicationId)
        val creditResult = creditCheckActivity.checkCredit(application)
        logger.info(
            "Credit check completed for application: {}, score: {}",
            application.applicationId,
            creditResult.score
        )

        // Step 2: Make decision based on credit score
        logger.info("Making decision for application: {}", application.applicationId)
        val decision = decisionActivity.makeDecision(application, creditResult.score)

        // Build result message
        val message = when (decision) {
            Decision.APPROVED -> "Congratulations! Your loan application has been approved."
            Decision.REJECTED -> "We're sorry, your loan application has been rejected based on credit assessment."
            Decision.MANUAL_REVIEW -> "Your application requires manual review by our underwriting team."
        }

        val result = LoanResult(
            applicationId = application.applicationId,
            decision = decision,
            creditScore = creditResult.score,
            message = message
        )

        logger.info("Workflow completed for application: {}, decision: {}", application.applicationId, decision)

        return result
    }
}
