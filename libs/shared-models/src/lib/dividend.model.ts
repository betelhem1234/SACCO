export interface Dividend {
  id?: string;
  startDate: number;
  endDate: number;
  dividendDate?: number;
  netProfitAmount: number;
  dividendSharePercentage?: number;
  memberAmount?: number;
  reservationAmount?: number;
  additionalAmount?: number;
  isDistributed?: boolean;
  isPublished?: boolean;
  remark?: string;
  createdAt?: number;
}

export interface ShareDividend {
  id?: string;
  memberId: string;
  memberName?: string;
  claimType?: number;
  dividendId: string;
  targetId?: string;
  noOfDays?: number;
  isFullYear?: boolean;
  weightedAverageShareAmount?: number;
  dividendAmount: number;
  startDate?: number;
  endDate?: number;
  unit?: number;
}

export interface DividendDetail {
  dividend: Dividend;
  rows: ShareDividend[];
}

export interface DividendPreview {
  netProfit: number;
  memberPct: number;
  reservationPct: number;
  additionalPct: number;
  memberAmount: number;
  reservationAmount: number;
  additionalAmount: number;
  unitPrice: number;
  totalDays: number;
  totalWeightedShares: number;
}