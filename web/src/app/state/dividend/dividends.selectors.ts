import { createSelector } from '@ngrx/store';
import { AppState } from '../../models/state.model';
import { DividendState } from './dividends.reducer';

export const selectDividendsState = (state: AppState) => state?.dividends;

export const selectAllDividends = createSelector(
    selectDividendsState,
    (state: DividendState) => state?.dividends ?? []
);

export const selectDividendDetail = createSelector(
    selectDividendsState,
    (state: DividendState) => state?.detail ?? null
);

export const selectDividendPreview = createSelector(
    selectDividendsState,
    (state: DividendState) => state?.preview ?? null
);

export const selectDividendsStatus = createSelector(
    selectDividendsState,
    (state: DividendState) => state?.status ?? 'idle'
);