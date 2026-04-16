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

        // Decision logic matching Camunda implementation:
        // >= 750: APPROVED
        // >= 600 && < 680: MANUAL_REVIEW
        // else: REJECTED
        val decision = when {
            creditScore >= 750 -> Decision.APPROVED
            creditScore >= 600 && creditScore < 680 -> Decision.MANUAL_REVIEW
            else -> Decision.REJECTED
        }

        logger.info(
            "DecisionActivity: Application {} decision: {}",
            application.applicationId,
            decision
        )

        return decision
    }
}
