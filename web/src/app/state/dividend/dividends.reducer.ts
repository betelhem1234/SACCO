import { createReducer, on } from '@ngrx/store';
import { Dividend, DividendDetail, DividendPreview } from '@sacco/shared-models';
import {
    loadDividends, loadDividendsSuccess, loadDividendsFailure,
    loadDividendDetail, loadDividendDetailSuccess, loadDividendDetailFailure,
    previewDividend, previewDividendSuccess, previewDividendFailure,
    generateDividend, generateDividendSuccess, generateDividendFailure,
    publishDividend, publishDividendSuccess, publishDividendFailure,
    deleteDividend, deleteDividendSuccess, deleteDividendFailure
} from './dividends.actions';

export interface DividendState {
    dividends: Dividend[];
    detail: DividendDetail | null;
    preview: DividendPreview | null;
    status: 'idle' | 'loading' | 'success' | 'error';
    errorMessage?: string | null;
}

export const initialState: DividendState = {
    dividends: [],
    detail: null,
    preview: null,
    status: 'idle',
    errorMessage: null
};

export const dividendReducer = createReducer(
    initialState,
    on(loadDividends, (state) => ({ ...state, status: 'loading' as const })),
    on(loadDividendsSuccess, (state, { dividends }) => ({ ...state, dividends, status: 'success' as const })),
    on(loadDividendsFailure, (state, { error }) => ({ ...state, status: 'error' as const, errorMessage: error })),

    on(loadDividendDetail, (state) => ({ ...state, status: 'loading' as const })),
    on(loadDividendDetailSuccess, (state, { detail }) => ({ ...state, detail, status: 'success' as const })),
    on(loadDividendDetailFailure, (state, { error }) => ({ ...state, status: 'error' as const, errorMessage: error })),

    on(previewDividend, (state) => ({ ...state, preview: null, status: 'loading' as const })),
    on(previewDividendSuccess, (state, { preview }) => ({ ...state, preview, status: 'success' as const })),
    on(previewDividendFailure, (state, { error }) => ({ ...state, preview: null, status: 'error' as const, errorMessage: error })),

    on(generateDividend, (state) => ({ ...state, status: 'loading' as const })),
    on(generateDividendSuccess, (state, { dividend }) => ({
        ...state,
        dividends: [dividend, ...state.dividends],
        status: 'success' as const
    })),
    on(generateDividendFailure, (state, { error }) => ({ ...state, status: 'error' as const, errorMessage: error })),

    on(publishDividend, (state) => ({ ...state, status: 'loading' as const })),
    on(publishDividendSuccess, (state, { dividend }) => ({
        ...state,
        dividends: state.dividends.map(d => d.id === dividend.id ? dividend : d),
        detail: state.detail?.dividend?.id === dividend.id ? { ...state.detail, dividend, rows: state.detail!.rows } : state.detail,
        status: 'success' as const
    })),
    on(publishDividendFailure, (state, { error }) => ({ ...state, status: 'error' as const, errorMessage: error })),

    on(deleteDividend, (state) => ({ ...state, status: 'loading' as const })),
    on(deleteDividendSuccess, (state, { id }) => ({
        ...state,
        dividends: state.dividends.filter(d => d.id !== id),
        detail: state.detail?.dividend?.id === id ? null : state.detail,
        status: 'success' as const
    })),
    on(deleteDividendFailure, (state, { error }) => ({ ...state, status: 'error' as const, errorMessage: error }))
);