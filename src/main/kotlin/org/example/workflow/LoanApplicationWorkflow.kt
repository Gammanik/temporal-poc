package org.example.workflow

import io.temporal.workflow.WorkflowInterface
import io.temporal.workflow.WorkflowMethod
import org.example.model.LoanApplication
import org.example.model.LoanResult

@WorkflowInterface
interface LoanApplicationWorkflow {

    @WorkflowMethod
    fun processApplication(application: LoanApplication): LoanResult

    companion object {
        const val TASK_QUEUE = "loan-application-queue"
    }
}
