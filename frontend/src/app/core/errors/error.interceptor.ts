import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { extractApiErrorMessage } from '../api/api-error.util';
import { GlobalErrorService } from './global-error.service';

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const globalErrors = inject(GlobalErrorService);

  return next(req).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse) {
        const isAuthRefresh = req.url.includes('/api/v1/auth/refresh') && err.status === 401;
        const isMissingExtraction = req.url.endsWith('/extraction') && err.status === 404;

        if (!isAuthRefresh && !isMissingExtraction) {
          const title =
            err.status === 0
              ? 'Connection Error'
              : err.status >= 500
                ? 'Server Error'
                : err.status === 403
                  ? 'Access Denied'
                  : 'Request Error';
          globalErrors.show(extractApiErrorMessage(err), title);
        }
      }
      return throwError(() => err);
    }),
  );
};
