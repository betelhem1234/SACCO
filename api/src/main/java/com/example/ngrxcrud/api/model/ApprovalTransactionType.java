package com.example.ngrxcrud.api.model;

import lombok.Getter;

@Getter
public enum ApprovalTransactionType {
    LOAN_APPROVE("Loan Request Approval", "Credit approval for member loan applications"),
    LOAN_DISBURSE("Loan Disbursement", "Cash or bank disbursement release for approved loans"),
    WITHDRAWAL_APPROVE("Savings Withdrawal Approval", "Authorization of member savings withdrawal requests"),
    WITHDRAWAL_DISBURSE("Savings Withdrawal Disbursement", "Payment execution and ledger posting of withdrawals"),
    TRANSFER_APPROVE("Account Transfer Approval", "Authorization of internal and account-to-account transfers"),
    TRANSFER_EXECUTE("Account Transfer Execution", "Execution of validated account fund transfers"),
    EXPENSE_APPROVE("Operating Expense / Asset Approval", "Procurement, utility, rent, and operational expense approvals"),
    EXPENSE_PAY("Expense Payment / Disbursement", "Payment and settlement of approved expense requests"),
    SHARE_APPROVE("Share Repurchase / Transfer Approval", "Member share purchase or capital redemption approvals");

    private final String displayName;
    private final String description;

    ApprovalTransactionType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }
}
