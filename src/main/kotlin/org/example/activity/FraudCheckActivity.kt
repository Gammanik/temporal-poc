package org.example.activity

import io.temporal.activity.ActivityInterface
import io.temporal.activity.ActivityMethod
import org.example.model.LoanApplication
import org.slf4j.LoggerFactory

data class FraudCheckResult(
    val passed: Boolean,
    val riskScore: Double,
    val checkId: String
)

@ActivityInterface
interface FraudCheckActivity {
    @ActivityMethod
    fun checkFraud(application: LoanApplication): FraudCheckResult
}

class FraudCheckActivityImpl : FraudCheckActivity {

    private val logger = LoggerFactory.getLogger(FraudCheckActivityImpl::class.java)

    override fun checkFraud(application: LoanApplication): FraudCheckResult {
        logger.info(
            "FraudCheckActivity: Checking application {} for fraud",
            application.applicationId
        )

        // Simulate fraud check - in real world this would call external service
        // For demo: consider it suspicious if amount > 10x income
        val riskScore = if (application.amount.toDouble() > application.income.toDouble() * 10) {
            0.8
        } else {
            0.1
        }

        val passed = riskScore < 0.5

        val result = FraudCheckResult(
            passed = passed,
            riskScore = riskScore,
            checkId = java.util.UUID.randomUUID().toString()
        )

        logger.info(
            "FraudCheckActivity: Application {} fraud check result: passed={}, riskScore={}",
            application.applicationId,
            result.passed,
            result.riskScore
        )

        return result
    }
}
