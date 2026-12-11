export interface AuditLog {
  id: string;
  userId?: string;
  username?: string;
  userFullName?: string;
  action: string;
  module?: string;
  entityName?: string;
  entityId?: string;
  description?: string;
  oldValues?: string;
  newValues?: string;
  ipAddress?: string;
  status?: string;
  timestamp: string;
}

export interface AuditLogFilter {
  page?: number;
  size?: number;
  action?: string;
  module?: string;
  userId?: string;
  startDate?: string;
  endDate?: string;
  search?: string;
  sortBy?: string;
  direction?: 'asc' | 'desc';
}

export interface AuditLogStats {
  totalActivities: number;
  todayCount: number;
  totalLogins: number;
  totalLogouts: number;
  totalReversals: number;
  totalAdds: number;
  totalEdits: number;
  totalDeletes: number;
  totalPrints: number;
  totalExports: number;
}
