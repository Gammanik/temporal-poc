package org.example.activity

import io.temporal.activity.ActivityInterface
import io.temporal.activity.ActivityMethod
import org.example.model.LoanApplication
import org.slf4j.LoggerFactory
import java.time.Instant

data class ContractGenerationResult(
    val contractId: String,
    val generatedAt: String
)

@ActivityInterface
interface ContractGenerationActivity {
    @ActivityMethod
    fun generateContract(application: LoanApplication): ContractGenerationResult
}

class ContractGenerationActivityImpl : ContractGenerationActivity {

    private val logger = LoggerFactory.getLogger(ContractGenerationActivityImpl::class.java)

    override fun generateContract(application: LoanApplication): ContractGenerationResult {
        logger.info(
            "ContractGenerationActivity: Generating contract for application {} (amount: {})",
            application.applicationId,
            application.amount
        )

        // Simulate contract generation (in real world, would call contract service/template engine)
        val contractId = generateContractId(application.applicationId)
        val generatedAt = Instant.now().toString()

        logger.info(
            "ContractGenerationActivity: Contract generated successfully: {}",
            contractId
        )

        return ContractGenerationResult(
            contractId = contractId,
            generatedAt = generatedAt
        )
    }

    private fun generateContractId(applicationId: String): String {
        val timestamp = Instant.now().epochSecond
        return "CONTRACT-$applicationId-$timestamp"
    }
}