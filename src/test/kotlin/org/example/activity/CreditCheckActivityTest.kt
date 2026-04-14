package org.example.activity

import org.example.model.LoanApplication
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.RepeatedTest
import java.math.BigDecimal
import java.util.UUID

class CreditCheckActivityTest {

    private lateinit var activity: CreditCheckActivityImpl

    @BeforeEach
    fun setup() {
        activity = CreditCheckActivityImpl()
    }

    @Test
    fun `should return credit score for valid application`() {
        val application = LoanApplication(
            applicationId = UUID.randomUUID().toString(),
            applicantName = "Test User",
            amount = BigDecimal("50000"),
            income = BigDecimal("150000")
        )

        // May fail on first attempt (30% chance), so we retry
        var result: org.example.model.CreditCheckResult? = null
        var attempts = 0
        while (result == null && attempts < 5) {
            attempts++
            try {
                result = activity.checkCredit(application)
            } catch (e: RuntimeException) {
                // Expected - retry
            }
        }

        assertNotNull(result)
        assertTrue(result!!.score in 300..850)
        assertTrue(result.reportId.isNotEmpty())
    }

    @Test
    fun `should return higher score for high income to loan ratio`() {
        val highIncomeApp = LoanApplication(
            applicationId = UUID.randomUUID().toString(),
            applicantName = "High Income User",
            amount = BigDecimal("10000"),
            income = BigDecimal("100000")  // 10x ratio
        )

        val lowIncomeApp = LoanApplication(
            applicationId = UUID.randomUUID().toString(),
            applicantName = "Low Income User",
            amount = BigDecimal("100000"),
            income = BigDecimal("50000")  // 0.5x ratio
        )

        // Get results (with retry)
        val highIncomeResult = getResultWithRetry(highIncomeApp)
        val lowIncomeResult = getResultWithRetry(lowIncomeApp)

        // High income ratio should generally produce higher scores
        assertTrue(highIncomeResult.score >= 650)
        assertTrue(lowIncomeResult.score <= 550)
    }

    @RepeatedTest(10)
    fun `should demonstrate flaky behavior on first attempt`() {
        val application = LoanApplication(
            applicationId = UUID.randomUUID().toString(),
            applicantName = "Flaky Test User",
            amount = BigDecimal("50000"),
            income = BigDecimal("100000")
        )

        var failedOnFirstAttempt = false
        try {
            activity.checkCredit(application)
        } catch (e: RuntimeException) {
            failedOnFirstAttempt = true
            assertTrue(e.message?.contains("Simulated") == true)
        }

        // Either it succeeded or it failed with expected message
        // This is expected behavior - sometimes fails, sometimes succeeds
    }

    private fun getResultWithRetry(application: LoanApplication): org.example.model.CreditCheckResult {
        var result: org.example.model.CreditCheckResult? = null
        var attempts = 0
        while (result == null && attempts < 5) {
            attempts++
            try {
                result = activity.checkCredit(application)
            } catch (e: RuntimeException) {
                // Expected - retry
            }
        }
        return result ?: throw AssertionError("Failed to get result after $attempts attempts")
    }
}
