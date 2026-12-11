package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.dto.VoucherDto;
import com.example.ngrxcrud.api.model.*;
import com.example.ngrxcrud.api.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VoucherService {

    private final VoucherRepository voucherRepository;
    private final SettingRepository settingRepository;
    private final SavingRepository savingRepository;
    private final WithdrawalRepository withdrawalRepository;
    private final SharePurchaseRepository sharePurchaseRepository;
    private final ShareSubscriptionRepository subscriptionRepository;
    private final LoanTransactionRepository loanTransactionRepository;
    private final MemberRepository memberRepository;
    private final LoanRepository loanRepository;
    private final TransferRepository transferRepository;
    private final ShareTransferRepository shareTransferRepository;

    @Transactional
    public VoucherDto generateVoucher(UUID transactionId, String type, String currentUser) {
        VoucherDto.VoucherDtoBuilder builder = VoucherDto.builder();
        String prefix = "CRV";
        
        if ("SAVING".equalsIgnoreCase(type)) {
            Saving saving = savingRepository.findById(transactionId).orElseThrow();
            Member member = memberRepository.findById(saving.getMemberId()).orElseThrow();
            builder.date(saving.getSavingDate())
                   .memberName(member.getFullName())
                   .memberId(getMemberId(member))
                   .debitAmount(saving.getSavingAmount())
                   .creditAmount(0.0)
                   .description("Savings Deposit")
                   .paymentMode("Bank/Cash")
                   .referenceNo(saving.getFtp())
                   .preparedBy(currentUser);
        } else if ("WITHDRAWAL".equalsIgnoreCase(type)) {
            Withdrawal withdrawal = withdrawalRepository.findById(transactionId).orElseThrow();
            Member member = memberRepository.findById(withdrawal.getMemberId()).orElseThrow();
            prefix = "CPV";
            builder.date(withdrawal.getDate())
                   .memberName(member.getFullName())
                   .memberId(getMemberId(member))
                   .debitAmount(0.0)
                   .creditAmount(withdrawal.getAmount())
                   .description("Savings Withdrawal")
                   .paymentMode("Bank/Cash")
                   .referenceNo(withdrawal.getFtp())
                   .preparedBy(currentUser);
        } else if ("SHARE_PURCHASE".equalsIgnoreCase(type)) {
            SharePurchase purchase = sharePurchaseRepository.findById(transactionId).orElseThrow();
            Member member = memberRepository.findById(purchase.getMemberId()).orElseThrow();
            builder.date(purchase.getPurchaseDate())
                   .memberName(member.getFullName())
                   .memberId(getMemberId(member))
                   .debitAmount(purchase.getTotalAmount())
                   .creditAmount(0.0)
                   .description("Share Purchase")
                   .paymentMode("Bank/Cash")
                   .referenceNo(purchase.getTransactionReference())
                   .preparedBy(currentUser);
        } else if ("SHARE_SUBSCRIPTION".equalsIgnoreCase(type)) {
            ShareSubscription sub = subscriptionRepository.findById(transactionId).orElseThrow();
            Member member = memberRepository.findById(sub.getMemberId()).orElseThrow();
            builder.date(sub.getSubscriptionDate())
                   .memberName(member.getFullName())
                   .memberId(getMemberId(member))
                   .debitAmount(sub.getTotalAmount())
                   .creditAmount(0.0)
                   .description("Share Subscription Pledge")
                   .paymentMode("Bank/Cash")
                   .referenceNo("SUB")
                   .preparedBy(currentUser);
        } else if ("SHARE_TRANSFER".equalsIgnoreCase(type)) {
            ShareTransfer st = shareTransferRepository.findById(transactionId).orElseThrow();
            Member srcMember = memberRepository.findById(st.getSourceMemberId()).orElseThrow();
            Member destMember = memberRepository.findById(st.getDestinationMemberId()).orElseThrow();
            
            builder.date(st.getTransferDate() != null ? st.getTransferDate() : st.getCreatedAt())
                   .memberName(srcMember.getFullName())
                   .memberId(getMemberId(srcMember))
                   .debitAmount(st.getTotalAmount() != null ? st.getTotalAmount().doubleValue() : 0.0)
                   .creditAmount(0.0)
                   .description("Share Transfer to " + destMember.getFullName() + " (ID: " + getMemberId(destMember) + ") - " + st.getUnits() + " units")
                   .paymentMode("Internal Transfer")
                   .referenceNo(st.getFtp())
                   .preparedBy(currentUser);
        } else if ("TRANSFER".equalsIgnoreCase(type)) {
            Transfer transfer = transferRepository.findById(transactionId).orElseThrow();
            Member srcMember = memberRepository.findById(transfer.getSourceMemberId()).orElseThrow();
            Member destMember = memberRepository.findById(transfer.getDestinationMemberId()).orElseThrow();
            
            builder.date(transfer.getDate() != null ? transfer.getDate() : transfer.getCreatedAt())
                   .memberName(srcMember.getFullName())
                   .memberId(getMemberId(srcMember))
                   .debitAmount(transfer.getAmount())
                   .creditAmount(0.0)
                   .description("Transfer to " + destMember.getFullName() + " (ID: " + getMemberId(destMember) + ")")
                   .paymentMode("Internal Transfer")
                   .referenceNo(transfer.getFtp())
                   .preparedBy(currentUser);
        } else if ("LOAN_TRANSACTION".equalsIgnoreCase(type) || "LOAN_REPAYMENT".equalsIgnoreCase(type)) {
            LoanTransaction loanTx = loanTransactionRepository.findById(transactionId).orElseThrow();
            Loan loan = loanRepository.findById(loanTx.getLoanId()).orElseThrow();
            Member member = memberRepository.findById(loan.getMemberId()).orElseThrow();
            
            boolean isDisbursement = "DISBURSEMENT".equalsIgnoreCase(loanTx.getTransactionType());
            prefix = isDisbursement ? "CPV" : "CRV";
            
            double txAmount = loanTx.getAmount().doubleValue();
            String description = isDisbursement ? "Loan Disbursement" : "Loan Repayment";



            if (isDisbursement) {
                double srvFee = loan.getServiceFee() != null ? loan.getServiceFee().doubleValue() : 0.0;
                double insFee = loan.getInsuranceFee() != null ? loan.getInsuranceFee().doubleValue() : 0.0;
                String srvSource = loan.getServiceFeeSource() != null ? loan.getServiceFeeSource() : "FROM_DISBURSED_AMOUNT";
                String insSource = loan.getInsuranceFeeSource() != null ? loan.getInsuranceFeeSource() : "FROM_DISBURSED_AMOUNT";

                if ("FROM_DISBURSED_AMOUNT".equalsIgnoreCase(srvSource)) {
                    txAmount -= srvFee;
                }
                if ("FROM_DISBURSED_AMOUNT".equalsIgnoreCase(insSource)) {
                    txAmount -= insFee;
                }
                
                StringBuilder desc = new StringBuilder("Loan Disbursement");
                if (srvFee > 0 || insFee > 0) {
                    desc.append(" (");
                    if (srvFee > 0) {
                        desc.append("Service Fee: ").append(String.format("%.2f", srvFee));
                        if (!"FROM_DISBURSED_AMOUNT".equalsIgnoreCase(srvSource)) {
                            desc.append(" [").append(srvSource.replace("_", " ")).append("]");
                        } else {
                            desc.append(" [DEDUCTED]");
                        }
                    }
                    if (insFee > 0) {
                        if (srvFee > 0) desc.append(", ");
                        desc.append("Insurance Fee: ").append(String.format("%.2f", insFee));
                        if (!"FROM_DISBURSED_AMOUNT".equalsIgnoreCase(insSource)) {
                            desc.append(" [").append(insSource.replace("_", " ")).append("]");
                        } else {
                            desc.append(" [DEDUCTED]");
                        }
                    }
                    desc.append(")");
                }
                description = desc.toString();
            } else {


                double principal = loanTx.getPrincipalPortion() != null ? loanTx.getPrincipalPortion().doubleValue() : 0;
                double interest = loanTx.getInterestPortion() != null ? loanTx.getInterestPortion().doubleValue() : 0;
                double penalty = loanTx.getPenaltyPortion() != null ? loanTx.getPenaltyPortion().doubleValue() : 0;
                description = String.format("Loan Repayment (Principal: %.2f, Interest: %.2f, Penalty & Int. of Int: %.2f)", principal, interest, penalty);
            }
            
            builder.date(loanTx.getCreatedAt())
                   .memberName(member.getFullName())
                   .memberId(getMemberId(member))
                   .debitAmount(isDisbursement ? 0.0 : txAmount)
                   .creditAmount(isDisbursement ? txAmount : 0.0)
                   .description(description)
                   .paymentMode("Bank/Cash")
                   .referenceNo(loanTx.getReferenceNo())
                   .preparedBy(currentUser);
        } else {
            throw new IllegalArgumentException("Unknown transaction type: " + type);
        }

        String voucherNumber = getOrCreateVoucherNumber(transactionId, type, prefix);
        
        builder.voucherNumber(voucherNumber);
        builder.voucherType(prefix);
        
        return builder.build();
    }

    private String getMemberId(Member member) {
        return member.getIdNumber() != null ? member.getIdNumber() : member.getId().toString().substring(0, 8);
    }

    private String getOrCreateVoucherNumber(UUID transactionId, String type, String prefix) {
        Optional<Voucher> existing = voucherRepository.findByTransactionId(transactionId);
        if (existing.isPresent()) {
            return existing.get().getVoucherNumber();
        }

        String settingKey = prefix.equalsIgnoreCase("CRV") ? "crv_sequence" : "cpv_sequence";
        Setting sequenceSetting = settingRepository.findByKey(settingKey).orElse(null);
        if (sequenceSetting == null) {
            sequenceSetting = new Setting();
            sequenceSetting.setKey(settingKey);
            sequenceSetting.setValue("1");
        }
        
        int currentSeq = Integer.parseInt(sequenceSetting.getValue());
        String newNumber = String.format("%05d", currentSeq);
        
        sequenceSetting.setValue(String.valueOf(currentSeq + 1));
        sequenceSetting.setUpdatedAt(System.currentTimeMillis());
        settingRepository.save(sequenceSetting);

        Voucher voucher = Voucher.builder()
                .transactionId(transactionId)
                .transactionType(type)
                .voucherNumber(prefix + "-" + newNumber)
                .createdAt(System.currentTimeMillis())
                .build();
        voucherRepository.save(voucher);

        return voucher.getVoucherNumber();
    }
}
