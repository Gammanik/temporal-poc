package org.example.workflow

import io.temporal.client.WorkflowOptions
import io.temporal.testing.TestWorkflowEnvironment
import io.temporal.worker.Worker
import org.example.activity.*
import org.example.model.CreditCheckResult
import org.example.model.Decision
import org.example.model.LoanApplication
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class LoanApplicationWorkflowTest {

    private lateinit var testEnv: TestWorkflowEnvironment
    private lateinit var worker: Worker

    @BeforeEach
    fun setup() {
        testEnv = TestWorkflowEnvironment.newInstance()
        worker = testEnv.newWorker(LoanApplicationWorkflow.TASK_QUEUE)
        worker.registerWorkflowImplementationTypes(LoanApplicationWorkflowImpl::class.java)
    }

    @AfterEach
    fun teardown() {
        testEnv.close()
    }

    @Test
    fun `workflow completes with APPROVED for high credit score`() {
        // Use stub activities that return predictable values
        worker.registerActivitiesImplementations(
            object : CreditCheckActivity {
                override fun checkCredit(application: LoanApplication) =
                    CreditCheckResult(score = 750, reportId = "report-123")
            },
            object : DecisionActivity {
                override fun makeDecision(application: LoanApplication, creditScore: Int) =
                    Decision.APPROVED
            },
            object : FraudCheckActivity {
                override fun checkFraud(application: LoanApplication) =
                    FraudCheckResult(passed = true, riskScore = 0.1, checkId = "fraud-123")
            }
        )
        testEnv.start()

        val application = LoanApplication(
            applicationId = "test-001",
            applicantName = "High Score User",
            amount = BigDecimal("50000"),
            income = BigDecimal("150000")
        )

        val workflowOptions = WorkflowOptions.newBuilder()
            .setTaskQueue(LoanApplicationWorkflow.TASK_QUEUE)
            .build()

        val workflow = testEnv.workflowClient.newWorkflowStub(
            LoanApplicationWorkflow::class.java,
            workflowOptions
        )

        val result = workflow.processApplication(application)

        assertEquals(Decision.APPROVED, result.decision)
        assertEquals(750, result.creditScore)
        assertEquals("test-001", result.applicationId)
        assertTrue(result.message.contains("approved"))
    }

    @Test
    fun `workflow completes with REJECTED for low credit score`() {
        worker.registerActivitiesImplementations(
            object : CreditCheckActivity {
                override fun checkCredit(application: LoanApplication) =
                    CreditCheckResult(score = 450, reportId = "report-456")
            },
            object : DecisionActivity {
                override fun makeDecision(application: LoanApplication, creditScore: Int) =
                    Decision.REJECTED
            },
            object : FraudCheckActivity {
                override fun checkFraud(application: LoanApplication) =
                    FraudCheckResult(passed = true, riskScore = 0.2, checkId = "fraud-456")
            }
        )
        testEnv.start()

        val application = LoanApplication(
            applicationId = "test-002",
            applicantName = "Low Score User",
            amount = BigDecimal("100000"),
            income = BigDecimal("30000")
        )

        val workflowOptions = WorkflowOptions.newBuilder()
            .setTaskQueue(LoanApplicationWorkflow.TASK_QUEUE)
            .build()

        val workflow = testEnv.workflowClient.newWorkflowStub(
            LoanApplicationWorkflow::class.java,
            workflowOptions
        )

        val result = workflow.processApplication(application)

        assertEquals(Decision.REJECTED, result.decision)
        assertEquals(450, result.creditScore)
        assertTrue(result.message.contains("rejected"))
    }

    @Test
    fun `workflow completes with MANUAL_REVIEW for medium credit score`() {
        worker.registerActivitiesImplementations(
            object : CreditCheckActivity {
                override fun checkCredit(application: LoanApplication) =
                    CreditCheckResult(score = 620, reportId = "report-789")
            },
            object : DecisionActivity {
                override fun makeDecision(application: LoanApplication, creditScore: Int) =
                    Decision.MANUAL_REVIEW
            },
            object : FraudCheckActivity {
                override fun checkFraud(application: LoanApplication) =
                    FraudCheckResult(passed = true, riskScore = 0.15, checkId = "fraud-789")
            }
        )
        testEnv.start()

        val application = LoanApplication(
            applicationId = "test-003",
            applicantName = "Medium Score User",
            amount = BigDecimal("50000"),
            income = BigDecimal("80000")
        )

        val workflowOptions = WorkflowOptions.newBuilder()
            .setTaskQueue(LoanApplicationWorkflow.TASK_QUEUE)
            .build()

        val workflow = testEnv.workflowClient.newWorkflowStub(
            LoanApplicationWorkflow::class.java,
            workflowOptions
        )

        val result = workflow.processApplication(application)

        assertEquals(Decision.MANUAL_REVIEW, result.decision)
        assertEquals(620, result.creditScore)
        assertTrue(result.message.contains("manual review"))
    }

    @Test
    fun `workflow rejects application when fraud check fails`() {
        worker.registerActivitiesImplementations(
            object : CreditCheckActivity {
                override fun checkCredit(application: LoanApplication) =
                    CreditCheckResult(score = 750, reportId = "report-bad")
            },
            object : DecisionActivity {
                override fun makeDecision(application: LoanApplication, creditScore: Int) =
                    Decision.APPROVED
            },
            object : FraudCheckActivity {
                override fun checkFraud(application: LoanApplication) =
                    FraudCheckResult(passed = false, riskScore = 0.9, checkId = "fraud-bad")
            }
        )
        testEnv.start()

        val application = LoanApplication(
            applicationId = "test-004",
            applicantName = "Suspicious User",
            amount = BigDecimal("500000"),
            income = BigDecimal("40000")
        )

        val workflowOptions = WorkflowOptions.newBuilder()
            .setTaskQueue(LoanApplicationWorkflow.TASK_QUEUE)
            .build()

        val workflow = testEnv.workflowClient.newWorkflowStub(
            LoanApplicationWorkflow::class.java,
            workflowOptions
        )

        val result = workflow.processApplication(application)

        // Should be rejected due to fraud without checking credit
        assertEquals(Decision.REJECTED, result.decision)
        assertEquals(0, result.creditScore)
        assertTrue(result.message.contains("fraud"))
    }

    @Test
    fun `workflow handles activity retry on failure`() {
        var creditCheckCallCount = 0

        worker.registerActivitiesImplementations(
            object : CreditCheckActivity {
                override fun checkCredit(application: LoanApplication): CreditCheckResult {
                    creditCheckCallCount++
                    if (creditCheckCallCount == 1) {
                        throw RuntimeException("Simulated failure")
                    }
                    return CreditCheckResult(score = 700, reportId = "report-retry")
                }
            },
            object : DecisionActivity {
                override fun makeDecision(application: LoanApplication, creditScore: Int) =
                    Decision.APPROVED
            },
            object : FraudCheckActivity {
                override fun checkFraud(application: LoanApplication) =
                    FraudCheckResult(passed = true, riskScore = 0.1, checkId = "fraud-retry")
            }
        )
        testEnv.start()

        val application = LoanApplication(
            applicationId = "test-005",
            applicantName = "Retry Test User",
            amount = BigDecimal("50000"),
            income = BigDecimal("100000")
        )

        val workflowOptions = WorkflowOptions.newBuilder()
            .setTaskQueue(LoanApplicationWorkflow.TASK_QUEUE)
            .build()

        val workflow = testEnv.workflowClient.newWorkflowStub(
            LoanApplicationWorkflow::class.java,
            workflowOptions
        )

        val result = workflow.processApplication(application)

        // Verify workflow completed successfully after retry
        assertEquals(Decision.APPROVED, result.decision)
        assertEquals(700, result.creditScore)

        // Verify credit check was called twice (first failed, second succeeded)
        assertEquals(2, creditCheckCallCount)
    }

    @Test
    fun `full integration test with real activity implementations`() {
        // Use actual implementations
        worker.registerActivitiesImplementations(
            CreditCheckActivityImpl(),
            DecisionActivityImpl(),
            FraudCheckActivityImpl()
        )
        testEnv.start()

        val application = LoanApplication(
            applicationId = "integration-001",
            applicantName = "Integration Test User",
            amount = BigDecimal("50000"),
            income = BigDecimal("250000")  // 5x ratio - should get high score
        )

        val workflowOptions = WorkflowOptions.newBuilder()
            .setTaskQueue(LoanApplicationWorkflow.TASK_QUEUE)
            .build()

        val workflow = testEnv.workflowClient.newWorkflowStub(
            LoanApplicationWorkflow::class.java,
            workflowOptions
        )

        val result = workflow.processApplication(application)

        // With 5x income ratio, should get APPROVED
        assertEquals("integration-001", result.applicationId)
        assertTrue(result.creditScore in 300..850)
        assertNotNull(result.decision)
        assertNotNull(result.message)
    }
}
