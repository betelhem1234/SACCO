package com.example.ngrxcrud.api.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.example.ngrxcrud.api.model.Dividend;
import com.example.ngrxcrud.api.model.ShareDividend;

public class DividendDetail {
    public Dividend dividend;
    public List<DividendRow> rows = new ArrayList<>();

    public static class DividendRow {
        public UUID id;
        public UUID memberId;
        public String memberName;
        public Integer claimType;
        public UUID targetId;
        public Integer noOfDays;
        public Boolean isFullYear;
        public Double weightedAverageShareAmount;
        public Double dividendAmount;
        public Long startDate;
        public Long endDate;
        public Double unit;

        public static DividendRow from(ShareDividend sd, String name) {
            DividendRow r = new DividendRow();
            r.id = sd.getId();
            r.memberId = sd.getMemberId();
            r.memberName = name;
            r.claimType = sd.getClaimType();
            r.targetId = sd.getTargetId();
            r.noOfDays = sd.getNoOfDays();
            r.isFullYear = sd.getIsFullYear();
            r.weightedAverageShareAmount = sd.getWeightedAverageShareAmount();
            r.dividendAmount = sd.getDividendAmount();
            r.startDate = sd.getStartDate();
            r.endDate = sd.getEndDate();
            r.unit = sd.getUnit();
            return r;
        }
    }
}
