package org.example.activity

import org.example.model.Decision
import org.example.model.LoanApplication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.math.BigDecimal

class DecisionActivityTest {

    private lateinit var activity: DecisionActivityImpl

    private val testApplication = LoanApplication(
        applicationId = "test-123",
        applicantName = "Test User",
        amount = BigDecimal("50000"),
        income = BigDecimal("100000")
    )

    @BeforeEach
    fun setup() {
        activity = DecisionActivityImpl()
    }

    @Test
    fun `score 700 or higher returns APPROVED`() {
        assertEquals(Decision.APPROVED, activity.makeDecision(testApplication, 700))
        assertEquals(Decision.APPROVED, activity.makeDecision(testApplication, 750))
        assertEquals(Decision.APPROVED, activity.makeDecision(testApplication, 850))
    }

    @Test
    fun `score below 500 returns REJECTED`() {
        assertEquals(Decision.REJECTED, activity.makeDecision(testApplication, 499))
        assertEquals(Decision.REJECTED, activity.makeDecision(testApplication, 400))
        assertEquals(Decision.REJECTED, activity.makeDecision(testApplication, 300))
    }

    @Test
    fun `score 500-699 returns MANUAL_REVIEW`() {
        assertEquals(Decision.MANUAL_REVIEW, activity.makeDecision(testApplication, 500))
        assertEquals(Decision.MANUAL_REVIEW, activity.makeDecision(testApplication, 600))
        assertEquals(Decision.MANUAL_REVIEW, activity.makeDecision(testApplication, 699))
    }

    @ParameterizedTest
    @CsvSource(
        "850, APPROVED",
        "750, APPROVED",
        "700, APPROVED",
        "699, MANUAL_REVIEW",
        "600, MANUAL_REVIEW",
        "500, MANUAL_REVIEW",
        "499, REJECTED",
        "400, REJECTED",
        "300, REJECTED"
    )
    fun `parameterized decision test`(score: Int, expectedDecision: String) {
        val expected = Decision.valueOf(expectedDecision)
        assertEquals(expected, activity.makeDecision(testApplication, score))
    }

    @Test
    fun `boundary cases`() {
        // Exactly 700 should be APPROVED
        assertEquals(Decision.APPROVED, activity.makeDecision(testApplication, 700))

        // Exactly 699 should be MANUAL_REVIEW
        assertEquals(Decision.MANUAL_REVIEW, activity.makeDecision(testApplication, 699))

        // Exactly 500 should be MANUAL_REVIEW
        assertEquals(Decision.MANUAL_REVIEW, activity.makeDecision(testApplication, 500))

        // Exactly 499 should be REJECTED
        assertEquals(Decision.REJECTED, activity.makeDecision(testApplication, 499))
    }
}
