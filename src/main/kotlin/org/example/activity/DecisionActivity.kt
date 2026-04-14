package org.example.activity

import io.temporal.activity.ActivityInterface
import io.temporal.activity.ActivityMethod
import org.example.model.Decision
import org.example.model.LoanApplication
import org.slf4j.LoggerFactory

@ActivityInterface
interface DecisionActivity {
    @ActivityMethod
    fun makeDecision(application: LoanApplication, creditScore: Int): Decision
}

class DecisionActivityImpl : DecisionActivity {

    private val logger = LoggerFactory.getLogger(DecisionActivityImpl::class.java)

    override fun makeDecision(application: LoanApplication, creditScore: Int): Decision {
        logger.info(
            "DecisionActivity: Evaluating application {} with credit score {}",
            application.applicationId,
            creditScore
        )

        val decision = when {
            creditScore >= 700 -> Decision.APPROVED
            creditScore < 500 -> Decision.REJECTED
            else -> Decision.MANUAL_REVIEW
        }

        logger.info(
            "DecisionActivity: Application {} decision: {}",
            application.applicationId,
            decision
        )

        return decision
    }
}
