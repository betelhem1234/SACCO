export interface WarrantyItem {
    id?: string;
    warrantyType: 'SAVINGS_PLEDGE' | 'GUARANTOR' | 'PROPERTY_COLLATERAL' | 'VEHICLE_COLLATERAL' | 'SALARY_GUARANTEE' | 'OTHER' | string;
    warrantyAmount: number;
    warrantyDescription?: string;

    // Savings Pledge fields (borrower or another member)
    pledgedMemberId?: string;
    pledgedMemberName?: string;
    pledgedMemberAvailableSavings?: number;

    // Guarantor fields
    guarantorMemberId?: string;
    guarantorName?: string;
    guarantorPhone?: string;
    relationship?: string;
    guarantorMonthlySalary?: number;

    // Property fields
    propertyCategory?: string;
    propertyTitleNo?: string;
    propertyLocation?: string;
    propertyOwnerName?: string;

    // Vehicle fields
    vehiclePlateNo?: string;
    vehicleModel?: string;
    vehicleChassisNo?: string;

    // Salary Guarantee fields
    employerName?: string;
    employeeId?: string;
    monthlySalary?: number;

    // Other fields
    title?: string;
    referenceNo?: string;
}

export interface LoanRequest {
    id?: string;
    memberId: string;
    loanTypeId: string;
    requestedAmount: number;
    requestedMonths: number;
    purpose?: string;
    status: 'PENDING' | 'DOC_VERIFIED' | 'AUDITED' | 'APPROVED' | 'REJECTED' | string;
    docVerifiedBy?: string;
    docVerifiedAt?: number;
    docVerificationNote?: string;
    auditedBy?: string;
    auditedAt?: number;
    auditNote?: string;
    approvedBy?: string;
    approvedAt?: number;
    approvedAmount?: number;
    createdAt?: number;
    warranties?: string; // JSON Array string
    warrantyItems?: WarrantyItem[]; // parsed array for UI convenience
    warrantyType?: 'SAVINGS_PLEDGE' | 'GUARANTOR' | 'PROPERTY_COLLATERAL' | 'VEHICLE_COLLATERAL' | 'SALARY_GUARANTEE' | 'OTHER' | string;
    warrantyAmount?: number;
    warrantyDescription?: string;
    warrantyDetails?: string;
    guarantorMemberId?: string;
    guarantorName?: string;
    guarantorPhone?: string;
    propertyTitleNo?: string;
    propertyLocation?: string;
    vehiclePlateNo?: string;
    employerName?: string;
    monthlySalary?: number;
}

export interface Loan {
    id?: string;
    loanRequestId?: string;
    memberId: string;
    loanTypeId: string;
    requestedAmount?: number;
    approvedAmount: number;
    interestRate: number;
    termMonths: number;
    serviceFee?: number;
    insuranceFee?: number;
    transferFee?: number;
    netDisbursedAmount?: number;
    feeDeductionMode?: string;
    serviceFeeSource?: string;
    serviceFeeReferenceNo?: string;
    insuranceFeeSource?: string;
    insuranceFeeReferenceNo?: string;
    disbursementDate?: number;
    isDisbursed: boolean;
    status: 'APPROVED' | 'ACTIVE' | 'CLOSED';
    loanCategory?: 'NORMAL' | 'DUNIA' | string;
    commissionRate?: number;
    shortTermAmount?: number;
    longTermAmount?: number;
    amortizationCalendar?: 'GREGORIAN' | 'ETHIOPIAN' | string;
    createdAt?: number;
}

export interface LoanApprovalRequest {
    approvedAmount?: number;
    serviceFeeSource?: 'FROM_SAVING' | 'FROM_BANK' | string;
    serviceFeeAccountId?: string;
    serviceFeeSavingId?: string;
    serviceFeeSavingTypeId?: string;
    serviceFeeReferenceNo?: string;
    insuranceFeeSource?: 'FROM_SAVING' | 'FROM_BANK' | string;
    insuranceFeeAccountId?: string;
    insuranceFeeSavingId?: string;
    insuranceFeeSavingTypeId?: string;
    insuranceFeeReferenceNo?: string;
    transferFeeSource?: 'FROM_SAVING' | 'FROM_BANK' | string;
    transferFeeAccountId?: string;
    feeSource?: string;
    feeAccountId?: string;
}

export interface LoanSchedule {
    id?: string;
    loanId: string;
    installmentNo: number;
    dueDate: number;
    ethiopianDueDate?: string;
    principalAmount: number;
    interestAmount: number;
    totalAmount: number;
    paidAmount: number;
    penaltyAmount?: number;
    interestOfInterestAmount?: number;
    paidPenaltyAmount?: number;
    status: 'PENDING' | 'PARTIAL' | 'PAID';
    createdAt?: number;
}

export interface LoanTransaction {
    id?: string;
    loanId: string;
    transactionType: 'DISBURSEMENT' | 'REPAYMENT';
    amount: number;
    principalPortion: number;
    interestPortion: number;
    penaltyPortion: number;
    referenceNo?: string;
    createdAt?: number;
}

export interface DisburseRequest {
    cashAccountId: string;
    referenceNo?: string;
    feeSource?: 'FROM_DISBURSED_AMOUNT' | 'FROM_BANK' | 'FROM_SAVING' | string;
    feeAccountId?: string;
}

export interface RepaymentRequest {
    amount: number;
    cashAccountId: string;
    referenceNo?: string;
}

export interface DueAmountResponse {
    loanId: string;
    totalDue: number;
    principalDue?: number;
    interestDue?: number;
    penaltyDue?: number;
    interestOfInterestDue?: number;
    overdueCount?: number;
}
