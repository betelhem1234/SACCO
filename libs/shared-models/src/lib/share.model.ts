export type ShareStatus = 'PENDING' | 'POSTED' | 'REJECTED';

export interface ShareSubscription {
  id?: string;
  memberId: string;
  units: number;
  totalAmount: number;
  subscriptionDate: number;
  remark?: string;
  createdAt?: number;
  status?: ShareStatus;
  approvedBy?: string;
  approvedAt?: number;
}

export interface SharePurchase {
  id?: string;
  memberId: string;
  units: number;
  totalAmount: number;
  purchaseDate: number;
  bankId?: string;
  transactionReference?: string;
  serviceFee?: number;
  remark?: string;
  transferId?: string;
  ftp?: string;
  createdAt?: number;
  status?: ShareStatus;
  approvedBy?: string;
  approvedAt?: number;
}

export interface ShareTransferLine {
  id?: string;
  transferId?: string;
  purchaseId: string;
  units: number;
  totalAmount: number;
  remark?: string;
}

export interface ShareTransferable {
  id: string;
  memberId: string;
  purchaseDate: number;
  units: number;
  totalAmount: number;
  remainingUnits: number;
}

export interface ShareTransfer {
  id?: string;
  sourceMemberId: string;
  destinationMemberId: string;
  units: number;
  totalAmount: number;
  transferDate: number;
  ftp: string;
  remark?: string;
  createdAt?: number;
  transferLines?: ShareTransferLine[];
}
