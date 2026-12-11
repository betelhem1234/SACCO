package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.dto.report.*;
import com.example.ngrxcrud.api.model.*;
import com.example.ngrxcrud.api.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LoanReportService {

    private final LoanRepository loanRepository;
    private final LoanScheduleRepository loanScheduleRepository;
    private final LoanTransactionRepository loanTransactionRepository;
    private final MemberRepository memberRepository;
    private final LoanTypeRepository loanTypeRepository;

    private boolean isWithinPeriod(Long createdAt, Long startDate, Long endDate) {
        if (createdAt == null) return true;
        if (startDate != null && createdAt < startDate) return false;
        if (endDate != null && createdAt > endDate) return false;
        return true;
    }

    private Member getMember(UUID memberId, List<Member> members) {
        return members.stream().filter(m -> m.getId().equals(memberId)).findFirst().orElse(null);
    }
    
    private LoanType getLoanType(UUID typeId, List<LoanType> types) {
        return types.stream().filter(t -> t.getId().equals(typeId)).findFirst().orElse(null);
    }

    public List<LoanPortfolioReportDto> getPortfolioReport(Long startDate, Long endDate) {
        List<Loan> loans = loanRepository.findAll();
        List<Member> members = memberRepository.findAll();
        List<LoanType> types = loanTypeRepository.findAll();
        List<LoanSchedule> schedules = loanScheduleRepository.findAll();

        return loans.stream()
                .filter(l -> "ACTIVE".equals(l.getStatus()) || "CLOSED".equals(l.getStatus()))
                .filter(l -> isWithinPeriod(l.getDisbursementDate(), startDate, endDate))
                .map(l -> {
                    LoanPortfolioReportDto dto = new LoanPortfolioReportDto();
                    dto.setLoanId(l.getId().toString().substring(0,8).toUpperCase());
                    
                    Member m = getMember(l.getMemberId(), members);
                    dto.setMemberName(m != null ? m.getFullName() : "Unknown");
                    
                    LoanType t = getLoanType(l.getLoanTypeId(), types);
                    dto.setLoanType(t != null ? t.getName() : "Unknown");
                    
                    dto.setDisbursedAmount(l.getNetDisbursedAmount() != null ? l.getNetDisbursedAmount() : l.getApprovedAmount());
                    
                    // calculate repaid
                    List<LoanSchedule> loanScheds = schedules.stream().filter(s -> s.getLoanId().equals(l.getId())).collect(Collectors.toList());
                    BigDecimal principalRepaid = loanScheds.stream().map(LoanSchedule::getPaidAmount).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
                    BigDecimal totalPrincipal = loanScheds.stream().map(LoanSchedule::getPrincipalAmount).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
                    BigDecimal totalInterest = loanScheds.stream().map(LoanSchedule::getInterestAmount).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
                    
                    // Simple approximation for principal vs interest repaid based on schedule status
                    BigDecimal principalOutstanding = totalPrincipal.subtract(principalRepaid); // Simplified
                    if(principalOutstanding.compareTo(BigDecimal.ZERO) < 0) principalOutstanding = BigDecimal.ZERO;
                    
                    dto.setPrincipalRepaid(principalRepaid);
                    dto.setPrincipalOutstanding(principalOutstanding);
                    dto.setInterestOutstanding(totalInterest); // Assuming total interest for simplicity, or we can calculate unpaid interest
                    dto.setStatus(l.getStatus());
                    return dto;
                }).collect(Collectors.toList());
    }

    public List<LoanDisbursementReportDto> getDisbursementReport(Long startDate, Long endDate) {
        List<Loan> loans = loanRepository.findAll();
        List<LoanType> types = loanTypeRepository.findAll();
        
        Map<UUID, List<Loan>> byType = loans.stream()
            .filter(l -> l.getIsDisbursed() && isWithinPeriod(l.getDisbursementDate(), startDate, endDate))
            .collect(Collectors.groupingBy(Loan::getLoanTypeId));
            
        List<LoanDisbursementReportDto> result = new ArrayList<>();
        for(Map.Entry<UUID, List<Loan>> entry : byType.entrySet()) {
            LoanType t = getLoanType(entry.getKey(), types);
            LoanDisbursementReportDto dto = new LoanDisbursementReportDto();
            dto.setLoanType(t != null ? t.getName() : "Unknown");
            dto.setNumberOfLoans(entry.getValue().size());
            
            BigDecimal approved = entry.getValue().stream().map(Loan::getApprovedAmount).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
            BigDecimal disbursed = entry.getValue().stream().map(l -> l.getNetDisbursedAmount() != null ? l.getNetDisbursedAmount() : l.getApprovedAmount()).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
            
            dto.setAmountApproved(approved);
            dto.setAmountDisbursed(disbursed);
            result.add(dto);
        }
        return result;
    }

    
    public List<LoanCollectionReportDto> getCollectionReport(Long startDate, Long endDate) {
        List<Loan> loans = loanRepository.findAll();
        List<LoanType> types = loanTypeRepository.findAll();
        List<LoanSchedule> schedules = loanScheduleRepository.findAll();
        List<LoanTransaction> transactions = loanTransactionRepository.findAll();

        Map<UUID, List<Loan>> byType = loans.stream()
                .filter(l -> l.getIsDisbursed())
                .collect(Collectors.groupingBy(Loan::getLoanTypeId));

        List<LoanCollectionReportDto> result = new ArrayList<>();
        for (Map.Entry<UUID, List<Loan>> entry : byType.entrySet()) {
            LoanType t = getLoanType(entry.getKey(), types);
            List<Loan> typeLoans = entry.getValue();
            Set<UUID> loanIds = typeLoans.stream().map(Loan::getId).collect(Collectors.toSet());

            // Amounts Due (Schedules up to current period)
            BigDecimal amountDue = schedules.stream()
                    .filter(s -> loanIds.contains(s.getLoanId()))
                    .filter(s -> isWithinPeriod(s.getDueDate(), startDate, endDate))
                    .map(LoanSchedule::getTotalAmount)
                    .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

            // Amounts Collected (Transactions within period)
            List<LoanTransaction> collected = transactions.stream()
                    .filter(tx -> "REPAYMENT".equals(tx.getTransactionType()))
                    .filter(tx -> loanIds.contains(tx.getLoanId()))
                    .filter(tx -> isWithinPeriod(tx.getCreatedAt(), startDate, endDate))
                    .collect(Collectors.toList());

            BigDecimal pCollected = collected.stream().map(LoanTransaction::getPrincipalPortion).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
            BigDecimal iCollected = collected.stream().map(LoanTransaction::getInterestPortion).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
            BigDecimal totalCollected = pCollected.add(iCollected);

            double collectionRate = 0.0;
            if (amountDue.compareTo(BigDecimal.ZERO) > 0) {
                // If they collected arrears, it might be > 100%
                collectionRate = totalCollected.divide(amountDue, 4, RoundingMode.HALF_UP).doubleValue();
            } else if (totalCollected.compareTo(BigDecimal.ZERO) > 0) {
                collectionRate = 1.0; // collected but nothing was strictly due this period
            }

            LoanCollectionReportDto dto = new LoanCollectionReportDto();
            dto.setLoanType(t != null ? t.getName() : "Unknown");
            dto.setAmountDue(amountDue);
            dto.setPrincipalCollected(pCollected);
            dto.setInterestCollected(iCollected);
            dto.setTotalCollected(totalCollected);
            dto.setCollectionRate(collectionRate);
            result.add(dto);
        }
        return result;
    }

    
    public List<LoanArrearsReportDto> getArrearsReport() {
        List<Loan> loans = loanRepository.findAll();
        List<Member> members = memberRepository.findAll();
        List<LoanSchedule> schedules = loanScheduleRepository.findAll();

        long now = Instant.now().toEpochMilli();
        List<LoanArrearsReportDto> result = new ArrayList<>();

        for (Loan l : loans) {
            if (!"ACTIVE".equals(l.getStatus())) continue;

            List<LoanSchedule> loanScheds = schedules.stream()
                .filter(s -> s.getLoanId().equals(l.getId()))
                .collect(Collectors.toList());

            List<LoanSchedule> overdueScheds = loanScheds.stream()
                .filter(s -> ("PENDING".equals(s.getStatus()) || "PARTIAL".equals(s.getStatus())) && s.getDueDate() < now)
                .collect(Collectors.toList());

            if (overdueScheds.isEmpty()) continue;

            // outstanding principal = total principal - paid principal
            BigDecimal totalPrincipal = loanScheds.stream().map(LoanSchedule::getPrincipalAmount).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
            BigDecimal paidPrincipal = loanScheds.stream().map(LoanSchedule::getPaidAmount).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
            BigDecimal outstandingPrincipal = totalPrincipal.subtract(paidPrincipal);

            BigDecimal amountOverdue = overdueScheds.stream()
                .map(s -> s.getTotalAmount().subtract(s.getPaidAmount()))
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

            long oldestDueDate = overdueScheds.stream().map(LoanSchedule::getDueDate).min(Long::compareTo).orElse(now);
            long daysOverdue = ChronoUnit.DAYS.between(Instant.ofEpochMilli(oldestDueDate), Instant.now());

            String category = "1-30 Days";
            if (daysOverdue > 180) category = "Over 180 Days";
            else if (daysOverdue > 90) category = "91-180 Days";
            else if (daysOverdue > 60) category = "61-90 Days";
            else if (daysOverdue > 30) category = "31-60 Days";

            LoanArrearsReportDto dto = new LoanArrearsReportDto();
            Member m = getMember(l.getMemberId(), members);
            dto.setMemberName(m != null ? m.getFullName() : "Unknown");
            dto.setLoanId(l.getId().toString().substring(0,8).toUpperCase());
            dto.setOutstandingPrincipal(outstandingPrincipal);
            dto.setAmountOverdue(amountOverdue);
            dto.setDaysOverdue((int)daysOverdue);
            dto.setArrearsCategory(category);
            dto.setRecoveryAction("Follow-up");
            
            result.add(dto);
        }
        return result;
    }

    public LoanDashboardKpiDto getDashboardKpi(Long startDate, Long endDate) {
        List<Loan> loans = loanRepository.findAll();
        List<LoanSchedule> schedules = loanScheduleRepository.findAll();
        
        LoanDashboardKpiDto kpi = new LoanDashboardKpiDto();
        
        long activeCount = loans.stream().filter(l -> "ACTIVE".equals(l.getStatus())).count();
        kpi.setActiveLoans((int)activeCount);
        
        BigDecimal totalPortfolio = loans.stream().filter(l -> "ACTIVE".equals(l.getStatus()))
            .map(Loan::getApprovedAmount).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
        kpi.setTotalPortfolio(totalPortfolio);
        
        long newCount = loans.stream().filter(l -> l.getIsDisbursed() && isWithinPeriod(l.getDisbursementDate(), startDate, endDate)).count();
        kpi.setNewLoansDisbursed((int)newCount);
        
        BigDecimal newDisbursed = loans.stream().filter(l -> l.getIsDisbursed() && isWithinPeriod(l.getDisbursementDate(), startDate, endDate))
            .map(l -> l.getNetDisbursedAmount() != null ? l.getNetDisbursedAmount() : l.getApprovedAmount())
            .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
        kpi.setTotalDisbursements(newDisbursed);
        
        // Dummy data for complex fields right now, can expand later
        
        // Real transaction data for collections
        List<LoanTransaction> transactions = loanTransactionRepository.findAll();
        List<LoanTransaction> periodRepayments = transactions.stream()
            .filter(tx -> "REPAYMENT".equals(tx.getTransactionType()))
            .filter(tx -> isWithinPeriod(tx.getCreatedAt(), startDate, endDate))
            .collect(Collectors.toList());
            
        BigDecimal pCollected = periodRepayments.stream().map(LoanTransaction::getPrincipalPortion).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
        BigDecimal iCollected = periodRepayments.stream().map(LoanTransaction::getInterestPortion).reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

        kpi.setPrincipalCollected(pCollected);
        kpi.setInterestCollected(iCollected);

                // Arrears
        long now = Instant.now().toEpochMilli();
        BigDecimal totalArrears = schedules.stream()
            .filter(s -> ("PENDING".equals(s.getStatus()) || "PARTIAL".equals(s.getStatus())) && s.getDueDate() < now)
            .map(s -> s.getTotalAmount().subtract(s.getPaidAmount()))
            .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
            
        kpi.setTotalArrears(totalArrears);
        kpi.setPortfolioAtRisk(0.0);
        kpi.setLoanLossProvision(BigDecimal.ZERO);
        kpi.setLoansWrittenOff(BigDecimal.ZERO);
        kpi.setCollectionRate(0.0);
        kpi.setAverageLoanSize(activeCount > 0 ? totalPortfolio.divide(new BigDecimal(activeCount), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO);
        
        return kpi;
    }
}
