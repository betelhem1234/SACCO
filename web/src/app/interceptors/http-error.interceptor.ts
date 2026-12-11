import { Injectable } from '@angular/core';
import {
    HttpRequest,
    HttpHandler,
    HttpEvent,
    HttpInterceptor,
    HttpErrorResponse
} from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { MatSnackBar } from '@angular/material/snack-bar';

@Injectable()
export class HttpErrorInterceptor implements HttpInterceptor {
    constructor(private snackBar: MatSnackBar) {}

    intercept(request: HttpRequest<unknown>, next: HttpHandler): Observable<HttpEvent<unknown>> {
        return next.handle(request).pipe(
            catchError((error: HttpErrorResponse) => {
                let errorMessage = 'An unexpected error occurred';

                if (error.error instanceof ErrorEvent) {
                    // Client-side error
                    errorMessage = `Error: ${error.error.message}`;
                } else if (error.status === 403) {
                    errorMessage = 'Access Denied: You do not have permission to perform this action.';
                } else if (error.status === 400) {
                    errorMessage = error.error?.message || error.error || 'Invalid request data provided.';
                } else if (error.status === 404) {
                    errorMessage = error.error?.message || 'Requested resource was not found.';
                } else if (error.status === 500) {
                    errorMessage = 'Internal server error. Please contact the administrator.';
                }

                if (error.status !== 401 && typeof errorMessage === 'string') {
                    this.snackBar.open(errorMessage, 'Close', {
                        duration: 5000,
                        panelClass: ['error-snackbar'],
                        horizontalPosition: 'center',
                        verticalPosition: 'bottom'
                    });
                }

                return throwError(() => error);
            })
        );
    }
}
