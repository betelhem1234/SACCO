import { createAction, props } from '@ngrx/store';
import { Dividend, DividendDetail, DividendPreview } from '@sacco/shared-models';

export const loadDividends = createAction('[DIVIDEND] Load Dividends');
export const loadDividendsSuccess = createAction('[DIVIDEND] Load Dividends Success', props<{ dividends: Dividend[] }>());
export const loadDividendsFailure = createAction('[DIVIDEND] Load Dividends Failure', props<{ error: any }>());

export const loadDividendDetail = createAction('[DIVIDEND] Load Dividend Detail', props<{ id: string }>());
export const loadDividendDetailSuccess = createAction('[DIVIDEND] Load Dividend Detail Success', props<{ detail: DividendDetail }>());
export const loadDividendDetailFailure = createAction('[DIVIDEND] Load Dividend Detail Failure', props<{ error: any }>());

export const previewDividend = createAction('[DIVIDEND] Preview Dividend', props<{ startDate: number; endDate: number }>());
export const previewDividendSuccess = createAction('[DIVIDEND] Preview Dividend Success', props<{ preview: DividendPreview }>());
export const previewDividendFailure = createAction('[DIVIDEND] Preview Dividend Failure', props<{ error: any }>());

export const generateDividend = createAction('[DIVIDEND] Generate Dividend', props<{ payload: { startDate: number; endDate: number; dividendDate?: number; remark?: string } }>());
export const generateDividendSuccess = createAction('[DIVIDEND] Generate Dividend Success', props<{ dividend: Dividend }>());
export const generateDividendFailure = createAction('[DIVIDEND] Generate Dividend Failure', props<{ error: any }>());

export const publishDividend = createAction('[DIVIDEND] Publish Dividend', props<{ id: string }>());
export const publishDividendSuccess = createAction('[DIVIDEND] Publish Dividend Success', props<{ dividend: Dividend }>());
export const publishDividendFailure = createAction('[DIVIDEND] Publish Dividend Failure', props<{ error: any }>());

export const deleteDividend = createAction('[DIVIDEND] Delete Dividend', props<{ id: string }>());
export const deleteDividendSuccess = createAction('[DIVIDEND] Delete Dividend Success', props<{ id: string }>());
export const deleteDividendFailure = createAction('[DIVIDEND] Delete Dividend Failure', props<{ error: any }>());