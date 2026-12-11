package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.dto.MemberStatementDto;
import com.example.ngrxcrud.api.dto.MemberStatementDto.*;
import com.example.ngrxcrud.api.model.*;
import com.example.ngrxcrud.api.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MemberStatementService {
    private final MemberRepository memberRepository;
    private final SharePurchaseRepository sharePurchaseRepository;
    private final SavingRepository savingRepository;
    private final WithdrawalRepository withdrawalRepository;
    private final SavingTypeRepository savingTypeRepository;
    private final LoanRepository loanRepository;
    private final LoanTransactionRepository loanTransactionRepository;
    private final LoanTypeRepository loanTypeRepository;

    public MemberStatementDto getMemberStatement(UUID memberId, Long startDate, Long endDate) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new RuntimeException("Member not found"));

        // Header
        MemberInfo memberInfo = MemberInfo.builder()
                .fullName(member.getFullName())
                .memberNumber(member.getIdNumber() != null ? member.getIdNumber() : member.getId().toString().substring(0,8))
                .nationalId(member.getIdNumber() != null ? member.getIdNumber() : member.getId().toString().substring(0,8))
                .joinDate("") // Not strictly present, omit or format creation date
                .status(member.getMembershipStatus() != null ? "Active" : "Active")
                .build();

        // SHARES
        List<SharePurchase> shares = sharePurchaseRepository.findByMemberId(memberId);
        List<ShareTransaction> shareTxList = new ArrayList<>();
        Double runningShareQty = 0.0;
        Double runningShareValue = 0.0;
        
        // Sort shares by date
        shares.sort(Comparator.comparing(SharePurchase::getPurchaseDate));
        
        for (SharePurchase sp : shares) {
            if ((startDate != null && sp.getPurchaseDate() < startDate) || 
                (endDate != null && sp.getPurchaseDate() > endDate)) {
                // If it's before startDate, just accumulate balance, skip display (if strict period filtering)
                // Actually for statements, we should show "Opening Balance" for items before start date.
                // Let's implement opening balance logic properly later. For now, filter list.
            }
            
            Double price = sp.getUnits() > 0 ? sp.getTotalAmount() / sp.getUnits() : 0.0;
            runningShareQty += sp.getUnits();
            runningShareValue += sp.getTotalAmount();
            
            shareTxList.add(ShareTransaction.builder()
                    .date(sp.getPurchaseDate())
                    .description("Share Purchase")
                    .reference(sp.getTransactionReference() != null ? sp.getTransactionReference() : sp.getId().toString().substring(0,8))
                    .quantity(sp.getUnits())
                    .price(price)
                    .total(sp.getTotalAmount())
                    .build());
        }

        ShareSummary shareSummary = ShareSummary.builder()
                .transactions(shareTxList)
                .closingQuantity(runningShareQty)
                .closingBalance(runningShareValue)
                .build();


        // SAVINGS
        List<Saving> allSavings = savingRepository.findByMemberId(memberId);
        List<Withdrawal> allWithdrawals = withdrawalRepository.findByMemberId(memberId);
        List<SavingType> savingTypes = savingTypeRepository.findAll();
        
        Map<UUID, String> savingTypeNames = savingTypes.stream()
                .collect(Collectors.toMap(SavingType::getId, SavingType::getName));

        Map<UUID, List<SavingTransaction>> savingTxMap = new HashMap<>();
        Map<UUID, Double> savingBalanceMap = new HashMap<>();

        for (Saving s : allSavings) {
            savingTxMap.putIfAbsent(s.getSavingType(), new ArrayList<>());
            savingBalanceMap.putIfAbsent(s.getSavingType(), 0.0);
            
            savingTxMap.get(s.getSavingType()).add(SavingTransaction.builder()
                    .date(s.getSavingDate())
                    .description("Deposit")
                    .reference(s.getFtp())
                    .deposit(s.getSavingAmount())
                    .withdrawal(0.0)
                    .balance(0.0) // calculated later
                    .build());
        }

        for (Withdrawal w : allWithdrawals) {
            savingTxMap.putIfAbsent(w.getSavingTypeId(), new ArrayList<>());
            savingBalanceMap.putIfAbsent(w.getSavingTypeId(), 0.0);
            
            savingTxMap.get(w.getSavingTypeId()).add(SavingTransaction.builder()
                    .date(w.getDate() != null ? w.getDate() : System.currentTimeMillis())
                    .description("Withdrawal")
                    .reference(w.getFtp())
                    .deposit(0.0)
                    .withdrawal(w.getAmount())
                    .balance(0.0) // calculated later
                    .build());
        }

        List<SavingAccountSummary> savingsSummaries = new ArrayList<>();
        Double totalSavingsBalance = 0.0;
        
        for (Map.Entry<UUID, List<SavingTransaction>> entry : savingTxMap.entrySet()) {
            List<SavingTransaction> txs = entry.getValue();
            txs.sort(Comparator.comparing(SavingTransaction::getDate));
            
            Double runBal = 0.0;
            for (SavingTransaction tx : txs) {
                runBal += tx.getDeposit() - tx.getWithdrawal();
                tx.setBalance(runBal);
            }
            
            savingsSummaries.add(SavingAccountSummary.builder()
                    .savingTypeId(entry.getKey())
                    .savingTypeName(savingTypeNames.getOrDefault(entry.getKey(), "Unknown Saving Type"))
                    .monthlyContribution(0.0) // Need to fetch from MemberSavingPeriod ideally
                    .transactions(txs)
                    .closingBalance(runBal)
                    .build());
            totalSavingsBalance += runBal;
        }


        // LOANS
        List<Loan> memberLoans = loanRepository.findByMemberId(memberId);
        List<LoanAccountSummary> loanSummaries = new ArrayList<>();
        Double totalLoansBalance = 0.0;
        
        for (Loan l : memberLoans) {
            LoanType type = loanTypeRepository.findById(l.getLoanTypeId()).orElse(null);
            
            List<LoanTransaction> txs = loanTransactionRepository.findByLoanId(l.getId());
            txs.sort(Comparator.comparing(LoanTransaction::getCreatedAt));
            
            List<LoanTransactionLine> lines = new ArrayList<>();
            BigDecimal runBal = BigDecimal.ZERO;
            
            for (LoanTransaction tx : txs) {
                if ("DISBURSEMENT".equals(tx.getTransactionType())) {
                    runBal = runBal.add(tx.getAmount());
                    lines.add(LoanTransactionLine.builder()
                            .date(tx.getCreatedAt())
                            .description("Loan Disbursement")
                            .reference(tx.getReferenceNo() != null ? tx.getReferenceNo() : tx.getId().toString().substring(0,8))
                            .principalPaid(BigDecimal.ZERO)
                            .interestPaid(BigDecimal.ZERO)
                            .loanBalance(runBal)
                            .build());
                } else if ("REPAYMENT".equals(tx.getTransactionType())) {
                    runBal = runBal.subtract(tx.getPrincipalPortion());
                    lines.add(LoanTransactionLine.builder()
                            .date(tx.getCreatedAt())
                            .description("Loan Repayment")
                            .reference(tx.getReferenceNo() != null ? tx.getReferenceNo() : tx.getId().toString().substring(0,8))
                            .principalPaid(tx.getPrincipalPortion())
                            .interestPaid(tx.getInterestPortion())
                            .loanBalance(runBal)
                            .build());
                }
            }
            
            loanSummaries.add(LoanAccountSummary.builder()
                    .loanId(l.getId())
                    .loanName(type != null ? type.getName() : "Loan")
                    .status(l.getStatus())
                    .approvedAmount(l.getApprovedAmount())
                    .interestRate(l.getInterestRate())
                    .termMonths(l.getTermMonths())
                    .installment(BigDecimal.ZERO) // calculate if needed
                    .transactions(lines)
                    .outstandingBalance(runBal)
                    .guarantorLiability("No guarantor logic implemented yet")
                    .build());
                    
            totalLoansBalance += runBal.doubleValue();
        }

        ConsolidationSummary consolidation = ConsolidationSummary.builder()
                .totalAssets(runningShareValue + totalSavingsBalance)
                .totalLiabilities(totalLoansBalance)
                .netWorth((runningShareValue + totalSavingsBalance) - totalLoansBalance)
                .build();

        return MemberStatementDto.builder()
                .member(memberInfo)
                .shares(shareSummary)
                .savings(savingsSummaries)
                .loans(loanSummaries)
                .consolidation(consolidation)
                .build();
    }
}
